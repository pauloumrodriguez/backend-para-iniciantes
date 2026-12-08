package com.livro.reservas.sala.validacao;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;

class ValidacaoDataFuturaStrategyTest {

    /** Quinta-feira, 03/12/2026, 9h em São Paulo. */
    private static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");

    private final ValidacaoDataFuturaStrategy regra =
            new ValidacaoDataFuturaStrategy(Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void aceitaInicioUmSegundoDepoisDeAgora() {
        Instant inicio = AGORA.plusSeconds(1);
        assertThatCode(() -> regra.validar(inicio, inicio.plusSeconds(3600)))
                .doesNotThrowAnyException();
    }

    @Test
    void recusaInicioExatamenteAgora() {
        assertThatThrownBy(() -> regra.validar(AGORA, AGORA.plusSeconds(3600)))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.PERIODO_INCONSISTENTE);
    }

    @Test
    void recusaFimIgualAoInicio() {
        Instant inicio = AGORA.plusSeconds(86_400);
        assertThatThrownBy(() -> regra.validar(inicio, inicio))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.PERIODO_INCONSISTENTE);
    }
}
