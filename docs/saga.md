# Orchestrateur : réserver un voyage de façon cohérente

[← Retour au README](../README.md)

Réserver un voyage modifie trois bases appartenant à trois services. Aucune transaction ACID ne peut les couvrir
ensemble. L'orchestrateur garantit autrement le même résultat métier : **tout est réservé et payé, ou rien ne l'est**.

## Correspondance avec le module SOA

| Notion | Réponse du projet | Code |
|---|---|---|
| Composition de services | un service compose vols, hôtel et paiement, qui s'ignorent | [`ReservationService`](../orchestrateur/src/main/java/com/soa/orchestrateur/service/ReservationService.java) |
| Orchestration | un coordinateur central décide de l'ordre et des annulations | `executer` |
| Saga et compensation | transactions locales successives, chacune avec son opération inverse | `compenser`, `synchroniser` |
| Tolérance aux pannes | délais, retry, circuit breaker, bulkhead | [`Partenaires`](../orchestrateur/src/main/java/com/soa/orchestrateur/client/Partenaires.java) |
| Garantie d'exécution | au moins une fois + idempotence = effet unique | `PUT` par référence |
| Convergence | une tâche reprend les sagas inachevées jusqu'à un état final | [`Reprise`](../orchestrateur/src/main/java/com/soa/orchestrateur/service/Reprise.java) |
| Cohérence à terme | état intermédiaire visible et annoncé (202), jamais présenté comme un succès | [`Statut`](../orchestrateur/src/main/java/com/soa/orchestrateur/model/Statut.java) |

## Le processus

### Tout réussit

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant O as Orchestrateur
    participant V as Vols
    participant H as Hôtel
    participant P as Paiement
    C->>O: POST /reservations, Idempotency-Key
    O->>O: vérifier les dates, enregistrer EN_COURS
    O->>V: PUT /vols/TU714/{date}/reservations/{id}
    V-->>O: 200, montant
    opt aller-retour
        O->>V: PUT /vols/TU715/{date}/reservations/{id}-R
        V-->>O: 200, montant
    end
    O->>H: PUT /chambres/2/reservations/{id}
    H-->>O: 200, montant
    O->>P: PUT /paiements/{id}, total
    P-->>O: 200
    O->>O: CONFIRMEE
    O-->>C: 201 Created, Location
```

Le débit est placé **en dernier** : c'est l'étape pivot. Avant lui, tout se compense sans toucher à l'argent du client.

### Un service refuse : compensation immédiate

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant O as Orchestrateur
    participant V as Vols
    participant H as Hôtel
    participant P as Paiement
    C->>O: POST /reservations
    O->>V: réserver
    V-->>O: 200
    O->>H: réserver
    H-->>O: 200
    O->>P: débiter
    P-->>O: 409 Solde insuffisant
    rect rgb(255, 235, 230)
        Note over O,P: Compensation
        O->>O: enregistrer l'intention, ANNULATION_EN_COURS
        O->>H: PUT /reservations/{id}/annulation
        H-->>O: 200
        O->>V: PUT /reservations/{id}/annulation
        V-->>O: 200
        O->>P: PUT /paiements/{id}/remboursement
        P-->>O: 200, rien à rendre, référence bloquée
    end
    O->>O: ECHOUEE
    O-->>C: 409 Solde insuffisant
```

Un refus métier (4xx) n'est jamais retenté : réessayer ne changerait pas la réponse.

### Un service est en panne : compensation différée

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant O as Orchestrateur
    participant V as Vols
    participant H as Hôtel
    participant P as Paiement
    Note over P: arrêté
    C->>O: POST /reservations
    O->>V: réserver
    V-->>O: 200
    O->>H: réserver
    H-->>O: 200
    loop 3 essais
        O-xP: débiter
    end
    Note over O: a-t-il débité ? résultat inconnu
    O->>H: annuler
    H-->>O: 200
    O->>V: annuler
    V-->>O: 200
    O-xP: rembourser
    O-->>C: 202 Accepted, ANNULATION_EN_COURS
    Note over P: redémarré
    loop toutes les 15 s
        O->>P: rembourser le total
    end
    P-->>O: 200
    O->>O: ECHOUEE, état final
    C->>O: GET /reservations/{id}
    O-->>C: 200, ECHOUEE et motif
```

Après un délai dépassé, l'orchestrateur **ne sait pas** si le débit a eu lieu. Il demande donc le remboursement dans
tous les cas : si le débit existe, il est rendu ; sinon, la référence est bloquée et un débit tardif sera refusé.

## Cycle de vie d'une réservation

```mermaid
stateDiagram-v2
    [*] --> EN_COURS
    EN_COURS --> CONFIRMEE : débit accepté
    EN_COURS --> ANNULATION_EN_COURS : refus, panne ou abandon de plus de 2 min
    CONFIRMEE --> ANNULATION_EN_COURS : annulation client ou partenaire
    PARTIELLEMENT_ANNULEE --> ANNULATION_EN_COURS : annulation du reste
    ANNULATION_EN_COURS --> ANNULATION_EN_COURS : service indisponible, reprise
    ANNULATION_EN_COURS --> ECHOUEE : échec entièrement compensé
    ANNULATION_EN_COURS --> PARTIELLEMENT_ANNULEE : vol ou hôtel annulé
    ANNULATION_EN_COURS --> ANNULEE : vol et hôtel annulés
    ECHOUEE --> [*]
    ANNULEE --> [*]
```

L'état est **déduit** de ce qui reste à faire (`resteAFaire`), pas fixé à la main. Une réservation ne peut donc pas
être `ANNULEE` tant qu'un siège, une chambre ou un remboursement est en attente.

## Nature de chaque étape

| Étape | Type | Opération inverse | Rejouable car |
|---|---|---|---|
| Réserver le vol (aller, retour) | compensable | annulation de la réservation | même référence |
| Réserver l'hôtel | compensable | annulation de la réservation | même référence |
| Débiter | **pivot** | remboursement | même référence et même montant |
| Annuler, rembourser | réessayable jusqu'au succès | | état cible, total cumulé |

## Tolérance aux pannes

| Mécanisme | Réglage | Ce qu'il évite |
|---|---|---|
| Délai de connexion et de lecture | 1 s et 2 s | attendre sans fin un service bloqué |
| Retry | 2 nouvelles tentatives, 200 ms ± 100 ms | échouer sur une coupure brève ; la gigue évite les vagues synchronisées |
| Retry sélectif | pannes réseau et 5xx uniquement | répéter un refus métier |
| Circuit breaker | ouvert si 50 % d'échecs sur 8 appels, pendant 5 s | insister auprès d'un service déjà en difficulté |
| Bulkhead | 10 appels simultanés par opération | qu'un partenaire lent épuise tous les threads |
| Reprise | toutes les 15 s | qu'une compensation soit oubliée |

```mermaid
stateDiagram-v2
    direction LR
    Ferme --> Ouvert : 4 échecs ou plus sur 8 appels
    Ouvert --> DemiOuvert : après 5 s
    DemiOuvert --> Ferme : essai réussi
    DemiOuvert --> Ouvert : essai échoué
    note right of Ouvert : appels refusés immédiatement
```

**Panne de l'orchestrateur lui-même.** Chaque étape est enregistrée avant la suivante. Au redémarrage, `Reprise`
retrouve les réservations `ANNULATION_EN_COURS` et les termine ; une réservation `EN_COURS` sans activité depuis
2 minutes est compensée. La reprise peut croiser une compensation encore en cours et répéter un appel : c'est sans
effet, puisque chaque opération est idempotente. En cas de doute, le projet **annule** plutôt que de confirmer sans certitude.

## Garanties

| Garantie | Comment |
|---|---|
| Pas de double réservation côté client | `Idempotency-Key` unique en base ; même clé et même corps : même réponse ; corps différent : 422 |
| Pas de double effet entre services | appels « au moins une fois » vers des `PUT` identifiés par la référence |
| Pas de double remboursement | total cumulé attendu, borné par le montant débité |
| Pas de réservation fantôme | une annulation arrivée avant la réservation bloque la référence |
| Pas de survente | verrou pessimiste local, plus contrainte `CHECK` pour les sièges et le solde |
| Pas de faux succès | 201 seulement si la réservation est `CONFIRMEE`, sinon 202 |
| Pas de verrou pendant un appel réseau | transactions locales courtes (`QuarkusTransaction.requiringNew`) |

### ACID ou BASE ?

| Propriété | Dans un service | Pour la saga |
|---|---|---|
| Atomicité | transaction locale | par compensation : effets annulés, pas invisibles |
| Cohérence | immédiate | à terme, après convergence |
| Isolation | verrou de ligne | **non garantie** : pendant quelques instants, un siège peut paraître pris puis redevenir libre |
| Durabilité | PostgreSQL | journal de la saga dans `orchestrateur_db` |

Le défaut d'isolation est limité par les états `EN_COURS` et `ANNULATION_EN_COURS`, qui signalent qu'une donnée est
provisoire. Sa conséquence reste acceptable : un autre client peut se voir refuser une place libérée peu après.

## Pourquoi pas une autre solution ?

| Alternative | Raison du refus |
|---|---|
| Validation à deux phases (2PC) | verrous conservés dans trois bases pendant les échanges, blocage si le coordinateur tombe, incompatible avec de simples API REST |
| Chorégraphie par événements | processus dispersé entre les services et courtier à exploiter ; peu lisible pour quatre étapes ordonnées |
| Appels REST sans compensation | un échec du paiement laisserait un siège et une chambre bloqués |

## Annulations après confirmation

Elles réutilisent le même mécanisme : enregistrer l'intention, puis `synchroniser` jusqu'à ce qu'il ne reste rien à faire.

| Origine | Effet | Remboursement |
|---|---|---|
| Client | vol, hôtel ou tout | 100 % à 7 jours ou plus, 50 % de 2 à 6 jours, 0 % ensuite |
| Compagnie | toutes les réservations du vol, aller et retour ensemble | 100 % des vols |
| Hôtelier | toutes les réservations à venir de la chambre | 100 % de l'hôtel |

## Observabilité

L'en-tête `X-Correlation-ID` est créé par l'orchestrateur (ou repris du client), transmis à chaque appel et écrit dans
les logs, avec une ligne par requête. Une recherche sur cet identifiant suit donc une même demande dans tous les
services : [exemple de trace](preuves.md#3-solde-insuffisant--compensation).

## Limites assumées

- L'orchestrateur est un point central. Son état étant en base, il peut redémarrer sans perte, mais plusieurs instances
  demanderaient de répartir la reprise (elle resterait correcte grâce à l'idempotence, avec des appels redondants).
- La reprise réessaie à intervalle fixe et sans limite : en production, on ajouterait une alerte après un délai donné.
- HTTP Basic et mots de passe de démonstration : à remplacer par HTTPS et OpenID Connect.
- Les seuils (délais, taux de remboursement) sont des choix du groupe.

Preuves d'exécution : [captures et scénarios](preuves.md).
