-- V5__inserir_admin_inicial.sql
-- Recusa valores ausentes (placeholder literal) e senhas que não são
-- hash BCrypt: a migration só roda uma vez, e um erro aqui é definitivo.
DO $$
BEGIN
    IF '${admin_email}' NOT LIKE '_%@_%'
       OR '${admin_senha_hash}' !~ '^\$2[aby]\$[0-9]{2}\$[./A-Za-z0-9]{53}$'
    THEN
        RAISE EXCEPTION 'V5: defina ADMIN_EMAIL e ADMIN_SENHA_HASH (BCrypt)';
    END IF;
END $$;

INSERT INTO usuarios (nome, email, senha_hash, papel, ativo,
                      criado_em, atualizado_em)
VALUES ('Administrador', '${admin_email}', '${admin_senha_hash}',
        'ROLE_ADMIN', TRUE, NOW(), NOW());
