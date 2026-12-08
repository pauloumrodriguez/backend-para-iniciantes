package com.livro.reservas.sala.validacao;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.livro.reservas.config.ReservasProperties;
import com.livro.reservas.config.ReservasProperties.Funcionamento;
import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;

class ValidacaoHorarioFuncionamentoStrategyTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    private final ValidacaoHorarioFuncionamentoStrategy regra =
            new ValidacaoHorarioFuncionamentoStrategy(SP,
                    new ReservasProperties(SP, new Funcionamento(
                            EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                            LocalTime.of(8, 0), LocalTime.of(20, 0))));

    @ParameterizedTest(name = "{0} a {1}: aceito")
    @CsvSource({
            "2026-12-07T08:00, 2026-12-07T09:00",   // abre às 8h
            "2026-12-07T19:00, 2026-12-07T20:00",   // fecha às 20h
            "2026-12-11T10:17, 2026-12-11T11:03"})  // sexta, minuto livre
    void aceitaDentroDaJanela(LocalDateTime inicio, LocalDateTime fim) {
        assertThatCode(() -> validar(inicio, fim)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} a {1}: {2}")
    @CsvSource({
            "2026-12-07T07:59, 2026-12-07T09:00, antes da abertura",
            "2026-12-07T19:30, 2026-12-07T20:01, depois do fechamento",
            "2026-12-12T10:00, 2026-12-12T11:00, sábado",
            "2026-12-13T10:00, 2026-12-13T11:00, domingo",
            "2026-12-07T21:30, 2026-12-08T00:30, dias diferentes"})
    void recusaForaDaJanela(LocalDateTime inicio, LocalDateTime fim,
            String motivo) {
        assertThatThrownBy(() -> validar(inicio, fim))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO);
    }

    @Test
    void pedidoDeParisQueTerminaDepoisDoFechamentoEmSaoPaulo() {
        // 23h30 em Paris são 19h30 em São Paulo; uma hora depois, 20h30
        Instant inicio = Instant.parse("2026-12-07T22:30:00Z");

        assertThatThrownBy(() -> regra.validar(inicio,
                inicio.plusSeconds(3600)))
                .hasMessageContaining("até as 20:00 (America/Sao_Paulo)")
                .extracting("problema")
                .isEqualTo(Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO);
    }

    /** Horário de parede em São Paulo, convertido em instantes. */
    private void validar(LocalDateTime inicio, LocalDateTime fim) {
        regra.validar(inicio.atZone(SP).toInstant(),
                fim.atZone(SP).toInstant());
    }
}
