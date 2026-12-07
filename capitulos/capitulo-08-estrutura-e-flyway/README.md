# Capítulo 8 — Estrutura do Projeto, Configuração e Migrations com Flyway

Parte III — Construindo o Núcleo do Sistema

## Nesta pasta

- [`requisicoes.http`](requisicoes.http): 2 exemplos de requisição e resposta HTTP do capítulo.
- [`consultas.sql`](consultas.sql): 4 trechos SQL do capítulo.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## Código do projeto citado neste capítulo

Os arquivos abaixo estão no projeto completo, em [`projeto/`](../../projeto/), na versão final do livro (Capítulo 14). Os capítulos seguintes podem ter acrescentado trechos a alguns deles.

**Apresentados neste capítulo**

- [`src/main/java/com/livro/reservas/ReservasApplication.java`](../../projeto/src/main/java/com/livro/reservas/ReservasApplication.java)
- [`src/main/java/com/livro/reservas/config/AuditoriaConfig.java`](../../projeto/src/main/java/com/livro/reservas/config/AuditoriaConfig.java)
- [`src/main/java/com/livro/reservas/config/JacksonConfig.java`](../../projeto/src/main/java/com/livro/reservas/config/JacksonConfig.java)
- [`src/main/java/com/livro/reservas/config/OpenApiConfig.java`](../../projeto/src/main/java/com/livro/reservas/config/OpenApiConfig.java)
- [`src/main/java/com/livro/reservas/config/ReservasProperties.java`](../../projeto/src/main/java/com/livro/reservas/config/ReservasProperties.java)
- [`src/main/java/com/livro/reservas/config/TempoConfig.java`](../../projeto/src/main/java/com/livro/reservas/config/TempoConfig.java)
- [`src/main/java/com/livro/reservas/exception/AcessoNegadoException.java`](../../projeto/src/main/java/com/livro/reservas/exception/AcessoNegadoException.java)
- [`src/main/java/com/livro/reservas/exception/ConflitoException.java`](../../projeto/src/main/java/com/livro/reservas/exception/ConflitoException.java)
- [`src/main/java/com/livro/reservas/exception/RecursoNaoEncontradoException.java`](../../projeto/src/main/java/com/livro/reservas/exception/RecursoNaoEncontradoException.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaService.java`](../../projeto/src/main/java/com/livro/reservas/reserva/ReservaService.java)

**Já apresentados antes e retomados aqui**

- [`src/main/java/com/livro/reservas/comum/PaginaResponse.java`](../../projeto/src/main/java/com/livro/reservas/comum/PaginaResponse.java)
- [`src/main/java/com/livro/reservas/exception/ExcecaoDominio.java`](../../projeto/src/main/java/com/livro/reservas/exception/ExcecaoDominio.java)
- [`src/main/java/com/livro/reservas/sala/SalaRepository.java`](../../projeto/src/main/java/com/livro/reservas/sala/SalaRepository.java)

**Configuração, migrations e infraestrutura**

- [`.env.exemplo`](../../projeto/.env.exemplo)
- [`.gitignore`](../../projeto/.gitignore)
- [`src/main/resources/ValidationMessages.properties`](../../projeto/src/main/resources/ValidationMessages.properties)
- [`src/main/resources/application.yml`](../../projeto/src/main/resources/application.yml)
- [`src/main/resources/db/migration/V1__criar_tabela_usuarios.sql`](../../projeto/src/main/resources/db/migration/V1__criar_tabela_usuarios.sql)
- [`src/main/resources/db/migration/V2__criar_tabela_salas.sql`](../../projeto/src/main/resources/db/migration/V2__criar_tabela_salas.sql)
- [`src/main/resources/db/migration/V3__criar_tabela_reservas.sql`](../../projeto/src/main/resources/db/migration/V3__criar_tabela_reservas.sql)
- [`src/main/resources/db/migration/V4__inserir_admin_inicial.sql`](../../projeto/src/main/resources/db/migration/V4__inserir_admin_inicial.sql)
- [`src/main/resources/db/migration/V5__adicionar_exclusao_sobreposicao_reservas.sql`](../../projeto/src/main/resources/db/migration/V5__adicionar_exclusao_sobreposicao_reservas.sql)
- [`src/main/resources/messages.properties`](../../projeto/src/main/resources/messages.properties)

