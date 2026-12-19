package tn.unishop.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** Client ayant passé une commande (table Client). */
public class Client {
    private final Integer id;
    private final String nom;
    private final String email;

    public Client(Integer id, String nom, String email) {
        this.id = id;
        this.nom = nom;
        this.email = email;
    }

    public Integer getId() { return id; }
    public String getNom() { return nom; }
    public String getEmail() { return email; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("nom", nom);
        m.put("email", email);
        return m;
    }
}
