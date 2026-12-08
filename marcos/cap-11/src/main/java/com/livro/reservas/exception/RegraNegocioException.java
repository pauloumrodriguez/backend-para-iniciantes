package com.livro.reservas.exception;

import static com.livro.reservas.exception.Problema.*;

import java.util.EnumSet;
import java.util.Set;

public class RegraNegocioException extends ExcecaoDominio {

    private static final Set<Problema> FAMILIA = EnumSet.of(
            PERIODO_INCONSISTENTE, DURACAO_FORA_DOS_LIMITES,
            FORA_DO_HORARIO_DE_FUNCIONAMENTO, SALA_INATIVA,
            CAPACIDADE_EXCEDIDA);

    public RegraNegocioException(Problema problema, String detalhe) {
        super(daFamilia(problema, FAMILIA), detalhe);
    }
}
