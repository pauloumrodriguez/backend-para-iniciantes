# Capítulo 11 — O Motor de Reservas: Concorrência, Travas Pessimistas e Defesa em Profundidade

Parte III — Construindo o Núcleo do Sistema

## Nesta pasta

- [`consultas.sql`](consultas.sql): 3 trechos SQL do capítulo.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## Código do projeto citado neste capítulo

Os arquivos abaixo estão no projeto completo, em [`projeto/`](../../projeto/), na versão final do livro (Capítulo 14). Os capítulos seguintes podem ter acrescentado trechos a alguns deles.

**Apresentados neste capítulo**

- [`src/main/java/com/livro/reservas/comum/LimiteDeEsperaPorTrava.java`](../../projeto/src/main/java/com/livro/reservas/comum/LimiteDeEsperaPorTrava.java)
- [`src/main/java/com/livro/reservas/comum/OrdenavelPor.java`](../../projeto/src/main/java/com/livro/reservas/comum/OrdenavelPor.java)
- [`src/main/java/com/livro/reservas/config/OrdenacaoConfig.java`](../../projeto/src/main/java/com/livro/reservas/config/OrdenacaoConfig.java)
- [`src/main/java/com/livro/reservas/exception/ErroDeCampo.java`](../../projeto/src/main/java/com/livro/reservas/exception/ErroDeCampo.java)
- [`src/main/java/com/livro/reservas/exception/ErroForaDoMvcController.java`](../../projeto/src/main/java/com/livro/reservas/exception/ErroForaDoMvcController.java)
- [`src/main/java/com/livro/reservas/reserva/ConsultaReservasUsuarioImpl.java`](../../projeto/src/main/java/com/livro/reservas/reserva/ConsultaReservasUsuarioImpl.java)
- [`src/main/java/com/livro/reservas/reserva/FiltrosReserva.java`](../../projeto/src/main/java/com/livro/reservas/reserva/FiltrosReserva.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoCapacidadeSalaStrategy.java`](../../projeto/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoCapacidadeSalaStrategy.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategy.java`](../../projeto/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategy.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoSalaAtivaStrategy.java`](../../projeto/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoSalaAtivaStrategy.java)

**Já apresentados antes e retomados aqui**

- [`src/main/java/com/livro/reservas/reserva/ReservaRepository.java`](../../projeto/src/main/java/com/livro/reservas/reserva/ReservaRepository.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaResponse.java`](../../projeto/src/main/java/com/livro/reservas/reserva/ReservaResponse.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java`](../../projeto/src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/RegraValidacaoReserva.java`](../../projeto/src/main/java/com/livro/reservas/reserva/validacao/RegraValidacaoReserva.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioRepository.java`](../../projeto/src/main/java/com/livro/reservas/usuario/UsuarioRepository.java)

**Configuração, migrations e infraestrutura**

- [`pom.xml`](../../projeto/pom.xml)
- [`src/main/resources/application.yml`](../../projeto/src/main/resources/application.yml)
- [`src/main/resources/db/migration/V5__adicionar_exclusao_sobreposicao_reservas.sql`](../../projeto/src/main/resources/db/migration/V5__adicionar_exclusao_sobreposicao_reservas.sql)

