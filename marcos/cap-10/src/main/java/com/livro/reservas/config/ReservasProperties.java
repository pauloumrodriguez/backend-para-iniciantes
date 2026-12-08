package com.livro.reservas.config;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Propriedades do sistema, lidas do prefixo "reservas". */
@ConfigurationProperties(prefix = "reservas")
public record ReservasProperties(
        @DefaultValue("America/Sao_Paulo") ZoneId fusoHorario,
        @DefaultValue Funcionamento funcionamento) {

    /** Janela da RN05, lida no fuso institucional. */
    public record Funcionamento(
            @DefaultValue({"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY",
                           "FRIDAY"}) Set<DayOfWeek> dias,
            @DefaultValue("08:00") LocalTime abertura,
            @DefaultValue("20:00") LocalTime fechamento) {

        public Funcionamento {
            if (!abertura.isBefore(fechamento)) {
                throw new IllegalArgumentException(
                        "a abertura deve ser anterior ao fechamento");
            }
        }
    }
}
