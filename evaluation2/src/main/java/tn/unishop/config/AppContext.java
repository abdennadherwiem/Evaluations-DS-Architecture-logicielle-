package tn.unishop.config;

import tn.unishop.notification.EmailNotificationService;
import tn.unishop.notification.JournalNotificationService;
import tn.unishop.notification.NotificationService;
import tn.unishop.repository.CommandeRepository;
import tn.unishop.repository.ProduitRepository;
import tn.unishop.repository.jdbc.JdbcCommandeRepository;
import tn.unishop.repository.jdbc.JdbcProduitRepository;
import tn.unishop.repository.memoire.MemoireCommandeRepository;
import tn.unishop.repository.memoire.MemoireProduitRepository;
import tn.unishop.service.CatalogueService;
import tn.unishop.service.CommandeService;

import java.util.logging.Logger;

/**
 * Composition root : le SEUL endroit où les composants sont créés et reliés entre eux.
 * Avant, chaque servlet faisait « new ProduitDAO() », « new CommandeDAO() » et appelait
 * EmailService en statique.
 */
public final class AppContext {

    public static final String ATTRIBUT = AppContext.class.getName();
    private static final Logger LOG = Logger.getLogger(AppContext.class.getName());

    private final CatalogueService catalogue;
    private final CommandeService commandes;
    private final String stockage;
    private final String canalNotification;

    public AppContext(ProduitRepository produits, CommandeRepository commandesRepo,
                      NotificationService notification, String stockage) {
        this.catalogue = new CatalogueService(produits);
        this.commandes = new CommandeService(commandesRepo, notification);
        this.stockage = stockage;
        this.canalNotification = notification.canal();
    }

    /** Construit l'application à partir de db.properties / mail.properties / variables d'environnement. */
    public static AppContext depuisConfiguration() {
        Configuration config = new Configuration("db.properties", "mail.properties");
        NotificationService notification = creerNotification(config);

        if ("memoire".equalsIgnoreCase(config.lire("unishop.stockage", "mysql"))) {
            MemoireProduitRepository p = MemoireProduitRepository.avecDonneesDeDemo();
            LOG.info("UniShop : stockage EN MEMOIRE (mode démo)");
            return new AppContext(p, new MemoireCommandeRepository(p), notification, "MEMOIRE");
        }
        ConnectionProvider cx = new DriverManagerConnectionProvider(config);
        LOG.info("UniShop : stockage MySQL, notification " + notification.canal());
        return new AppContext(new JdbcProduitRepository(cx), new JdbcCommandeRepository(cx), notification, "MYSQL");
    }

    /** E-mail si les identifiants ET la bibliothèque Jakarta Mail sont présents, sinon simple journal. */
    static NotificationService creerNotification(Configuration config) {
        String user = config.lire("UNISHOP_EMAIL", config.lire("mail.user"));
        String pass = config.lire("UNISHOP_EMAIL_PASSWORD", config.lire("mail.password"));
        if (user == null || pass == null) {
            LOG.info("UniShop : pas d'identifiants SMTP, confirmations écrites dans le journal");
            return new JournalNotificationService();
        }
        try {
            Class.forName("jakarta.mail.Session");
        } catch (ClassNotFoundException | LinkageError e) {
            LOG.warning("UniShop : jakarta.mail absent de WEB-INF/lib, confirmations écrites dans le journal");
            return new JournalNotificationService();
        }
        return new EmailNotificationService(config.lire("mail.smtp.host", "smtp.gmail.com"),
                Integer.parseInt(config.lire("mail.smtp.port", "587")), user, pass);
    }

    public CatalogueService catalogue() { return catalogue; }
    public CommandeService commandes() { return commandes; }
    public String stockage() { return stockage; }
    public String canalNotification() { return canalNotification; }
}
