package com.livro.reservas.sala.validacao;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.util.Locale;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.livro.reservas.config.ReservasProperties;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;

@Component
@Order(3)
class ValidacaoHorarioFuncionamentoStrategy implements RegraValidacaoPeriodo {

    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final ZoneId fuso;
    private final ReservasProperties.Funcionamento janela;

    ValidacaoHorarioFuncionamentoStrategy(ZoneId fuso,
            ReservasProperties propriedades) {
        this.fuso = fuso;
        this.janela = propriedades.funcionamento();
    }

    @Override
    public void validar(Instant inicio, Instant fim) {           // RN05
        ZonedDateTime de = inicio.atZone(fuso);
        ZonedDateTime ate = fim.atZone(fuso);
        if (!janela.dias().contains(de.getDayOfWeek())) {
            recusar("O dia " + de.toLocalDate() + " ("
                    + de.getDayOfWeek().getDisplayName(TextStyle.FULL, PT_BR)
                    + ") não é dia de funcionamento");
        }
        if (!de.toLocalDate().equals(ate.toLocalDate())) {
            recusar("O intervalo deve começar e terminar no mesmo dia");
        }
        if (de.toLocalTime().isBefore(janela.abertura())) {
            recusar("O intervalo deve começar a partir das "
                    + janela.abertura());
        }
        if (ate.toLocalTime().isAfter(janela.fechamento())) {
            recusar("O intervalo deve terminar até as " + janela.fechamento());
        }
    }

    private void recusar(String motivo) {
        throw new RegraNegocioException(
                Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO,
                motivo + " (" + fuso.getId() + ").");
    }
}
