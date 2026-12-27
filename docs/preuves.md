# Preuves d'exécution

[← Retour au README](../README.md)

Captures et sorties obtenues le 27 décembre 2026 sur la pile Docker Compose. Tout est reproductible :
`docker compose up -d --build --wait`, puis `bash scripts/scenarios.sh`.

## 1. Réservation complète

Vol aller, vol retour, hôtel et paiement : `201 Created`. Le panneau de droite montre les échanges HTTP réels.

![Réservation confirmée](images/reservation-confirmee.png)

## 2. Idempotence

La même demande est renvoyée avec la même `Idempotency-Key` : même référence, aucun second débit.

![Même demande renvoyée](images/idempotence.png)

## 3. Solde insuffisant : compensation

Le vol et l'hôtel étaient déjà réservés. Le paiement refuse : `409`, et les deux réservations sont annulées.

![Solde insuffisant](images/solde-insuffisant.png)

La même opération suivie dans les logs des quatre services, grâce à `X-Correlation-ID` (référence abrégée) :

```text
11:43:44.325  vols           PUT  /vols/TU714/2027-01-26/reservations/187c95d4  -> 200  (20 ms)
11:43:44.349  hotel          PUT  /chambres/2/reservations/187c95d4             -> 200  (13 ms)
11:43:44.388  paiement       PUT  /paiements/187c95d4                           -> 409  (26 ms)   refus
11:43:44.404  hotel          PUT  /reservations/187c95d4/annulation             -> 200   (5 ms)   compensation
11:43:44.420  vols           PUT  /reservations/187c95d4/annulation             -> 200   (7 ms)   compensation
11:43:44.434  paiement       PUT  /paiements/187c95d4/remboursement             -> 200   (6 ms)   référence bloquée
11:43:44.443  orchestrateur  POST /reservations                                 -> 409 (152 ms)
```

Pour l'obtenir : envoyer `X-Correlation-ID: demo-001`, puis `docker compose logs | grep demo-001`.

## 4. Service de paiement en panne : convergence

`docker compose stop paiement-service`, puis réservation. Le résultat du débit est inconnu : l'orchestrateur répond
`202`, pas un faux succès ni un échec définitif.

![Réponse 202 pendant la panne](images/panne-paiement.png)

Logs de l'orchestrateur (extraits) : le circuit breaker s'ouvre et la compensation est mise en attente.

```text
11:44:00.537 WARN  Réservation abfb6404 : échec technique: CircuitBreakerOpenException
11:44:07.461 WARN  Réservation abfb6404 : compensation à reprendre (ConnectTimeoutException)
11:44:08.257 WARN  Réservation abfb6404 : compensation à reprendre (rembourser circuit breaker is open)
```

Après `docker compose start paiement-service`, la reprise termine seule : état final `ECHOUEE`, rien n'est débité.

![État final après la reprise](images/apres-convergence.png)

## 5. Annulation partielle

Seul l'hôtel est annulé : 600 remboursés, les vols restent réservés.

![Annulation de l'hôtel](images/annulation-partielle.png)

## 6. Modification concurrente

La ressource a changé depuis la lecture : l'`ETag` est périmé et la modification est refusée par `412`.

![ETag périmé](images/etag-perime.png)

## 7. Scénarios automatisés

[`scripts/scenarios.sh`](../scripts/scenarios.sh) rejoue ces cas sur la pile réelle, arrête puis redémarre le paiement, et
contrôle les stocks et les soldes.

```text
Vol aller TU714 le 2027-01-26, retour TU715 le 2027-01-31

1. Réservation complète (vol aller-retour + hôtel + paiement)
  [OK] code HTTP : 201
  [OK] statut : CONFIRMEE
  [OK] sièges restants : 117
  solde : 3300.00 -> 1850.00

2. Idempotence : même Idempotency-Key renvoyée
  [OK] même réservation : f4acadc3-8292-49ca-a0a4-380addfebc1c
  [OK] solde inchangé : 1850.00
  [OK] clé réutilisée avec un autre corps : 422

3. Solde insuffisant : le vol et l'hôtel déjà réservés sont compensés
  [OK] code HTTP : 409
  {"type":"about:blank","title":"Conflict","status":409,"detail":"Solde insuffisant","instance":"/api/v1/reservations/5a51f068-d72d-4967-aa57-2475935df3de"}
  [OK] sièges rendus : 117
  [OK] chambres rendues : 7

4. Paiement en panne : compensation différée puis convergence
  [OK] code HTTP (résultat non définitif) : 202
  [OK] statut : ANNULATION_EN_COURS
  [OK] sièges déjà rendus : 117
  paiement redémarré, attente de la reprise automatique (toutes les 15 s)
  [OK] statut final : ECHOUEE
  [OK] solde inchangé : 1850.00

5. Annulation par le client : partielle, puis totale
  [OK] statut : PARTIELLEMENT_ANNULEE
  [OK] statut : ANNULEE
  [OK] remboursement intégral (plus de 7 jours avant) : 3300.00

6. Contrôles HTTP
  [OK] sans authentification : 401
  [OK] rôle insuffisant : 403
  [OK] réservation d'un autre client : 404
  [OK] Idempotency-Key absente : 400
  [OK] capacité dépassée : 422
  [OK] PUT sans If-Match : 428
  [OK] PUT avec ETag périmé : 412
  [OK] GET conditionnel : 304

Résultat : 25 vérifications réussies, 0 échec(s)
```

## 8. Tests automatisés

`mvn test` dans chaque dossier, aussi exécuté par
[GitHub Actions](https://github.com/HamzaEssoussi/soa-projet-voyage/actions) à chaque push.

| Service | Tests | Ce qui est vérifié |
|---|---|---|
| orchestrateur | 12 | saga complète, refus, panne et retry, reprise, idempotence, annulation partielle, droits, règles de dates |
| hotel-service | 2 | chevauchement des périodes, dernière chambre, occupation par nuit |
| vols-service | 3 | réservation idempotente, ETag (304, 412, 428), droits, pagination |
| paiement-service | 1 | débit puis remboursement répété sans double crédit |
| hotel-service-v2 | 5 | CRUD, réservation, annulation, validation |

## 9. Contrats OpenAPI

| Orchestrateur | Paiement |
|---|---|
| ![Swagger orchestrateur](images/swagger-orchestrateur.png) | ![Swagger paiement](images/swagger-paiement.png) |

| Hôtel | Vols |
|---|---|
| ![Swagger hôtel](images/swagger-hotel.png) | ![Swagger vols](images/swagger-vols.png) |

## 10. Application de démonstration

![Catalogue des vols et des chambres](images/catalogue.png)
