package com.livro.reservas.exception;

/** Um valor para cada motivo de recusa que o sistema conhece. */
public enum Problema {

    RECURSO_NAO_ENCONTRADO(null),
    CONFLITO_DE_HORARIO("RN07"),
    PERIODO_INCONSISTENTE("RN03"),
    DURACAO_FORA_DOS_LIMITES("RN04"),
    FORA_DO_HORARIO_DE_FUNCIONAMENTO("RN05"),
    SALA_INATIVA("RN06"),
    CAPACIDADE_EXCEDIDA("RN13");

    private final String regra;          // null quando não há regra

    Problema(String regra) { this.regra = regra; }

    public String regra() { return regra; }
}
