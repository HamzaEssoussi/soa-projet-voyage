# Service Paiement

API Quarkus sur le port `8081`. MongoDB stocke les comptes dans la collection `paiement_db.comptes`. Le numéro fourni à la création devient la clé `_id` et le solde est stocké en `Decimal128`.

## Démarrage local

Sur Ubuntu x86-64, ces commandes installent Java 21 et Maven et sélectionnent le JDK.

```bash
sudo apt update
sudo apt install openjdk-21-jdk maven
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
```

Avec Docker en marche, lancez MongoDB et le service depuis la racine du dépôt.

```bash
docker run -d --name soa-paiement-mongo -p 127.0.0.1:27017:27017 \
  -v soa-paiement-mongo-data:/data/db mongo:7.0
cd paiement-service
mvn dependency:go-offline
mvn quarkus:dev
```

Aux démarrages suivants, réutilisez le conteneur avec `docker start soa-paiement-mongo`. MongoDB crée la base au premier ajout. Si vous utilisez une autre instance, définissez `QUARKUS_MONGODB_CONNECTION_STRING` avant de lancer Quarkus.

## API

| Méthode | Route | Réponses |
|---|---|---|
| `POST` | `/comptes` | `201` avec `Location`, `400`, `409` si le numéro existe déjà |
| `GET` | `/comptes` | `200` |
| `GET` | `/comptes/{numero}` | `200`, `404` |
| `PUT` | `/comptes/{numero}` | `200`, `400`, `404` |
| `DELETE` | `/comptes/{numero}` | `204`, `404` |

Le solde doit être positif ou nul. Pour modifier le solde, indiquez le numéro dans l'URL. Le champ `numero` est facultatif dans le corps du `PUT` et doit correspondre à l'URL s'il est fourni.

```bash
api=http://localhost:8081/comptes

curl -i -X POST "$api" -H 'Content-Type: application/json' \
  -d '{"numero":"TN001","solde":1500.00}'
curl -i "$api"
curl -i "$api/TN001"
curl -i -X PUT "$api/TN001" -H 'Content-Type: application/json' \
  -d '{"solde":1250.50}'
curl -i -X DELETE "$api/TN001"
```
