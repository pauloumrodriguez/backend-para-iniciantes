package com.livro.reservas.sala;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.livro.reservas.comum.LimiteDeEsperaPorTrava;
import com.livro.reservas.comum.PaginaResponse;
import com.livro.reservas.exception.ConflitoException;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RecursoNaoEncontradoException;
import com.livro.reservas.sala.validacao.RegraValidacaoPeriodo;

@Service
public class SalaService {

    private final SalaRepository salas;
    private final ConsultaOcupacaoSala ocupacao;
    private final List<RegraValidacaoPeriodo> regrasDePeriodo;
    private final LimiteDeEsperaPorTrava limiteDeEspera;
    private final ZoneId fuso;

    SalaService(SalaRepository salas, ConsultaOcupacaoSala ocupacao,
            List<RegraValidacaoPeriodo> regrasDePeriodo,
            LimiteDeEsperaPorTrava limiteDeEspera, ZoneId fuso) {
        this.salas = salas;
        this.ocupacao = ocupacao;
        this.regrasDePeriodo = regrasDePeriodo;
        this.limiteDeEspera = limiteDeEspera;
        this.fuso = fuso;
    }

    @Transactional(readOnly = true)
    public PaginaResponse<SalaResponse> listarAtivas(Integer capacidadeMinima,
            Pageable pagina) {
        int minimo = capacidadeMinima == null ? 1 : capacidadeMinima;
        return PaginaResponse.de(
                salas.findByAtivaTrueAndCapacidadeGreaterThanEqual(minimo,
                        pagina),
                this::paraResponse);
    }

    @Transactional(readOnly = true)
    public SalaResponse buscarPorId(Long salaId) {
        return salas.findById(salaId).map(this::paraResponse)
                .orElseThrow(() -> naoEncontrada(salaId));
    }

    @Transactional
    public SalaResponse cadastrar(CriarSalaRequest pedido) {
        if (salas.existsByNome(pedido.nome())) {
            throw nomeEmUso(pedido.nome());
        }
        Sala nova = new Sala(pedido.nome(), pedido.capacidade(),
                pedido.localizacao(), pedido.recursos());
        return paraResponse(salas.save(nova));
    }

    private static ConflitoException nomeEmUso(String nome) {
        return new ConflitoException(Problema.NOME_DE_SALA_JA_CADASTRADO,
                "Já existe uma sala com o nome " + nome + ".");
    }

    @Transactional(readOnly = true)
    public List<SalaResponse> listarDisponiveis(OffsetDateTime inicio,
            OffsetDateTime fim) {
        Instant de = inicio.toInstant();
        Instant ate = fim.toInstant();
        regrasDePeriodo.forEach(regra -> regra.validar(de, ate));
        Set<Long> ocupadas = ocupacao.salasOcupadasEntre(de, ate);
        return salas.findByAtivaTrueOrderByNomeAsc().stream()
                .filter(sala -> !ocupadas.contains(sala.getId()))
                .map(this::paraResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AgendaSalaItemResponse> agenda(Long salaId, LocalDate data) {
        if (!salas.existsById(salaId)) {
            throw naoEncontrada(salaId);
        }
        Instant inicioDia = data.atStartOfDay(fuso).toInstant();
        Instant fimDia = data.plusDays(1).atStartOfDay(fuso).toInstant();
        return ocupacao.periodosOcupados(salaId, inicioDia, fimDia).stream()
                .map(p -> new AgendaSalaItemResponse(
                        p.inicio().atZone(fuso).toOffsetDateTime(),
                        p.fim().atZone(fuso).toOffsetDateTime(),
                        p.titulo()))
                .toList();
    }

    @Transactional
    public SalaResponse atualizar(Long salaId, AtualizarSalaRequest pedido) {
        Sala sala = buscarComBloqueio(salaId);
        int maior = ocupacao.maiorNumeroParticipantesPendentes(salaId);
        if (pedido.capacidade() < maior) {                         // RN14
            throw new ConflitoException(
                    Problema.REDUCAO_DE_CAPACIDADE_RECUSADA,
                    "A sala " + salaId + " tem reserva futura com " + maior
                    + " participantes; a capacidade não pode ser "
                    + pedido.capacidade() + ".");
        }
        if (salas.existsByNomeAndIdNot(pedido.nome(), salaId)) {
            throw nomeEmUso(pedido.nome());
        }
        sala.atualizar(pedido.nome(), pedido.capacidade(),
                pedido.localizacao(), pedido.recursos());
        return paraResponse(sala);
    }

    @Transactional
    public void alterarStatus(Long salaId, AlterarStatusSalaRequest pedido) {
        Sala sala = buscarComBloqueio(salaId);
        if (pedido.ativa()) {
            sala.ativar();                                // sem restrição
            return;
        }
        if (ocupacao.possuiReservasPendentes(salaId)) {            // RN11
            throw new ConflitoException(Problema.SALA_COM_RESERVAS_PENDENTES,
                    "A sala " + salaId + " tem reservas confirmadas"
                    + " que ainda não terminaram.");
        }
        sala.desativar();
    }

    /** Porta única da trava da sala; vale até o fim da transação. */
    @Transactional
    public Sala buscarComBloqueio(Long salaId) {
        limiteDeEspera.aplicar();
        return salas.findByIdWithLock(salaId)
                .orElseThrow(() -> naoEncontrada(salaId));
    }

    private static RecursoNaoEncontradoException naoEncontrada(Long salaId) {
        return new RecursoNaoEncontradoException(
                "Sala " + salaId + " não encontrada.");
    }

    private SalaResponse paraResponse(Sala sala) {
        return new SalaResponse(sala.getId(), sala.getNome(),
                sala.getCapacidade(), sala.getLocalizacao(),
                sala.getRecursos(), sala.isAtiva());
    }
}
