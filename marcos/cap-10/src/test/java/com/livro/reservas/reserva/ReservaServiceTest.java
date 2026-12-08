package com.livro.reservas.reserva;

import static com.livro.reservas.usuario.PapelUsuario.ROLE_USER;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;
import com.livro.reservas.reserva.validacao.RegraValidacaoReserva;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.sala.SalaService;
import com.livro.reservas.sala.validacao.RegraValidacaoPeriodo;
import com.livro.reservas.usuario.Solicitante;
import com.livro.reservas.usuario.Usuario;
import com.livro.reservas.usuario.UsuarioService;

@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {

    static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    static final Solicitante MARINA = new Solicitante(2L, ROLE_USER);

    @Mock ReservaRepository reservas;
    @Mock SalaService salas;
    @Mock UsuarioService usuarios;
    @Mock RegraValidacaoPeriodo regraDePeriodo;
    @Mock RegraValidacaoReserva regraDeReserva;

    ReservaService servico;

    @BeforeEach
    void montar() {
        servico = new ReservaService(reservas, salas, usuarios,
                List.of(regraDePeriodo), List.of(regraDeReserva), SP);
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

    static CriarReservaRequest pedido(String inicio) {
        OffsetDateTime i = LocalDateTime.parse(inicio).atZone(SP)
                .toOffsetDateTime();
        return new CriarReservaRequest(3L, "Revisão", i, i.plusHours(1), 4);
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
}
