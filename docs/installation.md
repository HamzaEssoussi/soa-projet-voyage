# Mise en marche

[← Retour au README](../README.md)

## 1. Prérequis

| Outil | Version | Nécessaire pour |
|---|---|---|
| Docker Desktop, ou Docker Engine + Compose v2 | 24+ | tout lancer |
| Git | | cloner le dépôt |
| JDK 21+ et Maven 3.9+ | | développer et tester hors Docker |
| Node.js 22 | | développer le front hors Docker |

Ports à laisser libres : 3000, 5432, 8080 à 8084.

## 2. Lancer tous les microservices

```bash
git clone https://github.com/HamzaEssoussi/soa-projet-voyage.git
cd soa-projet-voyage
cp .env.example .env
docker compose up -d --build --wait
```

Le premier lancement télécharge les images et les dépendances Maven : comptez plusieurs minutes.
`--wait` rend la main quand tous les services sont prêts.

```mermaid
flowchart LR
    A["postgres<br/>crée les 5 bases"] -->|healthy| B["vols, hôtel, paiement<br/>migrations Flyway"]
    B -->|healthy| C[orchestrateur]
    C -->|healthy| D[front]
```

Pour ajouter la seconde version du service hôtel :

```bash
docker compose --profile v2 up -d --build --wait
```

## 3. Vérifier

```bash
docker compose ps                         # tous les services : healthy
curl localhost:8080/q/health              # {"status": "UP", ...}
bash scripts/scenarios.sh                 # rejoue et contrôle les scénarios de démonstration
```

| Adresse | Contenu |
|---|---|
| <http://localhost:3000> | application de démonstration |
| <http://localhost:8080/q/swagger-ui> | API de l'orchestrateur |
| <http://localhost:8081/q/swagger-ui> | API paiement |
| <http://localhost:8082/q/swagger-ui> | API hôtel |
| <http://localhost:8083/q/swagger-ui> | API vols |

Sous Windows, lancez les scripts `.sh` depuis Git Bash.

## 4. Montrer la tolérance aux pannes

```bash
docker compose stop paiement-service      # 1. panne
# 2. réserver depuis le front : réponse 202, ANNULATION_EN_COURS
docker compose start paiement-service     # 3. retour du service
# 4. actualiser les réservations : ECHOUEE en moins d'une minute, solde intact
docker compose logs orchestrateur         # 5. compensation et reprise dans les logs
```

## 5. Développer un service

```bash
docker compose up -d postgres
cd hotel-service
mvn quarkus:dev                           # rechargement à chaud
```

Le port du service doit être libre (`docker compose stop hotel-service`). Pour le front :
`cd front && npm install && npm run dev`.

## 6. Tester

```bash
cd orchestrateur        # ou paiement-service, hotel-service, vols-service, hotel-service-v2
mvn test                # Docker doit tourner : PostgreSQL jetable
```

La même commande est exécutée pour chaque service par [GitHub Actions](../.github/workflows/ci.yml).

## 7. Arrêter

```bash
docker compose --profile v2 down          # conserve les données
docker compose --profile v2 down -v       # supprime aussi les données
```

## Variables de configuration

Définies dans `.env`, avec des valeurs par défaut de démonstration.

| Variable | Rôle |
|---|---|
| `POSTGRES_USER`, `POSTGRES_PASSWORD` | accès PostgreSQL |
| `ADMIN_PASSWORD`, `CLIENT1_PASSWORD`, `CLIENT2_PASSWORD` | utilisateurs |
| `COMPAGNIE_PASSWORD`, `HOTELIER_PASSWORD` | partenaires |
| `SERVICE_PASSWORD` | appels de l'orchestrateur vers les services |

Le front contient les mots de passe par défaut : si vous les changez, adaptez aussi `front/src/api.js`.

## Dépannage

| Symptôme | Solution |
|---|---|
| Un port est déjà utilisé | arrêter l'autre programme, ou changer le port de gauche dans `docker-compose.yml` |
| `database "…_db" does not exist` ou erreur Flyway | volume créé par une ancienne version : `docker compose --profile v2 down -v`, puis relancer |
| Les dates de démonstration sont passées | même commande : les vols sont recréés par rapport à la date du jour |
| `mvn test` : « Could not find a valid Docker environment » | démarrer Docker Desktop |
| 503 persistant juste après une panne | le circuit breaker reste ouvert 5 secondes : réessayer |
