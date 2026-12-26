# hotel-service-v2 : service Hôtel, version 2

> Note (étape 1) : la comparaison ci-dessous porte sur la V1 initiale. La V1 actuelle utilise /api/v1 et des réservations datées (voir le README racine).

Deuxième implémentation du service Hôtel, **indépendante de la V1** (`hotel-service` n'est pas modifié).
Les deux versions tournent en même temps pour pouvoir les comparer.

| | V1 (`hotel-service`) | V2 (`hotel-service-v2`) |
|---|---|---|
| Port | 8082 | **8084** |
| Base PostgreSQL (privée) | `hotel_db` | **`hotel_v2_db`** |
| URI racine | `/` | **`/api/v2`** (version dans l'URI) |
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

Format d'erreur identique au contrat commun : `{ "status": 409, "erreur": "Conflict", "message": "..." }`.

## Comparaison V1 / V2

| Critère | V1 | V2 |
|---|---|---|
| Style des URI | Verbes dans l'URI : `POST /chambres/{id}/reserver`, `POST /chambres/{id}/liberer` (style RPC) | Uniquement des **noms** : `POST /reservations` pour réserver, `DELETE /reservations/{id}` pour annuler. Les verbes sont les méthodes HTTP. |
| Réservation | Simple compteur décrémenté, aucune trace | **Ressource** persistée (qui, combien, montant, date), consultable et annulable |
| Réponse à une réservation | 200 + la chambre | **201 Created + `Location: /api/v2/reservations/{id}`** + la réservation |
| Annulation | `liberer?nombre=N` accepte n'importe quel N : `liberer?nombre=100` fait passer le stock de 10 à 110 | On annule **une réservation précise** ; le stock ne peut jamais dépasser `nombreTotal` |
| Cohérence du stock | `nombreDispo` modifiable librement par `PUT` | `nombreDispo` en lecture seule, recalculé ; `PUT` refusé (409) si le nouveau total < chambres réservées |
| Suppression d'une chambre réservée | Autorisée | Refusée (409) tant qu'il reste des réservations |
| Prix / montant | Absent | `prix` par chambre, `montant` calculé (utile pour débiter le compte dans le projet commun) |
| Sous-ressource | Aucune | `GET /chambres/{id}/reservations` |
| Erreurs 400 (validation) | Format Quarkus (`title`, `violations`), différent du contrat | **Format commun** `{status, erreur, message}` |
| Identifiants des données de démo | 1, 51, 101, 151 (séquence par défaut, pas de 50) | 1, 2, 3, 4 (`IDENTITY`) |
| Versionnement | Aucun | Version dans l'URI (`/api/v2`) |
| Points communs | Quarkus, JAX-RS, Panache, PostgreSQL, validation, verrou pessimiste contre la sur-réservation, Swagger, health, Docker | idem |

**Conclusion** : la V1 est plus simple, mais ses URI d'action (`/reserver`, `/liberer`) ne respectent pas le
principe REST « une URI = une ressource ». La V2 transforme la réservation en ressource : le client
utilise uniquement les méthodes HTTP standard (GET, POST, PUT, DELETE), obtient un `201` + `Location`,
et peut retrouver ou annuler précisément une réservation. Le stock reste cohérent.

## Lancer

```bash
# depuis la racine du dépôt
docker compose up --build            # postgres + hotel V1 (8082) + hotel V2 (8084)
```

> Si la base `hotel_v2_db` est introuvable (volume PostgreSQL créé avant l'ajout de la V2) :
> `docker compose down -v` puis relancer (le script `infra/init-databases.sql` ne tourne qu'au 1er démarrage).

Développement : `docker compose up -d postgres` puis `cd hotel-service-v2 && mvn quarkus:dev`.

Tests : `cd hotel-service-v2 && mvn test` (Docker requis).

> Docker Desktop 29+ : si les tests échouent avec *« Could not find a valid Docker environment »*,
> lancer `mvn test -Dapi.version=1.44` (la version de Testcontainers fournie avec Quarkus 3.15
> utilise une API Docker trop ancienne).

## Essayer

```bash
curl localhost:8084/api/v2/chambres
curl "localhost:8084/api/v2/chambres?type=SUITE&disponible=true"
curl -i -X POST localhost:8084/api/v2/reservations -H "Content-Type: application/json" \
     -d '{"chambreId":3,"nombre":2,"client":"Ali"}'          # 201 + Location
curl localhost:8084/api/v2/chambres/3/reservations
curl -i -X DELETE localhost:8084/api/v2/reservations/2         # 204, chambres rendues
```
