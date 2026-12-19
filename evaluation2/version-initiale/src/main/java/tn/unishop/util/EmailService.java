package tn.unishop.util;

import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Date;
import java.util.Properties;

/**
 * Envoi de l'e-mail de confirmation (SMTP Gmail, STARTTLS 587).
 *
 * Les identifiants sont cherchés dans cet ordre :
 *   1. variables d'environnement  UNISHOP_EMAIL / UNISHOP_EMAIL_PASSWORD
 *   2. propriétés système (-DUNISHOP_EMAIL=...)
 *   3. WEB-INF/classes/mail.properties   (dans le classpath de l'application)
 *   4. un fichier .env (user.dir, catalina.base, catalina.home)
 *
 * Aucune dépendance à dotenv-java : seule la bibliothèque Jakarta Mail est nécessaire.
 * Pas de classe anonyme : un seul fichier EmailService.class est généré.
 */
public final class EmailService {

    private static final String SMTP_HOST = "smtp.gmail.com";
    private static final int SMTP_PORT = 587;
    private static final String KEY_USER = "UNISHOP_EMAIL";
    private static final String KEY_PASS = "UNISHOP_EMAIL_PASSWORD";

    private EmailService() { }

    /** Version simple (compatible avec l'ancien appel). */
    public static void envoyerConfirmation(String emailClient, String nomClient, int commandeId) throws Exception {
        envoyerConfirmation(emailClient, nomClient, commandeId, null, 0, null);
    }

    /** Version détaillée : produit, quantité et total dans l'e-mail. */
    public static void envoyerConfirmation(String emailClient, String nomClient, int commandeId,
                                           String produitNom, int quantite, BigDecimal prixUnitaire) throws Exception {

        String expediteur = lire(KEY_USER);
        String motDePasse = lire(KEY_PASS);
        if (expediteur == null || motDePasse == null) {
            throw new IllegalStateException("Configuration e-mail introuvable : renseignez UNISHOP_EMAIL et "
                    + "UNISHOP_EMAIL_PASSWORD dans WEB-INF/classes/mail.properties (ou variables d'environnement).");
        }
        // Le mot de passe d'application Gmail s'affiche par blocs de 4 : on retire les espaces.
        motDePasse = motDePasse.replace(" ", "");

        Properties props = new Properties();
        props.put("mail.smtp.host", SMTP_HOST);
        props.put("mail.smtp.port", String.valueOf(SMTP_PORT));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
        props.put("mail.smtp.ssl.trust", SMTP_HOST);
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        StringBuilder sb = new StringBuilder();
        sb.append("Bonjour ").append(nomClient).append(",\n\n");
        sb.append("Votre commande UniShop a bien été enregistrée.\n\n");
        sb.append("Numéro de commande : ").append(commandeId).append('\n');
        if (produitNom != null && quantite > 0 && prixUnitaire != null) {
            sb.append("Produit            : ").append(produitNom).append('\n');
            sb.append("Quantité           : ").append(quantite).append('\n');
            sb.append("Prix unitaire      : ").append(prixUnitaire).append(" TND\n");
            sb.append("Total              : ").append(prixUnitaire.multiply(BigDecimal.valueOf(quantite))).append(" TND\n");
        }
        sb.append("\nMerci pour votre confiance.\nL'équipe UniShop\n");

        // Fixe le class loader : Jakarta Mail y cherche ses fournisseurs (angus-mail) dans WEB-INF/lib.
        Thread th = Thread.currentThread();
        ClassLoader ancien = th.getContextClassLoader();
        th.setContextClassLoader(EmailService.class.getClassLoader());
        Transport transport = null;
        try {
            Session session = Session.getInstance(props);
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(expediteur, "UniShop", "UTF-8"));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(emailClient, false));
            message.setSubject("Confirmation de votre commande UniShop n° " + commandeId, "UTF-8");
            message.setText(sb.toString(), "UTF-8");
            message.setSentDate(new Date());

            transport = session.getTransport("smtp");
            transport.connect(SMTP_HOST, SMTP_PORT, expediteur, motDePasse);
            transport.sendMessage(message, message.getAllRecipients());
        } finally {
            if (transport != null) {
                try { transport.close(); } catch (Exception ignored) { }
            }
            th.setContextClassLoader(ancien);
        }
    }

    // ---------------------------------------------------------------- lecture de la configuration

    private static String lire(String cle) {
        String v = nettoyer(System.getenv(cle));
        if (v != null) return v;
        v = nettoyer(System.getProperty(cle));
        if (v != null) return v;

        // 3) mail.properties dans le classpath de l'application
        try (InputStream in = EmailService.class.getClassLoader().getResourceAsStream("mail.properties")) {
            if (in != null) {
                Properties p = new Properties();
                p.load(in);
                v = nettoyer(p.getProperty(cle));
                if (v != null) return v;
            }
        } catch (IOException ignored) { }

        // 4) fichier .env dans les dossiers habituels de Tomcat
        for (String dirProp : new String[]{"user.dir", "catalina.base", "catalina.home"}) {
            String dir = System.getProperty(dirProp);
            if (dir == null) continue;
            Path f = Paths.get(dir, ".env");
            if (Files.isRegularFile(f)) {
                try (InputStream in = Files.newInputStream(f)) {
                    Properties p = new Properties();
                    p.load(in);
                    v = nettoyer(p.getProperty(cle));
                    if (v != null) return v;
                } catch (IOException ignored) { }
            }
        }
        return null;
    }

    private static String nettoyer(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            s = s.substring(1, s.length() - 1).trim();
        }
        return s.isEmpty() ? null : s;
    }
}
