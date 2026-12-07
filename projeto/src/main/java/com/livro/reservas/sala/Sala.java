package com.livro.reservas.sala;

import java.time.Instant;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "salas")
@EntityListeners(AuditingEntityListener.class)
public class Sala {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nome;
    private int capacidade;
    private String localizacao;
    private String recursos;
    private boolean ativa;
    @CreatedDate
    private Instant criadoEm;
    @LastModifiedDate
    private Instant atualizadoEm;

    protected Sala() {
    }

    public Sala(String nome, int capacidade, String localizacao,
            String recursos) {
        this.nome = nome;
        this.capacidade = capacidade;
        this.localizacao = localizacao;
        this.recursos = recursos;
        this.ativa = true;
    }

    public void atualizar(String nome, int capacidade, String localizacao,
            String recursos) {
        this.nome = nome;
        this.capacidade = capacidade;
        this.localizacao = localizacao;
        this.recursos = recursos;
    }

    public void ativar() { this.ativa = true; }
    public void desativar() { this.ativa = false; }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public int getCapacidade() { return capacidade; }
    public String getLocalizacao() { return localizacao; }
    public String getRecursos() { return recursos; }
    public boolean isAtiva() { return ativa; }
}
