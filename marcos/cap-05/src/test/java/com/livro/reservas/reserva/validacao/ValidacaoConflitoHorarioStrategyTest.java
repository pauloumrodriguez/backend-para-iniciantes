package com.livro.reservas.reserva.validacao;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.reserva.Reserva;
import com.livro.reservas.reserva.ReservaRepository;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.usuario.Usuario;

class ValidacaoConflitoHorarioStrategyTest {

    private static final Instant INICIO = Instant.parse("2026-12-07T13:30:00Z");
    private static final Instant FIM = Instant.parse("2026-12-07T14:30:00Z");

    private final ReservaRepository reservas = new ReservaRepository();
    private final ValidacaoConflitoHorarioStrategy regra =
            new ValidacaoConflitoHorarioStrategy(reservas,
                    ZoneId.of("America/Sao_Paulo"));
    private final Sala cedro = RegrasDeReservaTest.sala(3L, 10);

    @Test
    void salaSemReservasNaoTemConflito() {
        assertThatCode(() -> regra.validar(
                new DadosValidacaoReserva(cedro, INICIO, FIM, 4)))
                .doesNotThrowAnyException();
    }

    @Test
    void conflitoCitaOIntervaloNoFusoInstitucional() {
        Usuario marina =
                new Usuario(2L, "Marina Souza", "marina@empresa.example");
        reservas.salvar(new Reserva(marina, cedro,
                "Alinhamento com a equipe de Paris",
                Instant.parse("2026-12-07T13:00:00Z"),
                Instant.parse("2026-12-07T14:00:00Z"), 6));

        assertThatThrownBy(() -> regra.validar(
                new DadosValidacaoReserva(cedro, INICIO, FIM, 4)))
                .hasMessageContaining("2026-12-07T10:30-03:00 a"
                        + " 2026-12-07T11:30-03:00")
                .extracting("problema")
                .isEqualTo(Problema.CONFLITO_DE_HORARIO);
    }
}
