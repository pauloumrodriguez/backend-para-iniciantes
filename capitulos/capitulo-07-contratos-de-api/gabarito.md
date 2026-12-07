# Gabarito do Capítulo 7 — Contratos de API: REST + JSON + OpenAPI vs. GraphQL vs. gRPC

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam as convenções de recursos da Seção 7.2, a política de entrada e os limites da Seção 7.3, a paginação da Seção 7.4, o catálogo de tipos de problema da Seção 7.5, as regras de compatibilidade da Seção 7.6, o esquema GraphQL da Seção 7.7 e o ADR-005 da Seção 7.8. Vale a convenção dos capítulos anteriores: "agora" é quinta-feira, 3 de dezembro de 2026, 9h em São Paulo.

### Pergunta 1 — A lista da v1.1

A pergunta treina a classificação da Seção 7.6, mas a lição está em outro lugar: **quase toda mudança incompatível tem uma forma compatível**, e o trabalho de quem cuida do contrato é encontrá-la antes de pensar em v2.

**a) Classificação.**

| Pedido                                            | Classificação                                 | Justificativa                                                                                                                   |
| :------------------------------------------------ | :-------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------ |
| (a) `salaNome` no `ReservaResponse`               | Compatível                                    | Campo novo na resposta; clientes são leitores tolerantes                                                                        |
| (b) `descricao` opcional no `CriarReservaRequest` | Compatível                                    | Clientes antigos não o enviam                                                                                                   |
| (c) renomear `numeroParticipantes`                | Incompatível                                  | Na resposta, um campo some; no pedido, o nome antigo vira campo desconhecido (`400`)                                            |
| (d) remover `recursos` dos pedidos de sala        | Incompatível (com entrada estrita)            | Quem ainda o envia passa a receber `400`                                                                                        |
| (e) status `PENDENTE_APROVACAO`                   | Depende                                       | Formalmente compatível, porque o contrato avisa que enums crescem; na prática, muda o significado de "reserva que ocupa a sala" |
| (f) `size` máximo de 100 para 50                  | Formalmente compatível; na prática, arriscado | A normalização reduz o tamanho sem erro, e a resposta mostra `tamanho: 50`; pela Lei de Hyrum, algum cliente assumiu 100        |

**b) O que entra na v1.1, o que exige v2 e o que pode ser reformulado.**

- **(a) entra na v1.1.** O contrato muda de forma compatível; o custo está no servidor (veja o fim desta resposta). É, aliás, a mudança que o Capítulo 11 faz.
- **(b) entra na v1.1, mas só no `POST`.** O cuidado está no `PUT`. Se `descricao` também entrar no `AtualizarReservaRequest`, um cliente antigo, que não conhece o campo, passa a **apagar** a descrição a cada reagendamento, porque o `PUT` substitui a representação e o campo ausente vale `null`. A forma da mensagem continua compatível; o efeito, não. Para levar a descrição ao reagendamento sem esse risco, a saída é uma operação própria (por exemplo, `PATCH /reservas/{id}/descricao`) ou esperar a v2.
- **(c) não precisa de v2, e talvez nem deva acontecer.** É uma mudança cosmética, e o custo de qualquer forma dela recai sobre todos os clientes. Se a equipe insistir, a forma compatível tem dois passos: a resposta passa a trazer **os dois** campos (`numeroParticipantes` e `participantes`, com o mesmo valor), e o pedido passa a **aceitar os dois** nomes (no Jackson, `@JsonAlias`), com o antigo marcado como depreciado no OpenAPI. A remoção do nome antigo, essa sim, só na v2.
- **(d) reformular.** Durante o prazo de depreciação, o campo continua aceito nos pedidos, marcado como `deprecated: true` no esquema; só deixa de ser aceito na v2. Se `recursos` passar a ser cadastrado por outra rota, o campo nos pedidos de sala vira um apelido para ela até lá.
- **(e) entra apenas com anúncio prévio e com o domínio redesenhado.** O contrato da v1 avisou que enums crescem, e clientes bem escritos tratam um valor desconhecido como desconhecido. Mas o valor novo é uma mudança de **domínio** antes de ser uma mudança de contrato: uma reserva pendente ocupa a sala? A RN07 e o índice parcial do Capítulo 6 filtram `status = 'CONFIRMADA'` como literal; as RN11, RN14 e RN15 falam em reservas "pendentes" no sentido de futuras. Tudo isso precisa ser decidido antes, e o anúncio precisa vir com antecedência.
- **(f) entra na v1.1 com anúncio.** Clientes que leem `tamanho` e `totalPaginas` não percebem nada; clientes que pediam 100 e calculavam as páginas por conta própria passam a pular metade dos itens. O anúncio, com prazo, é o que separa uma mudança compatível de uma surpresa.

**c) Como anunciar uma depreciação, e por que (d) depende da política.**

Um **campo** ou uma **operação** depreciados são marcados com `deprecated: true` no documento OpenAPI, ganham uma nota na descrição com a data prevista de remoção e aparecem nas notas de versão do `info.version` novo (`1.1.0`). Os cabeçalhos `Deprecation` (RFC 9745) e `Sunset` (RFC 8594) servem quando o que vai deixar de existir é um **recurso** ou uma **versão inteira**: toda resposta da v1 passa a levá-los quando a v2 for anunciada. Para quem integra, o essencial é que o aviso esteja no próprio contrato, e não só em um e-mail.

O pedido (d) seria compatível com a política padrão do Spring, porque um campo desconhecido é ignorado: o cliente antigo continuaria enviando `recursos`, e o servidor o descartaria em silêncio. Com a política do livro, o mesmo cliente recebe `400`. É exatamente o custo que a Análise de Trade-offs da Seção 7.3 nomeou: a entrada estrita transforma a remoção de um campo de entrada em uma mudança incompatível. Vale reparar que a política padrão tornaria (d) compatível de um jeito perigoso: o cliente acharia que os recursos foram gravados.

**O custo de (a) no banco.** É a Pergunta 3 do Capítulo 6 vista do outro lado da fronteira. O `ReservaResponse` com `salaNome` exige o nome da sala de cada reserva. Com as associações `LAZY`, a conversão de uma página de 20 reservas em 8 salas dispararia até 8 consultas extras (o N+1), e trocar para `EAGER` espalharia o problema por todas as consultas. A correção é pedir o nome **na própria consulta** da listagem, com um grafo de entidades (a escolha do Capítulo 11), um `join fetch` ou uma projeção, mantendo duas consultas por página (os dados e a contagem). O contrato ganha um campo; o repositório ganha uma consulta escrita para a pergunta nova.

### Pergunta 2 — Os dois campos a mais

**a) A agenda corporativa tenta mudar a sala.**

_Com a política do livro:_ `400 requisicao-invalida`, com o `detail` "O campo salaId não faz parte deste pedido." e sem a lista `erros`, que é da Bean Validation e da ordenação. O corpo é recusado na **leitura**, antes da Bean Validation e de qualquer serviço; nenhuma transação começa, e a reserva 42 continua na sala 3. A integração falha no primeiro teste.

_Com a política padrão do Spring:_ `200 OK`. O `salaId` é ignorado, os outros campos são iguais aos atuais, e a resposta traz `"salaId": 3`. A integração registra sucesso.

A política padrão é a mais perigosa, porque **o erro não desaparece, só muda de lugar e de hora**. Em vez de um `400` durante o desenvolvimento da integração, há uma reunião marcada na sala errada, descoberta na segunda-feira às 10h, com seis pessoas na porta da sala 5, que ninguém reservou. Uma integração cuidadosa compararia o `salaId` da resposta com o pedido, mas a política padrão conta com esse cuidado para não perder dados; a do livro, não.

_Como a integração deveria mudar a sala._ O `PUT` nunca troca de sala (RN09), e o capítulo explica por quê: mudar de sala é cancelar uma reserva e criar outra. A ordem importa:

1. `POST /api/v1/reservas` para a sala 5, no mesmo horário. Se a sala 5 estiver ocupada, a resposta é `409 conflito-de-horario`, e Marina continua com a sala 3; nada foi perdido.
2. Só com o `201` em mãos, `PATCH /api/v1/reservas/42/cancelamento`, com um motivo como `"Mudança para a sala 5"`.

Criar primeiro e cancelar depois garante que Marina nunca fica sem sala. As duas operações não são atômicas: se o cancelamento falhar (por exemplo, com `409 recurso-ocupado`), Marina terá, por um momento, duas reservas, em salas diferentes, o que nenhuma regra proíbe. A integração repete o cancelamento até conseguir.

**b) O erro de digitação de Bruno.**

_Com a política do livro:_ `400`, com o `detail` "O campo recurso não faz parte deste pedido.". Os recursos da sala 3 ficam intocados.

_Com a política padrão:_ o campo `recurso` é ignorado, e o campo certo, `recursos`, chega **ausente**. Pela semântica do `PUT`, a representação enviada substitui a anterior, e `recursos` passa a valer `null`: os recursos da sala 3 são **apagados**. A resposta é `200 OK`, com `"recursos": null` no corpo, o único sinal do problema, visível apenas para quem ler a resposta com atenção.

**c) "Um servidor deve ser liberal no que aceita."**

A Lei de Postel nasceu na interoperabilidade dos primeiros protocolos da internet, e a própria comunidade que a formulou revisou o seu alcance: a RFC 9413 (2023), sobre a manutenção de protocolos robustos, mostra como a tolerância a desvios, com o tempo, transforma erros em comportamentos dos quais todos passam a depender, a Lei de Hyrum aplicada a protocolos.

O capítulo dá à tolerância um lugar preciso: **quem lê respostas**. Um cliente que ignora campos e valores de enum desconhecidos permite que a API cresça sem quebrá-lo, e nenhum dado é alterado por essa tolerância. Já o servidor, ao ler **pedidos**, está decidindo o que gravar. Tolerar um campo desconhecido, ali, é gravar uma coisa diferente do que o cliente quis dizer, como nos itens (a) e (b). A resposta à equipe de Paris é que o contrato **é** liberal onde isso é seguro: aceita qualquer _offset_ válido, qualquer ordem de campos e qualquer campo opcional ausente; e é estrito onde a tolerância apagaria dados.

### Pergunta 3 — Uma consulta para tudo

**a) A consulta.**

```graphql
query SalasLivresComAgenda {
  salasDisponiveis(
    inicio: "2026-12-07T14:00:00+01:00"
    fim: "2026-12-07T15:00:00+01:00"
  ) {
    id
    nome
    capacidade
    agenda(data: "2026-12-07") {
      inicio
      fim
      titulo
    }
  }
}
```

Um detalhe: a consulta viaja no corpo JSON de um `POST`, e o `+` do _offset_ não precisa do `%2B` da _query string_. A armadilha da Seção 7.3 não existe aqui; a da semântica de erros, sim, como mostra o item (d).

**b) Quantas consultas.**

_Sem DataLoader:_ a disponibilidade custa duas consultas (as salas ativas e os `id`s das salas ocupadas no intervalo), e o resolvedor de `Sala.agenda` é chamado **uma vez por sala**: com 30 salas livres, são 30 consultas de agenda, 32 no total. É o **problema N+1** da Caixa de Destaque "A Armadilha N+1 no JPA", do Capítulo 6, agora na camada de resolvedores, e não na de entidades.

_Com DataLoader:_ as 30 chamadas do mesmo nível são agrupadas em uma única chamada em lote, com o conjunto de `id`s, e a agenda vira uma consulta só (`where r.sala.id in :salaIds and ...`), 3 no total. O detalhe que o diagrama não mostra: o contrato `ConsultaOcupacaoSala` não tem um método em lote, e precisaria ganhar um (`periodosOcupados(Set<Long> salaIds, Instant inicio, Instant fim)`, devolvendo os períodos agrupados por sala). O GraphQL não elimina o trabalho de projetar consultas; muda o lugar em que ele é feito.

**c) O campo que a agenda nunca pode expor.**

O **dono** da reserva. A agenda mostra que o horário está ocupado e por qual reunião, mas não por quem: `AgendaSalaItemResponse` tem apenas `inicio`, `fim` e `titulo`, e é essa ausência que protege a RN08 na agenda. No REST, a proteção está na **forma** da representação de uma rota. No GraphQL, a proteção se desloca para o **esquema** e para os **resolvedores de campo**: o tipo `PeriodoOcupado` não pode ter um campo `usuario`, e, se algum outro caminho do grafo levar de uma sala ou de uma agenda a um tipo `Reserva` com dono, o resolvedor de `Reserva.usuario` precisa verificar, a cada chamada, se quem consulta é o dono ou um administrador. Cada novo caminho no grafo é um novo lugar para esquecer a verificação.

**d) Uma violação da RN05 nos dois estilos.**

Paris pede as salas livres das 23h30 de segunda-feira à 0h30 de terça no relógio de Paris, 19h30 às 20h30 em São Paulo, que termina depois das 20h. No REST:

```http
HTTP/1.1 422 Unprocessable Entity
Content-Type: application/problem+json

{
  "type": "https://reservas.example/problemas/fora-do-horario-de-funcionamento",
  "title": "Fora do horário de funcionamento",
  "status": 422,
  "detail": "O intervalo deve terminar até as 20:00 (America/Sao_Paulo).",
  "instance": "/api/v1/salas/disponiveis",
  "regra": "RN05"
}
```

No GraphQL, em geral:

```http
HTTP/1.1 200 OK
Content-Type: application/json

{
  "errors": [
    {
      "message": "O intervalo deve terminar até as 20:00.",
      "path": ["salasDisponiveis"],
      "extensions": {
        "tipo": "fora-do-horario-de-funcionamento",
        "regra": "RN05"
      }
    }
  ],
  "data": null
}
```

A informação pode ser a mesma, mas, no segundo caso, está **dentro do corpo**, com o formato que esta API escolheu para `extensions`. Um painel que conta respostas `4xx`, uma política de repetição de um _gateway_ e um teste que confere o status não veem nada além de `200`.

**e) Uma alternativa REST, dentro da v1.**

O que Paris precisa é a agenda de **várias** salas em uma chamada. Uma nova rota, de leitura, resolve sem quebrar ninguém, porque um _endpoint_ novo é uma mudança compatível:

```http
GET /api/v1/salas/agendas?data=2026-12-07&salaId=3&salaId=5&salaId=8
Accept: application/json
Authorization: Bearer {{token}}
```

A resposta traz, para cada sala pedida, a mesma representação `AgendaSalaItemResponse` da agenda individual, o que preserva a RN08 pela forma, como antes. O serviço usa o método em lote do item (b), com uma consulta só. Paris passa de 31 chamadas para duas: a disponibilidade e as agendas. O limite de salas por chamada (por exemplo, 30, o tamanho do catálogo) e o `400` para a lista vazia ou longa demais entram no contrato da rota nova.

_Quando o GraphQL passaria a valer a pena:_ quando pedidos como o de Paris se multiplicarem, cada cliente com uma combinação própria de dados (o aplicativo, um painel de ocupação, relatórios, outras equipes parceiras), e a API começar a acumular rotas de agregação feitas sob medida para cada um. É a cláusula "Quando revisitar" do ADR-005: o GraphQL entraria como uma **camada de agregação** sobre os mesmos serviços, ao lado do REST, e não no lugar dele.

### Pergunta 4 — Classifique os problemas

| Caso                                           | Status | `type`                                              | `regra` | Quem escreve a resposta                                                                  |
| :--------------------------------------------- | :----: | :-------------------------------------------------- | :-----: | :--------------------------------------------------------------------------------------- |
| (a) Rafael repete o cancelamento da reserva 57 | `409`  | `reserva-ja-cancelada`                              |  RN09   | `GlobalExceptionHandler`                                                                 |
| (b) Ana                                        | `201`  | — (sucesso, com `Location` da sala 31)              |    —    | Controller                                                                               |
| (b) Bruno                                      | `409`  | `nome-de-sala-ja-cadastrado`                        | ausente | `GlobalExceptionHandler`                                                                 |
| (c) `DELETE /reservas/42`                      | `405`  | `about:blank` (com `Allow: GET,PUT`)                | ausente | Spring MVC, pelo `ResponseEntityExceptionHandler` que o `GlobalExceptionHandler` estende |
| (d) `sort=usuario.senhaHash,asc`               | `400`  | `requisicao-invalida` (com `erros` no campo `sort`) | ausente | `GlobalExceptionHandler`                                                                 |
| (e) `size=500`                                 | `200`  | — (página normalizada, `tamanho: 100`)              |    —    | Controller                                                                               |
| (f) trava da sala 5 acima de 3 s               | `409`  | `recurso-ocupado`                                   | ausente | `GlobalExceptionHandler`                                                                 |
| (g) token expirado                             | `401`  | `nao-autenticado` (com `WWW-Authenticate: Bearer`)  | ausente | `ProblemDetailAuthenticationEntryPoint` (filtro)                                         |

Os comentários que a tabela não comporta:

- **(a)** A reserva 57 foi cancelada em 1º de dezembro e terminaria na quarta-feira, dia 2, às 15h: ela é, ao mesmo tempo, cancelada e já encerrada. A precedência da matriz de fases do Capítulo 2 resolve: o `status` é verificado antes do tempo, e a resposta é `409`, e não `422 reserva-encerrada`. O estado não muda; o cancelamento original, com motivo, instante e autor, permanece.
- **(b)** Quem respondeu a Bruno foi a **restrição do banco**, `uq_salas_nome`, com o SQLState `23505`, traduzida pelo nome no `GlobalExceptionHandler`. A verificação prévia não o barrou, porque a transação de Bruno não enxergava a inserção ainda não confirmada de Ana. Se Bruno tivesse chegado depois do _commit_ de Ana, a verificação prévia o teria barrado, com **o mesmo** `409`; para ele, a diferença é invisível, e esse é o objetivo.
- **(c)** O `405` não está no catálogo, porque não descreve uma situação do domínio: é o protocolo dizendo que a rota não aceita o verbo. O `Allow` indica o que a rota aceita.
- **(d)** O campo não está na lista de ordenação de `/reservas/minhas` (`inicio`, `fim`). Sem a lista, o Spring Data aceitaria a ordenação por um atributo aninhado, e a ordem dos itens revelaria informação sobre um _hash_ de senha. Um campo inexistente, sem a lista, viraria `500`.
- **(e)** Não é um erro. O cliente que confere `tamanho` sabe que recebeu 100 itens, e não 500.
- **(f)** A transação de Marina esperou pela trava da sala 5, mantida pela transação de Rafael, e desistiu depois de 3 segundos (SQLState `55P03`, `PessimisticLockingFailureException`). Repetir mais tarde pode dar certo, ou pode virar `409 conflito-de-horario` (RN07), se a reserva de Rafael ocupar o mesmo horário quando a trava for liberada; os dois disputam o mesmo intervalo, terça-feira das 14h às 15h, de modo que o segundo resultado é o mais provável.
- **(g)** A falha nasce no filtro JWT, antes de qualquer controller, e por isso a resposta é escrita pelo _entry point_. O `WWW-Authenticate: Bearer` é obrigatório em todo `401`.

**Quando repetir a mesma requisição, e como saber sem ler o `detail`.** Só em **(f)**. O tipo `recurso-ocupado` descreve uma condição passageira ("repetir mais tarde pode funcionar", na própria definição do catálogo), e um cliente pode tratá-lo com algumas novas tentativas, espaçadas e limitadas. Em (g), repetir a **mesma** requisição falha de novo: o cliente precisa obter um token novo, com um _login_, e só então repetir. Em todos os outros casos, a mesma requisição produz o mesmo resultado: (a), (b) e (d) dependem do estado ou do pedido, que não mudam sozinhos; (c) depende da rota; e (e) já deu certo. O cliente decide pelo **`type`**, combinado com o status, e nunca pelo texto, exatamente como o Capítulo 1 recomendou. Um aprimoramento possível seria o cabeçalho `Retry-After` nas respostas `recurso-ocupado`, indicando quanto esperar; o livro não o adota na v1.

### Próximos Passos de Evolução

- **`ETag` e `If-Match` contra a atualização perdida entre requisições.** As leituras de sala e de reserva passam a responder com um `ETag`, uma etiqueta da versão do recurso, que pode ser derivada de `atualizado_em` e do `id` (por exemplo, um _hash_ dos dois). Os `PUT` aceitam o cabeçalho `If-Match` com essa etiqueta, e o servidor compara a etiqueta enviada com a atual **dentro da transação, sob a trava** da linha: se forem diferentes, responde `412 Precondition Failed`, com um tipo de problema novo (por exemplo, `recurso-modificado`), e o cliente relê o recurso antes de tentar de novo. Introduzir o `If-Match` como **opcional** é uma mudança compatível; torná-lo obrigatório, com `428 Precondition Required` para quem não o envia, não é, e pertence a uma v2. O custo é o que o capítulo antecipou: um 11º código de status e uma segunda forma de concorrência, agora no protocolo, ao lado das travas do Capítulo 11.
- **Paginação por cursor.** Em `/reservas/minhas` e na listagem administrativa, um parâmetro `depoisDe`, com um cursor opaco (o valor de `inicio` e o `id` do último item, codificados em _base64_), substitui o `page`. A consulta usa a comparação de tuplas, `(r.inicio, r.id) < (:inicio, :id)` para a ordem decrescente, e o índice correspondente; o custo por página fica constante em qualquer profundidade, e o deslocamento do diagrama da Seção 7.4 desaparece. A resposta troca `totalPaginas` por um `proximo` (o cursor seguinte, ou `null` no fim); por isso, a mudança entra como uma rota ou um modo novo, convivendo com o _offset_, e não como uma alteração do envelope atual.
- **`PagedModel` do Spring Data no lugar de `PaginaResponse<T>`.** Desde a versão 3.3, o Spring Data oferece um envelope estável para páginas, ativado com `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)`, que devolve `content` e um objeto `page` com `size`, `number`, `totalElements` e `totalPages`. Adotá-lo eliminaria um tipo próprio e a sua conversão, ao custo de nomes em inglês e de uma forma diferente da atual: para os clientes da v1, é uma mudança incompatível, que só faz sentido em uma v2.
- **Anotações compostas do Springdoc.** O personalizador do Capítulo 10 (`OpenApiCustomizer`) já acrescenta, uma única vez, as respostas comuns (`400`, `401`, `500`) a todas as operações, e o esquema `Problema`, com as extensões `regra` e `erros`, aos componentes. Anotações compostas, como uma `@RespostasDeReserva` que reúne os `@ApiResponse` da família de rotas de reservas, encurtam os controllers. Um passo além é gerar, a partir do próprio `enum Problema`, a lista de tipos de cada operação, para que o catálogo e o documento nunca divirjam.
- **`Deprecation` e `Sunset` na prática.** Quando a v2 for anunciada, um filtro na camada Web da v1 acrescenta a todas as respostas os cabeçalhos `Deprecation` (com a data da depreciação), `Sunset` (com a data de desligamento) e um `Link` com `rel="sunset"` ou `rel="deprecation"` apontando para o guia de migração. Os _logs_ de acesso passam a medir quantos clientes ainda chamam a v1, e a data de desligamento só é cumprida quando esse número chega a zero, ou quando os clientes restantes foram avisados individualmente.
- **Comparação automática de contratos no _pipeline_.** Além do instantâneo do Capítulo 12, que aponta **que** o contrato mudou, uma ferramenta de comparação de documentos OpenAPI classifica **como** mudou, marcando as mudanças incompatíveis e fazendo a construção falhar quando uma delas aparece sem uma nova versão maior. Testes de contrato orientados ao consumidor (_consumer-driven contract tests_), em que cada cliente publica as expectativas que tem da API, completam o quadro: o servidor sabe, antes de publicar, qual cliente uma mudança quebraria.
- **Tipos de problema resolvíveis e `detail` traduzido.** As URIs `type` passam a apontar para páginas de documentação reais (um domínio da instituição no lugar de `reservas.example`), cada uma explicando a situação, a regra e a reação esperada do cliente. E o `detail` passa a ser traduzido conforme o `Accept-Language` da requisição, com as mensagens em arquivos de recursos; o `title` pode seguir o mesmo caminho. Nenhuma das duas mudanças afeta os clientes que decidem por `type`, status e `regra`, como o livro recomenda desde o Capítulo 1.
