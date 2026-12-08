package com.livro.reservas.exception;

/** Um valor para cada motivo de recusa que o sistema conhece. */
public enum Problema {

    RECURSO_NAO_ENCONTRADO(null),
    PERIODO_INCONSISTENTE("RN03"),
    DURACAO_FORA_DOS_LIMITES("RN04");

    private final String regra;          // null quando não há regra

    Problema(String regra) { this.regra = regra; }

    public String regra() { return regra; }
}
