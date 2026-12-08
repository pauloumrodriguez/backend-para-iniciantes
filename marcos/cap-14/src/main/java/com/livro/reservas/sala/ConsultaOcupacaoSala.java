package com.livro.reservas.sala;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * O que o módulo sala precisa saber sobre a ocupação das salas.
 * Declarado aqui, na língua de quem pergunta; implementado em reserva.
 * "Pendente" = confirmada e com fim posterior ao momento atual.
 */
public interface ConsultaOcupacaoSala {

    /** Salas com reserva confirmada que se sobrepõe a [inicio, fim). */
    Set<Long> salasOcupadasEntre(Instant inicio, Instant fim);

    /** Períodos confirmados da sala que tocam [inicio, fim), por início. */
    List<PeriodoOcupado> periodosOcupados(Long salaId, Instant inicio,
                                          Instant fim);

    /** RN11: existe reserva pendente na sala? */
    boolean possuiReservasPendentes(Long salaId);

    /** RN14: maior número de participantes pendente; 0 se não houver. */
    int maiorNumeroParticipantesPendentes(Long salaId);
}
