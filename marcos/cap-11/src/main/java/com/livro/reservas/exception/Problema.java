package com.livro.reservas.exception;

/** Um valor por tipo de problema de domínio do catálogo.
 *  Não conhece HTTP: status, type e title são atribuídos na borda. */
public enum Problema {
    RECURSO_NAO_ENCONTRADO(null),                     // 404
    RESERVA_DE_OUTRO_USUARIO("RN08"),                 // 403
    EMAIL_JA_CADASTRADO("RN01"),                      // 409
    NOME_DE_SALA_JA_CADASTRADO(null),
    CONFLITO_DE_HORARIO("RN07"),
    SALA_COM_RESERVAS_PENDENTES("RN11"),
    REDUCAO_DE_CAPACIDADE_RECUSADA("RN14"),
    PERIODO_INCONSISTENTE("RN03"),                    // 422
    DURACAO_FORA_DOS_LIMITES("RN04"),
    FORA_DO_HORARIO_DE_FUNCIONAMENTO("RN05"),
    SALA_INATIVA("RN06"),
    CAPACIDADE_EXCEDIDA("RN13");

    private final String regra;          // null quando não há regra

    Problema(String regra) { this.regra = regra; }

    public String regra() { return regra; }
}
