# Gabarito do Capítulo 4 — Arquitetura de Aplicação: Camadas vs. Hexagonal vs. Clean

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam as regras de camadas da Seção 4.2 e o ADR-002 da Seção 4.5. Vale a convenção dos capítulos anteriores: "agora" é quinta-feira, 3 de dezembro de 2026, às 9h, no fuso institucional de São Paulo (`-03:00`).

### Pergunta 1 — O atalho do `GET`

A proposta é sedutora porque o diagnóstico está correto: hoje, `GET /api/v1/salas/{id}` é um dos dois sumidouros da API, e o método do serviço praticamente repassa a chamada. O erro está na conclusão. Um sumidouro não é um caminho inútil; é um caminho que **ainda** não precisou fazer nada, e que guarda o lugar onde as próximas regras vão morar.

**a) Regras violadas e compilação.**

_Regras violadas._ Três regras da Seção 4.2, e não apenas uma:

- **Camadas fechadas.** O controller pularia a camada de Serviço. A regra vale "inclusive em consultas simples" justamente porque a simplicidade de hoje não garante a simplicidade de amanhã, como mostra o item (c).
- **Entidades não saem da camada de Serviço.** O controller passaria a receber a entidade `Sala`, e a conversão para `SalaResponse` aconteceria fora do serviço (item b).
- **Fronteira transacional no serviço.** A leitura deixaria de acontecer dentro de uma operação de serviço, e a pergunta "em que transação esta sala foi lida?" passaria a ter, nesta rota, uma resposta diferente da que tem nas outras dezesseis.

Há ainda uma violação mais discreta: o `404` de uma sala inexistente. Hoje, a forma de dizer "esta sala não existe" (a exceção, a mensagem, o `type` do `ProblemDetail`) tem um dono, o `SalaService`. Com o atalho, o controller teria de transformar o resultado vazio do repositório em uma exceção por conta própria, e a API passaria a ter duas fontes para a mesma resposta.

_Compilaria?_ **Sim**, e essa é a parte mais instrutiva da pergunta. O `SalaRepository` tem visibilidade de pacote, mas o `SalaController` mora no **mesmo pacote**, `sala`. A visibilidade de pacote do Java defende a fronteira entre **módulos** (o `ReservaService`, em `reserva`, realmente não enxerga o `SalaRepository`), mas não a fronteira entre **camadas** de um mesmo módulo, porque, no livro, as camadas não são pacotes. É a lição do `ReservaRepository` vista pelo outro lado: a linguagem ajuda a defender a arquitetura, mas não a defende sozinha. A regra das camadas fechadas depende da revisão de código, que foi exatamente onde o atalho apareceu, e pode ser automatizada por um teste de arquitetura (Próximos Passos).

Seria possível transformar as camadas em subpacotes (`sala.web`, `sala.servico`, `sala.persistencia`) para que o compilador as defendesse? O efeito seria o oposto do desejado. Como a visibilidade de pacote não alcança subpacotes, o serviço precisaria ser público para ser chamado pelo controller, e o repositório precisaria ser público para ser usado pelo serviço. O `SalaRepository` voltaria a ficar visível para o módulo `reserva`, e o livro perderia a única proteção que o compilador oferece hoje.

**b) A conversão fora do serviço.**

Com o atalho, a conversão de `Sala` para `SalaResponse` iria para o único lugar que sobrou no caminho: o controller. E, hoje, ela **funcionaria**. A entidade `Sala` só tem colunas simples (nome, capacidade, localização, recursos e status) e nenhuma associação; o repositório executa a busca em uma transação curta própria, devolve a entidade completa, e o controller copia os campos sem precisar do banco. É justamente por funcionar que o atalho é perigoso. Os riscos aparecem depois:

- **A primeira associação quebra a rota.** Suponha que, na v2, cada sala passe a pertencer a um prédio, por meio de uma associação `LAZY` para uma nova entidade `Predio`, e que a resposta passe a trazer o nome do prédio. Com o _Open Session in View_ desligado, o controller tentaria ler uma associação cujo contexto de persistência já foi fechado, e a requisição falharia, tipicamente com uma `LazyInitializationException` transformada em `500`. A falha seria ruidosa e apareceria nos testes, que é o motivo de o livro desligar o mecanismo. O perigo está no "conserto" tentador: religar o mecanismo, ou trocar a associação para carga imediata (`EAGER`) em toda a aplicação, dois remédios piores do que a doença.
- **A conversão passaria a ter dois endereços.** As outras rotas de sala (`GET /salas`, `POST /salas`, `PUT /salas/{id}`) continuariam convertendo no serviço; a rota do atalho converteria no controller. Quando a `SalaResponse` ganhasse um campo, alguém precisaria lembrar de alterar os dois lugares, e, até que alguém percebesse, a API devolveria formatos diferentes para a mesma sala, conforme a rota.
- **A entidade fica a um passo da resposta.** Com a entidade nas mãos do controller, o próximo atalho ("por que copiar os campos, se posso devolver a própria `Sala`?") é curto. A Pergunta 4 mostra aonde ele leva.

**c) A sala inativa na v2.**

A nova regra é de negócio. Para um usuário comum, uma sala inativa deve se comportar como uma sala que não existe, ou seja, `404`, de forma coerente com `GET /salas`, que já lista apenas as salas ativas. Administradores continuam vendo qualquer sala.

_Sem o atalho._ A mudança cabe em um único lugar. O método de consulta do `SalaService` passa a receber "quem está pedindo" e, se a sala estiver inativa e quem pede não for administrador, lança a mesma exceção de "não encontrado". O controller muda uma linha, para repassar quem pede. A regra é testada sem HTTP, como qualquer regra de serviço. E, principalmente, a **agenda da sala** (`GET /salas/{id}/reservas`), que também identifica uma sala pelo `id`, reaproveita exatamente a mesma verificação, porque também passa pelo serviço.

_Com o atalho._ A regra precisaria ser escrita em algum ponto do caminho, e o único ponto que restou é o controller: uma regra de negócio na camada Web, testável apenas com requisições HTTP. A agenda continuaria passando pelo serviço, de modo que a regra teria de ser escrita duas vezes, em duas camadas diferentes, ou, o que é mais provável, ficaria em apenas uma delas. Um usuário comum receberia `404` ao pedir a sala inativa e `200` ao pedir a agenda da mesma sala, descobrindo pela porta lateral o que a porta da frente esconde. A alternativa honesta seria desfazer o atalho antes de implementar a regra, e a "economia" seria paga com juros.

A lição generaliza o que a Seção 4.2 disse sobre os sumidouros: **o método que hoje só repassa é o lugar reservado para a regra de amanhã.** Mantê-lo custa pouco; recriá-lo quando a regra chega custa caro.

**d) A regra 80/20.**

A conta da Seção 4.2 continua valendo: 2 sumidouros quase puros em 17 rotas, cerca de 12%, abaixo dos 20% que a heurística de Richards e Ford considera saudáveis. As camadas fechadas se justificam: em quase 90% das rotas, a camada de Serviço faz trabalho real, e a uniformidade das outras duas custa dois métodos curtos.

A existência de alguns sumidouros **não** é, por si só, um problema. Eles pagam a uniformidade (o mesmo caminho em toda rota), a conversão dentro da transação e o lugar reservado para as regras futuras, como mostrou o item (c). O capítulo até assumiu um sumidouro deliberado: `buscarComBloqueio`, que, para o `ReservaService`, apenas repassa a chamada ao repositório, mas funciona como a porta publicada do módulo `sala`. Os sinais de alerta são outros:

- **A proporção se aproximando de 80%.** Seria o caso de um sistema que fosse, essencialmente, um cadastro sobre tabelas, em que as camadas só existiriam para repassar dados. Ali, abrir camadas ou mudar de estilo faria sentido.
- **Nenhum sumidouro.** Paradoxalmente, também é suspeito: pode indicar regras de negócio escondidas nos controllers.
- **Sumidouros que crescem para o lado.** Um controller que "só repassa" e começa a acumular condicionais é o atalho do item (c) acontecendo em câmera lenta.

Por fim, a regra 80/20 serve para **avaliar o estilo como um todo**, e não como licença para abrir exceções rota a rota. Se o colega quisesse abrir a camada de Serviço para as consultas, a discussão correta seria uma mudança do ADR-002 (camadas abertas para leitura, com as suas consequências), e não uma exceção aprovada em revisão de código.

### Pergunta 2 — Onde mora esta linha?

Um método resolve todos os itens. Pergunte primeiro **de que tipo de trabalho** se trata (traduzir, decidir ou lembrar, Seção 4.1): a resposta escolhe a camada. Depois, pergunte **de quem é o dado** envolvido (Capítulo 3): a resposta escolhe o módulo. Quando nenhuma camada servir, provavelmente se trata de uma tarefa transversal, que mora na borda.

**a) Recusar com `400` uma data enviada sem offset.**
_Camada Web do módulo dono da rota (`reserva`, no `POST` e no `PUT` de reservas; `sala`, na consulta de disponibilidade), com a resposta escrita pelo `GlobalExceptionHandler`, do módulo `exception`._ É um problema de **formato**, e não de negócio. O campo é declarado como `OffsetDateTime` no DTO de entrada, e um texto sem offset não pode ser convertido nesse tipo: a falha acontece na leitura do JSON ou da _query string_, antes que qualquer serviço seja chamado, e vira o `400` que a Seção 1.6 descreveu. Nenhuma regra de negócio escreve essa linha; ela decorre do tipo escolhido para o DTO e da configuração de serialização, decidida no Capítulo 7 e montada no módulo `config` no Capítulo 8. Como consequência, a camada de Serviço nunca vê uma data ambígua, e as regras de período podem trabalhar com instantes sem se preocupar com o fuso de cada cliente.

**b) Verificar se Marina é a dona da reserva que tenta reagendar (RN08).**
_Camada de Serviço do módulo `reserva` (`ReservaService`)._ É uma **decisão** de negócio sobre um dado de `reserva`, e só pode ser tomada depois que a reserva é carregada, com trava, dentro da transação do reagendamento: o `PUT` trava a reserva, confere a RN08 e só então segue para a RN09 e para as demais regras (Capítulo 11). O serviço recebe, como parâmetro, o `id` e o papel de Marina, extraídos pelo controller; a comparação "a reserva é de quem pede, ou quem pede é administrador?" não precisa de nenhum objeto de segurança. A borda não poderia fazer esse trabalho: os filtros do módulo `security` sabem **quem** é Marina e **que papel** ela tem, mas não sabem de quem é a reserva 42, e não deveriam consultar as tabelas de reservas para descobrir. A borda verifica papéis sobre **rotas inteiras**; o que depende do dado é decisão do serviço.

**c) Travar a sala 3 durante a criação de uma reserva.**
_Três células, com três responsabilidades._ A **decisão** de travar, e o momento de fazê-lo (depois das regras de período, antes das regras de reserva), pertence à camada de Serviço de `reserva`, porque é o `ReservaService` quem conhece o caso de uso. A **forma** de travar pertence à camada de Serviço de `sala`: `SalaService.buscarComBloqueio` é a única porta para obter uma sala travada, e é ele quem responde `404` se a sala não existir. A **execução** pertence à camada de Persistência de `sala`: o `SalaRepository` emite o `SELECT ... FOR UPDATE`, sob o tempo limite de 3 segundos. A trava dura até o _commit_ da transação aberta pelo `ReservaService`, porque a chamada ao `SalaService` entra nessa transação, pela propagação padrão. É o exemplo mais completo do capítulo de uma única linha de comportamento distribuída pela grade sem perder o dono.

**d) Escolher o código `201` e montar o cabeçalho `Location`.**
_Camada Web do módulo `reserva` (`ReservaController`)._ Códigos de status e cabeçalhos são vocabulário do HTTP, e o serviço não conhece HTTP. O `ReservaService` devolve o `ReservaResponse`, que traz o `id` da reserva criada; o controller decide que uma criação responde `201` e monta o `Location` absoluto a partir da requisição atual, com o esquema, o _host_ e a porta que só a camada Web conhece. Se as reservas também chegassem por uma fila (Pergunta 3), não haveria `201` nem `Location`, e o serviço seria exatamente o mesmo.

**e) Converter os instantes de uma reserva para `OffsetDateTime` na resposta.**
_Camada de Serviço do módulo `reserva`, na conversão da entidade em `ReservaResponse`._ É a resposta que mais surpreende, porque parece trabalho de tradução, e traduzir é tarefa da camada Web. Mas a conversão de entidades em DTOs acontece dentro do serviço, com a transação aberta, por causa da regra "entidades não saem da camada de Serviço". Os instantes guardados na entidade (`Instant`, em UTC) viram `OffsetDateTime` no fuso institucional (`2026-12-07T10:00:00-03:00`, como em todos os exemplos do livro) no mesmo momento em que os outros campos são copiados. O item mostra que as camadas são definidas por responsabilidades e por regras de dependência, e não por uma lista rígida de tarefas: a camada de Serviço faz uma tradução **de modelo** (de entidade para DTO) porque é a única que pode fazê-la com segurança. O que ela nunca faz é tradução **de protocolo**: status, cabeçalhos e JSON.

**f) Contar os administradores ativos antes de desativar uma conta (RN15).**
_Camada de Serviço do módulo `usuario` (`UsuarioService`), com as travas e a contagem executadas pela camada de Persistência do mesmo módulo (`UsuarioRepository`)._ O dado (contas e papéis) é de `usuario`, e a decisão ("este é o último administrador ativo?") é uma regra de negócio. A contagem só é correta sob trava. Como mostrou a Pergunta 4 do Capítulo 2, com Ana e Bruno desativando um ao outro, o serviço trava os administradores ativos em ordem crescente de `id` antes de contar, na mesma transação, e a segunda operação enxerga a primeira. A outra metade da RN15, "a conta tem reservas pendentes?", **não** mora aqui: é uma pergunta sobre dados de `reserva`, e viaja pelo contrato `ConsultaReservasUsuario`, declarado em `usuario` e implementado em `reserva`.

**g) Responder `401` a um token expirado.**
_Borda: módulo `security`._ O filtro JWT verifica a assinatura e a validade do token antes de qualquer controller, e o `ProblemDetailAuthenticationEntryPoint` escreve a resposta `401` no formato `ProblemDetail`. A requisição **nunca chega à camada Web**, e por isso o `GlobalExceptionHandler`, que só enxerga as falhas ocorridas a partir dos controllers, não participa. É por essa razão que o módulo `security` tem os seus próprios tradutores de erro: a borda trabalha antes da grade.

**h) Decidir que um nome de sala duplicado é um `409`.**
_Duas decisões, em dois lugares._ Decidir que um nome repetido é um **conflito** é uma regra de negócio sobre um dado de `sala`: o `SalaService` verifica a unicidade e, se o nome já existir, lança a exceção de domínio de conflito. Decidir que um conflito se escreve **`409`** é uma tradução de protocolo, feita uma única vez, para todas as regras, pelo `GlobalExceptionHandler`, que também preenche o `type` do `ProblemDetail` (o identificador do nome duplicado é definido no Capítulo 7). O serviço diz **o que** aconteceu; a borda diz **como** isso se escreve em HTTP. Há ainda uma terceira linha, na Persistência: a restrição `UNIQUE` da coluna `nome`, que protege o caso de dois administradores cadastrando o mesmo nome ao mesmo tempo, quando a verificação prévia do serviço, sozinha, não basta. É o mesmo padrão do e-mail único da RN01.

A tabela resume as oito respostas:

| Responsabilidade                 | Módulo                                     | Camada                                 | Tipo de trabalho   |
| :------------------------------- | :----------------------------------------- | :------------------------------------- | :----------------- |
| a) `400` para data sem offset    | `reserva` (ou `sala`); `exception` escreve | Web                                    | Traduzir           |
| b) Dono da reserva (RN08)        | `reserva`                                  | Serviço                                | Decidir            |
| c) Travar a sala 3               | `reserva` decide; `sala` executa           | Serviço (ambos); Persistência (`sala`) | Decidir e lembrar  |
| d) `201` e `Location`            | `reserva`                                  | Web                                    | Traduzir           |
| e) `OffsetDateTime` na resposta  | `reserva`                                  | Serviço (conversão em DTO)             | Traduzir modelo    |
| f) Administradores ativos (RN15) | `usuario`                                  | Serviço; travas na Persistência        | Decidir e lembrar  |
| g) `401` para token expirado     | `security`                                 | Borda                                  | Autenticar         |
| h) Nome de sala duplicado        | `sala` decide; `exception` traduz          | Serviço e borda Web                    | Decidir e traduzir |

### Pergunta 3 — Uma segunda porta de entrada

**a) O novo componente.**

Um **consumidor de mensagens** (_listener_): um componente que recebe cada mensagem da fila, a converte em um pedido de criação de reserva e chama o `ReservaService`. Ele mora no módulo `reserva`, porque traduz pedidos sobre reservas, e ocupa **a mesma posição do `ReservaController`**, ao lado dele:

```text
            Cliente HTTP                      Sistema acadêmico
                 │                                    │
      borda: security (JWT)               fila (canal autenticado)
                 │                                    │
 ENTRADA  ┌──────▼─────────────┐           ┌──────────▼───────────┐
          │ ReservaController  │           │ consumidor da fila   │◀─ novo
          │ HTTP vira DTO      │           │ mensagem vira DTO    │
          └─────────┬──────────┘           └──────────┬───────────┘
                    └───────────────┬─────────────────┘
 SERVIÇO                 ┌──────────▼──────────┐
                         │   ReservaService    │◀─ inalterado
                         └──────────┬──────────┘
 PERSISTÊNCIA            ┌──────────▼──────────┐
                         │  ReservaRepository  │
                         └─────────────────────┘
```

O diagrama revela o que a camada Web sempre foi: a camada de **entrada**, ou de apresentação, no vocabulário clássico, aquela que traduz um protocolo externo em chamadas de serviço. Até agora ela tinha um único protocolo, o HTTP. O consumidor de mensagens é o segundo, e faz o mesmo trabalho que o controller: lê a mensagem, valida o formato, recusa o que estiver mal formado, descobre quem está pedindo (item c) e chama **uma** operação de serviço. Ao módulo `config` cabe a infraestrutura: a conexão com o intermediário de mensagens e o registro do consumidor, do mesmo modo que ele já monta a cadeia de filtros de segurança.

O `ReservaService` **não muda**. As regras de período, a trava da sala, as regras de reserva, a transação e a conversão em DTO continuam onde estão e valem igualmente para as duas portas. O que muda é o que acontece **em volta** dele, e convém não subestimar esse trabalho:

- **Erros sem HTTP.** Um conflito de horário não vira `409` para ninguém, porque não há resposta HTTP. O consumidor recebe a mesma exceção de domínio e decide o que fazer: publicar uma mensagem de recusa ao sistema acadêmico, com a regra violada, ou desviar a mensagem para uma fila de mensagens com falha (_dead-letter queue_), para análise. As exceções de domínio, que não conhecem HTTP, servem às duas portas sem alteração.
- **Entregas repetidas.** Como a Pergunta 4 do Capítulo 3 mostrou, uma fila entrega cada mensagem **pelo menos** uma vez. Uma reserva entregue de novo bateria na RN07 contra a sua própria primeira cópia e seria recusada por conflito. A duplicata não aconteceria, mas o sistema acadêmico receberia uma recusa enganosa para um pedido que, na verdade, foi atendido. O consumidor precisa reconhecer as repetições pelo identificador da mensagem, como o consumidor idempotente daquela pergunta.

**b) As decisões que tornam a mudança barata.**

Quatro decisões do capítulo fazem o trabalho:

1. **Serviços sem tipos HTTP.** O `ReservaService` recebe um DTO de entrada, que é apenas um registro de dados, e devolve um DTO de saída. O consumidor consegue produzir o primeiro e simplesmente ignorar o segundo.
2. **Quem está pedindo como parâmetro.** O serviço não pergunta a ninguém quem é o usuário; recebe a resposta pronta, e o consumidor pode obtê-la de outra fonte (item c).
3. **Regras no serviço, e não no controller.** Graças às camadas fechadas, não há regra escondida no `ReservaController` que o consumidor precise copiar. Se as regras de período morassem no controller, o primeiro dia da integração seria o dia de duplicá-las.
4. **Erros de negócio sem HTTP.** O serviço diz "conflito", e não "`409`"; cada porta traduz o fato para o seu próprio vocabulário.

Agora, o contrafactual. _Se o `ReservaService` recebesse o objeto da requisição HTTP_, para ler os campos ou os cabeçalhos, o consumidor teria duas saídas, ambas ruins: fabricar uma requisição HTTP falsa para cada mensagem, um artifício frágil que mente sobre a origem do pedido, ou escrever um segundo serviço, com uma segunda cópia de todas as regras, destinada a divergir da primeira (a Pergunta 1 do Capítulo 3 mostrou como).

_Se o serviço lesse o usuário autenticado diretamente do contexto de segurança_, o problema seria mais traiçoeiro, porque o código compilaria e passaria em todos os testes da API. O contexto de segurança é preenchido pelo filtro JWT a cada requisição, e fica associado à própria _thread_ que a atende. Na _thread_ do consumidor de mensagens não há filtro nem requisição, e o contexto estaria vazio. O serviço falharia ao procurar o usuário ou, pior, alguém "resolveria" a falha preenchendo o contexto com uma autenticação forjada, fazendo cada mensagem se passar por um _login_ que nunca aconteceu. A regra de negócio ficaria dependente de um detalhe do _framework_ de segurança, invisível na assinatura do método.

**c) Quem está pedindo, quando ninguém fez _login_.**

A pergunta não tem resposta técnica: é uma decisão de negócio, que a arquitetura apenas torna explícita. Como "quem está pedindo" é um parâmetro, alguém precisa preenchê-lo, e não há como adiar a conversa. Há dois desenhos razoáveis, e eles afetam as regras de formas diferentes.

_Desenho 1: uma conta técnica para o sistema acadêmico._ A instituição cadastra uma conta própria para a integração, e o consumidor a informa como quem pede em todas as mensagens.

- **RN08:** a conta técnica é dona das reservas que cria. Pode reagendá-las e cancelá-las pela fila, e não pode tocar nas reservas de Marina. Os professores não alteram as reservas das turmas pela API (só um administrador pode, ou o próprio sistema acadêmico), o que provavelmente é o desejado: a fonte da verdade sobre as turmas é o sistema acadêmico.
- **RN10:** a auditoria continua dizendo a verdade. As reservas têm um dono identificável e, se o sistema acadêmico cancelar uma delas, `cancelado_por_id` registra a conta técnica, com o motivo informado na mensagem.
- **O papel deve ser `ROLE_USER`, e não `ROLE_ADMIN`.** Pelo princípio do menor privilégio, um defeito no sistema acadêmico não deve conseguir cancelar a reserva de qualquer pessoa. E há um motivo mais sutil: como administradora, a conta técnica entraria na contagem da RN15, e o sistema poderia ficar com "um administrador ativo" que não é uma pessoa, esvaziando a regra que existe para garantir que alguém consiga administrá-lo.

_Desenho 2: em nome do professor._ A mensagem traz a identificação do professor de cada turma, e o consumidor o informa como quem pede. As reservas aparecem em `GET /reservas/minhas` do professor, que pode cancelá-las pela API. O preço é de confiança: o sistema passa a aceitar a palavra de outro sistema sobre **quem** está pedindo, sem que essa pessoa tenha apresentado credenciais. A fila vira uma fronteira de autenticação e precisa ser protegida como tal. Na RN10, `cancelado_por_id` registraria o professor como autor de cancelamentos feitos, na verdade, pelo sistema acadêmico: uma versão branda da trilha de auditoria que mente, da Pergunta 1 do Capítulo 3.

Os dois desenhos esbarram em uma regra fácil de esquecer: a **RN12**. Na API, é o filtro do módulo `security` que recusa contas desativadas. A porta da fila não tem esse filtro, e o consumidor precisa verificar, ele mesmo, que a conta informada como quem pede existe e está ativa. Sem isso, uma conta desativada (a do professor, ou a própria conta técnica, desativada por um administrador) continuaria criando reservas pela porta lateral.

O livro recomendaria o primeiro desenho, mais simples e mais honesto na auditoria. Mas o ponto central é outro: **uma nova porta de entrada precisa da sua própria borda.** Tudo o que o módulo `security` faz pela API (autenticar o canal, identificar quem pede, recusar contas inativas) precisa de um equivalente na fila, e as regras de negócio só ficam corretas se esse equivalente existir.

**d) Revisitar o ADR-002?**

_Revisitar, sim; migrar, provavelmente não._ A primeira cláusula do "Quando revisitar" descreve exatamente este cenário: "uma segunda porta de entrada com fluxo próprio, como mensagens de outro sistema". A cláusula cumpre o seu papel: avisa que uma premissa da decisão ("uma única porta de entrada") deixou de valer, e que a decisão deve ser reavaliada **com os fatos novos**. Revisitar não é o mesmo que reverter. Os fatos novos, confrontados com os argumentos do capítulo:

- **O benefício principal do hexágono já foi obtido.** A arquitetura hexagonal promete um núcleo alcançável por vários adaptadores de entrada. O item (a) mostrou que o `ReservaService` já funciona como esse núcleo: a segunda porta custou um consumidor e nenhuma mudança nas regras. As decisões que o ADR-002 tomou quase de graça (serviços sem HTTP, quem pede como parâmetro, exceções sem HTTP) são exatamente as que fazem um serviço em camadas se comportar como uma porta de entrada.
- **O argumento mais forte contra o hexágono não mudou.** O sistema continua com um único banco, e o RNF01 continua dependendo da semântica dele. A independência do banco continuaria ilusória.
- **As outras duas cláusulas continuam em silêncio.** As regras não cresceram a ponto de merecer um modelo próprio, e ninguém precisa trocar de banco.

O resultado provável da revisão é um **ADR novo**, que registre as decisões que a integração realmente exige (o canal, a identidade de quem pede, o tratamento de erros e de repetições), e uma nota no ADR-002 dizendo que a camada Web passou a ser uma camada de entrada com dois tradutores. A migração ganharia força se a fila trouxesse, de fato, um **fluxo próprio**: por exemplo, se o sistema acadêmico enviasse a grade inteira de um semestre em uma única mensagem, exigindo uma criação em lote com regras de falha parcial que a API não tem, ou se novas portas continuassem a surgir (arquivos noturnos, uma linha de comando administrativa), cada uma com as suas necessidades. Mesmo então, a migração não precisaria ser total. Como os módulos só se falam pela camada de Serviço, o módulo `reserva` poderia adotar portas e adaptadores sozinho, sem que `sala` e `usuario` percebessem.

### Pergunta 4 — A entidade na resposta

A proposta ataca um custo real, as linhas que copiam campos das entidades para os DTOs. Mas troca um custo visível por custos invisíveis, e cada item a seguir revela um deles.

**a) O que `GET /api/v1/auth/me` passaria a expor.**

A rota serializaria a entidade `Usuario` inteira: `id`, `nome`, `email` e `papel`, que o `UsuarioResponse` já expõe, e também `ativo`, `criadoEm`, `atualizadoEm` e, sobretudo, `senhaHash`, o _hash_ BCrypt da senha de Marina. A regra violada é a **RN02**, armazenamento seguro de senha.

Alguém poderia objetar que o _hash_ não é a senha, e que a RN02 proíbe apenas o texto plano. A objeção esquece para que o _hash_ existe. Ele existe para que um vazamento do banco **não** entregue as senhas de imediato: o atacante precisa testar candidatas uma a uma, e o BCrypt foi desenhado para tornar cada teste lento. Mas esse ataque acontece na máquina do atacante, sem limite de tentativas e sem deixar rastro no sistema, e senhas fracas caem depressa. Publicar o _hash_ pela API é entregar, voluntariamente e uma conta por vez, o material de um vazamento do banco. E "uma conta por vez" é otimista: respostas ficam registradas em _logs_ de _proxies_, guardadas em caches, copiadas para ferramentas de depuração. O espírito da RN02 é que o segredo da senha **nunca sai do servidor**, em forma nenhuma.

"Basta marcar o campo para que a serialização o ignore", responderia o desenvolvedor. A marcação resolveria o `senhaHash`, mas não o problema. Ela funciona como uma **lista de bloqueio**: tudo sai, exceto o que alguém lembrou de esconder. Cada coluna nova nasce pública, e a segurança passa a depender, para sempre, da memória de cada pessoa que altera a tabela. O DTO funciona como uma **lista de permissão**: nada sai, exceto o que alguém decidiu mostrar. Em segurança, o comportamento seguro deve ser o padrão.

**b) `GET /api/v1/reservas/minhas` e a carga `LAZY`.**

Cada `Reserva` devolvida pelo serviço carregaria, no lugar da sala e do dono, **substitutos** (_proxies_): objetos que o Hibernate cria para representar uma entidade ainda não lida do banco, e que só a buscam quando alguém acessa os seus dados (Capítulo 6).

_Com o_ Open Session in View _desligado._ O serviço termina, a transação é confirmada e o contexto de persistência é fechado. Em seguida, já na camada Web, a serialização chega ao campo `sala` da primeira reserva e tenta ler os dados do substituto. Sem contexto de persistência, não há como buscá-los: a serialização falha, tipicamente com uma `LazyInitializationException`, e Marina recebe um `500`. É uma falha ruidosa, que aparece no primeiro teste de integração da rota, e é exatamente o que o livro deseja: com o mecanismo desligado, um erro de arquitetura vira um erro visível.

_Com o mecanismo ligado._ A rota "funciona", e esse é o problema. O contexto de persistência continua aberto durante a serialização, e cada substituto tocado dispara uma consulta, fora da transação do serviço, enquanto a requisição segura uma conexão do _pool_ até o fim da resposta. Numa página de 20 reservas de Marina distribuídas por, digamos, 8 salas, a rota faria a consulta da página, a contagem da paginação, uma consulta para carregar Marina (o mesmo dono em todas as reservas, carregado uma única vez) e uma para cada sala distinta: 11 consultas onde 2 bastariam. É o problema N+1 do Capítulo 6, escondido na camada Web, onde nenhum revisor o procuraria. E há um agravante: a entidade `Usuario` seria serializada dentro de cada reserva, e o `senhaHash` de Marina, o problema do item (a), apareceria 20 vezes na mesma resposta.

**c) A v2: `telefone` e `assunto`.**

_Sem DTOs:_

- **`telefone`.** A nova coluna vira um novo atributo da entidade e, no mesmo _deploy_, um novo campo em toda resposta que serialize um `Usuario`: `/auth/me` e, com o mecanismo ligado, cada reserva de cada listagem. Um dado pessoal começa a sair pela API sem que ninguém tenha decidido isso, e sem que alguém tenha perguntado quem pode vê-lo: um problema de LGPD criado por uma _migration_. Para os clientes, a mudança é aditiva e não quebra nada; para a instituição, é um vazamento.
- **`assunto`.** Ao renomear a coluna, a equipe renomeia o atributo da entidade para manter o código coerente com o banco, e o campo `titulo` desaparece de todas as respostas, substituído por `assunto`. Todo cliente que lia `titulo` passa a não receber nada, sem aviso. Se as requisições também usassem entidades, seria pior: os clientes continuariam enviando `titulo`, um campo que deixou de existir, e as reservas passariam a ser recusadas ou criadas sem título, conforme a configuração. Uma refatoração interna, feita por bons motivos, quebrou o contrato público. (Seria possível manter o nome antigo do atributo e apenas apontá-lo para a coluna nova, mas isso só desloca o problema: o código passaria a mentir sobre o banco para proteger a API.)

_Com DTOs:_

- **`telefone`.** Nada acontece na API. O campo só aparece se alguém o acrescentar ao `UsuarioResponse`, uma decisão explícita e revisável, em que a pergunta "quem pode ver o telefone de quem?" tem a chance de ser feita.
- **`assunto`.** A entidade muda, e o `ReservaResponse` continua com `titulo`. A única linha alterada é a da conversão, que passa a copiar o atributo novo para o campo antigo. Os clientes não percebem nada. Se a instituição quiser que a API também diga `assunto`, essa é uma decisão de **contrato**, tomada com as ferramentas de evolução de contrato do Capítulo 7, e não um efeito colateral de uma _migration_.

A comparação resume a função do DTO: ele separa a forma como **guardamos** os dados da forma como **prometemos entregá-los**, e permite que cada uma evolua no seu próprio ritmo.

**d) Repetição de conhecimento ou de forma?**

De **forma**. O princípio DRY (_Don't Repeat Yourself_), formulado por Andy Hunt e Dave Thomas em _O Programador Pragmático_, não diz "nunca escreva duas classes parecidas". Diz que **cada peça de conhecimento** deve ter uma representação única e autoritativa no sistema. A entidade `Reserva` e o `ReservaResponse` se parecem, mas representam conhecimentos diferentes:

|                          | Entidade `Reserva`                                  | `ReservaResponse`                           |
| :----------------------- | :-------------------------------------------------- | :------------------------------------------ |
| **Representa**           | Como uma reserva é guardada                         | O que a API promete aos clientes            |
| **Muda quando**          | O esquema do banco muda (Caps. 6 e 8)               | O contrato da API muda (Cap. 7)             |
| **Quem sente a mudança** | O módulo `reserva`                                  | Todos os clientes da API                    |
| **Sala e dono**          | Associações `LAZY` com `Sala` e `Usuario`           | Apenas `salaId` e `usuarioId`               |
| **Instantes**            | `Instant`, em UTC                                   | `OffsetDateTime`, no fuso institucional     |
| **Auditoria**            | `criado_em`, `atualizado_em`, autor do cancelamento | Apenas `motivoCancelamento` e `canceladoEm` |

A tabela mostra que os dois **já são diferentes hoje**, antes de qualquer v2. A semelhança está nos nomes de alguns campos, e não no que eles significam nem no momento em que mudam. Robert C. Martin chama esse fenômeno de **duplicação acidental**: dois trechos que parecem iguais agora, mas que mudam por motivos diferentes e vão divergir com o tempo. Eliminá-la, fundindo os dois, acopla duas decisões independentes, e o item (c) mostrou o resultado.

Repetição de conhecimento é outra coisa. Seria escrever a definição de "reserva pendente" (`CONFIRMADA` e `fim > agora`) em dois lugares, ou copiar a fórmula de conflito da RN07 para outro módulo, como na Pergunta 1 do Capítulo 3. Ali, as duas cópias representam **a mesma** regra: quando a regra mudar, as duas **precisam** mudar juntas, e esquecer uma delas é um defeito. É essa a duplicação que o DRY combate.

A distinção importa porque o DRY mal aplicado produz exatamente o mal que deveria evitar. Quem elimina repetição de forma em nome do DRY cria **acoplamento**: duas coisas que mudariam separadamente passam a mudar juntas, e uma mudança no banco vira uma mudança no contrato. O custo da separação, as linhas que copiam campos, é real e é aceito conscientemente. O Capítulo 5 o reduz com os `record`s do Java e com uma conversão concentrada em um único lugar por DTO, e os Próximos Passos discutem ferramentas que geram esse código automaticamente.

### Próximos Passos de Evolução

- **Testes de arquitetura para as camadas.** Os Próximos Passos do Capítulo 3 apresentaram o ArchUnit e o Spring Modulith para as regras entre módulos. As regras deste capítulo também podem virar testes que quebram o _build_: "controllers só chamam serviços do próprio módulo" (o atalho da Pergunta 1, que o compilador aceita); "nenhuma classe fora de `reserva` usa o `ReservaRepository`" (a regra que a visibilidade de pacote não alcança); "nenhum serviço depende de tipos do Spring Web" (a decisão que barateou a segunda porta da Pergunta 3); "nenhum controller referencia uma entidade" (a Pergunta 4). O ArchUnit tem uma API própria para arquiteturas em camadas, em que se declaram as camadas e quem pode acessar cada uma. O Spring Modulith complementa a verificação pelo outro lado: por padrão, considera o pacote-base de cada módulo como a sua interface pública e os **subpacotes como internos**, o inverso da visibilidade do Java. Com ele, as regras de `reserva.validacao` ficariam protegidas contra o uso por outros módulos; o `ReservaRepository`, que mora no pacote-base, ainda exigiria uma regra explícita.
- **Mapeamento automático com MapStruct vs. mapeamento manual.** O MapStruct gera, durante a compilação, o código que copia os campos entre entidades e DTOs, a partir de uma interface que declara as conversões. Ao contrário dos mapeadores baseados em reflexão, que descobrem os campos em tempo de execução e tendem a revelar os erros só quando a rota é chamada, ele produz código Java comum, sem custo extra em execução, e pode ser configurado para **recusar a compilação** quando um campo do DTO ficar sem origem. O renomeio de `titulo` da Pergunta 4 viraria um erro de compilação, e não uma resposta sem título. _Ganhamos_ menos código repetitivo e conversões padronizadas. _Sacrificamos_ visibilidade: as conversões com lógica (de `Instant` para `OffsetDateTime` no fuso institucional, de associação para `id`) exigem configurações próprias, e a convenção "mesmo nome, mesmo campo" esconde justamente a decisão que o DTO existe para tornar explícita. O livro mantém o mapeamento manual: com pouco mais de uma dúzia de DTOs, cada conversão é curta, legível e testável, e o leitor vê exatamente o que sai pela API. Com centenas de DTOs, a balança se inverte.
- **Projeções de leitura.** As rotas de consulta não precisam carregar entidades completas para depois copiá-las. O Spring Data permite que o repositório devolva **projeções**, interfaces ou `record`s com apenas os campos necessários, montados pela própria consulta. Em listagens como `GET /reservas/minhas`, isso elimina a conversão e, de quebra, a possibilidade do N+1 da Pergunta 4. O preço é que a camada de Persistência passa a conhecer formatos pensados para a leitura. Separar o modelo de escrita (entidades, com regras e travas) do modelo de leitura (projeções) é um primeiro passo na direção do CQRS, que o Capítulo 5 discute.
- **A segunda porta de entrada, na prática.** O consumidor da Pergunta 3 tem suporte pronto no ecossistema Spring (Spring for Apache Kafka e Spring AMQP, para o RabbitMQ). A parte difícil não é a biblioteca: é a borda que a fila precisa ter (canal autenticado, identidade de quem pede, contas inativas recusadas), o consumidor idempotente e a política para mensagens que falham repetidamente.
- **A arquitetura declarada no código.** O projeto jMolecules oferece anotações e tipos para declarar, no próprio código, o papel de cada classe na arquitetura (camada, porta, adaptador, agregado), e se integra ao ArchUnit para verificar as regras correspondentes. A documentação arquitetural deixa de viver apenas nos diagramas e nos ADRs e passa a ser conferida a cada _build_.
- **Migração incremental, se o ADR-002 for revisto.** Se as cláusulas "Quando revisitar" um dia dispararem de verdade, a migração para portas e adaptadores não precisa ser um grande projeto. Como os módulos só se falam pela camada de Serviço, cada módulo pode migrar sozinho, começando por aquele que tiver mais portas de entrada, sem que os outros percebam. É mais um dividendo da regra "uma porta por módulo" da Seção 4.2.
