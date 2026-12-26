# Projet SOA : réservation de voyage

Un orchestrateur compose trois services REST : vols, hôtel (version 1) et paiement.
Chaque service possède sa propre base PostgreSQL.

| Service | Port | Base | Rôle |
|---|---|---|---|
| orchestrateur | 8080 | orchestrateur_db | Réservation complète, annulation, remboursement |
| paiement-service | 8081 | paiement_db | Comptes, débits, remboursements |
| hotel-service | 8082 | hotel_db | Chambres et réservations par dates |
| vols-service | 8083 | vols_db | Vols datés et réservations |
| front | 3000 | | Application React de démonstration |
| hotel-service-v2 | 8084 | hotel_v2_db | Ancienne version non protégée, lancée avec `--profile v2` |

## Lancer

```bash
cp .env.example .env
docker compose down -v          # recommandé : repart avec des dates de démonstration fraîches
docker compose up --build
```

Front : http://localhost:3000. Swagger : http://localhost:8080/q/swagger-ui (et 8081 à 8083, bouton *Authorize*).
Santé : /q/health. Tests : `mvn test` dans chaque dossier (Docker doit tourner).
Front en développement : `cd front && npm install && npm run dev`.

Données : TU714 (TUN→CDG) dans 30 et 37 jours, retour TU715 dans 35 et 42 jours, AF342 (CDG→TUN)
dans 4 jours, TU999 (TUN→IST, un seul siège). Chambres : 1 simple, 2 double, 3 suite.

## Sécurité

HTTP Basic avec rôles. Mots de passe de démonstration dans `.env` ; hors démonstration il faut
HTTPS, des mots de passe forts et de préférence OpenID Connect (Keycloak).

| Utilisateur | Mot de passe | Rôle | Droits |
|---|---|---|---|
| client1 | client1-pass | CLIENT | ses réservations (compte TN001, 5000) |
| client2 | client2-pass | CLIENT | ses réservations (compte TN002, 100) |
| admin | admin-pass | ADMIN | catalogue, comptes, toutes les réservations |
| compagnie | compagnie-pass | PARTENAIRE_VOL | annuler un vol (via l'orchestrateur) |
| hotelier | hotelier-pass | PARTENAIRE_HOTEL | retirer une chambre (via l'orchestrateur) |
| orchestrateur | service-secret | SERVICE | appels internes entre services |

La consultation des vols et chambres est publique. La réservation d'un autre client répond 404.

## Essayer

```bash
curl "localhost:8083/api/v1/vols?page=0&size=5"
D1=AAAA-MM-JJ   # date d'un TU714
D2=AAAA-MM-JJ   # date d'un TU715 (retour), après D1

curl -i -u client1:client1-pass -X POST localhost:8080/api/v1/reservations \
  -H "Content-Type: application/json" -H "Idempotency-Key: voyage-001" \
  -d "{\"compte\":\"TN001\",\"numeroVol\":\"TU714\",\"dateVol\":\"$D1\",\"places\":2,
       \"chambreId\":2,\"dateArrivee\":\"$D1\",\"dateDepart\":\"$D2\",\"chambres\":1,
       \"numeroVolRetour\":\"TU715\",\"dateVolRetour\":\"$D2\"}"
# Aller simple : retirer numeroVolRetour et dateVolRetour

curl -u client1:client1-pass -X POST localhost:8080/api/v1/reservations/{id}/annulations \
  -H "Content-Type: application/json" -d '{"element":"VOL"}'      # VOL, HOTEL ou TOUT

# Annulations par les partenaires : toujours via l'orchestrateur, qui rembourse
curl -u compagnie:compagnie-pass -X POST localhost:8080/api/v1/vols/TU714/$D1/annulation
curl -u hotelier:hotelier-pass -X POST localhost:8080/api/v1/chambres/2/retrait

# ETag : lire, puis renvoyer l'ETag reçu dans If-Match
curl -i localhost:8082/api/v1/chambres/1
curl -i -u admin:admin-pass -X PUT localhost:8082/api/v1/chambres/1 -H "Content-Type: application/json" \
  -H 'If-Match: "VALEUR_ETAG"' -d '{"type":"SIMPLE","capacite":1,"nombreTotal":10,"prixNuit":85}'
```

Sans `If-Match` : 428. ETag périmé : 412. `GET` avec `If-None-Match` à jour : 304.
Listes paginées : `?page=0&size=20` (maximum 100), total dans l'en-tête `X-Total-Count`.

## Fonctionnement de l'orchestrateur

1. Vérifier les dates, puis enregistrer la réservation (`EN_COURS`).
2. Réserver le vol aller (puis retour), puis l'hôtel, puis débiter le compte.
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
| 401 / 403 | Non authentifié / compte d'un autre client ou rôle insuffisant |
| 404 | Vol, chambre ou compte inconnu |
| 409 | Plus de place, plus de chambre, solde insuffisant, vol annulé |
| 422 | Règle de date, de trajet retour ou de capacité non respectée, clé réutilisée |
| 503 | Service indisponible, réservation abandonnée et compensée |

## Règles métier

Les seuils et taux ci-dessous sont des choix à valider avec l'enseignant
(annulation : `orchestrateur/src/main/resources/application.properties`).

| Règle | Refus |
|---|---|
| Vol dans le passé ou à plus d'un an | 422 |
| Vol retour qui ne relie pas la destination à l'origine | 422 |
| Départ de l'hôtel ni le jour du vol retour ni la veille | 422 |
| Arrivée à l'hôtel avant le vol, ou après le lendemain du vol | 422 |
| Départ de l'hôtel non postérieur à l'arrivée, ou séjour de plus de 30 nuits | 422 |
| Personnes au-delà de la capacité des chambres | 422 |
| Chambre complète sur au moins une nuit de la période | 409 |
| Annulation après la date du vol ou de l'arrivée | 409 |
| Changement du trajet d'un vol déjà réservé | 409 |

L'aller-retour est indivisible : `VOL` annule les deux trajets, et l'annulation d'un trajet par la
compagnie rembourse les deux. Le barème client se calcule sur la date du vol aller.

Remboursement d'une annulation demandée par le client, calculé séparément pour le vol
(date du vol) et l'hôtel (date d'arrivée) : 100 % à 7 jours ou plus, 50 % de 2 à 6 jours,
0 % à moins de 2 jours. Échec de réservation ou annulation par le partenaire : 100 %.
Quand la compagnie annule un vol, la chambre reste réservée ; le client peut l'annuler
selon le barème.

## API des services

| Service | Méthode et URI |
|---|---|
| vols | `GET /api/v1/vols?date=&page=&size=`, `GET, PUT, DELETE /api/v1/vols/{numero}/{date}`, `POST /api/v1/vols` |
| vols (interne) | `PUT /api/v1/vols/{numero}/{date}/reservations/{ref}`, `PUT /api/v1/reservations/{ref}/annulation`, `PUT /api/v1/vols/{numero}/{date}/annulation` |
| hôtel | `GET, POST /api/v1/chambres`, `GET, PUT, DELETE /api/v1/chambres/{id}`, `GET /api/v1/chambres/{id}/disponibilite` |
| hôtel (interne) | `PUT /api/v1/chambres/{id}/reservations/{ref}`, `PUT /api/v1/reservations/{ref}/annulation`, `PUT /api/v1/chambres/{id}/retrait` |
| paiement | `GET, POST /api/v1/comptes`, `GET, PUT, DELETE /api/v1/comptes/{numero}` |
| paiement (interne) | `GET, PUT /api/v1/paiements/{ref}`, `PUT /api/v1/paiements/{ref}/remboursement` |
| orchestrateur | `GET, POST /api/v1/reservations`, `GET /api/v1/reservations/{id}`, `POST /api/v1/reservations/{id}/annulations`, `POST /api/v1/vols/{numero}/{date}/annulation`, `POST /api/v1/chambres/{id}/retrait` |

## Bonnes pratiques appliquées

- **Couches séparées** : ressource REST, service métier, entité.
- **Contrat**  : ressources nommées, version `/api/v1`, OpenAPI généré.
- **DTO et validation**: les demandes de réservation sont des records validés ;
  les montants sont calculés par les services, jamais fournis par le client de l'orchestrateur.
- **Erreurs** : format Problem Details (`application/problem+json`), sans détail interne.
- **Historique conservé** : une annulation change un état, elle n'efface rien.
- **Idempotence**  : `Idempotency-Key` sur l'orchestrateur ; entre services, des `PUT`
  identifiés par la référence de réservation. Une annulation reçue avant la réservation bloque
  la référence. Le remboursement indique un total cumulé, donc jamais de double crédit.
- **Résilience** : délais de connexion et de lecture, retry avec jitter limité aux
  pannes, circuit breaker, bulkhead. Un résultat incertain n'est jamais annoncé comme un succès.
- **Saga orchestrée avec compensation** : pas de transaction distribuée, aucun verrou de base
  conservé pendant un appel réseau, état enregistré à chaque étape.
- **Données** : une base par service, schéma versionné (Flyway), contraintes `CHECK`,
  verrous pour la dernière place et le solde, `BigDecimal` pour l'argent, `LocalDate` pour les dates.
- **Diagnostic**  : `X-Correlation-ID` propagé et présent dans les logs.
- **Configuration**: URL et mots de passe par variables d'environnement.

## Limites connues

- Pas de catalogue de séjours (destinations, options) ni de calcul de prix avant réservation.
- Pas de simulation de lenteur chez les partenaires : on arrête un service pour montrer la panne.
