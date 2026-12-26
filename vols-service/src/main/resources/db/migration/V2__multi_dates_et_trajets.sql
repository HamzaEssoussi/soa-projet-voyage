-- Un numéro de vol peut desservir plusieurs dates : la clé devient (numero, dateDepart).
ALTER TABLE Vol ADD COLUMN origine     varchar(3) NOT NULL DEFAULT 'TUN';
ALTER TABLE Vol ADD COLUMN destination varchar(3) NOT NULL DEFAULT 'CDG';
ALTER TABLE Reservation DROP CONSTRAINT reservation_numerovol_fkey;
ALTER TABLE Vol DROP CONSTRAINT vol_pkey;
ALTER TABLE Vol ADD PRIMARY KEY (numero, dateDepart);
UPDATE Reservation r SET dateDepart = v.dateDepart FROM Vol v WHERE r.numeroVol = v.numero;
ALTER TABLE Reservation ADD FOREIGN KEY (numeroVol, dateDepart) REFERENCES Vol(numero, dateDepart);

UPDATE Vol SET destination = 'IST' WHERE numero = 'TU999';
UPDATE Vol SET origine = 'CDG', destination = 'TUN' WHERE numero = 'AF342';

-- Deuxième date pour TU714, et vols retour
INSERT INTO Vol VALUES ('TU714', CURRENT_DATE + 37, 120, 120, 420.00, false, 'TUN', 'CDG');
INSERT INTO Vol VALUES ('TU715', CURRENT_DATE + 35, 120, 120, 400.00, false, 'CDG', 'TUN');
INSERT INTO Vol VALUES ('TU715', CURRENT_DATE + 42, 120, 120, 390.00, false, 'CDG', 'TUN');
