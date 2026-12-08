package com.livro.reservas.exception;

import static com.livro.reservas.exception.Problema.*;

import java.util.EnumSet;
import java.util.Set;

public class ConflitoException extends ExcecaoDominio {

    private static final Set<Problema> FAMILIA = EnumSet.of(
            EMAIL_JA_CADASTRADO, NOME_DE_SALA_JA_CADASTRADO,
            CONFLITO_DE_HORARIO, SALA_COM_RESERVAS_PENDENTES,
            REDUCAO_DE_CAPACIDADE_RECUSADA);

    public ConflitoException(Problema problema, String detalhe) {
        super(daFamilia(problema, FAMILIA), detalhe);
    }
}
