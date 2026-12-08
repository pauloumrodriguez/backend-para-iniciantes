package com.livro.reservas.reserva;

import java.time.Instant;

import com.livro.reservas.sala.Sala;
import com.livro.reservas.usuario.Usuario;

public class Reserva {

    private final Usuario usuario;       // o dono: nunca muda
    private final Sala sala;             // a sala: nunca muda
    private final String titulo;
    private final int numeroParticipantes;
    private final Instant inicio;
    private final Instant fim;
    private final StatusReserva status;

    public Reserva(Usuario usuario, Sala sala, String titulo,
                   Instant inicio, Instant fim, int numeroParticipantes) {
        this.usuario = usuario;
        this.sala = sala;
        this.titulo = titulo;
        this.inicio = inicio;
        this.fim = fim;
        this.numeroParticipantes = numeroParticipantes;
        this.status = StatusReserva.CONFIRMADA;
    }

    // apenas getters; nenhum setter
    public Usuario getUsuario() { return usuario; }
    public Sala getSala() { return sala; }
    public String getTitulo() { return titulo; }
    public int getNumeroParticipantes() { return numeroParticipantes; }
    public Instant getInicio() { return inicio; }
    public Instant getFim() { return fim; }
    public StatusReserva getStatus() { return status; }
}
