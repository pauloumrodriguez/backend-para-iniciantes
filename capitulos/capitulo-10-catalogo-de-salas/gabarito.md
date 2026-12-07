# Gabarito do Capítulo 10 — Catálogo de Salas, Disponibilidade, Agenda e Regras de Período

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam a fronteira entre módulos e as consultas da Seção 10.1, as regras de período da Seção 10.2, a disponibilidade e a agenda da Seção 10.4 e a trava da Seção 10.5. Os números citados foram medidos no projeto real (Spring Boot 3.5, Spring Security 6.5 e PostgreSQL 16) e no banco de volume do Capítulo 6, com cerca de 313 mil reservas de 30 salas. Vale a convenção dos capítulos anteriores: "agora" é quinta-feira, 3 de dezembro de 2026, 9h em São Paulo; Marina é a usuária 2, e a Sala Cedro é a sala 3.

### Pergunta 1 — As regras na casa errada

A pergunta parece de organização de pastas, e é de dependências. A lição: **uma peça usada por dois módulos mora no mais baixo deles, e uma regra copiada vira duas regras**.

**a) A primeira proposta: um ciclo.**

O `SalaService` precisa das regras de período para validar a disponibilidade. Se elas morarem em `reserva.validacao`, `sala` passa a depender de `reserva`. E `reserva` já depende de `sala`: a entidade `Reserva` referencia `Sala`, e o `ReservaService` do Capítulo 11 trava a sala pela porta `buscarComBloqueio`. O caminho fecha:

```text
sala.SalaService  -> reserva.validacao.RegraValidacaoPeriodo   (usa as regras)
reserva.Reserva   -> sala.Sala                                (referencia)
reserva.ReservaService -> sala.SalaService                    (trava a sala)
```

O compilador não reclama: para o Java, pacotes que se referenciam mutuamente no mesmo projeto compilam juntos. O custo é o do Capítulo 3: `sala` não pode mais ser entendida, testada ou separada sem `reserva`, e uma mudança em qualquer um dos lados pode quebrar o outro. Como nada falha, o ciclo só aparece em uma revisão atenta ou em um teste de arquitetura, como os do ArchUnit, que os Próximos Passos do Capítulo 3 apresentaram.

**b) A segunda proposta: duas verdades.**

A cópia simplificada funciona no dia em que é escrita. O problema é o dia em que a RN05 muda. Suponha que a instituição passe a abrir aos sábados, de 8h às 13h, e que a mudança seja feita na regra de `reserva`, a única que alguém lembra. Marina pergunta pelas salas livres no sábado, das 10h às 11h, e a disponibilidade, com a cópia antiga, responde `422`: "não é dia de funcionamento". A criação de reservas aceitaria o mesmo pedido. No sentido contrário, se a cópia esquecer a verificação de "mesma data", a disponibilidade lista salas para um intervalo das 21h30 à 0h30, e o `POST /reservas` recusa. Nos dois casos, a disponibilidade promete o que o sistema não cumpre, que é exatamente o problema que a Seção 10.2 abriu. E nenhum teste da disponibilidade falha, porque cada cópia é coerente consigo mesma.

A versão do Capítulo 10 não tem esse risco por construção: há uma única lista de regras, injetada nos dois serviços.

**c) O critério.**

Uma peça compartilhada mora no **módulo mais baixo entre os que a usam**, ou seja, no módulo do qual os outros já dependem. As regras de período são usadas por `sala` (disponibilidade) e por `reserva` (criação e reagendamento); `reserva` depende de `sala`; logo, as regras moram em `sala`, e o subpacote `sala.validacao` as separa do catálogo. É o mesmo raciocínio que pôs o contrato `ConsultaOcupacaoSala` em `sala`. O critério tem um limite: se a peça não tem nada do domínio de nenhum dos dois (uma `PaginaResponse`, uma restrição `@MaximoBytes`), ela desce mais um nível, para `comum`. Regras de negócio nunca descem para `comum`.

### Pergunta 2 — A consulta que ficou lenta

A pergunta treina a leitura de um plano de execução contra o desenho de um índice. A lição: **um índice atende às perguntas que a sua primeira coluna e a sua condição permitem, e o plano é a única prova**.

**a) Os dois problemas.**

O primeiro é o `distinct r.sala.id` sem filtro de sala. O índice `idx_reservas_sala_periodo` está ordenado por `(sala_id, fim, inicio)`; uma pergunta que não cita sala nenhuma não tem por onde entrar nele. No banco de volume, essa forma, mesmo com o status literal, fez uma varredura completa: `Parallel Seq Scan`, mais de 104 mil linhas descartadas por processo, 15,6 ms.

O segundo é o status como parâmetro. O índice é parcial, só com as reservas confirmadas, e o PostgreSQL só o usa quando prova, ao montar o plano, que a consulta só quer linhas que estão nele. Com `status = :status`, um plano genérico não tem essa prova. Medido na agenda de uma sala, onde o índice serviria perfeitamente: 13,3 ms com o parâmetro, contra 0,045 ms com o literal, para o mesmo resultado.

Os dois problemas se somam na direção errada: mesmo que um dos dois fosse corrigido, o outro manteria a varredura.

**b) Por que ninguém viu.**

Três motivos. Com poucas reservas, uma varredura completa custa quase nada, e o planejador a prefere de qualquer jeito: em uma tabela pequena, ler tudo é mais barato que consultar um índice. Os testes rodam a consulta poucas vezes, e o _driver_ JDBC só passa a usar instruções preparadas no servidor a partir da quinta execução; antes disso, cada execução recebe um plano sob medida, que conhece o valor `'CONFIRMADA'` (Caixa-Preta da Seção 10.1). E o custo da varredura cresce com o **histórico**, e não com o uso: cada reserva confirmada fica na tabela para sempre, e a consulta fica um pouco mais lenta a cada semana, sem nenhum degrau que chame atenção. Os 40 ms do enunciado são o resultado de meses de reservas acumuladas.

**c) A correção e a conferência.**

A consulta volta à forma da Seção 10.1: `select s.id from Sala s where exists (select 1 from Reserva r where r.sala = s and r.status = com.livro.reservas.reserva.StatusReserva.CONFIRMADA and r.inicio < :fim and r.fim > :inicio)`. Se alguém realmente precisar da pergunta para outro status, a resposta é outro método, com outro literal, e não um parâmetro; para o status `CANCELADA`, aliás, nenhum índice parcial existe, e a pergunta merece uma conversa antes de uma consulta.

Antes de aceitar a correção, três conferências. No _log_ da aplicação, o SQL precisa mostrar `r1_0.status='CONFIRMADA'` escrito, e não um `?`. No banco de volume, o `EXPLAIN (ANALYZE)` com `SET plan_cache_mode = force_generic_plan` precisa mostrar `Index Only Scan using idx_reservas_sala_periodo` com `loops` igual ao número de salas (no livro, 30 mergulhos e 0,24 ms). E a conferência precisa ser feita com o plano genérico forçado, porque é o que a aplicação vai usar depois de aquecida; um `EXPLAIN` com valores escritos à mão mostra o plano sob medida e pode enganar.

### Pergunta 3 — A agenda de Paris

A pergunta mostra que "segunda-feira" não é um intervalo de tempo até que alguém diga onde. A lição: **o cliente escolhe como ver o tempo; o prédio decide as regras**.

**a) O intervalo e o _offset_.**

A data `2026-12-07` é interpretada no fuso institucional, `America/Sao_Paulo`: o intervalo consultado vai de `2026-12-07T03:00Z` a `2026-12-08T03:00Z`, que em Paris é das 4h de segunda às 4h de terça (`+01:00`). Os horários voltam com o _offset_ de São Paulo, `-03:00`, que é a convenção de resposta do Capítulo 1 (Seção 1.6): a reunião de Marina aparece como `2026-12-07T10:00:00-03:00`, e o cliente de Paris a exibe como 14h no relógio local, convertendo o instante.

**b) A reserva das 19h às 20h.**

Aparece, porque está dentro da segunda-feira de São Paulo. No relógio de Paris, ela vai das 23h de segunda à meia-noite de terça (`2026-12-07T23:00+01:00` a `2026-12-08T00:00+01:00`). Para este prédio e para Paris, a coincidência é quase perfeita: a janela da RN05, das 8h às 20h em São Paulo, corresponde ao intervalo do meio-dia à meia-noite em Paris, inteiro dentro da segunda-feira parisiense. Para um cliente em Tóquio, a mesma janela vai das 20h de segunda às 8h de terça, e uma "agenda de segunda-feira" no relógio de Tóquio mostraria só parte do dia do prédio.

**c) O parâmetro `?fuso=`.**

No contrato, é uma mudança compatível: um parâmetro opcional novo, com padrão igual ao comportamento atual. Precisa de validação (um nome de zona inválido recebe `400`, como qualquer parâmetro mal formado) e de uma decisão sobre a resposta: se a data é interpretada em Paris, os horários deveriam voltar com o _offset_ de Paris, para que a resposta seja coerente com a pergunta. No código, o `SalaService.agenda` passa a receber a zona como parâmetro, em vez de usar só o bean `ZoneId`. O risco é de confusão: duas pessoas pedindo "a agenda de segunda" recebem listas diferentes, e um cliente que envia `fuso=Europe/Paris` e exibe os horários como se fossem de São Paulo erra por quatro horas sem perceber.

A RN05, essa não deve aceitar o fuso do cliente. O horário de funcionamento é um fato do prédio: ele abre às 8h **em São Paulo**, para quem estiver onde estiver. Se a regra aceitasse o fuso do pedido, o cliente de Paris poderia reservar a sala às 10h de Paris, 6h em São Paulo, com o prédio fechado. A apresentação do tempo pode ser do cliente; as regras do tempo são da instituição. É por isso que as mensagens da RN05 citam o fuso: "O intervalo deve terminar até as 20:00 (America/Sao_Paulo)."

### Pergunta 4 — A trava esquecida

A pergunta mostra por que a trava é a única linha do `alterarStatus` que nenhum teste em sequência defende. A lição: **uma corrida não é um defeito do código que roda; é um defeito do código que roda ao mesmo tempo**.

**a) A corrida.**

Suponha a Sala Cedro sem reservas pendentes, e duas requisições quase simultâneas:

```text
Admin: PATCH /salas/3/status {"ativa": false}   Marina: POST /reservas (Cap. 11)
T1  findById(3): sala ativa, sem trava
T1  RN11: há reservas pendentes? não
                                                T2  buscarComBloqueio(3): trava
                                                T2  RN06: sala ativa? sim
                                                T2  RN13, RN07: ok
                                                T2  INSERT reserva; COMMIT
T1  desativar(); UPDATE salas ...; COMMIT
```

As duas confirmam. A Cedro fica inativa com uma reserva pendente de Marina, exatamente o estado que a RN11 proíbe. A trava de Marina não ajuda, porque a desativação não passou pela porta: não há com quem disputar. Se a ordem fosse outra, com o `INSERT` de Marina ainda aberto quando o `UPDATE` do administrador chegasse, o `UPDATE` esperaria a trava de Marina e depois gravaria mesmo assim, porque a decisão da RN11 já tinha sido tomada. O resultado seria o mesmo. Para o sistema, nada falhou: as duas respostas foram de sucesso, e nenhum _log_ registra o problema. A violação só aparece quando alguém encontra uma reunião marcada em uma sala desativada.

**b) Por que os testes não falham.**

Todos os testes do capítulo, e todas as requisições do `.http`, rodam **uma de cada vez**. Em sequência, `findById` e `buscarComBloqueio` produzem o mesmo resultado: a RN11 lê o mesmo estado, a resposta é a mesma, o `204` e o `409` continuam certos. A única diferença visível é o fim do SQL da leitura, que perde o `for no key update`. Para pegar o defeito, o teste precisa criar a concorrência: segurar a trava da sala em uma transação paralela, como a sessão do `psql` da Seção 10.5, e verificar que o `PATCH` **espera**; ou disparar as duas operações em duas _threads_, sincronizadas para que se cruzem. É o tipo de teste que o Capítulo 12 escreve com o Testcontainers, contra um PostgreSQL real.

**c) A porta chamada fora de transação.**

O `buscarComBloqueio` tem `@Transactional` com a propagação padrão, `REQUIRED`. Chamado por um serviço sem transação, ele abre uma transação **só para si**, executa o `select ... for no key update`, e confirma ao retornar. A trava é liberada no `return`, e o serviço que chamou continua com uma `Sala` desligada do contexto de persistência, achando que está protegido. Pior: como não há transação em volta, uma mudança que ele faça na entidade, como `sala.desativar()`, nem sequer é gravada, porque não há _commit_ que leve o _dirty checking_ ao banco. Nada falha; a proteção e a gravação simplesmente não acontecem.

Com `Propagation.MANDATORY`, a mesma chamada lançaria `IllegalTransactionStateException` na primeira execução, porque a porta exigiria uma transação já aberta. O esquecimento viraria um erro no primeiro teste, e não uma corrida em produção. É o argumento do quadro de _trade-offs_ da Seção 10.5 a favor da mudança, e ele é forte: uma porta de trava só faz sentido dentro da transação de quem a chama. Um detalhe completa a resposta: dentro do próprio `SalaService`, a anotação de `buscarComBloqueio` nem é consultada, porque uma chamada de um método para outro do mesmo objeto não passa pelo _proxy_ do Spring (Seção A.4 do Apêndice A); quem protege `atualizar` e `alterarStatus` é o `@Transactional` deles. A propagação da porta só importa para quem a chama de fora, que é justamente o `ReservaService` do Capítulo 11.

### Próximos Passos de Evolução

- **Disponibilidade com capacidade mínima.** Marina precisa de uma sala para 10 pessoas, e a disponibilidade lista a Jacarandá, com 6 lugares. Um parâmetro opcional `capacidadeMinima` em `GET /salas/disponiveis`, com a mesma validação e a mesma normalização da listagem, é uma mudança compatível que poupa ao cliente o cruzamento com o catálogo. O filtro cabe na consulta das salas ativas, do lado de `sala`, sem tocar no contrato de ocupação.
- **Janela de funcionamento por sala.** A janela da RN05 é uma só para o prédio. Um auditório que abre aos sábados, ou uma sala de treinamento que fecha às 18h, pede uma tabela de horários por sala e por dia da semana, consultada pela regra com a sala em mãos. A mudança toca a interface: a regra de período passaria a precisar da sala, e a disponibilidade teria de validar sala por sala. É a mesma família de evolução dos feriados, que os Próximos Passos do Capítulo 2 apresentaram.
- **Salas inativas para administradores.** Nenhuma rota lista as salas desativadas, e reativar uma exige lembrar o `id`. Um filtro `?ativa=false` em `GET /salas`, aceito só para `ROLE_ADMIN` (com `403` para os demais, ou ignorado, decisão que precisa de critério), fecha a lacuna sem uma rota nova.
- **Reservas privadas na agenda.** O título de toda reserva é visível a todos. Uma marca de privacidade na reserva faria a agenda mostrar "Ocupado" no lugar do título, como as agendas corporativas fazem. É uma mudança compatível no `CriarReservaRequest` (campo opcional) e uma regra nova na conversão do `PeriodoOcupado`, dentro de `reserva`.
- **Projeção direta no contrato de ocupação.** A agenda carrega a entidade `Reserva` inteira, com o dono, e o descarta na conversão. Uma projeção JPQL (`select new com.livro.reservas.sala.PeriodoOcupado(r.inicio, r.fim, r.titulo) ...`) faria o banco devolver só as três colunas, e o dono nem sairia do banco. O exercício vale também como medida: com o _log_ de SQL ligado, a diferença aparece na lista de colunas.
- **Lista de ordenação no documento.** O Capítulo 11 levou a lista e o desempate para uma anotação no parâmetro (`@OrdenavelPor`) e um resolvedor de `Pageable` próprio, registrado pelo `OrdenacaoConfig`, e as três rotas paginadas passaram a usá-los. Faltam dois passos: traduzir os nomes do contrato para os nomes dos atributos, para que o cliente nunca dependa de um nome interno, e contar a lista ao documento OpenAPI, que ainda publica o `sort` como texto livre; um personalizador de operações poderia escrevê-la como `enum`, para que um cliente gerado ofereça só as ordenações aceitas.
- **Vigilância de planos em produção.** A Pergunta 2 mostrou uma regressão que só o volume revela. A extensão `pg_stat_statements` acumula, por consulta, o número de execuções e o tempo total, e o módulo `auto_explain` registra no _log_ o plano de toda consulta que passar de um limite de tempo. Com os dois, a consulta da Pergunta 2 apareceria no topo da lista semanas antes de alguém reclamar. O Capítulo 14 trata da observabilidade da aplicação; estas são as ferramentas equivalentes do lado do banco.
