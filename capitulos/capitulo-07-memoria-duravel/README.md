# Capítulo 7 — A Memória Durável

Parte III — A Primeira Fatia Ganha Corpo

## Nesta pasta

- [`consultas.sql`](consultas.sql): os comandos SQL do capítulo, para executar com o psql.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## O projeto ao fim do capítulo

O projeto, no estado em que este capítulo o deixa e com os testes passando, está em [`marcos/cap-07/`](../../marcos/cap-07/).

## Arquivos novos

- [`.env.exemplo`](../../marcos/cap-07/.env.exemplo)
- [`src/main/java/com/livro/reservas/config/AuditoriaConfig.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/config/AuditoriaConfig.java)
- [`src/main/java/com/livro/reservas/usuario/PapelUsuario.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/usuario/PapelUsuario.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioRepository.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/usuario/UsuarioRepository.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioService.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/usuario/UsuarioService.java)
- [`src/main/resources/db/migration/V1__criar_tabela_usuarios.sql`](../../marcos/cap-07/src/main/resources/db/migration/V1__criar_tabela_usuarios.sql)
- [`src/main/resources/db/migration/V2__criar_tabela_salas.sql`](../../marcos/cap-07/src/main/resources/db/migration/V2__criar_tabela_salas.sql)
- [`src/main/resources/db/migration/V3__criar_tabela_reservas.sql`](../../marcos/cap-07/src/main/resources/db/migration/V3__criar_tabela_reservas.sql)
- [`src/test/java/com/livro/reservas/EsquemaDoBancoTest.java`](../../marcos/cap-07/src/test/java/com/livro/reservas/EsquemaDoBancoTest.java)
- [`src/test/java/com/livro/reservas/reserva/CriacaoDeReservaTest.java`](../../marcos/cap-07/src/test/java/com/livro/reservas/reserva/CriacaoDeReservaTest.java)
- [`src/test/java/com/livro/reservas/testes/CenarioDeTeste.java`](../../marcos/cap-07/src/test/java/com/livro/reservas/testes/CenarioDeTeste.java)
- [`src/test/java/com/livro/reservas/testes/PostgresDeTeste.java`](../../marcos/cap-07/src/test/java/com/livro/reservas/testes/PostgresDeTeste.java)

## Arquivos alterados

- [`.gitignore`](../../marcos/cap-07/.gitignore)
- [`pom.xml`](../../marcos/cap-07/pom.xml)
- [`src/main/java/com/livro/reservas/reserva/Reserva.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/reserva/Reserva.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaRepository.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/reserva/ReservaRepository.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaService.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/reserva/ReservaService.java)
- [`src/main/java/com/livro/reservas/sala/Sala.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/sala/Sala.java)
- [`src/main/java/com/livro/reservas/sala/SalaRepository.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/sala/SalaRepository.java)
- [`src/main/java/com/livro/reservas/sala/SalaService.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/sala/SalaService.java)
- [`src/main/java/com/livro/reservas/usuario/Usuario.java`](../../marcos/cap-07/src/main/java/com/livro/reservas/usuario/Usuario.java)
- [`src/main/resources/application.yml`](../../marcos/cap-07/src/main/resources/application.yml)
- [`src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java`](../../marcos/cap-07/src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java)
- [`src/test/java/com/livro/reservas/reserva/validacao/RegrasDeReservaTest.java`](../../marcos/cap-07/src/test/java/com/livro/reservas/reserva/validacao/RegrasDeReservaTest.java)
- [`src/test/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategyTest.java`](../../marcos/cap-07/src/test/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategyTest.java)
- [`src/test/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategyTest.java`](../../marcos/cap-07/src/test/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategyTest.java)
- [`src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java`](../../marcos/cap-07/src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java)

## Arquivos que saem

- `src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java`

