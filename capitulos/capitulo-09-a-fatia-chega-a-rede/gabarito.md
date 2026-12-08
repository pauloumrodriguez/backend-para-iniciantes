# Gabarito do Capítulo 9 — A Fatia Chega à Rede

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — O campo a mais

**a) Que a prioridade funciona.**

Um `201` para um pedido com `"prioridade": "alta"` diz à equipe de Paris que o pedido foi entendido **inteiro**. Ela concluiria, com razão, que as reservas dela têm prioridade, e talvez construísse um processo em cima disso ("as reuniões com a diretoria vão como alta"). O campo seria ignorado em silêncio, e a crença errada só apareceria no dia em que uma reserva de "alta prioridade" perdesse uma disputa. Pela Lei de Hyrum, a tolerância viraria um comportamento de que alguém depende.

**b) `fail-on-unknown-properties: true`.**

A linha fica em `spring.jackson.deserialization`, no `application.yml`. Com `false`, o padrão da biblioteca, o campo desconhecido seria descartado sem aviso.

**c) Remover campos de entrada passa a ser uma mudança incompatível.**

Com a entrada estrita, todo campo que a API deixa de aceitar quebra quem ainda o envia, e campos novos precisam chegar ao servidor **antes** de os clientes começarem a enviá-los. A evolução exige mais coordenação, e uma v2 fica mais provável. A Análise de *Trade-offs* da Seção 9.2 registra o limite da escolha: ela deixa de valer quando os clientes não podem ser atualizados no ritmo do servidor, como aplicativos instalados em milhões de aparelhos.

**d) Que tirem o campo, e que conversemos sobre a necessidade.**

A correção do lado deles é uma linha, e o `400` diz exatamente qual: "O campo prioridade não faz parte deste pedido.". A recusa está protegendo a equipe de uma promessa que a API não cumpre. Se prioridade for uma necessidade real, ela é uma regra de negócio nova, com perguntas a responder (quem pode pedir prioridade? ela desaloja reservas confirmadas?), e entra no catálogo como qualquer regra. E vale a recomendação do outro lado: ao **ler** as respostas, o cliente deve ignorar o que não conhece, para que um campo novo na saída não o quebre.

### Pergunta 2 — A regra na anotação

**a) `400` em vez de `422`, e a reação esperada muda.**

O pedido com o fim antes do início passaria a receber `400` do tipo `requisicao-invalida`, com o campo na lista `erros`, e sem o campo `regra`. Pela fronteira da Seção 1.5, `400` diz "o seu **programa** tem um defeito"; `422` diz "o seu **pedido** viola uma regra, mude o pedido". O cliente que decide por status e por `regra` perde o sinal de que se trata da RN03. E a mesma regra passaria a responder com dois códigos: `400` para o fim antes do início, `422` para o início no passado, que a anotação não alcança porque depende do relógio.

**b) Continuaria, e precisa continuar.**

O serviço é a única porta da regra para **todos** os chamadores: a rota HTTP, o reagendamento que vem no Capítulo 13, um leitor de arquivo como o da Pergunta 4 do Capítulo 6, os testes que chamam o serviço. A anotação só vale para quem chega pelo `@Valid` da camada Web. Tirar a RN03 do serviço faria a regra depender do canal. Mantê-la nos dois lugares cria duas implementações da mesma regra, com dois códigos de status, que podem divergir: a cópia do Capítulo 3.

**c) O que um campo, sozinho, permite julgar.**

O filtro 2 julga só o que se confere olhando um campo isolado: presença, tamanho, formato, um número maior que zero. Tudo o que depende de **outro campo, do relógio ou do banco** é regra de negócio e mora no serviço. "O fim vem depois do início" compara dois campos: é a RN03.

**d) Quando o cruzamento é sobre a forma da mensagem, e não sobre o domínio.**

Uma validação entre campos é defensável quando qualquer API do mundo recusaria a mensagem, sem saber nada do negócio. Exemplos: dois campos que só fazem sentido juntos ("envie `inicio` e `fim`, ou nenhum dos dois", em uma consulta com filtro opcional de período), ou dois campos mutuamente exclusivos ("informe a sala pelo número ou pelo nome, não os dois"). Nesses casos, a mensagem é malformada, e o `400` é a resposta certa. "O fim vem depois do início" não é desse tipo: é uma afirmação sobre o que uma reserva é.

### Pergunta 3 — O `500` depois da *migration*

**a) Porque a restrição quase nunca é acionada.**

No caminho normal, a trava da sala põe os pedidos em fila, e a RN07 recusa o derrotado antes de qualquer gravação: a restrição de exclusão **nunca** dispara pela API. Ela só dispara quando uma gravação contorna a trava, como um roteiro de importação ou uma rota nova que esqueceu `buscarComBloqueio`, e coincide com um pedido para a mesma sala e o mesmo horário. Nesse caso raro, o banco recusa a segunda gravação. Antes da V6, o *handler* encontrava `ex_reservas_sem_sobreposicao` no mapa e respondia `409` do tipo `conflito-de-horario`. Depois, o nome não está no mapa, e a resposta cai no caso geral: `500`.

O `500` é, portanto, sintoma de dois problemas, e não de um: a renomeação e uma escrita que não passa pela porta da trava. Vale procurar a segunda.

**b) `restricoesQueOHandlerTraduzExistemComEssesNomes`.**

O teste do `EsquemaDoBancoTest` consulta o catálogo do PostgreSQL e confere que as restrições do mapa existem com esses nomes. Com a V6 na suíte, ele falharia na esteira, antes da produção, que é o motivo de ele existir: transformar uma quebra silenciosa em falha. `gravacaoQueContornaATravaEBarradaPelaV4`, que espera `conflito-de-horario` para uma gravação que contorna a trava, também falharia.

**c) Porque o texto muda, e o campo não.**

A mensagem de erro do PostgreSQL é escrita no idioma configurado no servidor, e o texto pode mudar entre versões. Um servidor em português diz outra coisa que um em inglês, e um código que procurasse o nome no texto funcionaria em um ambiente e falharia no outro. O nome da restrição viaja em um **campo estruturado** do erro, igual em qualquer idioma e versão.

**d) Uma chave estrangeira violada é um defeito do sistema, e não do pedido.**

Antes de gravar, o serviço confere que a sala existe (`404`), e o dono é quem fez o pedido, uma conta que acabou de ser lida. Se a chave estrangeira recusa a gravação, alguma camada acima deixou passar o que devia ter barrado. Responder `404` ou `409` diria ao cliente que o erro é dele e esconderia o defeito da equipe. O `500` é a resposta honesta: o cliente recebe uma mensagem genérica, sem nomes de tabela, e o registro completo vai para o *log*, onde a equipe o encontra. O mesmo vale para os `CHECK`s: por isso nenhum deles está no mapa de traduções.

### Pergunta 4 — O painel da recepção

**a) Com várias chamadas, ou com uma rota nova.**

Com a API de hoje, o painel listaria as salas e, para cada uma, consultaria a agenda do dia: uma chamada por sala, e o painel montaria "a atual e a próxima" a partir da lista. A agenda, porém, não traz o dono, de propósito: expõe só início, fim e título (Seção 2.2). A listagem geral de reservas, de administrador, traz o identificador do usuário, e não o nome, e não há rota que devolva o nome de outro usuário. O REST atenderia com uma rota nova, sob medida, como `GET /api/v1/salas/ocupacao`, com a resposta no formato do painel. A desvantagem é essa: cada tela nova com necessidades próprias pede uma rota nova ao backend, ou muitas idas e voltas.

**b) Uma consulta sob medida, ao preço de um servidor mais complexo.**

O painel pediria, em uma única consulta, as salas com a reserva atual, a próxima e o nome do dono, exatamente com os campos que quer. O custo, pela Seção 9.3: resolvedores ingênuos fazem uma consulta por sala e mais uma por dono; limitar o custo de uma consulta arbitrária e **autorizar campo a campo** viram problemas do servidor (quem pode ver o nome do dono?); e as recusas passam a viajar em um `200`, fora da semântica do HTTP.

**c) Que GraphQL entra como camada de agregação, e não como substituto.**

A cláusula prevê "clientes com necessidades de dados divergentes (GraphQL como camada de agregação sobre os mesmos serviços)". A proposta de **migrar** a API vai além do que o ADR prevê: o REST continua sendo o contrato dos clientes que já existem, e o GraphQL, se vier, fica ao lado, chamando os mesmos serviços.

**d) Não.**

A cláusula fala de clientes, no plural, com necessidades divergentes. Um painel com uma necessidade específica é atendido por uma rota específica, com muito menos custo. A revisão se justifica quando o padrão aparece: rotas sob medida que se acumulam, cada tela nova esperando uma mudança no backend. E há uma pergunta anterior à tecnologia: mostrar em uma tela da recepção **quem** reservou cada sala contraria a decisão de expor o mínimo (Seção 2.2). Essa é uma decisão de produto, a ser tomada antes de qualquer rota.

### Próximos Passos de Evolução

- **Paginação por cursor.** As listas do livro usam página e tamanho. Em listas que crescem enquanto são percorridas, um cursor opaco ("depois da reserva 1.042") evita itens repetidos ou pulados.
- **Hipermídia (nível 3 de Richardson).** As respostas poderiam trazer links para as operações possíveis no estado atual: uma reserva futura traria os links de reagendar e cancelar; uma cancelada, nenhum. O cliente deixaria de reimplementar a matriz de operações da Seção 2.3.
- **Idempotência no `POST`.** Com a borda pronta, o cabeçalho `Idempotency-Key` dos Próximos Passos do Capítulo 1 tem onde ser implementado: um filtro que guarda a chave e a resposta original.
- **Limite de tamanho e de taxa por cliente.** Recusar corpos grandes demais e limitar pedidos por cliente protege a borda de abusos. O Capítulo 16 faz uma versão disso no *proxy*, para o *login*.
