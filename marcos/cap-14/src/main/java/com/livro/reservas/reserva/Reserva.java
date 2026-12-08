package com.livro.reservas.reserva;

import java.time.Instant;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import com.livro.reservas.sala.Sala;
import com.livro.reservas.usuario.Usuario;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "reservas")
@EntityListeners(AuditingEntityListener.class)
public class Reserva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)  // BIGSERIAL
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", updatable = false)  // dono fixo
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sala_id", updatable = false)     // RN09
    private Sala sala;

    private String titulo;
    private int numeroParticipantes;     // coluna numero_participantes
    private Instant inicio;              // TIMESTAMPTZ
    private Instant fim;

    @Enumerated(EnumType.STRING)
    private StatusReserva status;        // 'CONFIRMADA' | 'CANCELADA'

    private String motivoCancelamento;
    private Instant canceladoEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelado_por_id")
    private Usuario canceladoPor;

    @CreatedDate
    private Instant criadoEm;

    @LastModifiedDate
    private Instant atualizadoEm;

    protected Reserva() { }              // exigido pela JPA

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

    public void reagendar(String titulo, Instant inicio, Instant fim,
                          int numeroParticipantes) {
        this.titulo = titulo;
        this.inicio = inicio;
        this.fim = fim;
        this.numeroParticipantes = numeroParticipantes;
    }

    // Espelha ck_reservas_cancelamento_coerente: tudo junto.
    public void cancelar(String motivo, Usuario autor, Instant instante) {
        this.status = StatusReserva.CANCELADA;
        this.motivoCancelamento = motivo;
        this.canceladoPor = autor;
        this.canceladoEm = instante;
    }

    // apenas getters; nenhum setter
    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public Sala getSala() { return sala; }
    public String getTitulo() { return titulo; }
    public int getNumeroParticipantes() { return numeroParticipantes; }
    public Instant getInicio() { return inicio; }
    public Instant getFim() { return fim; }
    public StatusReserva getStatus() { return status; }
    public String getMotivoCancelamento() { return motivoCancelamento; }
    public Instant getCanceladoEm() { return canceladoEm; }
}
