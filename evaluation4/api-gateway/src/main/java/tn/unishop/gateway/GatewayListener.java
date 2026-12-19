package tn.unishop.gateway;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import tn.unishop.commun.Configuration;

import java.util.logging.Logger;

@WebListener
public class GatewayListener implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent e) {
        Services s = new Services(new Configuration("gateway.properties"));
        e.getServletContext().setAttribute(Services.ATTRIBUT, s);
        Logger.getLogger(GatewayListener.class.getName()).info("[api-gateway] démarré — routes : " + s.tableDeRoutage());
    }
}
