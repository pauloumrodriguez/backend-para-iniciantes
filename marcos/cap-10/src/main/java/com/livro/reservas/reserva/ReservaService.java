package com.livro.reservas.reserva;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.livro.reservas.exception.AcessoNegadoException;
import com.livro.reservas.exception.RecursoNaoEncontradoException;
import com.livro.reservas.reserva.validacao.DadosValidacaoReserva;
import com.livro.reservas.reserva.validacao.RegraValidacaoReserva;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.sala.SalaService;
import com.livro.reservas.sala.validacao.RegraValidacaoPeriodo;
import com.livro.reservas.usuario.Solicitante;
import com.livro.reservas.usuario.UsuarioService;

@Service
public class ReservaService {

    private final ReservaRepository reservas;
    private final SalaService salas;
    private final UsuarioService usuarios;
    private final List<RegraValidacaoPeriodo> regrasDePeriodo;
    private final List<RegraValidacaoReserva> regrasDeReserva;
    private final ZoneId fuso;

    ReservaService(ReservaRepository reservas, SalaService salas,
            UsuarioService usuarios,
            List<RegraValidacaoPeriodo> regrasDePeriodo,
            List<RegraValidacaoReserva> regrasDeReserva, ZoneId fuso) {
        this.reservas = reservas;
        this.salas = salas;
        this.usuarios = usuarios;
        this.regrasDePeriodo = regrasDePeriodo;
        this.regrasDeReserva = regrasDeReserva;
        this.fuso = fuso;
    }

    @Transactional
    public ReservaResponse criar(CriarReservaRequest pedido,
            Solicitante solicitante) {
        Instant inicio = pedido.inicio().toInstant();
        Instant fim = pedido.fim().toInstant();
        regrasDePeriodo.forEach(regra -> regra.validar(inicio, fim));
        Sala sala = salas.buscarComBloqueio(pedido.salaId());       // trava
        var dados = new DadosValidacaoReserva(sala, inicio, fim,
                pedido.numeroParticipantes());
        regrasDeReserva.forEach(regra -> regra.validar(dados));
        Reserva nova = new Reserva(usuarios.referencia(solicitante.id()),
                sala, pedido.titulo(), inicio, fim,
                pedido.numeroParticipantes());
        return paraResponse(reservas.save(nova));
    }

    @Transactional(readOnly = true)
    public ReservaResponse buscarPorId(Long reservaId,
            Solicitante solicitante) {
        Reserva reserva = reservas.findById(reservaId)
                .orElseThrow(() -> naoEncontrada(reservaId));
        verificarPropriedade(reserva, solicitante);                  // RN08
        return paraResponse(reserva);
    }

    private static void verificarPropriedade(Reserva reserva,
            Solicitante solicitante) {
        if (!solicitante.ehAdministrador()
                && !reserva.getUsuario().getId().equals(solicitante.id())) {
            throw new AcessoNegadoException("A reserva " + reserva.getId()
                    + " pertence a outro usuário.");
        }
    }

    private static RecursoNaoEncontradoException naoEncontrada(Long id) {
        return new RecursoNaoEncontradoException(
                "Reserva " + id + " não encontrada.");
    }

    private ReservaResponse paraResponse(Reserva r) {
        return new ReservaResponse(r.getId(), r.getSala().getId(),
                r.getSala().getNome(), r.getUsuario().getId(), r.getTitulo(),
                r.getInicio().atZone(fuso).toOffsetDateTime(),
                r.getFim().atZone(fuso).toOffsetDateTime(),
                r.getNumeroParticipantes(), r.getStatus(),
                r.getMotivoCancelamento(),
                r.getCanceladoEm() == null ? null
                        : r.getCanceladoEm().atZone(fuso).toOffsetDateTime());
    }
}
