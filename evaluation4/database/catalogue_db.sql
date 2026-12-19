-- =====================================================================
-- Base de catalogue-service (UniShop v4). Seul ce service y accède.
-- =====================================================================
CREATE DATABASE IF NOT EXISTS catalogue_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE catalogue_db;

CREATE TABLE IF NOT EXISTS Produit (
  id INT PRIMARY KEY AUTO_INCREMENT,
  nom VARCHAR(120) NOT NULL,
  description TEXT,
  prix DECIMAL(10,2) NOT NULL,
  categorie VARCHAR(80) NOT NULL,
  stock INT NOT NULL DEFAULT 0,
  CONSTRAINT chk_produit_prix CHECK (prix >= 0),
  CONSTRAINT chk_produit_stock CHECK (stock >= 0)
) ENGINE=InnoDB;

-- Réservation de stock demandée par commande-service (saga : RESERVEE → CONFIRMEE | ANNULEE)
CREATE TABLE IF NOT EXISTS Reservation (
  id INT PRIMARY KEY AUTO_INCREMENT,
  statut VARCHAR(20) NOT NULL DEFAULT 'RESERVEE',
  commande_id INT NULL,                     -- identifiant dans commande_db (pas de clé étrangère : autre base)
  montant_total DECIMAL(10,2) NOT NULL DEFAULT 0,
  date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS ReservationLigne (
  reservation_id INT NOT NULL,
  produit_id INT NOT NULL,
  quantite INT NOT NULL,
  prix_unitaire DECIMAL(10,2) NOT NULL,
  PRIMARY KEY (reservation_id, produit_id),
  CONSTRAINT fk_rl_reservation FOREIGN KEY (reservation_id) REFERENCES Reservation(id),
  CONSTRAINT fk_rl_produit FOREIGN KEY (produit_id) REFERENCES Produit(id),
  CONSTRAINT chk_rl_quantite CHECK (quantite > 0)
) ENGINE=InnoDB;

INSERT INTO Produit (nom, description, prix, categorie, stock)
SELECT 'Ordinateur portable', 'Ordinateur portable pour les études et le développement.', 1899.00, 'Informatique', 12
WHERE NOT EXISTS (SELECT 1 FROM Produit WHERE nom = 'Ordinateur portable');
INSERT INTO Produit (nom, description, prix, categorie, stock)
SELECT 'Souris sans fil', 'Souris sans fil avec récepteur USB.', 49.90, 'Accessoires', 40
WHERE NOT EXISTS (SELECT 1 FROM Produit WHERE nom = 'Souris sans fil');
INSERT INTO Produit (nom, description, prix, categorie, stock)
SELECT 'Clavier USB', 'Clavier USB AZERTY.', 69.00, 'Accessoires', 25
WHERE NOT EXISTS (SELECT 1 FROM Produit WHERE nom = 'Clavier USB');
INSERT INTO Produit (nom, description, prix, categorie, stock)
SELECT 'Casque audio', 'Casque audio filaire avec microphone.', 119.50, 'Audio', 18
WHERE NOT EXISTS (SELECT 1 FROM Produit WHERE nom = 'Casque audio');
