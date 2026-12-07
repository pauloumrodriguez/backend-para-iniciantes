# Capítulo 6 — Modelagem Relacional e Persistência: PostgreSQL + JPA/Flyway vs. Documentos vs. Em Memória/Arquivo

Parte II — Arquitetura, Modelagem e Trade-offs

## Nesta pasta

- [`consultas.sql`](consultas.sql): 6 trechos SQL do capítulo.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## Código do projeto citado neste capítulo

Os arquivos abaixo estão no projeto completo, em [`projeto/`](../../projeto/), na versão final do livro (Capítulo 14). Os capítulos seguintes podem ter acrescentado trechos a alguns deles.

**Apresentados neste capítulo**

- [`src/main/java/com/livro/reservas/reserva/Reserva.java`](../../projeto/src/main/java/com/livro/reservas/reserva/Reserva.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaRepository.java`](../../projeto/src/main/java/com/livro/reservas/reserva/ReservaRepository.java)
- [`src/main/java/com/livro/reservas/sala/SalaRepository.java`](../../projeto/src/main/java/com/livro/reservas/sala/SalaRepository.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioRepository.java`](../../projeto/src/main/java/com/livro/reservas/usuario/UsuarioRepository.java)

**Configuração, migrations e infraestrutura**

- [`src/main/resources/db/migration/V1__criar_tabela_usuarios.sql`](../../projeto/src/main/resources/db/migration/V1__criar_tabela_usuarios.sql)
- [`src/main/resources/db/migration/V2__criar_tabela_salas.sql`](../../projeto/src/main/resources/db/migration/V2__criar_tabela_salas.sql)
- [`src/main/resources/db/migration/V3__criar_tabela_reservas.sql`](../../projeto/src/main/resources/db/migration/V3__criar_tabela_reservas.sql)
- [`src/main/resources/db/migration/V4__inserir_admin_inicial.sql`](../../projeto/src/main/resources/db/migration/V4__inserir_admin_inicial.sql)
- [`src/main/resources/db/migration/V5__adicionar_exclusao_sobreposicao_reservas.sql`](../../projeto/src/main/resources/db/migration/V5__adicionar_exclusao_sobreposicao_reservas.sql)

