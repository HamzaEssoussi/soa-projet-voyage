# Service Vols

Service Quarkus sur le port `8083`, avec PostgreSQL (`vols_db`). Flyway crée le
schéma et les vols de démonstration au démarrage.

Depuis la racine du dépôt, démarrez l'ensemble des services avec
`docker compose up --build`. En développement local, démarrez PostgreSQL avec
`docker compose up -d postgres`, puis lancez `mvn quarkus:dev` dans ce dossier.

Toutes les routes sont préfixées par `/api/v1`.

| Méthode | Route | Description |
|---|---|---|
| `GET`, `POST` | `/api/v1/vols` | Lister (filtre `?date=`) ou créer un vol |
| `GET`, `PUT`, `DELETE` | `/api/v1/vols/{numero}/{date}` | Lire, modifier ou supprimer un vol |
| `PUT` | `/api/v1/vols/{numero}/{date}/reservations/{reference}` | Réserver des places |
| `PUT` | `/api/v1/reservations/{reference}/annulation` | Annuler une réservation |
| `PUT` | `/api/v1/vols/{numero}/{date}/annulation` | Signaler l'annulation d'un vol |

Les réservations sont idempotentes pour une même référence et une même demande.
Les erreurs suivent le format Problem Details (`application/problem+json`).
Voir [le README racine](../README.md) pour le scénario de réservation complet.
Contrat : [vols-service.yaml](../docs/openapi/vols-service.yaml). Détails : [API](../docs/api.md).
