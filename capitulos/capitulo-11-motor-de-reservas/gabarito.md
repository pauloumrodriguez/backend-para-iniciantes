# Gabarito do Capítulo 11 — O Motor de Reservas: Concorrência, Travas Pessimistas e Defesa em Profundidade

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam a corrida e o _phantom_ da Seção 11.1, as travas das rotas da Seção 11.3, a borda da Seção 11.4 e a tradução da restrição de exclusão da Seção 11.5. Os números citados foram medidos no projeto real (Spring Boot 3.5, Spring Security 6.5 e PostgreSQL 16). Quatro respostas trazem medições feitas para este gabarito, fora do capítulo, com sessões do `psql` e com o projeto final do livro, cujo _handler_ é o da Seção 11.5, contra um PostgreSQL 16.15: a trava nas reservas sobrepostas e a corrida da capacidade (Pergunta 1), os reagendamentos cruzados (Pergunta 2), o servidor configurado em português (Pergunta 3) e a fila de uma trava medida só no banco (Pergunta 4). Os tempos das sessões do `psql` contam a partir do início de cada experimento, e as pausas entre os comandos foram postas de propósito, para fixar a ordem dos acontecimentos. Vale a convenção dos capítulos anteriores: "agora" é quinta-feira, 3 de dezembro de 2026, 9h em São Paulo; Marina é a usuária 2, Rafael é o 4, e a Sala Peroba é a sala 5, com 10 lugares.

### Pergunta 1 — A trava nas reservas

A proposta do colega parece mais precisa que a do livro: em vez de travar a sala inteira, travar só as reservas que conflitam. A lição: **uma trava de linha protege linhas que existem; quando a regra depende de uma linha que ainda não existe, é preciso travar outra coisa, que exista e que todos disputem**.

**a) O diagrama com a proposta.**

Com a Peroba livre na terça-feira às 14h, a consulta com `for update` não encontra nenhuma reserva sobreposta. Ela termina na hora, e não trava nada, porque não há linha para travar. A corrida da Seção 11.1 se repete passo a passo:

```mermaid
sequenceDiagram
    autonumber
    participant R as Rafael<br/>POST /reservas
    participant DB as PostgreSQL
    participant M as Marina<br/>POST /reservas
    R->>DB: BEGIN; trava as reservas sobrepostas (FOR UPDATE)
    DB-->>R: 0 linhas: nada travado
    M->>DB: BEGIN; trava as reservas sobrepostas (FOR UPDATE)
    DB-->>M: 0 linhas: nada travado, nada a esperar
    R->>DB: RN07: há conflito? não
    M->>DB: RN07: há conflito? não
    R->>DB: INSERT e COMMIT
    M->>DB: INSERT e COMMIT
    Note over R,M: no esquema da Seção 11.1, duas reservas sobrepostas
```

Duas sessões do `psql`, uma no lugar de cada pessoa, fizeram exatamente isso, primeiro em uma cópia do banco sem a V5, que é o esquema da Seção 11.1:

```text
sem a V5
[Rafael] 0.03 s  trava as reservas sobrepostas: 0 linha(s)
[Marina] 0.34 s  trava as reservas sobrepostas: 0 linha(s)
[Rafael] 1.04 s  RN07: 0 conflito(s)
[Rafael] 1.04 s  INSERT
[Marina] 1.34 s  RN07: 0 conflito(s)
[Marina] 1.34 s  INSERT
[Rafael] 2.04 s  fim da transação
[Marina] 2.35 s  fim da transação

 usuario_id |        titulo         |       inicio
------------+-----------------------+---------------------
          4 | Reunião com o cliente | 2026-12-08 14:00:00
          2 | Revisão do roadmap    | 2026-12-08 14:00:00
```

Marina pediu a "trava" 0,3 segundo depois de Rafael e não esperou nada: o _double booking_ acontece como na variante sem trava, e pelo mesmo motivo. No banco do livro, que já tem a V5, a mesma cena termina de outro jeito:

```text
com a V5
[Marina] 1.34 s  INSERT
[Marina] ERROR:  conflicting key value violates exclusion constraint
         "ex_reservas_sem_sobreposicao"
[Marina] 2.04 s  fim da transação
```

O `INSERT` de Marina encontrou a linha de Rafael ainda não confirmada, esperou a transação dele terminar, às 2,04 s, e só então falhou com `23P01`. Os dados ficam certos, mas quem os salvou foi a restrição, e não a proposta. A proposta, na prática, equivale a esquecer a trava: Marina recebe o `409` genérico da tradução da Seção 11.5 ("o intervalo pedido"), e não a mensagem da regra, que cita a sala e o horário. É a camada de defesa em profundidade fazendo o seu trabalho, num caminho que deveria ser o normal.

**b) Quando a proposta serializaria.**

Só quando a consulta encontra alguma linha, isto é, quando **já existe** uma reserva confirmada sobreposta ao intervalo pedido. Com uma reserva de outra pessoa já confirmada na Peroba das 14h às 15h, gravada só para o experimento, as duas sessões disputaram a linha dela:

```text
[Rafael] 0.06 s  trava as reservas sobrepostas: 1 linha(s)
[Rafael] 1.06 s  RN07: 1 conflito(s)
[Rafael] 2.07 s  fim da transação
[Marina] 2.07 s  trava as reservas sobrepostas: 1 linha(s)
[Marina] 3.07 s  RN07: 1 conflito(s)
[Marina] 4.07 s  fim da transação
```

Marina pediu a trava 0,3 segundo depois de Rafael, como antes, e só a recebeu às 2,07 s, quando ele terminou. Agora a segunda transação esperou, cerca de 1,7 segundo, e esperou para nada: as duas foram recusadas pela RN07, como seriam sem trava alguma, porque a reserva que já existia estava confirmada e visível às duas. A proposta só trava quando a resposta já é "não". No único caso que importa, o do horário livre, ela não tem o que travar. É a leitura fantasma da Seção 11.1 vista por outro ângulo: o que causa o conflito é a linha que a **outra** transação vai inserir, e uma trava não alcança uma linha que ainda não foi escrita.

**c) As outras regras.**

A criação verifica três regras sob a trava, e a proposta só pretendia cobrir uma. A RN06 e a RN13 leem `ativa` e `capacidade` da sala, e o que garante essas leituras é a mesma trava que a desativação (RN11) e a edição da sala (RN14) adquirem desde o Capítulo 10. Sem a trava da sala na criação, essas operações perdem a contraparte, e as corridas da Seção 10.5 voltam. A da capacidade, reproduzida com duas sessões do `psql`: o administrador reduz a Peroba de 10 para 8 lugares, enquanto Marina reserva a Peroba para 10 pessoas na quarta-feira, 09/12:

```text
[admin ] 0.03 s  trava a sala 5 (capacidade 10)
[admin ] 0.03 s  RN14: maior reserva futura tem 4 pessoas
[Marina] 0.34 s  trava as reservas sobrepostas: 0 linha(s)
[Marina] 0.34 s  RN06 e RN13 leem: ativa=true, capacidade=10
[Marina] 0.34 s  INSERT (10 participantes)
[Marina] 0.34 s  fim da transação
[admin ] 1.03 s  UPDATE capacidade = 8
[admin ] 1.03 s  fim da transação

    nome     | capacidade |        titulo         | participantes
-------------+------------+-----------------------+---------------
 Sala Peroba |          8 | Reunião com o cliente |             4
 Sala Peroba |          8 | Revisão do roadmap    |            10
```

As duas operações confirmaram, e a Peroba ficou com 8 lugares e uma reunião de 10 pessoas, exatamente o estado que a RN13 e a RN14 proíbem. Um detalhe do resultado merece atenção: o `INSERT` de Marina passou pela verificação da chave estrangeira `sala_id` enquanto o administrador segurava a sala, sem esperar nada. É a compatibilidade entre `FOR KEY SHARE` e `FOR NO KEY UPDATE` que a Seção 11.1 mostrou, e ela não salvaria o caso nem com um `FOR UPDATE`: a RN13 de Marina já tinha lido a capacidade antiga, e a espera só atrasaria o `INSERT`. A restrição de exclusão também não ajuda, porque não sabe nada de capacidade nem de salas inativas (Seção 11.5). A trava da sala existe porque é o único ponto que **todas** essas operações disputam.

### Pergunta 2 — O reagendamento que troca de sala

O pedido de produto é razoável, e o custo está todo na ordem das travas. A lição: **cada linha nova que uma transação trava precisa de um lugar na ordem global, e a ordem só vale se for a mesma para todas as transações**.

**a) O que travar, e em que ordem.**

A transação continua começando pela **reserva**, pelo mesmo motivo da Seção 11.3: ela altera uma linha que já existe, e o cancelamento concorrente não pode ressuscitá-la. Depois da reserva, basta travar a **sala nova**. A sala antiga não precisa de trava, porque uma reserva que sai de uma sala não pode violar nenhuma regra dela: a RN11 e a RN14 só ficam mais folgadas. O pior que pode acontecer na sala antiga é uma recusa conservadora: uma desativação da sala antiga que rode durante a troca ainda enxerga a reserva lá, pela versão confirmada, e responde `409 sala-com-reservas-pendentes`; repetida um segundo depois, passa. Ninguém fica com um estado inválido.

Quem insistir em travar as duas salas, por exemplo para registrar algo na antiga, precisa travá-las em **ordem crescente de `id`**, como a RN15 faz com os administradores. A ordem que parece natural, "antiga, depois nova", produz um _deadlock_ assim que dois reagendamentos se cruzam. Duas sessões do `psql` simularam Marina movendo a sua reunião de quinta, 10/12, da Aroeira (sala 1) para o Buriti (sala 2), e Rafael, ao mesmo tempo, movendo a dele do Buriti para a Aroeira, cada uma com o `SET LOCAL lock_timeout` do livro:

```text
"antiga, depois nova"
[Marina] 0.03 s  trava a reserva de Marina
[Marina] 0.03 s  trava a sala 1
[Rafael] 0.23 s  trava a reserva de Rafael
[Rafael] 0.23 s  trava a sala 2
[Marina] 1.03 s  pede a sala 2
[Rafael] 1.24 s  pede a sala 1
[Marina] ERROR:  deadlock detected
         DETAIL:  Process 1073 waits for ShareLock on transaction 842;
         blocked by process 1074.
         Process 1074 waits for ShareLock on transaction 841; blocked
         by process 1073.
         CONTEXT:  while locking tuple (0,2) in relation "salas"
[Rafael] 2.03 s  trava a sala 1
[Marina] 2.04 s  fim da transação (desfeita)
[Rafael] 2.54 s  fim da transação

em ordem crescente de id
[Marina] 0.03 s  trava a reserva de Marina
[Marina] 0.03 s  trava a sala 1
[Rafael] 0.23 s  trava a reserva de Rafael
[Marina] 1.03 s  pede a sala 2
[Marina] 1.03 s  trava a sala 2
[Marina] 1.54 s  fim da transação
[Rafael] 1.54 s  trava a sala 1
[Rafael] 2.54 s  pede a sala 2
[Rafael] 2.54 s  trava a sala 2
[Rafael] 3.04 s  fim da transação

só a sala nova
[Marina] 0.03 s  trava a reserva de Marina
[Marina] 0.03 s  trava a sala 2 (nova)
[Rafael] 0.24 s  trava a reserva de Rafael
[Rafael] 0.24 s  trava a sala 1 (nova)
[Marina] 1.04 s  fim da transação
[Rafael] 1.24 s  fim da transação
```

No primeiro bloco, cada transação segura a sala que a outra quer. O PostgreSQL esperou o `deadlock_timeout` de 1 segundo, encontrou o ciclo e abortou a transação de Marina com `40P01`; a de Rafael seguiu. Pelo _handler_ da Seção 11.1, o `40P01` chega ao cliente como `409 recurso-ocupado`: Marina recebe um "tente novamente" sem ter feito nada de errado, e o `lock_timeout` de 3 segundos nem chega a agir, porque o detector de _deadlocks_ age antes. No segundo bloco, as duas transações começam pela Aroeira; Rafael espera ali, sem segurar nada que Marina queira, e as duas terminam em fila. No terceiro, as duas transações travam salas diferentes e correm em paralelo: travar só a sala nova é, além de suficiente, o desenho que menos espera.

No código, a troca de sala com as duas travas pediria uma porta nova no `SalaService`, que trave uma lista de salas com `order by s.id`, como a consulta dos administradores ativos, em vez de duas chamadas a `buscarComBloqueio` em uma ordem que depende do pedido.

**b) O que muda de sala, e o que fica na reserva.**

As regras se dividem pelo que leem:

```text
verificação                    sobre o quê            muda com a troca?
-----------------------------  ---------------------  -------------------
RN08 propriedade (403)         a reserva travada      não
RN09 cancelada, encerrada, em  a reserva travada      não
  andamento (409, 422)
RN03, RN04, RN05 (422)         o pedido e o relógio   não
404 sala inexistente           a sala nova            novo motivo no PUT
RN06 sala ativa (422)          a sala nova            sim
RN13 capacidade (422)          a sala nova            sim
RN07 conflito (409)            as reservas da nova    sim
```

A RN07 continua recebendo o `id` da própria reserva. Com a troca, a exclusão é inofensiva, porque a reserva está em outra sala e a consulta nunca a encontra; quando o `salaId` pedido é o mesmo da reserva, ela volta a ser indispensável, como hoje. A V5 acompanha sem mudança: o `UPDATE` que troca `sala_id` e o intervalo é verificado contra as reservas confirmadas da sala nova.

As mudanças vão além do serviço. A coluna `sala_id` deixa de ser `updatable = false`, a marca que o Capítulo 6 pôs no mapeamento para registrar que a sala de uma reserva nunca muda; o método de intenção `reagendar` da entidade passa a receber a sala; e a resposta precisa trazer o `salaNome` da sala nova, que já está no contexto de persistência, travada. No contrato, o `salaId` entra no `AtualizarReservaRequest` como campo **opcional**, com o significado "manter a sala atual" quando ausente: é a forma compatível pela regra do Capítulo 7, e os clientes que já existem continuam funcionando. E a decisão precisa ser registrada como tal: o texto da RN09 diz que o reagendamento nunca troca de sala, e o ADR-006 inclui a frase na sua decisão. Mudar isso é revisitar um ADR, e não só acrescentar um campo.

**c) Cancelar e criar.**

No fluxo atual, a troca são duas requisições. Se o cliente cancela primeiro e cria depois, há um intervalo em que o horário antigo já foi liberado e o novo ainda não foi pedido. Qualquer pessoa pode tomar qualquer um dos dois nesse intervalo, e, se a criação perder uma corrida pela sala nova, o usuário termina sem nenhum dos dois horários.

A ordem inversa elimina o risco: **criar a nova reserva antes de cancelar a antiga**. Nenhuma regra impede um usuário de ter duas reservas simultâneas em salas diferentes, porque a RN07 é por sala, e a API confirma:

```text
POST /reservas  (Marina, Cedro, quarta 09/12, 16h às 17h)    201
POST /reservas  (Marina, Peroba, quarta 09/12, 16h às 17h)   201
```

Se a criação falhar, nada foi perdido. Se o cancelamento falhar depois, por uma queda de rede, por exemplo, o usuário fica com as duas, e o cliente repete o cancelamento: um `204`, ou um `409 reserva-ja-cancelada` se a primeira tentativa tinha chegado, e os dois significam que o estado desejado foi atingido. O custo é segurar dois horários por alguns segundos, o que bloqueia brevemente uma sala para os outros.

A escolha entre as duas formas é uma **análise de _trade-offs_**. A troca atômica ganha tudo ou nada em uma transação, sem depender da disciplina do cliente, e uma requisição só; sacrifica uma regra de negócio e um ADR revisados, uma coluna que deixa de ser imutável, uma porta de trava nova e uma ordem de travas a mais para manter, em troca de uma operação rara. Criar e depois cancelar não muda nada no servidor, e a ordem certa pode ser documentada no contrato ou embutida no cliente; o risco que sobra é o cliente que esquece a ordem. Para um sistema interno, em que a troca de sala é rara e o cliente controla a sequência, é o equilíbrio que o livro escolhe. A troca atômica passa a valer a pena se a operação ficar frequente, ou se clientes de terceiros começarem a fazê-la.

### Pergunta 3 — A tradução que voltou ao Hibernate

A regressão é invisível por construção: ela só muda o caminho que o fluxo normal nunca percorre. A lição: **um tratamento de erro só está testado quando algum teste produz o erro que ele trata, no ambiente em que ele vai rodar**.

**a) O que muda para o cliente.**

Para a corrida entre duas requisições da API, nada muda: com a trava, a restrição nunca é acionada (20 rodadas, 20 respostas `409` com a mensagem da regra, nenhum `23P01` no _log_, Seção 11.5). O `nomeDaRestricao` simplesmente não é chamado.

Muda em dois caminhos. O primeiro é o da pergunta: uma rota nova que esqueça a trava. Os perdedores que chegam ao `INSERT` recebem `500` em vez de `409`, embora os dados continuem corretos: 14 das 20 rodadas no experimento da Seção 11.5. O segundo existe mesmo com a trava no lugar: uma gravação que **contorna** a aplicação, como um _script_ de manutenção, concorrendo com uma requisição da API. Ela não pede a trava da sala, e a verificação de chave estrangeira do seu `INSERT` (`FOR KEY SHARE`) não impede a requisição de obter a sua (`FOR NO KEY UPDATE`). A requisição passa pela RN07 antes de a linha do _script_ ser confirmada e só encontra a restrição de exclusão no `INSERT`. Com o `getConstraintName()` do Hibernate, o cliente recebe `500` por uma colisão que não causou.

**b) Por que os testes não perceberam.**

Porque as corridas de e-mail e de nome de sala usam o `23505`, e o extrator de texto do Hibernate tem um molde para ele. Os testes continuam verdes, e com razão: o que eles verificam continua funcionando. Nenhum deles leva um `23P01` até o _handler_, e a entrada `ex_reservas_sem_sobreposicao` do mapa fica sem teste.

O teste que pega a regressão força o caminho da restrição, que no código do livro a trava impede pela API. Ele precisa de uma gravação que contorne a trava, ou de uma corrida contra uma rota sem trava, e deve esperar `409 conflito-de-horario` com `regra = RN07` e o `detail` do mapa. O Capítulo 12 escreveu exatamente esse teste, `gravacaoQueContornaATravaEBarradaPelaV5`, com uma sessão paralela no papel do _script_ (Seção 12.4), e executou a regressão desta pergunta como uma das variantes da sua matriz de mutações. Foi o único teste a falhar:

```text
[ERROR]   ConcorrenciaDeReservasTest.gravacaoQueContornaATravaEBarradaPelaV5:98
expected: 409
 but was: 500
```

A regra geral: cada entrada de um mapa de traduções é um comportamento próprio, e merece um teste que a exercite. Três entradas pedem três testes, mesmo que o código que as atende seja um só.

**c) O servidor em português.**

O parâmetro `lc_messages` muda o idioma das mensagens de erro do servidor. O SQLState não muda, nem o campo estruturado com o nome da restrição; muda só o texto, e é do texto que o extrator do Hibernate depende. As duas versões do método foram comparadas em quatro configurações, com seis cadastros idênticos em paralelo, cinco rodadas de contas e cinco de salas em cada uma:

```text
handler                   lc_messages   respostas dos 50 perdedores
------------------------  ------------  ------------------------------
nomeDaRestricao (livro)   C (inglês)    50 x 409
getConstraintName()       C (inglês)    50 x 409
getConstraintName()       pt_BR.UTF-8   13 x 409 (verificação prévia),
                                        37 x 500 (todas as colisões
                                        na restrição)
nomeDaRestricao (livro)   pt_BR.UTF-8   50 x 409
```

Com o servidor em inglês, a regressão é invisível para o `23505`, como na alínea b. Com o servidor em português, toda colisão na restrição virou `500`; só passaram os perdedores que chegaram depois do _commit_ do vencedor e foram recusados pela verificação prévia. O _log_ da API mostra a causa, com o nome da restrição escrito no texto e ausente do campo que o Hibernate preencheu:

```text
ERROR GlobalExceptionHandler : Falha não tratada
org.springframework.dao.DataIntegrityViolationException: could not
execute statement [ERRO: duplicar valor da chave viola a restrição de
unicidade "ux_usuarios_email_lower"
  Detail: Chave (lower(email::text))=(diana....@empresa.example) já
  existe.] [insert into usuarios ...]; constraint [null]
```

O molde procura `violates unique constraint "`, e a frase em português não o contém. A versão do livro lê o nome no campo `n` da mensagem de erro do protocolo do PostgreSQL, que o _driver_ expõe pela `ServerErrorMessage` e que não depende do idioma: 50 em 50.

Dois detalhes completam a resposta. O `Detail` da mensagem traz o e-mail duplicado, dado pessoal, e ele vai para o _log_ junto com cada `500`: a regressão produz também o problema que a Caixa de Destaque da Seção 11.4 descreveu. E a suíte do Capítulo 12 roda contra um PostgreSQL com a configuração padrão da imagem; o próprio Capítulo 12 lista o `lc_messages` entre as diferenças possíveis entre o ambiente de teste e o de produção. Um teste de tradução contra um servidor com o mesmo `lc_messages` da produção pegaria a regressão antes de ela chegar lá.

### Pergunta 4 — A abertura do auditório

A pergunta parece de capacidade, e é sobre filas. A lição: **uma requisição atravessa mais de uma fila, e cada limite de espera só protege a fila em que está**.

**a) Quem recebe o quê.**

A primeira transação a obter a trava do auditório recebe `201`. As seguintes entram, uma de cada vez, na trava da sala, fazem a consulta de conflito (décimos de milissegundo) e recebem `409 conflito-de-horario` em sequência rápida, porque a primeira já confirmou e a RN07 a enxerga. As últimas recebem o mesmo `409`, só que mais tarde. O Capítulo 14 executou essa rajada (Seção 14.5): um `201` e 149 `409 conflito-de-horario`, nenhum `recurso-ocupado`, com p95 de 1,03 segundo no cliente com a API recém-iniciada e de 0,11 a 0,21 segundo depois do aquecimento da JVM.

`409 recurso-ocupado` só aparece para quem esperar mais de 3 segundos **pela trava**. Com transações de poucos milissegundos, nem 150 em fila somariam isso: no experimento do Capítulo 14, cada transação segurou a trava por menos de 2 ms. E há um limite que a pergunta esconde: as 150 nunca estão juntas na fila da trava. Só quem tem uma conexão está dentro de uma transação, e só ele pode estar esperando a trava; as outras esperam antes, no _pool_. Com um _pool_ de 10, uma transação espera, no máximo, as 9 que estão à frente dela na trava.

Para encontrar o limite, um pequeno programa disputou a trava da sala 1 diretamente no banco, sem a API: 150 pedidos, cada um em uma transação com o `SET LOCAL lock_timeout` do livro, que trava a sala e a segura por um tempo fixo, repartidos entre um número fixo de conexões:

```text
conexões  posse da trava  trava obtida  maior espera  55P03   total
--------  --------------  ------------  ------------  ------  -------
   10          2 ms            150         0,03 s        0     0,4 s
   10         50 ms            150         0,47 s        0     7,8 s
   10        200 ms            150         1,83 s        0    30,4 s
   10        300 ms            150         2,72 s        0    45,4 s
   10        400 ms            133         3,25 s       17    53,5 s
   30         50 ms            150         1,54 s        0     7,8 s
   90          2 ms            150         0,26 s        0     0,7 s
   90         50 ms            118         3,04 s       32     6,4 s
```

A espera máxima acompanha a conta "conexões menos uma, vezes o tempo de posse": com 10 conexões, o `55P03` só aparece quando cada transação segura a trava por cerca de um terço de segundo, mais de cem vezes o tempo medido. As respostas passam a ser `recurso-ocupado` em duas condições: quando cada transação segura a trava por muito mais tempo (uma consulta lenta, uma pausa longa da JVM), ou quando a fila na trava cresce, porque mais transações estão nela ao mesmo tempo, e a última linha mostra que, com 90 conexões e 50 ms, 32 pedidos desistiram. A forma mais comum do primeiro caso é uma única transação lenta: no "dia ruim" do Capítulo 14, um `psql` segurou a trava do auditório por 5 segundos, e as 9 requisições que tinham conexão e esperavam na trava receberam `409 recurso-ocupado`.

**b) A fila antes do banco.**

Só 10 requisições têm conexão ao mesmo tempo, e as outras esperam o Hikari, antes mesmo de chegar ao banco:

```text
 150 requisições
      |
      v
 Tomcat (até 200 threads)
      |  1) JwtAuthenticationFilter carrega o usuário (RN12)
      |  2) ReservaService.criar abre a transação
      |     (cada passo pede a sua conexão)
      v
 FILA 1: Hikari, 10 conexões        limite: connectionTimeout
      |                             (30 s por padrão) -> 500
      v
 FILA 2: trava da sala              limite: lock_timeout (3 s)
      |  SELECT ... FOR NO KEY UPDATE       -> 409 recurso-ocupado
      v
 RN06, RN13, RN07, INSERT, COMMIT   -> 201 ou 409 conflito-de-horario
```

A conexão é obtida no início da transação, e o filtro JWT usa outra, antes, para carregar o usuário a cada requisição. Com o _pool_ cheio, uma requisição pode entrar na fila do Hikari duas vezes: uma no filtro e outra no serviço. Cada espera vai até o `connectionTimeout`, de 30 segundos por padrão, os mesmos 30 segundos que a Seção 11.4 mediu com o banco fora do ar. Se o tempo se esgota, o resultado é um `500 erro-interno`: pelo `GlobalExceptionHandler`, se a falha acontece no serviço, ou pelo `ErroForaDoMvcController`, se acontece no filtro.

O `lock_timeout` não as protege. Ele é um parâmetro da transação, aplicado pelo `SET LOCAL` dentro dela, e uma requisição que ainda espera uma conexão não tem transação, nem uma sessão do banco para si. Na rajada normal do Capítulo 14, a fila do _pool_ chegou a 14 requisições, e a espera mais longa por uma conexão foi de 0,77 segundo; no dia ruim, com o `connectionTimeout` já reduzido para 3 segundos, 119 das 150 requisições desistiram na fila do _pool_, com `500`.

**c) O que medir antes de mudar.**

Quatro números, cada um ligado a uma fila:

- **o tempo de posse da trava por transação**, que decide a velocidade da fila 2. Nenhuma métrica o mede diretamente; o Capítulo 14 o estimou pela duração de uma rajada aquecida (150 transações em menos de 0,24 segundo), e, no banco, o `log_lock_waits` do PostgreSQL registra toda espera por trava que passe do `deadlock_timeout`;
- **o tempo de obtenção de conexão e o número de _threads_ esperando o _pool_**, que mostram a fila 1 (`hikaricp_connections_acquire_seconds` e `hikaricp_connections_pending`, Seção 14.5);
- **a latência p95 do `POST /reservas`**, o que o usuário sente;
- **a contagem de `409` por tipo**, porque `conflito-de-horario` é demanda e `recurso-ocupado` é saturação (`reservas_conflitos_total{tipo=...}`, Seção 14.5).

Com eles na mão, as duas mudanças da pergunta mostram o seu efeito. Aumentar o _pool_ não acelera uma fila de uma linha só: apenas move a espera do _pool_ para a trava. A tabela da alínea a mostra isso no banco: com 50 ms de posse, 10 conexões e 30 conexões levaram os mesmos 7,8 segundos, mas a maior espera na trava subiu de 0,47 para 1,54 segundo, mais perto do limite de 3. O Capítulo 14 viu o mesmo na API: com o _pool_ de 30, a rajada não ficou mais rápida, e o dia ruim trocou `500` por `409 recurso-ocupado`. Aumentar o `lock_timeout` também não acelera nada: transforma `409 recurso-ocupado` em esperas mais longas, com a conexão presa durante a espera, e empurra a fila de volta para o _pool_. O que encurta as duas filas é encurtar o tempo de posse da trava, e é esse o número a medir primeiro.

### Próximos Passos de Evolução

- **Índice para a listagem administrativa.** O índice `(inicio, id)` da Análise de Trade-offs da Seção 11.3 está medido e pronto: a primeira página caiu de 74 ms para 0,094 ms, ao custo de 9,4 MB de índice e de uma escrita a mais em cada reserva. Vale criá-lo, em uma migration nova, quando a observabilidade do Capítulo 14 mostrar a rota entre as lentas de verdade.
- **`Retry-After` no `409 recurso-ocupado`.** O tipo já diz que repetir pode funcionar; o cabeçalho diria quando. Do lado do cliente, a resposta certa é a retentativa com recuo exponencial e um componente aleatório (_jitter_), para que 150 clientes recusados ao mesmo tempo não voltem todos no mesmo instante e recriem a fila que os recusou.
- **Recusa rápida sem entrar na fila.** Na abertura do auditório, quase todas as transações seguram a trava só para descobrir que o horário já foi tomado. Uma verificação da RN07 **sem** trava, antes da porta, recusaria com `409` quem chega depois do _commit_ do vencedor, sem entrar na fila da sala; a verificação sob a trava continua, porque é ela que garante a regra. O preço é uma consulta a mais para quem passa e uma ordem de respostas diferente: um pedido para uma sala inativa e já ocupada passaria a receber `conflito-de-horario`, e não `sala-inativa`. É uma otimização que só se justifica com os números da Pergunta 4 na mão.
- **O _pool_ e a falha rápida.** O Capítulo 14 reduziu o `connectionTimeout` para 3 segundos, alinhado ao `lock_timeout`, e mediu o efeito. O passo seguinte, a tradução da falta de conexão para `503` com `Retry-After`, está nos Próximos Passos daquele capítulo.
- **O _log_ dos erros esperados.** O Capítulo 14 desligou o `SqlExceptionHelper`, que registrava em `ERROR` cada `55P03` e cada `23505` tratados, e com isso o e-mail duplicado deixou de ir para o _log_. O que sobra é a disciplina: nenhuma mensagem do banco no `detail`, e nenhum dado pessoal nos eventos que a aplicação registra.
- **Paginação por cursor na listagem administrativa.** Se o volume crescer, o deslocamento (`offset`) fica mais caro a cada página. A paginação por cursor dos Próximos Passos do Capítulo 7 se aplica aqui com o mesmo índice `(inicio, id)` do primeiro item.
- **Os testes que este capítulo prometeu, e um a mais.** O Capítulo 12 levou o `23P01` até o _handler_ e transformou as corridas deste capítulo em testes repetidos a cada execução. A Pergunta 3 acrescenta um: rodar os testes de tradução contra um servidor com o `lc_messages` de produção, para que uma mudança de configuração do banco não desfaça, em silêncio, o que o código garante.
- **Reagendamento com troca de sala, se o produto insistir.** A Pergunta 2 deixou o desenho medido: a reserva, depois só a sala nova; ou as duas salas em ordem crescente de `id`, por uma porta que trave uma lista. A mudança começa pela revisão da RN09 e do ADR-006, e não pelo código.
