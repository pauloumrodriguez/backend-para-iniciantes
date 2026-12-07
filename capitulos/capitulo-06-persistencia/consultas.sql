-- Trechos SQL do Capítulo 6, na ordem em que aparecem no livro.

CREATE TABLE reservas (
    id                   BIGSERIAL    PRIMARY KEY,
    usuario_id           BIGINT       NOT NULL,
    sala_id              BIGINT       NOT NULL,
    titulo               VARCHAR(200) NOT NULL,
    numero_participantes INT          NOT NULL,
    inicio               TIMESTAMPTZ  NOT NULL,
    fim                  TIMESTAMPTZ  NOT NULL,
    status               VARCHAR(20)  NOT NULL,
    motivo_cancelamento  VARCHAR(500),
    cancelado_em         TIMESTAMPTZ,
    cancelado_por_id     BIGINT,
    criado_em            TIMESTAMPTZ  NOT NULL,
    atualizado_em        TIMESTAMPTZ  NOT NULL,

    CONSTRAINT fk_reservas_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT fk_reservas_sala
        FOREIGN KEY (sala_id) REFERENCES salas (id),
    CONSTRAINT fk_reservas_cancelado_por
        FOREIGN KEY (cancelado_por_id) REFERENCES usuarios (id),

    CONSTRAINT ck_reservas_periodo CHECK (fim > inicio),
    CONSTRAINT ck_reservas_participantes_positivo
        CHECK (numero_participantes > 0),
    CONSTRAINT ck_reservas_status
        CHECK (status IN ('CONFIRMADA', 'CANCELADA')),
    CONSTRAINT ck_reservas_cancelamento_coerente CHECK (
           (status = 'CONFIRMADA' AND motivo_cancelamento IS NULL
                                  AND cancelado_em        IS NULL
                                  AND cancelado_por_id    IS NULL)
        OR (status = 'CANCELADA'  AND motivo_cancelamento IS NOT NULL
                                  AND cancelado_em        IS NOT NULL
                                  AND cancelado_por_id    IS NOT NULL)
    )
);

CREATE UNIQUE INDEX ux_usuarios_email_lower ON usuarios (LOWER(email));

CREATE INDEX idx_reservas_sala_periodo
    ON reservas (sala_id, fim, inicio)
    WHERE status = 'CONFIRMADA';

CREATE INDEX idx_reservas_usuario_id ON reservas (usuario_id);

-- V1__criar_tabela_usuarios.sql
CREATE TABLE usuarios (
    id            BIGSERIAL    PRIMARY KEY,
    nome          VARCHAR(100) NOT NULL,
    email         VARCHAR(254) NOT NULL,
    senha_hash    VARCHAR(100) NOT NULL,
    papel         VARCHAR(20)  NOT NULL,
    ativo         BOOLEAN      NOT NULL,
    criado_em     TIMESTAMPTZ  NOT NULL,
    atualizado_em TIMESTAMPTZ  NOT NULL,

    CONSTRAINT ck_usuarios_papel
        CHECK (papel IN ('ROLE_USER', 'ROLE_ADMIN'))
);

-- RN01: unicidade sem distinção de maiúsculas e minúsculas
CREATE UNIQUE INDEX ux_usuarios_email_lower ON usuarios (LOWER(email));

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
