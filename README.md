# Projet SOA / Services Web : réservation de voyage

Architecture **microservices REST** : trois services indépendants, chacun avec sa propre base PostgreSQL, qui seront composés dans le projet commun (réservation vol + hôtel + paiement).

| Service | Rôle | Port | Base |
|---|---|---|---|
| `paiement-service` | Comptes (numéro, solde), débit / crédit | 8081 | `paiement_db`  |
| `hotel-service` | Chambres (type, capacité, nombre dispo) | 8082 | `hotel_db` |
| `vols-service` | Vols (numéro, sièges dispo) | 8083 | `vols_db` |
| `hotel-service-v2` | Hôtel V2 : chambres + réservations (ressource), comparée à la V1 ([README](hotel-service-v2/README.md)) | 8084 | `hotel_v2_db` |

## Architecture

```
                     ┌──────────────────────────┐
   Client /          │   (projet commun plus    │
   / Swagger UI ───▶ │    tard : orchestrateur) │
                     └────────────┬─────────────┘
              REST / JSON         │
        ┌─────────────────────────┼─────────────────────────┐
        ▼                         ▼                         ▼
┌────────────────┐       ┌────────────────┐        ┌────────────────┐
│ paiement-service│      │  hotel-service │        │  vols-service  │
│     :8081       │      │     :8082      │        │     :8083      │
└───────┬────────┘       └───────┬────────┘        └───────┬────────┘
        │                        │                         │
        └────────────┬───────────┴─────────────────────────┘
                     ▼
          ┌───────────────────────┐
          │ PostgreSQL 16 (:5432) │   1 conteneur, 3 bases :
          │ paiement_db hotel_db  │   chaque service n'accède
          │ vols_db               │   qu'à SA base
          └───────────────────────┘
```

Principes : un service = une base, communication uniquement par REST/JSON, contrat d'API commun ([`docs/API-CONTRACT.md`](docs/API-CONTRACT.md)).

## Structure du dépôt

```
soa-projet-voyage/
├── README.md                  ← ce fichier
├── docker-compose.yml         ← PostgreSQL + services
├── .env.example               ← variables (copier en .env)
├── .gitignore
├── infra/
│   └── init-databases.sql     ← crée les 3 bases au 1er démarrage
├── docs/
│   └── API-CONTRACT.md        ← contrat d'API (endpoints, codes d'erreur)
├── hotel-service/             ← ✅ service complet 
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/soa/hotel/
│       │   ├── model/Chambre.java            (entité JPA / Panache + validation)
│       │   ├── service/ChambreService.java   (logique métier)
│       │   ├── resource/ChambreResource.java (endpoints REST)
│       │   └── exception/ApiExceptionMapper.java (erreurs JSON)
│       ├── main/resources/ application.properties, import.sql
│       └── test/java/com/soa/hotel/ChambreResourceTest.java
├── paiement-service/          ← 🔲 README d'instructions
└── vols-service/              ← 🔲 README d'instructions
```

## Stack

Java 21 · Quarkus 3.15 (REST Jackson, Hibernate ORM Panache, Hibernate Validator, SmallRye OpenAPI/Health) · PostgreSQL 16 · Maven · Docker / Docker Compose · JUnit 5 + REST Assured.

## Prérequis

- JDK 21 et Maven 3.9+ (pour développer hors Docker)
- Docker Desktop (ou Docker Engine + Compose)
- Git

## Lancer le projet

### Option A : tout dans Docker (démo)

```bash
cp .env.example .env        # une seule fois
docker compose up --build
```

Hôtel : <http://localhost:8082/q/swagger-ui> · Santé : <http://localhost:8082/q/health>

Arrêter : `docker compose down` (ajouter `-v` pour supprimer aussi les données PostgreSQL).

### Option B : développement (rechargement à chaud)

```bash
docker compose up -d postgres          # uniquement la base
cd hotel-service
mvn quarkus:dev
```

Modifiez le code, sauvegardez : Quarkus recharge automatiquement.

### Tests

```bash
cd hotel-service
mvn test        # Docker doit tourner (Quarkus lance un PostgreSQL jetable)
```

> Les tables sont recréées et les données de démo (`import.sql`) rechargées à chaque démarrage du service (`drop-and-create`). C'est voulu pour le projet ; pour conserver les données, passer `quarkus.hibernate-orm.database.generation` à `update`.

## Essayer l'API hôtel

```bash
curl localhost:8082/chambres
curl localhost:8082/chambres/1
curl -X POST localhost:8082/chambres -H "Content-Type: application/json" \
     -d '{"type":"DOUBLE","capacite":2,"nombreDispo":5}'
curl -X POST "localhost:8082/chambres/1/reserver?nombre=2"
curl -X DELETE localhost:8082/chambres/5
```

Une réservation avec trop de chambres renvoie `409` :

```json
{ "status": 409, "erreur": "Conflict", "message": "Pas assez de chambres disponibles (demandé : 99, disponible : 8)" }
```

## Ajouter votre service (binômes paiement / vols)

1. Lisez `docs/API-CONTRACT.md` : endpoints, ports, codes d'erreur à respecter.
2. Suivez le `README.md` de votre dossier (`paiement-service/` ou `vols-service/`) : copier le modèle `hotel-service` puis adapter.
3. Décommentez votre bloc dans `docker-compose.yml`.
4. Vérifiez : `docker compose up --build` doit démarrer votre service sans casser les autres.

## Workflow Git en groupe

- Branche `main` : toujours fonctionnelle, jamais de commit direct.
- Une branche par fonctionnalité : `feature/paiement-service`, `feature/vols-service`...
- Chacun ne modifie **que son dossier**. Les fichiers partagés (`docker-compose.yml`, `docs/API-CONTRACT.md`, `README.md`) : petites modifications, annoncées au groupe.
- Pull Request relue par un autre membre avant fusion.

```bash
git checkout -b feature/vols-service
# ... travail ...
git add vols-service docker-compose.yml
git commit -m "feat(vols): CRUD + réservation"
git push -u origin feature/vols-service
# puis ouvrir une Pull Request sur GitHub
```

## Mettre le projet sur GitHub (pour le créateur du dépôt)

1. Sur <https://github.com/new> : créer un dépôt **vide** (`soa-projet-voyage`, sans README ni .gitignore).
2. Dans le dossier du projet :

```bash
git init
git add .
git status                  # vérifier : .env et target/ ne doivent PAS apparaître
git commit -m "feat: structure du projet, docker compose, hotel-service"
git branch -M main
git remote add origin https://github.com/<votre-compte>/soa-projet-voyage.git
git push -u origin main
```

3. Sur GitHub : *Settings → Collaborators* → inviter les 3 autres membres (et l'enseignant si demandé).
4. Chaque collaborateur : `git clone https://github.com/<votre-compte>/soa-projet-voyage.git`, puis `cp .env.example .env`.

Authentification : GitHub n'accepte plus le mot de passe en ligne de commande. Utilisez un *Personal Access Token*, GitHub CLI (`gh auth login`) ou une clé SSH (dans ce cas, l'URL est `git@github.com:<compte>/soa-projet-voyage.git`).

## Dépannage

| Problème | Solution |
|---|---|
| `Connection refused` sur le port 5432 | `docker compose up -d postgres` puis attendre quelques secondes |
| Port déjà utilisé | Arrêter le processus qui l'occupe ou changer le port mappé dans `docker-compose.yml` |
| Base `xxx_db` introuvable | Le script d'init ne tourne qu'au 1er démarrage : `docker compose down -v` puis relancer |
| `mvn test` échoue au démarrage | Docker n'est pas lancé |
| Windows : fins de ligne | `git config core.autocrlf true` |
