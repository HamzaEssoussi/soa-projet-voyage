# Service Hôtel

Service Quarkus sur le port `8082`, avec PostgreSQL (`hotel_db`). Flyway crée le schéma et les chambres de
démonstration au démarrage. C'est cette version que l'orchestrateur utilise.

Depuis la racine du dépôt, démarrez l'ensemble des services avec `docker compose up --build`. En développement local,
démarrez PostgreSQL avec `docker compose up -d postgres`, puis lancez `mvn quarkus:dev` dans ce dossier.

Toutes les routes sont préfixées par `/api/v1`.

| Méthode | Route | Description |
|---|---|---|
| `GET`, `POST` | `/api/v1/chambres` | Lister ou créer une chambre |
| `GET`, `PUT`, `DELETE` | `/api/v1/chambres/{id}` | Lire, modifier ou supprimer une chambre |
| `GET` | `/api/v1/chambres/{id}/disponibilite` | Chambres libres entre deux dates |
| `PUT` | `/api/v1/chambres/{id}/reservations/{reference}` | Réserver sur une période |
| `PUT` | `/api/v1/reservations/{reference}/annulation` | Annuler une réservation |
| `PUT` | `/api/v1/chambres/{id}/retrait` | Retirer une chambre de la vente |

L'occupation est calculée nuit par nuit : le jour du départ, la chambre est de nouveau libre.
Les réservations sont idempotentes pour une même référence et une même demande.
Les erreurs suivent le format Problem Details (`application/problem+json`).

Contrat : [hotel-service.yaml](../docs/openapi/hotel-service.yaml). Détails : [API](../docs/api.md).
Autre implémentation : [comparaison avec la V2](../hotel-service-v2/README.md).
