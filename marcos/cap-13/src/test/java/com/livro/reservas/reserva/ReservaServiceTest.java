package com.livro.reservas.reserva;

import static com.livro.reservas.usuario.PapelUsuario.ROLE_USER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.livro.reservas.comum.LimiteDeEsperaPorTrava;
import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;
import com.livro.reservas.reserva.validacao.DadosValidacaoReserva;
import com.livro.reservas.reserva.validacao.RegraValidacaoReserva;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.sala.SalaService;
import com.livro.reservas.sala.validacao.RegraValidacaoPeriodo;
import com.livro.reservas.usuario.Solicitante;
import com.livro.reservas.usuario.Usuario;
import com.livro.reservas.usuario.UsuarioService;

@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {

    static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");
    static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    static final Solicitante MARINA = new Solicitante(2L, ROLE_USER);
    static final Solicitante RAFAEL = new Solicitante(4L, ROLE_USER);

    @Mock ReservaRepository reservas;
    @Mock SalaService salas;
    @Mock UsuarioService usuarios;
    @Mock RegraValidacaoPeriodo regraDePeriodo;
    @Mock RegraValidacaoReserva regraDeReserva;
    @Mock LimiteDeEsperaPorTrava limiteDeEspera;

    ReservaService servico;

    @BeforeEach
    void montar() {
        servico = new ReservaService(reservas, salas, usuarios,
                List.of(regraDePeriodo), List.of(regraDeReserva),
                limiteDeEspera, Clock.fixed(AGORA, ZoneOffset.UTC), SP);
    }

    @Test
    void regraDePeriodoVioladaNaoTravaASala() {
        doThrow(new RegraNegocioException(
                Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO, "sábado"))
                .when(regraDePeriodo).validar(any(), any());

        assertThatThrownBy(() -> servico.criar(pedido("2026-12-12T10:00"),
                MARINA)).isInstanceOf(RegraNegocioException.class);

        verifyNoInteractions(salas, regraDeReserva, reservas);
    }

    @Test
    void criarTravaASalaDepoisDoPeriodoEAntesDasRegrasDeReserva() {
        when(salas.buscarComBloqueio(3L)).thenReturn(sala(3L));
        when(usuarios.referencia(2L)).thenReturn(usuario(2L));
        when(reservas.save(any())).thenAnswer(i -> i.getArgument(0));

        servico.criar(pedido("2026-12-08T14:00"), MARINA);

        InOrder ordem = inOrder(regraDePeriodo, salas, regraDeReserva,
                reservas);
        ordem.verify(regraDePeriodo).validar(any(), any());
        ordem.verify(salas).buscarComBloqueio(3L);
        ordem.verify(regraDeReserva).validar(any());
        ordem.verify(reservas).save(any());
    }

    @Test
    void reagendarTravaAReservaAntesDaSalaEExcluiAPropria() {
        Reserva r42 = reserva(42L, 2L, "2026-12-07T10:00", "2026-12-07T11:00");
        when(reservas.findByIdWithLock(42L)).thenReturn(Optional.of(r42));
        when(salas.buscarComBloqueio(3L)).thenReturn(r42.getSala());

        servico.reagendar(42L, novoHorario("2026-12-07T10:30"), MARINA);

        InOrder ordem = inOrder(limiteDeEspera, reservas, salas);
        ordem.verify(limiteDeEspera).aplicar();
        ordem.verify(reservas).findByIdWithLock(42L);
        ordem.verify(salas).buscarComBloqueio(3L);
        var dados = ArgumentCaptor.forClass(DadosValidacaoReserva.class);
        verify(regraDeReserva).validar(dados.capture());
        assertThat(dados.getValue().idReservaEmEdicao()).isEqualTo(42L);
    }

    @Test
    void propriedadeAntesDoEstado() {
        Reserva r42 = reserva(42L, 2L, "2026-12-07T10:00", "2026-12-07T11:00");
        r42.cancelar("Mudança de planos", r42.getUsuario(), AGORA);
        when(reservas.findByIdWithLock(42L)).thenReturn(Optional.of(r42));

        assertThatThrownBy(() -> servico.reagendar(42L,
                novoHorario("2026-12-07T10:30"), RAFAEL))
                .extracting("problema")
                .isEqualTo(Problema.RESERVA_DE_OUTRO_USUARIO);
    }

    @Test
    void statusAntesDoTempo() {
        Reserva r57 = reserva(57L, 4L, "2026-12-02T14:00", "2026-12-02T15:00");
        r57.cancelar("Fornecedor remarcou", r57.getUsuario(),
                Instant.parse("2026-12-01T13:00:00Z"));
        when(reservas.findByIdWithLock(57L)).thenReturn(Optional.of(r57));

        assertThatThrownBy(() -> servico.cancelar(57L,
                new CancelarReservaRequest("De novo"), RAFAEL))
                .extracting("problema")
                .isEqualTo(Problema.RESERVA_JA_CANCELADA);
    }

    @Test
    void emAndamentoNaoReagendaENemChegaASala() {
        Reserva r40 = reserva(40L, 4L, "2026-12-03T08:30", "2026-12-03T10:00");
        when(reservas.findByIdWithLock(40L)).thenReturn(Optional.of(r40));

        assertThatThrownBy(() -> servico.reagendar(40L,
                novoHorario("2026-12-08T10:00"), RAFAEL))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.RESERVA_EM_ANDAMENTO);
        verify(salas, never()).buscarComBloqueio(any());
    }

    @Test
    void emAndamentoPodeSerCanceladaComOInstanteDoRelogio() {
        Reserva r40 = reserva(40L, 4L, "2026-12-03T08:30", "2026-12-03T10:00");
        when(reservas.findByIdWithLock(40L)).thenReturn(Optional.of(r40));

        servico.cancelar(40L,
                new CancelarReservaRequest("Reunião terminou mais cedo"),
                RAFAEL);

        assertThat(r40.getStatus()).isEqualTo(StatusReserva.CANCELADA);
        assertThat(r40.getCanceladoEm()).isEqualTo(AGORA);
        verifyNoInteractions(salas);
    }

    static CriarReservaRequest pedido(String inicio) {
        OffsetDateTime i = LocalDateTime.parse(inicio).atZone(SP)
                .toOffsetDateTime();
        return new CriarReservaRequest(3L, "Revisão", i, i.plusHours(1), 4);
    }

    static AtualizarReservaRequest novoHorario(String inicio) {
        OffsetDateTime i = LocalDateTime.parse(inicio).atZone(SP)
                .toOffsetDateTime();
        return new AtualizarReservaRequest("Revisão", i, i.plusHours(1), 4);
    }

    static Sala sala(Long id) {
        Sala sala = new Sala("Sala Cedro", 10, "Bloco A", null);
        ReflectionTestUtils.setField(sala, "id", id);
        return sala;
    }

    static Usuario usuario(Long id) {
        Usuario u = new Usuario("Dono", "dono@empresa.example", "hash");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    static Reserva reserva(Long id, Long dono, String inicio, String fim) {
        Reserva r = new Reserva(usuario(dono), sala(3L), "Reunião",
                LocalDateTime.parse(inicio).atZone(SP).toInstant(),
                LocalDateTime.parse(fim).atZone(SP).toInstant(), 4);
        ReflectionTestUtils.setField(r, "id", id);
        return r;
    }
}
