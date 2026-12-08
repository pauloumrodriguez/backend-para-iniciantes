-- V3__criar_tabela_reservas.sql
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

CREATE INDEX idx_reservas_sala_periodo
    ON reservas (sala_id, fim, inicio)
    WHERE status = 'CONFIRMADA';

CREATE INDEX idx_reservas_usuario_id ON reservas (usuario_id);
