CREATE TABLE Vol (
    numero            varchar(10)   PRIMARY KEY,
    dateDepart        date          NOT NULL,
    nombreSieges      int           NOT NULL CHECK (nombreSieges >= 0),
    nombreSiegesDispo int           NOT NULL CHECK (nombreSiegesDispo >= 0 AND nombreSiegesDispo <= nombreSieges),
    prix              numeric(12,2) NOT NULL CHECK (prix >= 0),
    annule            boolean       NOT NULL DEFAULT false
);
-- numeroVol nul : annulation reçue avant la réservation (la référence est bloquée)
CREATE TABLE Reservation (
    reference  varchar(64) PRIMARY KEY,
    numeroVol  varchar(10) REFERENCES Vol(numero),
    dateDepart date,
    places     int         NOT NULL,
    montant    numeric(12,2) NOT NULL,
    annulee    boolean     NOT NULL
);
INSERT INTO Vol VALUES ('TU714', CURRENT_DATE + 30, 120, 120, 450.00, false);
INSERT INTO Vol VALUES ('AF342', CURRENT_DATE + 4, 180, 180, 380.00, false);
INSERT INTO Vol VALUES ('TU999', CURRENT_DATE + 30, 1, 1, 200.00, false);
