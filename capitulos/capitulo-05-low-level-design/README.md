# Capítulo 5 — Low-Level Design: Repository + DTO + Strategy vs. Transaction Script vs. DDD Tático

Parte II — Arquitetura, Modelagem e Trade-offs

## Nesta pasta

- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## Código do projeto citado neste capítulo

Os arquivos abaixo estão no projeto completo, em [`projeto/`](../../projeto/), na versão final do livro (Capítulo 14). Os capítulos seguintes podem ter acrescentado trechos a alguns deles.

**Apresentados neste capítulo**

- [`src/main/java/com/livro/reservas/comum/PaginaResponse.java`](../../projeto/src/main/java/com/livro/reservas/comum/PaginaResponse.java)
- [`src/main/java/com/livro/reservas/exception/ExcecaoDominio.java`](../../projeto/src/main/java/com/livro/reservas/exception/ExcecaoDominio.java)
- [`src/main/java/com/livro/reservas/reserva/AtualizarReservaRequest.java`](../../projeto/src/main/java/com/livro/reservas/reserva/AtualizarReservaRequest.java)
- [`src/main/java/com/livro/reservas/reserva/CancelarReservaRequest.java`](../../projeto/src/main/java/com/livro/reservas/reserva/CancelarReservaRequest.java)
- [`src/main/java/com/livro/reservas/reserva/CriarReservaRequest.java`](../../projeto/src/main/java/com/livro/reservas/reserva/CriarReservaRequest.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaResponse.java`](../../projeto/src/main/java/com/livro/reservas/reserva/ReservaResponse.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java`](../../projeto/src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/RegraValidacaoReserva.java`](../../projeto/src/main/java/com/livro/reservas/reserva/validacao/RegraValidacaoReserva.java)
- [`src/main/java/com/livro/reservas/sala/AgendaSalaItemResponse.java`](../../projeto/src/main/java/com/livro/reservas/sala/AgendaSalaItemResponse.java)
- [`src/main/java/com/livro/reservas/sala/AlterarStatusSalaRequest.java`](../../projeto/src/main/java/com/livro/reservas/sala/AlterarStatusSalaRequest.java)
- [`src/main/java/com/livro/reservas/sala/AtualizarSalaRequest.java`](../../projeto/src/main/java/com/livro/reservas/sala/AtualizarSalaRequest.java)
- [`src/main/java/com/livro/reservas/sala/ConsultaOcupacaoSala.java`](../../projeto/src/main/java/com/livro/reservas/sala/ConsultaOcupacaoSala.java)
- [`src/main/java/com/livro/reservas/sala/CriarSalaRequest.java`](../../projeto/src/main/java/com/livro/reservas/sala/CriarSalaRequest.java)
- [`src/main/java/com/livro/reservas/sala/PeriodoOcupado.java`](../../projeto/src/main/java/com/livro/reservas/sala/PeriodoOcupado.java)
- [`src/main/java/com/livro/reservas/sala/Sala.java`](../../projeto/src/main/java/com/livro/reservas/sala/Sala.java)
- [`src/main/java/com/livro/reservas/sala/SalaResponse.java`](../../projeto/src/main/java/com/livro/reservas/sala/SalaResponse.java)
- [`src/main/java/com/livro/reservas/sala/validacao/RegraValidacaoPeriodo.java`](../../projeto/src/main/java/com/livro/reservas/sala/validacao/RegraValidacaoPeriodo.java)
- [`src/main/java/com/livro/reservas/usuario/AlterarStatusUsuarioRequest.java`](../../projeto/src/main/java/com/livro/reservas/usuario/AlterarStatusUsuarioRequest.java)
- [`src/main/java/com/livro/reservas/usuario/ConsultaReservasUsuario.java`](../../projeto/src/main/java/com/livro/reservas/usuario/ConsultaReservasUsuario.java)
- [`src/main/java/com/livro/reservas/usuario/LoginRequest.java`](../../projeto/src/main/java/com/livro/reservas/usuario/LoginRequest.java)
- [`src/main/java/com/livro/reservas/usuario/RegistrarUsuarioRequest.java`](../../projeto/src/main/java/com/livro/reservas/usuario/RegistrarUsuarioRequest.java)
- [`src/main/java/com/livro/reservas/usuario/Solicitante.java`](../../projeto/src/main/java/com/livro/reservas/usuario/Solicitante.java)
- [`src/main/java/com/livro/reservas/usuario/TokenResponse.java`](../../projeto/src/main/java/com/livro/reservas/usuario/TokenResponse.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioResponse.java`](../../projeto/src/main/java/com/livro/reservas/usuario/UsuarioResponse.java)

