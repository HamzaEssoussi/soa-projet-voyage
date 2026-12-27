# Architecture

[← Retour au README](../README.md)

## Vue d'ensemble

```mermaid
flowchart LR
    navigateur([Navigateur])
    subgraph compose[Docker Compose]
        front["front<br/>React + nginx<br/>:3000"]
        orch["orchestrateur<br/>saga, reprise<br/>:8080"]
        vols["vols-service<br/>:8083"]
        hotel["hotel-service<br/>:8082"]
        paie["paiement-service<br/>:8081"]
        v2["hotel-service-v2<br/>:8084, profil v2"]
        subgraph pg[PostgreSQL 16]
            dbo[(orchestrateur_db)]
            dbv[(vols_db)]
            dbh[(hotel_db)]
            dbp[(paiement_db)]
            db2[(hotel_v2_db)]
        end
    end
    navigateur --> front
    front -->|"/o/"| orch
    front -->|"/v/ catalogue"| vols
    front -->|"/h/ catalogue"| hotel
    front -->|"/p/ comptes"| paie
    orch -->|"PUT idempotents"| vols
    orch --> hotel
    orch --> paie
    orch --> dbo
    vols --> dbv
    hotel --> dbh
    paie --> dbp
    v2 --> db2
```

- **Une base par service.** Aucun service ne lit la base d'un autre ; ils ne communiquent que par REST/JSON.
  Les cinq bases partagent un seul conteneur PostgreSQL pour alléger la démonstration.
- **Services autonomes.** Vols, hôtel et paiement ne se connaissent pas. Seul l'orchestrateur connaît le processus.
- **nginx** sert le front et relaie `/o/`, `/v/`, `/h/`, `/p/` vers les services : tout passe par la même origine,
  donc sans configuration CORS.

## Couches d'un service

Les quatre services suivent la même organisation.

```mermaid
flowchart TB
    subgraph web["web : HTTP uniquement"]
        R["Resource<br/>URI, codes, en-têtes, rôles"]
        E["ApiErreurs<br/>exceptions vers Problem Details"]
        C["CorrelationFilter<br/>X-Correlation-ID"]
        A["ApiDocumentation<br/>OpenAPI"]
    end
    subgraph service["service : règles métier"]
        S["Service<br/>transactions, verrous, idempotence"]
    end
    subgraph model["model : persistance"]
        M["Entités Panache"]
    end
    DB[("Base privée<br/>schéma Flyway")]
    subgraph client["client : orchestrateur seulement"]
        P["Partenaires<br/>retry, circuit breaker, bulkhead"]
        K["Clients REST<br/>vols, hôtel, paiement"]
    end
    R --> S --> M --> DB
    S --> P --> K
```

| Principe | Application |
|---|---|
| Responsabilité unique | la ressource traduit le HTTP, le service décide, l'entité persiste |
| Règles testables seules | `Regles` et `Occupation` sont des fonctions pures, sans base ni réseau |
| Point d'accès unique | tout appel sortant passe par `Partenaires`, qui porte la tolérance aux pannes |
| Configuration externe | URL, mots de passe, délais et barème hors du code |
| Schéma versionné | migrations Flyway, contraintes `CHECK` en dernier rempart |

## Modèles de données

Chaque cadre est une base distincte. Les liens entre bases sont **logiques** (la référence de réservation),
jamais des clés étrangères.

```mermaid
erDiagram
    ORCHESTRATEUR_Reservation {
        varchar id PK "référence transmise aux services"
        varchar cleIdempotence UK
        varchar compte
        varchar numeroVol
        date dateVol
        varchar numeroVolRetour "nul si aller simple"
        bigint chambreId
        numeric prixVol
        numeric prixHotel
        varchar statut
        boolean annulerVol
        boolean volLibere
        boolean annulerHotel
        boolean hotelLibere
        numeric remboursementDemande
        numeric remboursementTraite
    }
    VOLS_Vol {
        varchar numero PK
        date dateDepart PK
        varchar origine
        varchar destination
        int nombreSieges
        int nombreSiegesDispo
        numeric prix
        boolean annule
    }
    VOLS_Reservation {
        varchar reference PK
        varchar numeroVol FK
        date dateDepart FK
        int places
        numeric montant
        boolean annulee
    }
    HOTEL_Chambre {
        bigint id PK
        varchar type
        int capacite
        int nombreTotal
        numeric prixNuit
        boolean retiree
    }
    HOTEL_Reservation {
        varchar reference PK
        bigint chambreId FK
        date dateArrivee
        date dateDepart
        int nombre
        numeric montant
        boolean annulee
    }
    PAIEMENT_Compte {
        varchar numero PK
        numeric solde
    }
    PAIEMENT_Paiement {
        varchar reference PK
        varchar compteNumero FK
        numeric montant
        numeric montantRembourse
    }
    VOLS_Vol ||--o{ VOLS_Reservation : "réservé par"
    HOTEL_Chambre ||--o{ HOTEL_Reservation : "réservée par"
    PAIEMENT_Compte ||--o{ PAIEMENT_Paiement : "débité par"
    ORCHESTRATEUR_Reservation ||..o{ VOLS_Reservation : "id, id-R"
    ORCHESTRATEUR_Reservation ||..o| HOTEL_Reservation : "id"
    ORCHESTRATEUR_Reservation ||..o| PAIEMENT_Paiement : "id"
```

Le nombre de chambres libres n'est pas stocké : il est calculé nuit par nuit à partir des réservations actives.
Il ne peut donc pas diverger de leur contenu.

## Choix techniques

| Choix | Raison |
|---|---|
| Java 21, Quarkus 3.15 | JAX-RS, MicroProfile (Fault Tolerance, REST Client, OpenAPI, Health) intégrés |
| Orchestration, pas de chorégraphie | processus lisible et suivi au même endroit ; pas de courtier de messages à exploiter |
| REST synchrone | le client attend une réponse immédiate ; la reprise asynchrone ne sert qu'aux compensations |
| Verrou pessimiste | la dernière place et le solde sont disputés ; la transaction reste locale et courte |
| `BigDecimal` et `LocalDate` | pas d'arrondi sur l'argent, pas de décalage de fuseau sur les dates |
