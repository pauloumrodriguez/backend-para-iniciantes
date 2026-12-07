package com.livro.reservas.usuario;

// Pergunta de usuario sobre reservas. Implementado em reserva.
public interface ConsultaReservasUsuario {

    // RN15: o usuário é dono de alguma reserva pendente?
    boolean possuiReservasPendentes(Long usuarioId);
}
