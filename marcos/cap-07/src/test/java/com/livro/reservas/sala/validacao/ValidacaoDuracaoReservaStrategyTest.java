package com.livro.reservas.sala.validacao;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;

class ValidacaoDuracaoReservaStrategyTest {

    private static final Instant INICIO = Instant.parse("2026-12-07T13:00:00Z");

    private final ValidacaoDuracaoReservaStrategy regra =
            new ValidacaoDuracaoReservaStrategy();

    @ParameterizedTest(name = "{0} é aceita")
    @ValueSource(strings = {"PT30M", "PT1H", "PT4H"})
    void aceitaDuracoesDentroDosLimites(Duration duracao) {
        assertThatCode(() -> regra.validar(INICIO, INICIO.plus(duracao)))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} é recusada")
    @ValueSource(strings = {"PT29M59S", "PT4H0M1S", "PT4H1M"})
    void recusaDuracoesForaDosLimites(Duration duracao) {
        assertThatThrownBy(() -> regra.validar(INICIO, INICIO.plus(duracao)))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.DURACAO_FORA_DOS_LIMITES);
    }
}
