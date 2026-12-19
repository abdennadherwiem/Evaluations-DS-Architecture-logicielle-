package tn.unishop.web;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import tn.unishop.config.AppContext;

/** Au démarrage de l'application dans Tomcat : construit les composants une seule fois. */
@WebListener
public class UniShopListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        AppContext app = AppContext.depuisConfiguration();
        sce.getServletContext().setAttribute(AppContext.ATTRIBUT, app);
        sce.getServletContext().log("UniShop v2 démarrée — stockage " + app.stockage()
                + ", notification " + app.canalNotification());
    }
}
