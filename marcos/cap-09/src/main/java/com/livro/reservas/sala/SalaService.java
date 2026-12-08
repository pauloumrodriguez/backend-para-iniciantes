package com.livro.reservas.sala;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.livro.reservas.comum.LimiteDeEsperaPorTrava;
import com.livro.reservas.exception.RecursoNaoEncontradoException;

@Service
public class SalaService {

    private final SalaRepository salas;
    private final LimiteDeEsperaPorTrava limiteDeEspera;

    SalaService(SalaRepository salas, LimiteDeEsperaPorTrava limiteDeEspera) {
        this.salas = salas;
        this.limiteDeEspera = limiteDeEspera;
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
}
