# hotel-service-v2 : service Hôtel, version 2

Deuxième implémentation du service Hôtel, **indépendante de la V1** (`hotel-service`), avec sa propre base.
Les deux versions peuvent tourner en même temps pour être comparées.

| | V1 (`hotel-service`) | V2 (`hotel-service-v2`) |
|---|---|---|
| Port | 8082 | **8084** |
| Base PostgreSQL (privée) | `hotel_db` | **`hotel_v2_db`** |
| URI racine | `/api/v1` | **`/api/v2`** (version dans l'URI) |
| Swagger | <http://localhost:8082/q/swagger-ui> | <http://localhost:8084/q/swagger-ui> |

## Ressources

`Chambre` : `{ "id": 2, "type": "DOUBLE", "capacite": 2, "prix": 120.0, "nombreTotal": 8, "nombreDispo": 6 }`
(`nombreDispo` est en lecture seule : il est calculé par le service à partir des réservations)

`Reservation` : `{ "id": 1, "chambreId": 2, "nombre": 2, "client": "Ali", "montant": 240.0, "dateReservation": "..." }`

| Méthode | URI | Description | Réponses |
|---|---|---|---|
| GET | `/api/v2/chambres` | Liste (filtres `?type=DOUBLE`, `?disponible=true`) | 200 |
| GET | `/api/v2/chambres/{id}` | Détail | 200, 404 |
| POST | `/api/v2/chambres` | Créer | 201 + `Location`, 400 |
| PUT | `/api/v2/chambres/{id}` | Modifier | 200, 400, 404, 409 (stock < chambres réservées) |
| DELETE | `/api/v2/chambres/{id}` | Supprimer | 204, 404, 409 (réservations existantes) |
| GET | `/api/v2/chambres/{id}/reservations` | Réservations d'une chambre (sous-ressource) | 200, 404 |
| GET | `/api/v2/reservations` | Liste (filtre `?client=Ali`) | 200 |
| GET | `/api/v2/reservations/{id}` | Détail | 200, 404 |
| POST | `/api/v2/reservations` | **Réserver** : `{"chambreId":2,"nombre":1,"client":"Ali"}` | 201 + `Location`, 400, 404, 409 (stock insuffisant) |
| DELETE | `/api/v2/reservations/{id}` | **Annuler** (les chambres redeviennent disponibles) | 204, 404 |

Format d'erreur : `{ "status": 409, "erreur": "Conflict", "message": "..." }`.

## Comparaison des deux implémentations

La V1 a évolué : elle gère aujourd'hui les dates et sert l'orchestrateur. La comparaison porte sur son état actuel.

| Critère | V1 (`hotel-service`) | V2 (`hotel-service-v2`) |
|---|---|---|
| Usage visé | service appelé par un orchestrateur | service appelé directement par un client |
| Réserver | `PUT /chambres/{id}/reservations/{reference}` | `POST /reservations` |
| Identifiant de la réservation | choisi par l'appelant | choisi par le service |
| Réponse | 200 | 201 + `Location` |
| Rejouer la requête | sans effet (idempotent) | crée une seconde réservation |
| Annuler | `PUT /reservations/{reference}/annulation`, historique conservé | `DELETE /reservations/{id}`, réservation supprimée |
| Annulation reçue avant la réservation | référence bloquée | 404 |
| Disponibilité | calculée par nuit, selon les dates | compteur `nombreDispo`, sans dates |
| Consulter les réservations | non exposé | `GET /reservations`, `GET /chambres/{id}/reservations` |
| Modification concurrente | `ETag` et `If-Match` (412, 428) | dernière écriture gagnante |
| Erreurs | Problem Details (RFC 9457) | `{status, erreur, message}` |
| Sécurité | HTTP Basic et rôles | aucune |
| Schéma | Flyway, données conservées | recréé à chaque démarrage |
| Point commun | verrou pessimiste contre la survente, OpenAPI, sonde de santé | idem |

**Conclusion.** Les deux API sont correctes, pour des usages différents. La V2 est la plus simple à utiliser : `POST`
crée, `DELETE` supprime. Mais après un délai dépassé, un client ne peut pas rejouer son `POST` sans risquer une double
réservation. La V1 lève ce risque grâce au `PUT` identifié par une référence : c'est pourquoi l'orchestrateur l'utilise.

## Lancer

```bash
# depuis la racine du dépôt
docker compose --profile v2 up --build     # toute la pile, plus l'hôtel V2 (8084)
```

> Si la base `hotel_v2_db` est introuvable (volume PostgreSQL créé avant l'ajout de la V2) :
> `docker compose --profile v2 down -v` puis relancer (le script `infra/init-databases.sql` ne tourne qu'au 1er démarrage).

Développement : `docker compose up -d postgres` puis `cd hotel-service-v2 && mvn quarkus:dev`.

Tests : `cd hotel-service-v2 && mvn test` (Docker requis).

## Essayer

```bash
curl localhost:8084/api/v2/chambres
curl "localhost:8084/api/v2/chambres?type=SUITE&disponible=true"
curl -i -X POST localhost:8084/api/v2/reservations -H "Content-Type: application/json" \
     -d '{"chambreId":3,"nombre":2,"client":"Ali"}'          # 201 + Location
curl localhost:8084/api/v2/chambres/3/reservations
curl -i -X DELETE localhost:8084/api/v2/reservations/2         # 204, chambres rendues
```
