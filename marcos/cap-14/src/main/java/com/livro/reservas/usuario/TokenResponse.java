package com.livro.reservas.usuario;

import java.time.OffsetDateTime;

public record TokenResponse(String token, String tipo,
                            OffsetDateTime expiraEm) {
}
