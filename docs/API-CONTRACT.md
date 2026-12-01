# Contrat d'API commun

Tous les services respectent ces règles. **Toute modification doit être discutée en groupe** puis reportée ici.

## Règles générales

| Règle | Valeur |
|---|---|
| Format | JSON (`Content-Type: application/json`) |
| Style | REST, ressources au pluriel en minuscules |
| Création | `201 Created` + en-tête `Location` + ressource créée |
| Suppression | `204 No Content` |
| Ressource inconnue | `404 Not Found` |
| Données invalides | `400 Bad Request` |
| Stock / solde insuffisant | `409 Conflict` |

### Format d'erreur (404, 409, ...)

```json
{ "status": 409, "erreur": "Conflict", "message": "Pas assez de chambres disponibles" }
```

## Ports et bases de données

| Service | Port | Base PostgreSQL | Responsable |
|---|---|---|---|
| paiement-service | 8081 | `paiement_db` | à compléter |
| hotel-service | 8082 | `hotel_db` | à compléter |
| vols-service | 8083 | `vols_db` | à compléter |

Utilisateur / mot de passe PostgreSQL : `soa` / `soa` (voir `.env`).

---

## Service Hôtel (8082) ✅ implémenté

Ressource `Chambre` : `{ "id": 1, "type": "DOUBLE", "capacite": 2, "nombreDispo": 8 }`

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| GET | `/chambres` | Liste (filtre `?type=DOUBLE`) | 200 |
| GET | `/chambres/{id}` | Détail | 200, 404 |
| POST | `/chambres` | Créer | 201, 400 |
| PUT | `/chambres/{id}` | Modifier | 200, 400, 404 |
| DELETE | `/chambres/{id}` | Supprimer | 204, 404 |
| POST | `/chambres/{id}/reserver?nombre=1` | Décrémente `nombreDispo` | 200, 404, 409 |
| POST | `/chambres/{id}/liberer?nombre=1` | Annule (incrémente) | 200, 404 |

---

## Service Paiement (8081) 🔲 à faire

Ressource `Compte` : `{ "numero": "TN001", "solde": 1500.0 }` (le `numero` est la clé d'accès dans l'URL)

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| GET | `/comptes` | Liste | 200 |
| GET | `/comptes/{numero}` | Détail | 200, 404 |
| POST | `/comptes` | Créer | 201, 400, 409 (numéro déjà utilisé) |
| PUT | `/comptes/{numero}` | Modifier | 200, 400, 404 |
| DELETE | `/comptes/{numero}` | Supprimer | 204, 404 |
| POST | `/comptes/{numero}/debit?montant=100` | Retire du solde | 200, 404, **409 si solde insuffisant** |
| POST | `/comptes/{numero}/credit?montant=100` | Ajoute au solde (aussi pour rembourser) | 200, 404 |

## Service Vols (8083) 🔲 à faire

Ressource `Vol` : `{ "numero": "TU714", "nombreSiegesDispo": 120 }`

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| GET | `/vols` | Liste | 200 |
| GET | `/vols/{numero}` | Détail | 200, 404 |
| POST | `/vols` | Créer | 201, 400, 409 (numéro déjà utilisé) |
| PUT | `/vols/{numero}` | Modifier | 200, 400, 404 |
| DELETE | `/vols/{numero}` | Supprimer | 204, 404 |
| POST | `/vols/{numero}/reserver?nombre=1` | Décrémente les sièges | 200, 404, **409 si plus de places** |
| POST | `/vols/{numero}/liberer?nombre=1` | Annule (incrémente) | 200, 404 |

---

## Réservation complète (projet commun)

Scénario type d'un orchestrateur : réserver vol → réserver hôtel → débiter le compte.
Si une étape échoue (409), on **compense** les étapes déjà faites avec `liberer` / `credit`.
