-- Exécuté automatiquement au PREMIER démarrage du conteneur PostgreSQL.
-- Une base par microservice (pas de base partagée entre services).
CREATE DATABASE hotel_db;
CREATE DATABASE paiement_db;
CREATE DATABASE vols_db;
CREATE DATABASE hotel_v2_db;
