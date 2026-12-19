package tn.unishop.repository;

import tn.unishop.model.Client;
import tn.unishop.model.Commande;
import tn.unishop.model.LigneDemandee;

import java.util.List;
import java.util.Optional;

/** Accès aux commandes. */
public interface CommandeRepository {

    /**
     * Enregistre, en UNE transaction : le client, la commande, ses lignes, et décrémente le stock.
     * Lève StockInsuffisantException ou RessourceIntrouvableException si un produit ne le permet pas :
     * dans ce cas rien n'est enregistré.
     */
    Commande enregistrer(Client client, List<LigneDemandee> lignes);

    List<Commande> trouverToutes();
    Optional<Commande> trouverParId(int id);
    List<Commande> trouverParEmail(String email);
}
