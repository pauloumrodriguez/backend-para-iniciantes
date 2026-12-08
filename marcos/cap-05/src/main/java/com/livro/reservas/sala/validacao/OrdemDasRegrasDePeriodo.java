package com.livro.reservas.sala.validacao;

import java.time.Clock;
import java.time.ZoneId;
import java.util.List;

/** Monta as regras de período na ordem em que devem ser avaliadas. */
public final class OrdemDasRegrasDePeriodo {

    private OrdemDasRegrasDePeriodo() {
    }

    public static List<RegraValidacaoPeriodo> montar(Clock relogio,
            ZoneId fuso) {
        return List.of(
                new ValidacaoDataFuturaStrategy(relogio),         // RN03
                new ValidacaoDuracaoReservaStrategy(),            // RN04
                new ValidacaoHorarioFuncionamentoStrategy(fuso)); // RN05
    }
}
