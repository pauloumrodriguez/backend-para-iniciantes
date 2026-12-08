package com.livro.reservas.reserva;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.livro.reservas.comum.LimiteDeEsperaPorTrava;
import com.livro.reservas.comum.PaginaResponse;
import com.livro.reservas.exception.AcessoNegadoException;
import com.livro.reservas.exception.ConflitoException;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RecursoNaoEncontradoException;
import com.livro.reservas.exception.RegraNegocioException;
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
    private final LimiteDeEsperaPorTrava limiteDeEspera;
    private final Clock relogio;
    private final ZoneId fuso;

    ReservaService(ReservaRepository reservas, SalaService salas,
            UsuarioService usuarios,
            List<RegraValidacaoPeriodo> regrasDePeriodo,
            List<RegraValidacaoReserva> regrasDeReserva,
            LimiteDeEsperaPorTrava limiteDeEspera, Clock relogio,
            ZoneId fuso) {
        this.reservas = reservas;
        this.salas = salas;
        this.usuarios = usuarios;
        this.regrasDePeriodo = regrasDePeriodo;
        this.regrasDeReserva = regrasDeReserva;
        this.limiteDeEspera = limiteDeEspera;
        this.relogio = relogio;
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
                pedido.numeroParticipantes(), null);
        regrasDeReserva.forEach(regra -> regra.validar(dados));
        Reserva nova = new Reserva(usuarios.referencia(solicitante.id()),
                sala, pedido.titulo(), inicio, fim,
                pedido.numeroParticipantes());
        return paraResponse(reservas.save(nova));
    }

    @Transactional(readOnly = true)
    public PaginaResponse<ReservaResponse> listarMinhas(Solicitante solicitante,
            Pageable pagina) {
        return PaginaResponse.de(
                reservas.findByUsuarioId(solicitante.id(), pagina),
                this::paraResponse);
    }

    @Transactional(readOnly = true)
    public ReservaResponse buscarPorId(Long reservaId,
            Solicitante solicitante) {
        Reserva reserva = reservas.findById(reservaId)
                .orElseThrow(() -> naoEncontrada(reservaId));
        verificarPropriedade(reserva, solicitante);                  // RN08
        return paraResponse(reserva);
    }

    @Transactional(readOnly = true)
    public PaginaResponse<ReservaResponse> listarTodas(Long salaId,
            LocalDate data, StatusReserva status, Pageable pagina) {
        Instant inicioDia = data == null ? null
                : data.atStartOfDay(fuso).toInstant();
        Instant fimDia = data == null ? null
                : data.plusDays(1).atStartOfDay(fuso).toInstant();
        Specification<Reserva> filtros = Specification.allOf(
                FiltrosReserva.daSala(salaId),
                FiltrosReserva.comStatus(status),
                FiltrosReserva.entre(inicioDia, fimDia));
        return PaginaResponse.de(reservas.findAll(filtros, pagina),
                this::paraResponse);
    }

    @Transactional
    public ReservaResponse reagendar(Long reservaId,
            AtualizarReservaRequest pedido, Solicitante solicitante) {
        Reserva reserva = buscarComBloqueio(reservaId);         // 1ª trava
        verificarPropriedade(reserva, solicitante);                  // RN08
        Instant agora = Instant.now(relogio);
        verificarNaoCancelada(reserva);                              // RN09
        verificarNaoEncerrada(reserva, agora);
        if (!reserva.getInicio().isAfter(agora)) {
            throw new RegraNegocioException(Problema.RESERVA_EM_ANDAMENTO,
                    "A reserva " + reservaId + " já começou e não pode ser"
                    + " reagendada; ela ainda pode ser cancelada.");
        }
        Instant inicio = pedido.inicio().toInstant();
        Instant fim = pedido.fim().toInstant();
        regrasDePeriodo.forEach(regra -> regra.validar(inicio, fim));
        Sala sala = salas.buscarComBloqueio(
                reserva.getSala().getId());                     // 2ª trava
        var dados = new DadosValidacaoReserva(sala, inicio, fim,
                pedido.numeroParticipantes(), reservaId);
        regrasDeReserva.forEach(regra -> regra.validar(dados));
        reserva.reagendar(pedido.titulo(), inicio, fim,
                pedido.numeroParticipantes());
        return paraResponse(reserva);
    }

    @Transactional
    public void cancelar(Long reservaId, CancelarReservaRequest pedido,
            Solicitante solicitante) {
        Reserva reserva = buscarComBloqueio(reservaId);    // única trava
        verificarPropriedade(reserva, solicitante);                  // RN08
        Instant agora = Instant.now(relogio);
        verificarNaoCancelada(reserva);                              // RN09
        verificarNaoEncerrada(reserva, agora);
        reserva.cancelar(pedido.motivo(),
                usuarios.referencia(solicitante.id()), agora);       // RN10
    }

    private Reserva buscarComBloqueio(Long reservaId) {
        limiteDeEspera.aplicar();
        return reservas.findByIdWithLock(reservaId)
                .orElseThrow(() -> naoEncontrada(reservaId));
    }

    private static void verificarPropriedade(Reserva reserva,
            Solicitante solicitante) {
        if (!solicitante.ehAdministrador()
                && !reserva.getUsuario().getId().equals(solicitante.id())) {
            throw new AcessoNegadoException("A reserva " + reserva.getId()
                    + " pertence a outro usuário.");
        }
    }

    private static void verificarNaoCancelada(Reserva reserva) {
        if (reserva.getStatus() == StatusReserva.CANCELADA) {
            throw new ConflitoException(Problema.RESERVA_JA_CANCELADA,
                    "A reserva " + reserva.getId() + " já foi cancelada.");
        }
    }

    private static void verificarNaoEncerrada(Reserva reserva, Instant agora) {
        if (!reserva.getFim().isAfter(agora)) {
            throw new RegraNegocioException(Problema.RESERVA_ENCERRADA,
                    "A reserva " + reserva.getId() + " já terminou.");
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
