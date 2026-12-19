package tn.unishop.api;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.config.AppContext;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Adaptateur Servlet → ApiRouter : point d'entrée de l'API REST dans Tomcat (/api/*).
 * Ne contient que la traduction HttpServletRequest/Response ↔ ApiRequest/ApiResponse.
 */
@WebServlet(urlPatterns = "/api/*", loadOnStartup = 1)
public class ApiServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private transient ApiRouter router;

    @Override
    public void init() throws ServletException {
        AppContext app = (AppContext) getServletContext().getAttribute(AppContext.ATTRIBUT);
        if (app == null) throw new ServletException("AppContext non initialisé (UniShopListener)");
        router = new ApiRouter(app);
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");

        Map<String, String> params = new HashMap<>();
        req.getParameterMap().forEach((k, v) -> params.put(k, v.length > 0 ? v[0] : null));

        String corps = null;
        if ("POST".equalsIgnoreCase(req.getMethod()) || "PUT".equalsIgnoreCase(req.getMethod())) {
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = req.getReader()) {
                char[] buf = new char[4096];
                int n;
                while ((n = r.read(buf)) != -1) sb.append(buf, 0, n);
            }
            corps = sb.toString();
        }

        ApiResponse r = router.traiter(new ApiRequest(req.getMethod(), req.getPathInfo(), params, corps));

        resp.setStatus(r.getStatus());
        resp.setHeader("Access-Control-Allow-Origin", "*");
        resp.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        resp.setHeader("Access-Control-Allow-Headers", "Content-Type");
        for (Map.Entry<String, String> e : r.getEntetes().entrySet()) {
            String v = e.getValue();
            if ("Location".equals(e.getKey())) v = req.getContextPath() + v;   // /UniShopV2/api/commandes/5
            resp.setHeader(e.getKey(), v);
        }
        if (r.getCorps() != null) {
            byte[] json = r.corpsJson().getBytes(StandardCharsets.UTF_8);
            resp.setContentType("application/json;charset=UTF-8");
            resp.setContentLength(json.length);
            resp.getOutputStream().write(json);
        }
    }
}
