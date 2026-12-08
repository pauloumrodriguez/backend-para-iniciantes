package com.livro.reservas.sala;

public class Sala {

    private final Long id;
    private final String nome;
    private final int capacidade;
    private final String localizacao;
    private final String recursos;
    private boolean ativa;

    public Sala(Long id, String nome, int capacidade, String localizacao,
            String recursos) {
        this.id = id;
        this.nome = nome;
        this.capacidade = capacidade;
        this.localizacao = localizacao;
        this.recursos = recursos;
        this.ativa = true;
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
