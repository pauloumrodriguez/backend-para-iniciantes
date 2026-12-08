-- V2__criar_tabela_salas.sql
CREATE TABLE salas (
    id            BIGSERIAL    PRIMARY KEY,
    nome          VARCHAR(100) NOT NULL,
    capacidade    INT          NOT NULL,
    localizacao   VARCHAR(200) NOT NULL,
    recursos      TEXT,
    ativa         BOOLEAN      NOT NULL,
    criado_em     TIMESTAMPTZ  NOT NULL,
    atualizado_em TIMESTAMPTZ  NOT NULL,

    CONSTRAINT uq_salas_nome UNIQUE (nome),
    CONSTRAINT ck_salas_capacidade_positiva CHECK (capacidade > 0)
);
