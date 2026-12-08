package com.livro.reservas.exception;

import java.util.Objects;
import java.util.Set;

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

    /** Recusa um problema que não pertence à família da subclasse. */
    protected static Problema daFamilia(Problema problema,
                                        Set<Problema> familia) {
        if (!familia.contains(problema)) {
            throw new IllegalArgumentException(
                    problema + " não pertence a esta família de exceções");
        }
        return problema;
    }
}
