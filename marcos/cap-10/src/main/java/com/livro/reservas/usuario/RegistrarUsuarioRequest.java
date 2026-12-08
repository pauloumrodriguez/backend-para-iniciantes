package com.livro.reservas.usuario;

import com.livro.reservas.comum.MaximoBytes;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistrarUsuarioRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 15, max = 64) @MaximoBytes(72) String senha) {
}
