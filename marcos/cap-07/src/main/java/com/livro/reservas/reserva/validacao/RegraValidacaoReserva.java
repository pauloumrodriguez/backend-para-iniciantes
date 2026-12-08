package com.livro.reservas.reserva.validacao;

/** Regra que depende da sala, dos participantes ou das outras reservas. */
public interface RegraValidacaoReserva {

    /** Lança uma exceção de domínio na primeira violação. */
    void validar(DadosValidacaoReserva dados);
}
