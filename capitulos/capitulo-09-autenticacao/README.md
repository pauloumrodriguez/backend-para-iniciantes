# Capítulo 9 — Autenticação e Controle de Acesso (Spring Security, BCrypt e JWT)

Parte III — Construindo o Núcleo do Sistema

## Nesta pasta

- [`requisicoes.http`](requisicoes.http): as requisições do capítulo, na ordem do livro, inclusive as que o texto só cita.
- [`consultas.sql`](consultas.sql): 2 trechos SQL do capítulo.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## Código do projeto citado neste capítulo

Os arquivos abaixo estão no projeto completo, em [`projeto/`](../../projeto/), na versão final do livro (Capítulo 14). Os capítulos seguintes podem ter acrescentado trechos a alguns deles.

**Apresentados neste capítulo**

- [`src/main/java/com/livro/reservas/comum/MaximoBytes.java`](../../projeto/src/main/java/com/livro/reservas/comum/MaximoBytes.java)
- [`src/main/java/com/livro/reservas/config/SecurityConfig.java`](../../projeto/src/main/java/com/livro/reservas/config/SecurityConfig.java)
- [`src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java`](../../projeto/src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java)
- [`src/main/java/com/livro/reservas/exception/Problemas.java`](../../projeto/src/main/java/com/livro/reservas/exception/Problemas.java)
- [`src/main/java/com/livro/reservas/security/JwtAuthenticationFilter.java`](../../projeto/src/main/java/com/livro/reservas/security/JwtAuthenticationFilter.java)
- [`src/main/java/com/livro/reservas/security/JwtProperties.java`](../../projeto/src/main/java/com/livro/reservas/security/JwtProperties.java)
- [`src/main/java/com/livro/reservas/security/JwtService.java`](../../projeto/src/main/java/com/livro/reservas/security/JwtService.java)
- [`src/main/java/com/livro/reservas/security/ProblemDetailAuthenticationEntryPoint.java`](../../projeto/src/main/java/com/livro/reservas/security/ProblemDetailAuthenticationEntryPoint.java)
- [`src/main/java/com/livro/reservas/usuario/AuthController.java`](../../projeto/src/main/java/com/livro/reservas/usuario/AuthController.java)
- [`src/main/java/com/livro/reservas/usuario/AuthService.java`](../../projeto/src/main/java/com/livro/reservas/usuario/AuthService.java)
- [`src/main/java/com/livro/reservas/usuario/UserDetailsImpl.java`](../../projeto/src/main/java/com/livro/reservas/usuario/UserDetailsImpl.java)
- [`src/main/java/com/livro/reservas/usuario/UserDetailsServiceImpl.java`](../../projeto/src/main/java/com/livro/reservas/usuario/UserDetailsServiceImpl.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioController.java`](../../projeto/src/main/java/com/livro/reservas/usuario/UsuarioController.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioService.java`](../../projeto/src/main/java/com/livro/reservas/usuario/UsuarioService.java)

**Já apresentados antes e retomados aqui**

- [`src/main/java/com/livro/reservas/usuario/AlterarStatusUsuarioRequest.java`](../../projeto/src/main/java/com/livro/reservas/usuario/AlterarStatusUsuarioRequest.java)
- [`src/main/java/com/livro/reservas/usuario/LoginRequest.java`](../../projeto/src/main/java/com/livro/reservas/usuario/LoginRequest.java)
- [`src/main/java/com/livro/reservas/usuario/RegistrarUsuarioRequest.java`](../../projeto/src/main/java/com/livro/reservas/usuario/RegistrarUsuarioRequest.java)
- [`src/main/java/com/livro/reservas/usuario/TokenResponse.java`](../../projeto/src/main/java/com/livro/reservas/usuario/TokenResponse.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioRepository.java`](../../projeto/src/main/java/com/livro/reservas/usuario/UsuarioRepository.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioResponse.java`](../../projeto/src/main/java/com/livro/reservas/usuario/UsuarioResponse.java)

**Configuração, migrations e infraestrutura**

- [`.env.exemplo`](../../projeto/.env.exemplo)
- [`pom.xml`](../../projeto/pom.xml)
- [`src/main/resources/ValidationMessages.properties`](../../projeto/src/main/resources/ValidationMessages.properties)
- [`src/main/resources/application.yml`](../../projeto/src/main/resources/application.yml)
- [`src/main/resources/db/migration/V4__inserir_admin_inicial.sql`](../../projeto/src/main/resources/db/migration/V4__inserir_admin_inicial.sql)
- [`src/main/resources/messages.properties`](../../projeto/src/main/resources/messages.properties)

