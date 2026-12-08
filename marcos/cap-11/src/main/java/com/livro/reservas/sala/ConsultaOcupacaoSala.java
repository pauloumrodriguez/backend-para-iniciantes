package com.livro.reservas.sala;

/**
 * O que o módulo sala precisa saber sobre a ocupação das salas.
 * Declarado aqui, na língua de quem pergunta; implementado em reserva.
 * "Pendente" = confirmada e com fim posterior ao momento atual.
 */
public interface ConsultaOcupacaoSala {

    /** RN11: existe reserva pendente na sala? */
    boolean possuiReservasPendentes(Long salaId);

    /** RN14: maior número de participantes pendente; 0 se não houver. */
    int maiorNumeroParticipantesPendentes(Long salaId);
}
