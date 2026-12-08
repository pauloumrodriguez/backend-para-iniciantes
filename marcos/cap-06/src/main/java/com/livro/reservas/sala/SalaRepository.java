package com.livro.reservas.sala;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Repository;

/** As salas que existem. Provisório: guarda tudo na memória. */
@Repository
public class SalaRepository {

    private final Map<Long, Sala> salas = new HashMap<>();

    public Sala salvar(Sala sala) {
        salas.put(sala.getId(), sala);
        return sala;
    }

    public Optional<Sala> buscarPorId(Long id) {
        return Optional.ofNullable(salas.get(id));
    }
}
