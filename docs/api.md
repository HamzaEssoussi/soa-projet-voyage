# API des microservices

[← Retour au README](../README.md)

## Contrats OpenAPI

Fichiers générés depuis le code, à ouvrir par exemple dans <https://editor.swagger.io> :

| Service | Contrat | Swagger UI (pile démarrée) |
|---|---|---|
| Orchestrateur | [orchestrateur.yaml](openapi/orchestrateur.yaml) | <http://localhost:8080/q/swagger-ui> |
| Paiement | [paiement-service.yaml](openapi/paiement-service.yaml) | <http://localhost:8081/q/swagger-ui> |
| Hôtel | [hotel-service.yaml](openapi/hotel-service.yaml) | <http://localhost:8082/q/swagger-ui> |
| Vols | [vols-service.yaml](openapi/vols-service.yaml) | <http://localhost:8083/q/swagger-ui> |
| Hôtel V2 | [hotel-service-v2.yaml](openapi/hotel-service-v2.yaml) | <http://localhost:8084/q/swagger-ui> |

Pour les régénérer : `bash scripts/exporter-openapi.sh`.

## Ressources et URI

Toutes les URI sont préfixées par `/api/v1`. « Interne » signifie réservé au rôle `SERVICE`, donc à l'orchestrateur.

### Vols (8083)

| Méthode | URI | Accès | Succès | Erreurs |
|---|---|---|---|---|
| GET | `/vols?date=&page=&size=` | public | 200 | 400 |
| GET | `/vols/{numero}/{date}` | public | 200, 304 | 404 |
| POST | `/vols` | ADMIN | 201 | 400, 409, 422 |
| PUT | `/vols/{numero}/{date}` | ADMIN | 200 | 400, 404, 409, 412, 428 |
| DELETE | `/vols/{numero}/{date}` | ADMIN | 204 | 404, 409 |
| PUT | `/vols/{numero}/{date}/reservations/{reference}` | interne | 200 | 400, 404, 409, 422 |
| PUT | `/vols/{numero}/{date}/annulation` | interne | 200 | 404, 409 |
| PUT | `/reservations/{reference}/annulation` | interne | 200 | |

Un numéro de vol revient à plusieurs dates : l'identifiant d'un vol est donc le couple `{numero}/{date}`.

### Hôtel (8082)

| Méthode | URI | Accès | Succès | Erreurs |
|---|---|---|---|---|
| GET | `/chambres?page=&size=` | public | 200 | 400 |
| GET | `/chambres/{id}` | public | 200, 304 | 404 |
| GET | `/chambres/{id}/disponibilite?dateArrivee=&dateDepart=` | public | 200 | 400, 404, 422 |
| POST | `/chambres` | ADMIN | 201 | 400 |
| PUT | `/chambres/{id}` | ADMIN | 200 | 400, 404, 409, 412, 428 |
| DELETE | `/chambres/{id}` | ADMIN | 204 | 404, 409 |
| PUT | `/chambres/{id}/reservations/{reference}` | interne | 200 | 400, 404, 409, 422 |
| PUT | `/chambres/{id}/retrait` | interne | 200 | 404 |
| PUT | `/reservations/{reference}/annulation` | interne | 200 | |

Une seconde implémentation existe : [comparaison des deux services hôtel](../hotel-service-v2/README.md).

### Paiement (8081)

| Méthode | URI | Accès | Succès | Erreurs |
|---|---|---|---|---|
| GET | `/comptes?page=&size=` | ADMIN | 200 | 400 |
| GET | `/comptes/{numero}` | ADMIN, CLIENT (le sien) | 200, 304 | 404 |
| POST | `/comptes` | ADMIN | 201 | 400, 409 |
| PUT | `/comptes/{numero}` | ADMIN | 200 | 400, 404, 412, 428 |
| DELETE | `/comptes/{numero}` | ADMIN | 204 | 404, 409 |
| GET | `/paiements/{reference}` | ADMIN, interne | 200 | 404 |
| PUT | `/paiements/{reference}` | interne | 200 | 400, 404, 409 |
| PUT | `/paiements/{reference}/remboursement` | interne | 200 | 400 |

### Orchestrateur (8080)

| Méthode | URI | Accès | Succès | Erreurs |
|---|---|---|---|---|
| POST | `/reservations` (en-tête `Idempotency-Key`) | CLIENT, ADMIN | 201, 202 | 400, 404, 409, 422, 503 |
| GET | `/reservations?compte=&page=&size=` | CLIENT, ADMIN | 200 | 400 |
| GET | `/reservations/{id}` | CLIENT, ADMIN | 200 | 404 |
| POST | `/reservations/{id}/annulations` | CLIENT, ADMIN | 200, 202 | 400, 404, 409 |
| POST | `/vols/{numero}/{date}/annulation` | PARTENAIRE_VOL, ADMIN | 200 | 404, 409, 503 |
| POST | `/chambres/{id}/retrait` | PARTENAIRE_HOTEL, ADMIN | 200 | 404, 503 |

Les accès protégés ajoutent partout **401** (non authentifié) et **403** (rôle insuffisant).

## Bonnes pratiques REST

| Pratique | Application dans le projet |
|---|---|
| Noms, pas de verbes | `/vols`, `/chambres`, `/comptes`, `/reservations` au pluriel ; l'action est portée par la méthode HTTP |
| Hiérarchie | `/chambres/{id}/reservations/{reference}` : une réservation appartient à une chambre |
| Opérations métier en ressources | annuler crée ou remplace une `annulation`, rembourser remplace un `remboursement` ; pas de `/annuler` ni `/rembourser` |
| Version dans l'URI | `/api/v1` : une V2 peut cohabiter sans casser les clients |
| Sans état | aucune session : chaque requête porte son authentification |
| POST ou PUT | `POST` quand le serveur choisit l'identifiant (201 + `Location`) ; `PUT` quand l'appelant le fournit, donc rejouable |
| Pagination | `page` et `size` (100 au maximum), total dans `X-Total-Count` |
| Concurrence optimiste | `ETag` en lecture, `If-Match` obligatoire en modification |
| Cache conditionnel | `If-None-Match` à jour : 304 sans corps |
| Champs protégés | `nombreSiegesDispo`, `annule`, `retiree` en lecture seule ; montants calculés par le service |
| Erreurs uniformes | Problem Details (RFC 9457), sans trace interne |
| Contrôle d'accès par objet | un client qui demande la réservation d'un autre reçoit 404, pas 403 : l'existence n'est pas révélée |

### Pourquoi des PUT entre services ?

`PUT /paiements/{reference}` signifie « le paiement *reference* doit exister avec ce montant ». Le rejouer ne change
rien. Avec un `POST /debits`, un simple retry après un délai dépassé pourrait débiter deux fois.

### Modification concurrente (ETag)

```mermaid
sequenceDiagram
    participant A as Admin A
    participant B as Admin B
    participant S as hotel-service
    A->>S: GET /chambres/1
    S-->>A: 200, ETag "abc"
    B->>S: GET /chambres/1
    S-->>B: 200, ETag "abc"
    A->>S: PUT /chambres/1, If-Match "abc"
    S-->>A: 200, ETag "def"
    B->>S: PUT /chambres/1, If-Match "abc"
    S-->>B: 412 : relire avant de modifier
    Note over B,S: sans If-Match, la réponse est 428
```

## Codes HTTP utilisés

| Code | Quand | Exemple |
|---|---|---|
| 200 OK | lecture, modification, opération rejouée | `GET /vols` |
| 201 Created | ressource créée, URI dans `Location` | `POST /reservations` confirmée |
| 202 Accepted | résultat pas encore définitif | compensation en attente d'un service en panne |
| 204 No Content | suppression | `DELETE /chambres/{id}` |
| 304 Not Modified | ETag encore valable | `GET` avec `If-None-Match` |
| 400 Bad Request | requête mal formée ou champ manquant | JSON invalide, `Idempotency-Key` absente |
| 401 Unauthorized | identité absente ou incorrecte | aucun en-tête `Authorization` |
| 403 Forbidden | rôle insuffisant | client qui liste tous les comptes |
| 404 Not Found | ressource inconnue, ou non visible | vol inexistant |
| 405, 415 | méthode ou type de contenu non pris en charge | `PATCH /chambres/1` |
| 409 Conflict | l'état actuel interdit l'opération | plus de siège, solde insuffisant |
| 412 Precondition Failed | ETag périmé | modification concurrente |
| 422 Unprocessable Content | requête bien formée, règle métier violée | retour avant l'aller, capacité dépassée |
| 428 Precondition Required | `If-Match` absent | `PUT` sans lecture préalable |
| 500 Internal Server Error | erreur imprévue, sans détail interne | |
| 503 Service Unavailable | partenaire en panne | réservation abandonnée et compensée |

**400, 409 ou 422 ?** 400 : la requête est illisible. 422 : elle est lisible mais ne sera jamais acceptable telle quelle.
409 : elle serait acceptable, mais pas dans l'état actuel (elle pourrait réussir plus tard).

Un paramètre d'URI du mauvais type (`/chambres/abc`, `?date=demain`) donne 404 : c'est le comportement défini par JAX-RS.

Exemple d'erreur :

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Solde insuffisant",
  "instance": "/api/v1/reservations/0f0c…"
}
```

## Patterns des services vols, hôtel et paiement

| Pattern | Vols | Hôtel | Paiement |
|---|---|---|---|
| Base privée, migrations Flyway | ✓ | ✓ | ✓ |
| Couches ressource / service / entité | ✓ | ✓ | ✓ |
| Opérations idempotentes par référence | siège | chambre | débit |
| Compensation idempotente | libère les sièges | libère la période | total remboursé **cumulé** |
| Référence bloquée si l'annulation arrive en premier | ✓ | ✓ | ✓ |
| Verrou pessimiste contre la survente | dernier siège | dernière chambre | solde |
| ETag / If-Match | ✓ | ✓ | ✓ |
| Historique conservé (pas de suppression) | ✓ | ✓ | ✓ |
| Corrélation des logs, sonde `/q/health` | ✓ | ✓ | ✓ |

**Référence bloquée.** Une réservation peut arriver *après* son annulation (délai réseau dépassé puis retry). Le service
enregistre alors l'annulation d'une référence encore inconnue ; la réservation tardive reçoit 409 et ne bloque pas de stock.

**Remboursement cumulé.** Le corps indique le total à atteindre, pas un ajout : répéter « 600 au total » ne crédite
qu'une fois.
