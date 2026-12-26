# Projet SOA : réservation de voyage (étape 1)

Un orchestrateur compose trois services REST : vols, hôtel (version 1) et paiement.
Chaque service possède sa propre base PostgreSQL.

| Service | Port | Base | Rôle |
|---|---|---|---|
| orchestrateur | 8080 | orchestrateur_db | Réservation complète, annulation, remboursement |
| paiement-service | 8081 | paiement_db | Comptes, débits, remboursements |
| hotel-service | 8082 | hotel_db | Chambres et réservations par dates |
| vols-service | 8083 | vols_db | Vols datés et réservations |
| hotel-service-v2 | 8084 | hotel_v2_db | Inchangé, prévu pour l'étape 2 |

## Lancer

```bash
cp .env.example .env
docker compose down -v          # obligatoire une fois : le schéma a changé (efface les anciennes données)
docker compose up --build
```

Swagger : http://localhost:8080/q/swagger-ui (et de même sur 8081 à 8083).
Santé : /q/health. Tests : `mvn test` dans chaque dossier (Docker doit tourner).

Les dates de démonstration sont calculées à la création de la base : TU714 part 30 jours
plus tard, AF342 4 jours plus tard, TU999 (un seul siège) 30 jours plus tard.
Comptes : TN001 (5000.00) et TN002 (100.00). Chambres : 1 simple, 2 double, 3 suite.

## Essayer

Lire d'abord la date du vol, puis l'utiliser :

```bash
curl localhost:8083/api/v1/vols/TU714
D1=AAAA-MM-JJ      # dateDepart retournée ci-dessus
D2=AAAA-MM-JJ      # quelques jours après D1

curl -i -X POST localhost:8080/api/v1/reservations \
  -H "Content-Type: application/json" -H "Idempotency-Key: voyage-001" \
  -d "{\"compte\":\"TN001\",\"numeroVol\":\"TU714\",\"dateVol\":\"$D1\",\"places\":2,
       \"chambreId\":2,\"dateArrivee\":\"$D1\",\"dateDepart\":\"$D2\",\"chambres\":1}"

# Annuler le vol seul, la chambre seule, ou tout : element = VOL, HOTEL, TOUT
curl -X POST localhost:8080/api/v1/reservations/{id}/annulations \
  -H "Content-Type: application/json" -d '{"element":"VOL"}'

# Vol annulé par la compagnie / chambre retirée par l'hôtel : remboursement intégral
curl -X POST localhost:8080/api/v1/vols/TU714/annulation
curl -X POST localhost:8080/api/v1/chambres/2/retrait
```

Pour voir la compensation : utiliser le compte TN002 (solde insuffisant), ou arrêter un
service (`docker compose stop paiement-service`) puis le relancer.

## Fonctionnement de l'orchestrateur

1. Vérifier les dates, puis enregistrer la réservation (`EN_COURS`).
2. Réserver le vol, puis l'hôtel, puis débiter le compte.
3. En cas d'échec : rembourser, libérer la chambre, libérer le siège.
4. Si une compensation échoue, l'état reste `ANNULATION_EN_COURS` et une tâche la reprend
   toutes les 15 secondes. Une réservation `EN_COURS` abandonnée depuis 2 minutes est annulée.

États : `EN_COURS`, `CONFIRMEE`, `PARTIELLEMENT_ANNULEE`, `ANNULATION_EN_COURS`, `ANNULEE`, `ECHOUEE`.

Réponses de `POST /api/v1/reservations` :

| Statut | Sens |
|---|---|
| 201 | Confirmée |
| 202 | Résultat pas encore définitif, consulter l'URI `Location` |
| 400 | Format invalide ou `Idempotency-Key` absente |
| 404 | Vol, chambre ou compte inconnu |
| 409 | Plus de place, plus de chambre, solde insuffisant, vol annulé, date différente de celle du vol |
| 422 | Règle de date ou de capacité non respectée, clé réutilisée pour une autre demande |
| 503 | Service indisponible, réservation abandonnée et compensée |

## Règles métier

Les seuils et taux ci-dessous sont des choix à valider avec l'enseignant
(annulation : `orchestrateur/src/main/resources/application.properties`).

| Règle | Refus |
|---|---|
| Vol dans le passé ou à plus d'un an | 422 |
| Date demandée différente de la date du vol | 409 |
| Arrivée à l'hôtel avant le vol, ou après le lendemain du vol | 422 |
| Départ de l'hôtel non postérieur à l'arrivée, ou séjour de plus de 30 nuits | 422 |
| Personnes au-delà de la capacité des chambres | 422 |
| Chambre complète sur au moins une nuit de la période | 409 |
| Annulation après la date du vol ou de l'arrivée | 409 |
| Changement de la date d'un vol déjà réservé | 409 |

Remboursement d'une annulation demandée par le client, calculé séparément pour le vol
(date du vol) et l'hôtel (date d'arrivée) : 100 % à 7 jours ou plus, 50 % de 2 à 6 jours,
0 % à moins de 2 jours. Échec de réservation ou annulation par le partenaire : 100 %.
Quand la compagnie annule un vol, la chambre reste réservée ; le client peut l'annuler
selon le barème.

## API des services

| Service | Méthode et URI |
|---|---|
| vols | `GET /api/v1/vols?date=`, `GET, PUT, DELETE /api/v1/vols/{numero}`, `POST /api/v1/vols` |
| vols | `PUT /api/v1/vols/{numero}/reservations/{ref}`, `PUT /api/v1/reservations/{ref}/annulation`, `PUT /api/v1/vols/{numero}/annulation` |
| hôtel | `GET, POST /api/v1/chambres`, `GET, PUT, DELETE /api/v1/chambres/{id}`, `GET /api/v1/chambres/{id}/disponibilite` |
| hôtel | `PUT /api/v1/chambres/{id}/reservations/{ref}`, `PUT /api/v1/reservations/{ref}/annulation`, `PUT /api/v1/chambres/{id}/retrait` |
| paiement | `GET, POST /api/v1/comptes`, `GET, PUT, DELETE /api/v1/comptes/{numero}` |
| paiement | `GET, PUT /api/v1/paiements/{ref}`, `PUT /api/v1/paiements/{ref}/remboursement` |
| orchestrateur | `GET, POST /api/v1/reservations`, `GET /api/v1/reservations/{id}`, `POST /api/v1/reservations/{id}/annulations` |

## Bonnes pratiques appliquées

Les numéros renvoient aux sections du support de cours.

- **Couches séparées** (3.2) : ressource REST, service métier, entité.
- **Contrat** (2.2, 2.10, 2.11) : ressources nommées, version `/api/v1`, OpenAPI généré.
- **DTO et validation** (3.3, 3.5) : les demandes de réservation sont des records validés ;
  les montants sont calculés par les services, jamais fournis par le client de l'orchestrateur.
- **Erreurs** (3.6) : format Problem Details (`application/problem+json`), sans détail interne.
- **Historique conservé** (2.7) : une annulation change un état, elle n'efface rien.
- **Idempotence** (4.6) : `Idempotency-Key` sur l'orchestrateur ; entre services, des `PUT`
  identifiés par la référence de réservation. Une annulation reçue avant la réservation bloque
  la référence. Le remboursement indique un total cumulé, donc jamais de double crédit.
- **Résilience** (4.2 à 4.4) : délais de connexion et de lecture, retry avec jitter limité aux
  pannes, circuit breaker, bulkhead. Un résultat incertain n'est jamais annoncé comme un succès.
- **Saga orchestrée avec compensation** : pas de transaction distribuée, aucun verrou de base
  conservé pendant un appel réseau, état enregistré à chaque étape.
- **Données** : une base par service, schéma versionné (Flyway), contraintes `CHECK`,
  verrous pour la dernière place et le solde, `BigDecimal` pour l'argent, `LocalDate` pour les dates.
- **Diagnostic** (6.3) : `X-Correlation-ID` propagé et présent dans les logs.
- **Configuration** (6.4) : URL et mots de passe par variables d'environnement.

## Limites de l'étape 1

- Pas d'authentification ni d'autorisation (chapitre 5) : les annulations par les partenaires
  et les modifications de catalogue ou de solde sont ouvertes à tous. Ne pas exposer en l'état.
- Pas d'ETag/`If-Match` ni de pagination.
- Vol aller simple. Un numéro de vol correspond à une seule date.
- L'orchestrateur utilise l'hôtel version 1 ; `hotel-service-v2` n'est pas modifié.
