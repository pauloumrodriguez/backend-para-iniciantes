package com.livro.reservas.sala;

public class Sala {

    private final Long id;
    private final String nome;
    private final int capacidade;
    private final String localizacao;
    private final String recursos;

    public Sala(Long id, String nome, int capacidade, String localizacao,
            String recursos) {
        this.id = id;
        this.nome = nome;
        this.capacidade = capacidade;
        this.localizacao = localizacao;
        this.recursos = recursos;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public int getCapacidade() { return capacidade; }
    public String getLocalizacao() { return localizacao; }
    public String getRecursos() { return recursos; }
}
