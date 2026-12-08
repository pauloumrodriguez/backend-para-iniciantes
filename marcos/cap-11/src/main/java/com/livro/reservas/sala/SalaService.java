package com.livro.reservas.sala;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.livro.reservas.comum.LimiteDeEsperaPorTrava;
import com.livro.reservas.comum.PaginaResponse;
import com.livro.reservas.exception.ConflitoException;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RecursoNaoEncontradoException;

@Service
public class SalaService {

    private final SalaRepository salas;
    private final ConsultaOcupacaoSala ocupacao;
    private final LimiteDeEsperaPorTrava limiteDeEspera;

    SalaService(SalaRepository salas, ConsultaOcupacaoSala ocupacao,
            LimiteDeEsperaPorTrava limiteDeEspera) {
        this.salas = salas;
        this.ocupacao = ocupacao;
        this.limiteDeEspera = limiteDeEspera;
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
