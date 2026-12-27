# Service Paiement

Service Quarkus sur le port `8081`, avec PostgreSQL (`paiement_db`). Le schéma et
les comptes de démonstration sont créés par Flyway.

Depuis la racine du dépôt, démarrez l'ensemble des services avec
`docker compose up --build`. En développement local, démarrez PostgreSQL avec
`docker compose up -d postgres`, puis lancez `mvn quarkus:dev` dans ce dossier.

Toutes les routes sont préfixées par `/api/v1`. Les comptes se gèrent sous
`/comptes`; les opérations de paiement sont identifiées par une référence :

| Méthode | Route | Description |
|---|---|---|
| `GET`, `POST` | `/api/v1/comptes` | Lister ou créer un compte |
| `GET`, `PUT`, `DELETE` | `/api/v1/comptes/{numero}` | Lire, modifier ou supprimer un compte |
| `GET`, `PUT` | `/api/v1/paiements/{reference}` | Lire ou débiter un paiement |
| `PUT` | `/api/v1/paiements/{reference}/remboursement` | Rembourser un montant cumulé |

Un débit est idempotent pour une même référence et un même compte/montant.
Les erreurs suivent le format Problem Details (`application/problem+json`).
Voir [le README racine](../README.md) pour le scénario de réservation complet.
Contrat : [paiement-service.yaml](../docs/openapi/paiement-service.yaml). Détails : [API](../docs/api.md).
