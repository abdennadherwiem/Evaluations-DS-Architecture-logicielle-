package tn.unishop.support;

import tn.unishop.config.AppContext;
import tn.unishop.model.Commande;
import tn.unishop.notification.NotificationService;
import tn.unishop.repository.memoire.MemoireCommandeRepository;
import tn.unishop.repository.memoire.MemoireProduitRepository;

import java.util.ArrayList;
import java.util.List;

/** Construction d'une application complète en mémoire, avec une notification « espion ». */
public final class Fixtures {

    /** Notification de test : enregistre les commandes reçues, peut simuler une panne. */
    public static final class NotificationEspion implements NotificationService {
        public final List<Commande> recues = new ArrayList<>();
        public boolean enPanne;

        @Override
        public void envoyerConfirmation(Commande c) {
            if (enPanne) throw new IllegalStateException("SMTP indisponible (simulé)");
            recues.add(c);
        }

        @Override
        public String canal() { return "ESPION"; }
    }

    public final MemoireProduitRepository produits = MemoireProduitRepository.avecDonneesDeDemo();
    public final MemoireCommandeRepository commandes = new MemoireCommandeRepository(produits);
    public final NotificationEspion notification = new NotificationEspion();
    public final AppContext app = new AppContext(produits, commandes, notification, "MEMOIRE");
}
