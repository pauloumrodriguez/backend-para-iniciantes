package com.livro.reservas.sala.validacao;

import java.time.Instant;

/** Regra que depende só do intervalo (e do relógio): RN03 a RN05. */
public interface RegraValidacaoPeriodo {

    /** Lança uma exceção de domínio na primeira violação. */
    void validar(Instant inicio, Instant fim);
}
