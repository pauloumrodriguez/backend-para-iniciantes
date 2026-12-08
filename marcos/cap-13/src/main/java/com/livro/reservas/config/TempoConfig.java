package com.livro.reservas.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class TempoConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    ZoneId fusoInstitucional(ReservasProperties propriedades) {
        return propriedades.fusoHorario();
    }
}
