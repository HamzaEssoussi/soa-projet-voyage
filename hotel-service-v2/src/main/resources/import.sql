-- Données de démo (ids 1..4 grâce à la stratégie IDENTITY)
INSERT INTO Chambre(type, capacite, prix, nombreTotal, nombreDispo) VALUES ('SIMPLE', 1, 80.0, 10, 10);
INSERT INTO Chambre(type, capacite, prix, nombreTotal, nombreDispo) VALUES ('DOUBLE', 2, 120.0, 8, 6);
INSERT INTO Chambre(type, capacite, prix, nombreTotal, nombreDispo) VALUES ('SUITE', 4, 300.0, 3, 3);
INSERT INTO Chambre(type, capacite, prix, nombreTotal, nombreDispo) VALUES ('FAMILIALE', 5, 200.0, 2, 2);

-- Une réservation de démo (2 chambres DOUBLE => nombreDispo DOUBLE = 8 - 2 = 6)
INSERT INTO Reservation(chambre_id, nombre, client, montant, dateReservation) VALUES (2, 2, 'Client Demo', 240.0, CURRENT_TIMESTAMP);
