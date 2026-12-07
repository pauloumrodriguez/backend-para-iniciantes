package com.livro.reservas.sala;

import java.time.Instant;

/** Um horário ocupado, sem dono: tudo o que a agenda pode mostrar. */
public record PeriodoOcupado(Instant inicio, Instant fim, String titulo) {
}
