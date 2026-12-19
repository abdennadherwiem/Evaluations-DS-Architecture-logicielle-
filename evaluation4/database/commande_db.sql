-- =====================================================================
-- Base de commande-service (UniShop v4). Seul ce service y accède.
-- Pas de table Produit ici : le nom et le prix sont copiés dans LigneCommande
-- au moment de la commande (le catalogue appartient à catalogue-service).
-- =====================================================================
CREATE DATABASE IF NOT EXISTS commande_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE commande_db;

CREATE TABLE IF NOT EXISTS Client (
  id INT PRIMARY KEY AUTO_INCREMENT,
  nom VARCHAR(120) NOT NULL,
  email VARCHAR(180) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS Commande (
  id INT PRIMARY KEY AUTO_INCREMENT,
  client_id INT NOT NULL,
  date_commande TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  statut VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE',
  montant_total DECIMAL(10,2) NOT NULL DEFAULT 0,
  reservation_id INT NULL,                  -- identifiant de la réservation dans catalogue_db
  CONSTRAINT fk_commande_client FOREIGN KEY (client_id) REFERENCES Client(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS LigneCommande (
  commande_id INT NOT NULL,
  produit_id INT NOT NULL,                  -- référence logique vers catalogue-service (pas de clé étrangère)
  produit_nom VARCHAR(120) NOT NULL,        -- copie du nom au moment de la commande
  quantite INT NOT NULL,
  prix_unitaire DECIMAL(10,2) NOT NULL,     -- prix figé au moment de la commande
  PRIMARY KEY (commande_id, produit_id),
  CONSTRAINT fk_ligne_commande FOREIGN KEY (commande_id) REFERENCES Commande(id),
  CONSTRAINT chk_ligne_quantite CHECK (quantite > 0)
) ENGINE=InnoDB;
