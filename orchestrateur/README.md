# Orchestrateur

Service Quarkus sur le port `8080`, avec PostgreSQL (`orchestrateur_db`). Il réserve un voyage complet en appelant les
services vols, hôtel et paiement, et compense les étapes déjà faites en cas d'échec.

| Méthode | Route | Description |
|---|---|---|
| `GET`, `POST` | `/api/v1/reservations` | Lister ou créer une réservation (en-tête `Idempotency-Key`) |
| `GET` | `/api/v1/reservations/{id}` | Lire une réservation et son état |
| `POST` | `/api/v1/reservations/{id}/annulations` | Annuler `VOL`, `HOTEL` ou `TOUT` |
| `POST` | `/api/v1/vols/{numero}/{date}/annulation` | Vol annulé par la compagnie |
| `POST` | `/api/v1/chambres/{id}/retrait` | Chambre retirée par l'hôtelier |

| Paquet | Contenu |
|---|---|
| `web` | API REST, erreurs, corrélation |
| `service` | saga (`ReservationService`), règles de dates (`Regles`), reprise (`Reprise`) |
| `client` | appels aux services et tolérance aux pannes (`Partenaires`) |
| `model` | journal de la saga (`Reservation`, `Statut`) |

Les tests (`mvn test`) simulent les trois services par un serveur HTTP local : succès, refus, panne, compensation,
reprise, idempotence et droits d'accès.

Fonctionnement et patterns : [docs/saga.md](../docs/saga.md).
Contrat : [orchestrateur.yaml](../docs/openapi/orchestrateur.yaml).
