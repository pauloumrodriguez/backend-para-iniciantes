package com.livro.reservas.reserva.validacao;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.reserva.ReservaRepository;
import com.livro.reservas.sala.Sala;

@ExtendWith(MockitoExtension.class)
class ValidacaoConflitoHorarioStrategyTest {

    private static final Instant INICIO = Instant.parse("2026-12-07T13:30:00Z");
    private static final Instant FIM = Instant.parse("2026-12-07T14:30:00Z");

    @Mock
    ReservaRepository reservas;

    @Test
    void conflitoVira409ComOIntervaloNoFusoInstitucional() {
        Sala cedro = RegrasDeReservaTest.sala(3L, 10);
        when(reservas.existeConflito(3L, INICIO, FIM)).thenReturn(true);
        var regra = new ValidacaoConflitoHorarioStrategy(reservas,
                ZoneId.of("America/Sao_Paulo"));

        assertThatThrownBy(() -> regra.validar(
                new DadosValidacaoReserva(cedro, INICIO, FIM, 4)))
                .hasMessageContaining("2026-12-07T10:30-03:00 a"
                        + " 2026-12-07T11:30-03:00")
                .extracting("problema")
                .isEqualTo(Problema.CONFLITO_DE_HORARIO);
    }
}
