package com.livro.reservas.comum;

import org.springframework.stereotype.Component;

import jakarta.persistence.EntityManager;

/**
 * Limita a 3 s a espera por qualquer trava da transação corrente.
 * Chamado pelas portas da trava, antes do SELECT ... FOR NO KEY UPDATE.
 */
@Component
public class LimiteDeEsperaPorTrava {

    private final EntityManager em;

    LimiteDeEsperaPorTrava(EntityManager em) {
        this.em = em;
    }

    public void aplicar() {
        em.createNativeQuery("SET LOCAL lock_timeout = '3000'")
                .executeUpdate();
    }
}
