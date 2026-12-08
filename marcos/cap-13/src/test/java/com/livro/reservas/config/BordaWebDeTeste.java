package com.livro.reservas.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

import com.livro.reservas.security.JwtService;
import com.livro.reservas.security.ProblemDetailAccessDeniedHandler;
import com.livro.reservas.security.ProblemDetailAuthenticationEntryPoint;
import com.livro.reservas.testes.RelogioDeTeste;

/**
 * Porta pública para as configurações de visibilidade de pacote:
 * mora em com.livro.reservas.config, por isso as enxerga.
 */
@TestConfiguration(proxyBeanMethods = false)
@EnableConfigurationProperties(ReservasProperties.class)
@Import({ SecurityConfig.class, JacksonConfig.class, TempoConfig.class,
        RelogioDeTeste.class, JwtService.class,
        ProblemDetailAuthenticationEntryPoint.class,
        ProblemDetailAccessDeniedHandler.class })
public class BordaWebDeTeste {
}
