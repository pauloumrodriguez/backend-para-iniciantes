package com.livro.reservas.sala.validacao;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;

class ValidacaoHorarioFuncionamentoStrategy implements RegraValidacaoPeriodo {

    private static final Set<DayOfWeek> DIAS_DE_FUNCIONAMENTO =
            EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
    private static final LocalTime ABERTURA = LocalTime.of(8, 0);
    private static final LocalTime FECHAMENTO = LocalTime.of(20, 0);
    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final ZoneId fuso;

    ValidacaoHorarioFuncionamentoStrategy(ZoneId fuso) {
        this.fuso = fuso;
    }

    @Override
    public void validar(Instant inicio, Instant fim) {           // RN05
        ZonedDateTime de = inicio.atZone(fuso);
        ZonedDateTime ate = fim.atZone(fuso);
        if (!DIAS_DE_FUNCIONAMENTO.contains(de.getDayOfWeek())) {
            recusar("O dia " + de.toLocalDate() + " ("
                    + de.getDayOfWeek().getDisplayName(TextStyle.FULL, PT_BR)
                    + ") não é dia de funcionamento");
        }
        if (!de.toLocalDate().equals(ate.toLocalDate())) {
            recusar("O intervalo deve começar e terminar no mesmo dia");
        }
        if (de.toLocalTime().isBefore(ABERTURA)) {
            recusar("O intervalo deve começar a partir das " + ABERTURA);
        }
        if (ate.toLocalTime().isAfter(FECHAMENTO)) {
            recusar("O intervalo deve terminar até as " + FECHAMENTO);
        }
    }

    private void recusar(String motivo) {
        throw new RegraNegocioException(
                Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO,
                motivo + " (" + fuso.getId() + ").");
    }
}
