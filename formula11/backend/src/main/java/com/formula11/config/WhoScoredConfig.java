package com.formula11.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.formula11.adapter.whoscored.WhoScoredArchivoAdapter;
import com.formula11.adapter.whoscored.WhoScoredPlaywrightAdapter;
import com.formula11.adapter.whoscored.WhoScoredPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WhoScoredConfig {
    static final String MODO_ARCHIVOS = "archivos";

    @Bean
    public WhoScoredPort whoScoredPort(WhoScoredProperties properties, ObjectMapper objectMapper) {
        if (MODO_ARCHIVOS.equalsIgnoreCase(properties.getModo())) {
            return new WhoScoredArchivoAdapter(properties, objectMapper);
        }
        return new WhoScoredPlaywrightAdapter(properties, objectMapper);
    }
}
