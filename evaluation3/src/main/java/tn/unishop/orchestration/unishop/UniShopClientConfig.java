package tn.unishop.orchestration.unishop;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UniShopClientConfig {

    @Bean
    public UniShopClient uniShopClient(UniShopApiConfig config) {
        return new UniShopClient(config.getUrl(), config.getTimeoutSecondes());
    }
}
