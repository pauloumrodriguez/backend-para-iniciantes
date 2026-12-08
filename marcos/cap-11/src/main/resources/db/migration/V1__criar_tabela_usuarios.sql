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
