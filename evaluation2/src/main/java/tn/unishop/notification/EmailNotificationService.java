package tn.unishop.notification;

import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import tn.unishop.model.Commande;
import tn.unishop.model.LigneCommande;

import java.util.Date;
import java.util.Properties;

/**
 * Envoi de la confirmation par e-mail (SMTP Gmail, STARTTLS 587).
 * Reprend le comportement de l'ancien EmailService (correctif de l'évaluation 1),
 * mais les identifiants sont injectés au lieu d'être cherchés par la classe elle-même.
 */
public class EmailNotificationService implements NotificationService {

    private final String hote;
    private final int port;
    private final String expediteur;
    private final String motDePasse;

    public EmailNotificationService(String hote, int port, String expediteur, String motDePasse) {
        this.hote = hote;
        this.port = port;
        this.expediteur = expediteur;
        this.motDePasse = motDePasse.replace(" ", ""); // mot de passe d'application Gmail affiché par blocs
    }

    @Override
    public void envoyerConfirmation(Commande commande) throws Exception {
        Properties props = new Properties();
        props.put("mail.smtp.host", hote);
        props.put("mail.smtp.port", String.valueOf(port));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
        props.put("mail.smtp.ssl.trust", hote);
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        // Jakarta Mail cherche ses fournisseurs (angus-mail) via le class loader du thread
        Thread th = Thread.currentThread();
        ClassLoader ancien = th.getContextClassLoader();
        th.setContextClassLoader(EmailNotificationService.class.getClassLoader());
        try {
            Session session = Session.getInstance(props);
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(expediteur, "UniShop", "UTF-8"));
            message.setRecipients(Message.RecipientType.TO,
                    InternetAddress.parse(commande.getClient().getEmail(), false));
            message.setSubject("Confirmation de votre commande UniShop n° " + commande.getId(), "UTF-8");
            message.setText(corps(commande), "UTF-8");
            message.setSentDate(new Date());
            try (Transport transport = session.getTransport("smtp")) {
                transport.connect(hote, port, expediteur, motDePasse);
                transport.sendMessage(message, message.getAllRecipients());
            }
        } finally {
            th.setContextClassLoader(ancien);
        }
    }

    static String corps(Commande c) {
        StringBuilder sb = new StringBuilder();
        sb.append("Bonjour ").append(c.getClient().getNom()).append(",\n\n");
        sb.append("Votre commande UniShop a bien été enregistrée.\n\n");
        sb.append("Numéro de commande : ").append(c.getId()).append("\n\n");
        for (LigneCommande l : c.getLignes()) {
            sb.append("- ").append(l.getProduitNom()).append(" x").append(l.getQuantite())
              .append(" à ").append(l.getPrixUnitaire()).append(" TND = ").append(l.getSousTotal()).append(" TND\n");
        }
        sb.append("\nTotal : ").append(c.getMontantTotal()).append(" TND\n");
        sb.append("\nMerci pour votre confiance.\nL'équipe UniShop\n");
        return sb.toString();
    }

    @Override
    public String canal() {
        return "EMAIL";
    }
}
