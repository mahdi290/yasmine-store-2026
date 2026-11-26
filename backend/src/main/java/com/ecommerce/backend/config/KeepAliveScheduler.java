package com.ecommerce.backend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Keep-alive en deux parties :
 * - toutes les 8 min, appel de /api/ping (sans base) pour que Render ne se mette pas en veille
 *   (après 15 min sans trafic). Render fournit RENDER_EXTERNAL_URL ; en local rien n'est appelé.
 * - une fois par jour, un "SELECT 1" pour que Supabase ne mette pas la base en pause
 *   (après 7 jours sans activité), sans consommer de quota inutilement.
 */
@Component
@Slf4j
public class KeepAliveScheduler {

    private final String baseUrl;
    private final RestClient restClient;
    private final JdbcTemplate jdbc;

    public KeepAliveScheduler(@Value("${app.keep-alive.url:${RENDER_EXTERNAL_URL:}}") String baseUrl,
                              JdbcTemplate jdbc) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.jdbc = jdbc;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(10_000);
        requestFactory.setReadTimeout(30_000);
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    @Scheduled(initialDelay = 60_000, fixedRate = 8 * 60 * 1000)
    public void ping() {
        if (baseUrl.isBlank()) {
            return;
        }
        try {
            restClient.get().uri(baseUrl + "/api/ping").retrieve().toBodilessEntity();
        } catch (Exception e) {
            log.warn(">>> Keep-alive échoué : {}", e.getMessage());
        }
    }

    @Scheduled(initialDelay = 5 * 60 * 1000, fixedRate = 24 * 60 * 60 * 1000)
    public void pingDatabase() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            log.info(">>> Keep-alive base OK");
        } catch (Exception e) {
            log.warn(">>> Keep-alive base échoué : {}", e.getMessage());
        }
    }
}
