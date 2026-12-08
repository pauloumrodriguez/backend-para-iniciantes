package com.livro.reservas.testes;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** "Agora" dos testes: quinta-feira, 03/12/2026, 9h em São Paulo. */
@TestConfiguration(proxyBeanMethods = false)
public class RelogioDeTeste {

    public static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");

    @Bean
    @Primary
    Clock relogioFixo() {
        return Clock.fixed(AGORA, ZoneOffset.UTC);
    }
}
