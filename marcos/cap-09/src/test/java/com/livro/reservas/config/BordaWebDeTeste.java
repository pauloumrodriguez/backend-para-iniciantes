package com.livro.reservas.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

import com.livro.reservas.testes.RelogioDeTeste;

/**
 * Porta pública para as configurações de visibilidade de pacote:
 * mora em com.livro.reservas.config, por isso as enxerga.
 */
@TestConfiguration(proxyBeanMethods = false)
@EnableConfigurationProperties(ReservasProperties.class)
@Import({ JacksonConfig.class, TempoConfig.class, RelogioDeTeste.class })
public class BordaWebDeTeste {
}
