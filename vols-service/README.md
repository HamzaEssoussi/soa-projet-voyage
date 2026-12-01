# vols-service (à réaliser par le binôme responsable)

- **Entité** : Vol (numero, nombreSiegesDispo)
- **Opérations métier** : reserver / liberer (409 si plus de sièges)
- **Port** : 8083
- **Base** : `vols_db` (déjà créée par Docker Compose)
- **Contrat d'API** : voir [`../docs/API-CONTRACT.md`](../docs/API-CONTRACT.md)

## Démarrage rapide (copier le modèle du hotel-service)

1. Copier `hotel-service/pom.xml`, `Dockerfile`, `.dockerignore` et `src/main/resources/application.properties` dans ce dossier.
2. Adapter : `artifactId` (pom), le port (`application.properties` + `EXPOSE` du Dockerfile), l'URL de base (`vols_db`) et le package Java (`com.soa.vols`).
3. Recréer `model/`, `service/`, `resource/` et `exception/` en vous inspirant de `hotel-service`
   (garder **le même format d'erreur** : copier `ApiExceptionMapper`).
4. Écrire `import.sql` avec quelques données de démo et les tests.
5. Décommenter le bloc `vols-service` dans `docker-compose.yml`.
6. Supprimer ce README ou le remplacer par la doc de votre service.

> Attention à la clé : ici `numero` est **fourni par le client**
> (pas d'`id` auto-généré) : utiliser `PanacheEntityBase` avec `@Id public String numero;`.
