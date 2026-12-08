# Capítulo 10 — Quem Está Pedindo

Parte III — A Primeira Fatia Ganha Corpo

## Nesta pasta

- [`requisicoes.http`](requisicoes.http): as requisições do capítulo, prontas para executar, na ordem do livro.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## O projeto ao fim do capítulo

O projeto, no estado em que este capítulo o deixa e com os testes passando, está em [`marcos/cap-10/`](../../marcos/cap-10/).

## Arquivos novos

- [`src/main/java/com/livro/reservas/comum/MaximoBytes.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/comum/MaximoBytes.java)
- [`src/main/java/com/livro/reservas/config/SecurityConfig.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/config/SecurityConfig.java)
- [`src/main/java/com/livro/reservas/exception/AcessoNegadoException.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/exception/AcessoNegadoException.java)
- [`src/main/java/com/livro/reservas/security/JwtAuthenticationFilter.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/security/JwtAuthenticationFilter.java)
- [`src/main/java/com/livro/reservas/security/JwtProperties.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/security/JwtProperties.java)
- [`src/main/java/com/livro/reservas/security/JwtService.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/security/JwtService.java)
- [`src/main/java/com/livro/reservas/security/ProblemDetailAccessDeniedHandler.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/security/ProblemDetailAccessDeniedHandler.java)
- [`src/main/java/com/livro/reservas/security/ProblemDetailAuthenticationEntryPoint.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/security/ProblemDetailAuthenticationEntryPoint.java)
- [`src/main/java/com/livro/reservas/usuario/AuthController.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/AuthController.java)
- [`src/main/java/com/livro/reservas/usuario/AuthService.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/AuthService.java)
- [`src/main/java/com/livro/reservas/usuario/LoginRequest.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/LoginRequest.java)
- [`src/main/java/com/livro/reservas/usuario/RegistrarUsuarioRequest.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/RegistrarUsuarioRequest.java)
- [`src/main/java/com/livro/reservas/usuario/Solicitante.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/Solicitante.java)
- [`src/main/java/com/livro/reservas/usuario/TokenResponse.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/TokenResponse.java)
- [`src/main/java/com/livro/reservas/usuario/UserDetailsImpl.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/UserDetailsImpl.java)
- [`src/main/java/com/livro/reservas/usuario/UserDetailsServiceImpl.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/UserDetailsServiceImpl.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioResponse.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/UsuarioResponse.java)
- [`src/main/resources/db/migration/V5__inserir_admin_inicial.sql`](../../marcos/cap-10/src/main/resources/db/migration/V5__inserir_admin_inicial.sql)
- [`src/test/java/com/livro/reservas/security/JwtAuthenticationFilterTest.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/security/JwtAuthenticationFilterTest.java)
- [`src/test/java/com/livro/reservas/usuario/AuthControllerTest.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/usuario/AuthControllerTest.java)
- [`src/test/resources/application-teste.yml`](../../marcos/cap-10/src/test/resources/application-teste.yml)

## Arquivos alterados

- [`.env.exemplo`](../../marcos/cap-10/.env.exemplo)
- [`pom.xml`](../../marcos/cap-10/pom.xml)
- [`src/main/java/com/livro/reservas/exception/ConflitoException.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/exception/ConflitoException.java)
- [`src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java)
- [`src/main/java/com/livro/reservas/exception/Problema.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/exception/Problema.java)
- [`src/main/java/com/livro/reservas/exception/Problemas.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/exception/Problemas.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaController.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/reserva/ReservaController.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaService.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/reserva/ReservaService.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioRepository.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/UsuarioRepository.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioService.java`](../../marcos/cap-10/src/main/java/com/livro/reservas/usuario/UsuarioService.java)
- [`src/main/resources/ValidationMessages.properties`](../../marcos/cap-10/src/main/resources/ValidationMessages.properties)
- [`src/main/resources/application.yml`](../../marcos/cap-10/src/main/resources/application.yml)
- [`src/test/java/com/livro/reservas/BordaDeProducaoTest.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/BordaDeProducaoTest.java)
- [`src/test/java/com/livro/reservas/EsquemaDoBancoTest.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/EsquemaDoBancoTest.java)
- [`src/test/java/com/livro/reservas/config/BordaWebDeTeste.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/config/BordaWebDeTeste.java)
- [`src/test/java/com/livro/reservas/reserva/ConcorrenciaDeReservasTest.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/reserva/ConcorrenciaDeReservasTest.java)
- [`src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaControllerTest.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/reserva/ReservaControllerTest.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java)
- [`src/test/java/com/livro/reservas/testes/CenarioDeTeste.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/testes/CenarioDeTeste.java)
- [`src/test/java/com/livro/reservas/testes/ClienteDaApi.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/testes/ClienteDaApi.java)
- [`src/test/java/com/livro/reservas/testes/TesteDaBordaWeb.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/testes/TesteDaBordaWeb.java)
- [`src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java`](../../marcos/cap-10/src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java)

