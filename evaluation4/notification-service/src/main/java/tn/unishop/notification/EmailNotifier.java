package tn.unishop.notification;

import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Envoi réel par SMTP Gmail (STARTTLS 587) — repris de l'évaluation 2. */
public class EmailNotifier implements Notifier {
    private final String hote;
    private final int port;
    private final String expediteur;
    private final String motDePasse;

    public EmailNotifier(String hote, int port, String expediteur, String motDePasse) {
        this.hote = hote;
        this.port = port;
        this.expediteur = expediteur;
        this.motDePasse = motDePasse.replace(" ", "");
    }

    @Override
    @SuppressWarnings("unchecked")
    public void envoyer(Map<String, Object> m) throws Exception {
        Map<String, Object> client = (Map<String, Object>) m.get("client");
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

        Thread th = Thread.currentThread();
        ClassLoader ancien = th.getContextClassLoader();
        th.setContextClassLoader(EmailNotifier.class.getClassLoader());
        try {
            Session session = Session.getInstance(props);
            MimeMessage msg = new MimeMessage(session);
            msg.setFrom(new InternetAddress(expediteur, "UniShop", "UTF-8"));
            msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(String.valueOf(client.get("email")), false));
            msg.setSubject("Confirmation de votre commande UniShop n° " + ApiFormat.entier(m.get("commandeId")), "UTF-8");
            StringBuilder sb = new StringBuilder("Bonjour ").append(client.get("nom")).append(",\n\n")
                    .append("Votre commande UniShop n° ").append(ApiFormat.entier(m.get("commandeId"))).append(" a bien été enregistrée.\n\n");
            Object lignes = m.get("lignes");
            if (lignes instanceof List) {
                for (Object o : (List<Object>) lignes) {
                    Map<String, Object> l = (Map<String, Object>) o;
                    sb.append("- ").append(l.get("produitNom")).append(" x").append(ApiFormat.entier(l.get("quantite")))
                      .append(" à ").append(ApiFormat.montant(l.get("prixUnitaire"))).append(" TND\n");
                }
            }
            sb.append("\nTotal : ").append(ApiFormat.montant(m.get("montantTotal"))).append(" TND\n\nL'équipe UniShop\n");
            msg.setText(sb.toString(), "UTF-8");
            msg.setSentDate(new Date());
            try (Transport t = session.getTransport("smtp")) {
                t.connect(hote, port, expediteur, motDePasse);
                t.sendMessage(msg, msg.getAllRecipients());
            }
        } finally {
            th.setContextClassLoader(ancien);
        }
    }

    @Override
    public String canal() { return "EMAIL"; }
}
