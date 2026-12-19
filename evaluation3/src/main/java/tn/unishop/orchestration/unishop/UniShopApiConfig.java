package tn.unishop.orchestration.unishop;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Adresse et paramètres des services REST de UniShop (évaluation 2).
 *
 * Le bean s'appelle « unishopApi » : le processus BPMN l'utilise directement dans ses
 * expressions, par exemple l'URL du connecteur :  ${unishopApi.url}/produits/${produitId}
 * L'adresse du service n'est donc écrite QU'UNE fois (application.yaml), jamais dans le BPMN.
 */
@Component("unishopApi")
@ConfigurationProperties(prefix = "unishop.api")
public class UniShopApiConfig {

    /** Ex. http://localhost:8586/UniShopV2/api */
    private String url = "http://localhost:8586/UniShopV2/api";

    /** Montant (TND) au-delà duquel un gestionnaire doit valider la commande. */
    private double seuilValidation = 500;

    private int timeoutSecondes = 10;

    public String getUrl() { return url; }
    public void setUrl(String url) {
        this.url = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public double getSeuilValidation() { return seuilValidation; }
    public void setSeuilValidation(double seuilValidation) { this.seuilValidation = seuilValidation; }

    public int getTimeoutSecondes() { return timeoutSecondes; }
    public void setTimeoutSecondes(int timeoutSecondes) { this.timeoutSecondes = timeoutSecondes; }
}
