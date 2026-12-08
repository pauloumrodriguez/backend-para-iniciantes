package com.livro.reservas.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/** Propriedades do token, lidas do prefixo "reservas.jwt". */
@Validated
@ConfigurationProperties(prefix = "reservas.jwt")
public record JwtProperties(
        @NotBlank String segredo,                   // Base64, sem padrão
        @DefaultValue("PT2H") Duration validade) {
}
