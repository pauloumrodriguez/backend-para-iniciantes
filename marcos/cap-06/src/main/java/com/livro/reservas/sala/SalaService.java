package com.livro.reservas.sala;

import org.springframework.stereotype.Service;

import com.livro.reservas.exception.RecursoNaoEncontradoException;

@Service
public class SalaService {

    private final SalaRepository salas;

    SalaService(SalaRepository salas) {
        this.salas = salas;
    }

    /** A sala pedida, para quem está fora do módulo; falha se não existe. */
    public Sala buscar(Long salaId) {
        return salas.buscarPorId(salaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Sala " + salaId + " não encontrada."));
    }
}
