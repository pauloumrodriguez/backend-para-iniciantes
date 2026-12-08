package com.livro.reservas.reserva;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.reserva.validacao.OrdemDasRegrasDeReserva;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.sala.SalaRepository;
import com.livro.reservas.sala.validacao.OrdemDasRegrasDePeriodo;
import com.livro.reservas.usuario.Usuario;

/** A RN07 de ponta a ponta: o serviço, a regra e o repositório juntos. */
class ConflitoDeHorarioTest {

    /** Quinta-feira, 03/12/2026, 9h em São Paulo. */
    static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");
    static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    static final Usuario MARINA =
            new Usuario(2L, "Marina Souza", "marina@empresa.example");
    static final Usuario RAFAEL =
            new Usuario(4L, "Rafael Teixeira", "rafael@empresa.example");

    ReservaRepository reservas;
    ReservaService servico;

    @BeforeEach
    void montar() {
        reservas = new ReservaRepository();
        SalaRepository salas = new SalaRepository();
        salas.salvar(new Sala(3L, "Sala Cedro", 10, "Bloco B, 2º andar",
                "Projetor, videoconferência"));
        salas.salvar(new Sala(4L, "Sala Jacarandá", 6, "Bloco B, 2º andar",
                null));
        Clock relogio = Clock.fixed(AGORA, ZoneOffset.UTC);
        servico = new ReservaService(reservas, salas,
                OrdemDasRegrasDePeriodo.montar(relogio, SP),
                OrdemDasRegrasDeReserva.montar(reservas, SP));

        // a reserva de Marina: sala 3, segunda-feira 07/12, das 10h às 11h
        servico.criar(new CriarReservaRequest(3L,
                "Alinhamento com a equipe de Paris", segunda("10:00"),
                segunda("11:00"), 6), MARINA);
    }

    @ParameterizedTest(name = "{0} às {1}: livre")
    @CsvSource({
            "09:00, 10:00",                   // encostada antes
            "11:00, 12:00"})                  // encostada depois
    void intervaloEncostadoNaoConflita(String inicio, String fim) {
        assertThatCode(() -> servico.criar(new CriarReservaRequest(3L,
                "Revisão", segunda(inicio), segunda(fim), 4), RAFAEL))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} às {1}: conflito")
    @CsvSource({
            "10:00, 11:00",                   // idêntica
            "10:30, 11:30",                   // sobreposição parcial
            "09:30, 10:01",                   // um minuto basta
            "10:15, 10:45",                   // dentro da outra
            "09:00, 12:00"})                  // contém a outra
    void intervaloSobrepostoConflita(String inicio, String fim) {
        assertThatThrownBy(() -> servico.criar(new CriarReservaRequest(3L,
                "Revisão", segunda(inicio), segunda(fim), 4), RAFAEL))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.CONFLITO_DE_HORARIO);
        assertThat(reservas.listarTodas()).hasSize(1);
    }

    @Test
    void mesmoHorarioEmOutraSalaNaoConflita() {
        assertThatCode(() -> servico.criar(new CriarReservaRequest(4L,
                "Entrevista", segunda("10:00"), segunda("11:00"), 3),
                RAFAEL)).doesNotThrowAnyException();
    }

    /** Horário de parede em São Paulo, na segunda-feira 07/12/2026. */
    static OffsetDateTime segunda(String hora) {
        return LocalDateTime.parse("2026-12-07T" + hora).atZone(SP)
                .toOffsetDateTime();
    }
}
