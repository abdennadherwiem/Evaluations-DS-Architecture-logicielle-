package tn.unishop.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import tn.unishop.api.ApiRequest;
import tn.unishop.api.ApiResponse;
import tn.unishop.api.ApiRouter;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Sert le MÊME ApiRouter que l'ApiServlet de Tomcat, mais avec le serveur HTTP du JDK.
 * Permet de tester l'API par de vraies requêtes HTTP sans déployer le WAR.
 */
public final class ServeurHttpDeTest implements AutoCloseable {

    private final HttpServer serveur;

    public ServeurHttpDeTest(ApiRouter router) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/api", ex -> repondre(ex, router));
        serveur.start();
    }

    public String base() {
        return "http://127.0.0.1:" + serveur.getAddress().getPort() + "/api";
    }

    private static void repondre(HttpExchange ex, ApiRouter router) throws IOException {
        Map<String, String> params = new HashMap<>();
        String q = ex.getRequestURI().getRawQuery();
        if (q != null) {
            for (String paire : q.split("&")) {
                int i = paire.indexOf('=');
                params.put(URLDecoder.decode(i < 0 ? paire : paire.substring(0, i), StandardCharsets.UTF_8),
                        i < 0 ? "" : URLDecoder.decode(paire.substring(i + 1), StandardCharsets.UTF_8));
            }
        }
        String corps = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String chemin = ex.getRequestURI().getPath().substring("/api".length());
        ApiResponse r = router.traiter(new ApiRequest(ex.getRequestMethod(), chemin, params, corps));
        r.getEntetes().forEach((k, v) -> ex.getResponseHeaders().set(k, v));
        byte[] json = r.corpsJson().getBytes(StandardCharsets.UTF_8);
        if (r.getCorps() == null) {
            ex.sendResponseHeaders(r.getStatus(), -1);
        } else {
            ex.getResponseHeaders().set("Content-Type", "application/json;charset=UTF-8");
            ex.sendResponseHeaders(r.getStatus(), json.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(json); }
        }
        ex.close();
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
