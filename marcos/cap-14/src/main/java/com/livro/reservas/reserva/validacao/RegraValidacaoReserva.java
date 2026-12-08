package com.livro.reservas.reserva.validacao;

/** Regra que depende da sala travada, dos participantes ou do banco. */
public interface RegraValidacaoReserva {

    /** Lança uma exceção de domínio na primeira violação. */
    void validar(DadosValidacaoReserva dados);
}
