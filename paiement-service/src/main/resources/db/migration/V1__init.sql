CREATE TABLE Compte (
    numero varchar(30)   PRIMARY KEY,
    solde  numeric(12,2) NOT NULL CHECK (solde >= 0)
);
-- compteNumero nul : remboursement demandé avant le débit (la référence est bloquée)
CREATE TABLE Paiement (
    reference      varchar(64) PRIMARY KEY,
    compteNumero   varchar(30) REFERENCES Compte(numero),
    montant        numeric(12,2) NOT NULL CHECK (montant >= 0),
    montantRembourse numeric(12,2) NOT NULL CHECK (montantRembourse >= 0 AND montantRembourse <= montant),
    creeLe         timestamp NOT NULL,
    majLe          timestamp NOT NULL
);
INSERT INTO Compte VALUES ('TN001', 5000.00);
INSERT INTO Compte VALUES ('TN002', 100.00);
