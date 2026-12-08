package com.livro.reservas.exception;

import java.util.Objects;

/** Base das recusas do domínio: diz qual problema ocorreu e por quê. */
public abstract class ExcecaoDominio extends RuntimeException {

    private final Problema problema;

    protected ExcecaoDominio(Problema problema, String detalhe) {
        super(detalhe);
        this.problema = Objects.requireNonNull(problema);
    }

    public Problema getProblema() {
        return problema;
    }

    public String getRegra() {
        return problema.regra();
    }
}
