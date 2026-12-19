package tn.unishop.unit;

import tn.unishop.api.Json;
import tn.unishop.support.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static tn.unishop.support.Assert.*;

public class JsonTest {

    @Test("Parse un objet avec texte, nombre, booléen, null, tableau et accents")
    @SuppressWarnings("unchecked")
    void parseObjet() {
        Map<String, Object> m = Json.parseObjet(
                "{ \"client\": \"Amina\\u00e9\", \"quantite\": 3, \"prix\": 40.5, \"ok\": true, "
                + "\"rien\": null, \"tags\": [1, \"a\"], \"produit\": \"Café\" }");
        assertEquals("Aminaé", m.get("client"));
        assertEquals(3.0, m.get("quantite"));
        assertEquals(40.5, m.get("prix"));
        assertEquals(Boolean.TRUE, m.get("ok"));
        assertTrue(m.containsKey("rien") && m.get("rien") == null, "null conservé");
        assertEquals(2, ((List<Object>) m.get("tags")).size());
        assertEquals("Café", m.get("produit"));
    }

    @Test("Sérialise Map / List / nombres / caractères spéciaux")
    void stringify() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", 1L);
        m.put("total", 136.8);
        m.put("rond", 114.0);
        m.put("texte", "a\"b\nc");
        m.put("liste", Arrays.asList(true, null));
        assertEquals("{\"id\":1,\"total\":136.8,\"rond\":114.0,\"texte\":\"a\\\"b\\nc\",\"liste\":[true,null]}",
                Json.stringify(m));
    }

    @Test("Aller-retour stringify → parse")
    void allerRetour() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("x", "é\t\"");
        assertEquals(m, Json.parseObjet(Json.stringify(m)));
    }

    @Test("JSON mal formé → JsonException")
    void invalide() {
        assertThrows(Json.JsonException.class, () -> Json.parse("{\"a\": }"));
        assertThrows(Json.JsonException.class, () -> Json.parse("{\"a\": 1"));
        assertThrows(Json.JsonException.class, () -> Json.parse(""));
        assertThrows(Json.JsonException.class, () -> Json.parseObjet("[1,2]"));
        assertThrows(Json.JsonException.class, () -> Json.parse("{} x"));
    }

    @Test("BigDecimal sérialisé sans perte : 1899.00 → 1899.00")
    void bigDecimal() {
        assertEquals("[1899.00,49.90]", Json.stringify(Arrays.asList(new java.math.BigDecimal("1899.00"), new java.math.BigDecimal("49.90"))));
    }
}
