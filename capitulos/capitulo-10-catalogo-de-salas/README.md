# Capítulo 10 — Catálogo de Salas, Disponibilidade, Agenda e Regras de Período

Parte III — Construindo o Núcleo do Sistema

## Nesta pasta

- [`requisicoes.http`](requisicoes.http): as requisições do capítulo, na ordem do livro, inclusive as que o texto só cita.
- [`dados-demonstracao.sql`](dados-demonstracao.sql): as reservas de demonstração do capítulo, para executar uma vez com o psql no banco local (não é migration).
- [`consultas.sql`](consultas.sql): 1 trechos SQL do capítulo.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## Código do projeto citado neste capítulo

Os arquivos abaixo estão no projeto completo, em [`projeto/`](../../projeto/), na versão final do livro (Capítulo 14). Os capítulos seguintes podem ter acrescentado trechos a alguns deles.

**Apresentados neste capítulo**

- [`src/main/java/com/livro/reservas/reserva/ConsultaOcupacaoSalaImpl.java`](../../projeto/src/main/java/com/livro/reservas/reserva/ConsultaOcupacaoSalaImpl.java)
- [`src/main/java/com/livro/reservas/sala/SalaController.java`](../../projeto/src/main/java/com/livro/reservas/sala/SalaController.java)
- [`src/main/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategy.java`](../../projeto/src/main/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategy.java)
- [`src/main/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategy.java`](../../projeto/src/main/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategy.java)
- [`src/main/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategy.java`](../../projeto/src/main/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategy.java)

**Já apresentados antes e retomados aqui**

- [`src/main/java/com/livro/reservas/config/ReservasProperties.java`](../../projeto/src/main/java/com/livro/reservas/config/ReservasProperties.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaRepository.java`](../../projeto/src/main/java/com/livro/reservas/reserva/ReservaRepository.java)
- [`src/main/java/com/livro/reservas/sala/AgendaSalaItemResponse.java`](../../projeto/src/main/java/com/livro/reservas/sala/AgendaSalaItemResponse.java)
- [`src/main/java/com/livro/reservas/sala/AlterarStatusSalaRequest.java`](../../projeto/src/main/java/com/livro/reservas/sala/AlterarStatusSalaRequest.java)
- [`src/main/java/com/livro/reservas/sala/AtualizarSalaRequest.java`](../../projeto/src/main/java/com/livro/reservas/sala/AtualizarSalaRequest.java)
- [`src/main/java/com/livro/reservas/sala/ConsultaOcupacaoSala.java`](../../projeto/src/main/java/com/livro/reservas/sala/ConsultaOcupacaoSala.java)
- [`src/main/java/com/livro/reservas/sala/CriarSalaRequest.java`](../../projeto/src/main/java/com/livro/reservas/sala/CriarSalaRequest.java)
- [`src/main/java/com/livro/reservas/sala/PeriodoOcupado.java`](../../projeto/src/main/java/com/livro/reservas/sala/PeriodoOcupado.java)
- [`src/main/java/com/livro/reservas/sala/SalaRepository.java`](../../projeto/src/main/java/com/livro/reservas/sala/SalaRepository.java)
- [`src/main/java/com/livro/reservas/sala/SalaResponse.java`](../../projeto/src/main/java/com/livro/reservas/sala/SalaResponse.java)
- [`src/main/java/com/livro/reservas/sala/validacao/RegraValidacaoPeriodo.java`](../../projeto/src/main/java/com/livro/reservas/sala/validacao/RegraValidacaoPeriodo.java)

**Configuração, migrations e infraestrutura**

- [`src/main/resources/ValidationMessages.properties`](../../projeto/src/main/resources/ValidationMessages.properties)
- [`src/main/resources/application.yml`](../../projeto/src/main/resources/application.yml)

