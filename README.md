# Projet SOA : réservation de voyage

[![CI](https://github.com/HamzaEssoussi/soa-projet-voyage/actions/workflows/ci.yml/badge.svg)](https://github.com/HamzaEssoussi/soa-projet-voyage/actions/workflows/ci.yml)

Un orchestrateur compose trois services REST indépendants (vols, hôtel, paiement) pour réserver un voyage complet.
Si une étape échoue, les précédentes sont compensées : tout est réservé et payé, ou rien ne l'est.

**Groupe** : Hamza Essoussi, Mohamed Aziz Ncir, Yacine Boujelbene, Souhail Mbarki

![Réservation confirmée dans l'application de démonstration](docs/images/reservation-confirmee.png)

## Documentation

| Document | Contenu |
|---|---|
| [Mise en marche](docs/installation.md) | prérequis, lancement, vérification, démonstration de panne, dépannage |
| [API des microservices](docs/api.md) | contrats OpenAPI, URI, bonnes pratiques, patterns, codes HTTP |
| [Orchestrateur et saga](docs/saga.md) | orchestration, compensation, tolérance aux pannes, garanties, convergence |
| [Architecture](docs/architecture.md) | vue d'ensemble, couches, modèles de données, choix techniques |
| [Preuves](docs/preuves.md) | captures, scénarios exécutés, logs, tests |
| [Comparaison des deux services hôtel](hotel-service-v2/README.md) | deux conceptions REST de la même fonction |

## Services

| Service | Port | Base | Rôle |
|---|---|---|---|
| [orchestrateur](orchestrateur/README.md) | 8080 | orchestrateur_db | Réservation complète, annulation, remboursement |
| [paiement-service](paiement-service/README.md) | 8081 | paiement_db | Comptes, débits, remboursements |
| [hotel-service](hotel-service/README.md) | 8082 | hotel_db | Chambres et réservations par dates |
| [vols-service](vols-service/README.md) | 8083 | vols_db | Vols datés et réservations |
| front | 3000 | | Application React de démonstration |
| [hotel-service-v2](hotel-service-v2/README.md) | 8084 | hotel_v2_db | Seconde implémentation, lancée avec `--profile v2` |

```mermaid
flowchart LR
    client([Client]) -->|POST /reservations| orch[orchestrateur]
    orch -->|1. réserver| vols[vols-service]
    orch -->|2. réserver| hotel[hotel-service]
    orch -->|3. débiter| paie[paiement-service]
    orch -.->|en cas d'échec : annuler, rembourser| vols & hotel & paie
    vols --> dv[(vols_db)]
    hotel --> dh[(hotel_db)]
    paie --> dp[(paiement_db)]
    orch --> do[(orchestrateur_db)]
```

## Lancer

```bash
cp .env.example .env
docker compose up -d --build --wait
```

Application : <http://localhost:3000>. Swagger : <http://localhost:8080/q/swagger-ui> (et 8081 à 8083, bouton *Authorize*).
Vérification automatique des scénarios : `bash scripts/scenarios.sh`. Détails : [mise en marche](docs/installation.md).

Données : TU714 (TUN→CDG) dans 30 et 37 jours, retour TU715 dans 35 et 42 jours, AF342 (CDG→TUN)
dans 4 jours, TU999 (TUN→IST, un seul siège). Chambres : 1 simple, 2 double, 3 suite.

## Sécurité

HTTP Basic avec rôles. Mots de passe de démonstration dans `.env` ; hors démonstration il faut
HTTPS, des mots de passe forts et de préférence OpenID Connect (Keycloak).

| Utilisateur | Mot de passe | Rôle | Droits |
|---|---|---|---|
| client1 | client1-pass | CLIENT | ses réservations (compte TN001, 5000) |
| client2 | client2-pass | CLIENT | ses réservations (compte TN002, 100) |
| admin | admin-pass | ADMIN | catalogue, comptes, toutes les réservations |
| compagnie | compagnie-pass | PARTENAIRE_VOL | annuler un vol (via l'orchestrateur) |
| hotelier | hotelier-pass | PARTENAIRE_HOTEL | retirer une chambre (via l'orchestrateur) |
| orchestrateur | service-secret | SERVICE | appels internes entre services |

La consultation des vols et chambres est publique. La réservation d'un autre client répond 404.

## Essayer

```bash
curl "localhost:8083/api/v1/vols?page=0&size=5"
D1=AAAA-MM-JJ   # date d'un TU714
D2=AAAA-MM-JJ   # date d'un TU715 (retour), après D1

curl -i -u client1:client1-pass -X POST localhost:8080/api/v1/reservations \
  -H "Content-Type: application/json" -H "Idempotency-Key: voyage-001" \
  -d "{\"compte\":\"TN001\",\"numeroVol\":\"TU714\",\"dateVol\":\"$D1\",\"places\":2,
       \"chambreId\":2,\"dateArrivee\":\"$D1\",\"dateDepart\":\"$D2\",\"chambres\":1,
       \"numeroVolRetour\":\"TU715\",\"dateVolRetour\":\"$D2\"}"
# Aller simple : retirer numeroVolRetour et dateVolRetour

curl -u client1:client1-pass -X POST localhost:8080/api/v1/reservations/{id}/annulations \
  -H "Content-Type: application/json" -d '{"element":"VOL"}'      # VOL, HOTEL ou TOUT

# Annulations par les partenaires : toujours via l'orchestrateur, qui rembourse
curl -u compagnie:compagnie-pass -X POST localhost:8080/api/v1/vols/TU714/$D1/annulation
curl -u hotelier:hotelier-pass -X POST localhost:8080/api/v1/chambres/2/retrait

# ETag : lire, puis renvoyer l'ETag reçu dans If-Match
curl -i localhost:8082/api/v1/chambres/1
curl -i -u admin:admin-pass -X PUT localhost:8082/api/v1/chambres/1 -H "Content-Type: application/json" \
  -H 'If-Match: "VALEUR_ETAG"' -d '{"type":"SIMPLE","capacite":1,"nombreTotal":10,"prixNuit":85}'
```

Sans `If-Match` : 428. ETag périmé : 412. `GET` avec `If-None-Match` à jour : 304.
Listes paginées : `?page=0&size=20` (maximum 100), total dans l'en-tête `X-Total-Count`.

## Règles métier

Les seuils et taux ci-dessous sont des choix du groupe
(annulation : `orchestrateur/src/main/resources/application.properties`).

| Règle | Refus |
|---|---|
| Vol dans le passé ou à plus d'un an | 422 |
| Vol retour qui ne relie pas la destination à l'origine | 422 |
| Départ de l'hôtel ni le jour du vol retour ni la veille | 422 |
| Arrivée à l'hôtel avant le vol, ou après le lendemain du vol | 422 |
| Départ de l'hôtel non postérieur à l'arrivée, ou séjour de plus de 30 nuits | 422 |
| Personnes au-delà de la capacité des chambres | 422 |
| Chambre complète sur au moins une nuit de la période | 409 |
| Annulation après la date du vol ou de l'arrivée | 409 |
| Changement du trajet d'un vol déjà réservé | 409 |

L'aller-retour est indivisible : `VOL` annule les deux trajets, et l'annulation d'un trajet par la
compagnie rembourse les deux. Le barème client se calcule sur la date du vol aller.

Remboursement d'une annulation demandée par le client, calculé séparément pour le vol
(date du vol) et l'hôtel (date d'arrivée) : 100 % à 7 jours ou plus, 50 % de 2 à 6 jours,
0 % à moins de 2 jours. Échec de réservation ou annulation par le partenaire : 100 %.
Quand la compagnie annule un vol, la chambre reste réservée ; le client peut l'annuler
selon le barème.

## Structure du dépôt

```
orchestrateur/        saga : réservation, compensation, reprise
paiement-service/     comptes et paiements
hotel-service/        chambres et réservations par dates
hotel-service-v2/     seconde implémentation du service hôtel
vols-service/         vols et réservations de sièges
front/                application React de démonstration
infra/                création des bases
scripts/              scénarios de démonstration, export OpenAPI
docs/                 documentation, contrats OpenAPI, captures
.github/workflows/    intégration continue
```

## Limites connues

- Pas de catalogue de séjours (destinations, options) ni de calcul de prix avant réservation.
- Pas de simulation de lenteur chez les partenaires : on arrête un service pour montrer la panne.
