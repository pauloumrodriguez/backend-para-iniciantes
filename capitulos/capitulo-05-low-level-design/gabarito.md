# Gabarito do Capítulo 5 — Low-Level Design: Repository + DTO + Strategy vs. Transaction Script vs. DDD Tático

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam as assinaturas da Seção 5.2, a comparação das Seções 5.3 e 5.4 e o ADR-003 da Seção 5.5. Vale a convenção dos capítulos anteriores: "agora" é quinta-feira, 3 de dezembro de 2026, às 9h, no fuso institucional de São Paulo (`-03:00`).

### Pergunta 1 — A regra número 16

A pergunta é um teste de estresse do caminho escolhido. A promessa do Strategy é que uma regra nova seja uma classe nova, sem tocar no serviço. A regra 16 mostra até onde a promessa vale, onde ela cobra um pequeno preço e onde ela simplesmente não alcança, porque o problema deixa de ser de design e passa a ser de concorrência.

**a) A família e a posição em relação à trava.**

_A família._ A regra entra em `RegraValidacaoReserva`, e não em `RegraValidacaoPeriodo`. O critério é o mesmo que separou as duas famílias: as regras de período decidem olhando **apenas o intervalo** (e o relógio, e a janela configurada), e por isso servem também à consulta de salas livres, que não tem nem sala travada nem dono. A regra 16 não decide nada a partir do intervalo. Ela precisa saber **quem** está reservando e **quantas** reservas pendentes essa pessoa já tem, o que exige uma consulta ao banco. Colocá-la entre as regras de período seria pior do que errado: ela passaria a ser executada pela consulta de disponibilidade, que não tem dono a quem aplicá-la.

_Antes ou depois da trava?_ Aqui a resposta exige cuidado, porque a pergunta tem uma armadilha. Na ordem atual, as regras de reserva rodam **depois** da trava da sala, e a regra 16, por pertencer à família, rodaria ali também. Mas a trava da sala **não tem nada a ver** com a regra 16: ela protege a agenda de uma sala, e a regra 16 é sobre a agenda de uma pessoa, espalhada por várias salas. Rodar depois da trava não protege a regra (item d) e tem um custo: a sala fica travada enquanto o banco conta as reservas de Marina, e quem espera pela sala 3 espera um pouco mais por uma verificação que não depende dela.

A resposta completa, portanto, tem duas partes. Pelo **design**, a regra pertence à família de reserva, porque precisa de dados que só o caso de uso de reserva tem. Pela **correção**, o que importa não é a posição relativa à trava da sala, e sim a existência de uma **segunda trava**, sobre o usuário, que o item (d) discute. Dentro da família, uma posição razoável é logo depois da lotação (RN13) e antes do conflito (RN07), com o mesmo raciocínio de custo da Seção 5.2: verificações baratas primeiro. Como a regra 16 e a RN07 custam uma consulta cada, a ordem entre elas é uma questão de qual erro se prefere mostrar primeiro, e não de correção. A violação é uma regra de negócio, portanto `422`.

**b) O dado que falta e o que o ISP diz sobre ele.**

O `record` tem a sala, o intervalo, o número de participantes e o `id` da reserva em edição. Falta o **dono**: o `id` de quem reserva e o seu papel, porque administradores estão isentos. Há duas formas de fornecer esse dado à regra.

_Opção 1: ampliar o `record`._ `DadosValidacaoReserva` ganha um campo `Solicitante solicitante`, preenchido pelo `ReservaService`, que já recebe o `Solicitante` como parâmetro. A contagem das reservas pendentes fica dentro da própria regra, que consulta o `ReservaRepository`, exatamente como a `ValidacaoConflitoHorarioStrategy` já faz para a RN07.

_Opção 2: a regra descobre o dono sozinha._ A regra precisaria obter "quem está pedindo" de algum lugar que não fosse o `record`. Os candidatos são todos ruins:

- **Ler o usuário autenticado do contexto de segurança.** Violaria a decisão do Capítulo 4 de que a camada de Serviço não conhece o HTTP nem a autenticação, e quebraria a segunda porta de entrada da Pergunta 3 daquele capítulo, em que não existe usuário autenticado.
- **Consultar o `UsuarioRepository`.** Ele tem visibilidade de pacote em `usuario` e não compila fora dele. E, mesmo que compilasse, não resolveria nada: o repositório sabe quem são os usuários, mas não sabe quem está pedindo agora.
- **Usar o contrato `ConsultaReservasUsuario`.** O contrato existe para que o módulo `usuario` pergunte sobre reservas sem depender de `reserva`. Ele é implementado **em** `reserva`. Uma regra de `reserva` que o chamasse estaria perguntando a si mesma, por um desvio, algo que pode perguntar diretamente ao `ReservaRepository`. E, de novo, o contrato responde sobre um usuário dado; não diz quem é o usuário.

A opção 1 é a correta, e o motivo é instrutivo: **o dono é um fato do pedido**, como o intervalo e o número de participantes. A regra não deve buscá-lo; deve recebê-lo.

_E o ISP?_ O princípio diz que nenhum cliente deve depender do que não usa. Ampliar o `record` faz com que as outras três regras da família recebam um `Solicitante` que ignoram, uma tensão leve com o ISP. Ela é aceitável por três motivos. O campo não traz **comportamento** nem dependências novas, só um dado imutável. O dado pertence ao pedido, e não a uma regra específica: amanhã, uma regra de prioridade para administradores também o usaria. E a alternativa, uma terceira família de regras com uma interface própria para receber o solicitante, criaria uma interface com uma única implementação e mais uma lista injetada no serviço, cerimônia sem ganho.

O ISP volta a ser uma objeção séria quando o `record` começa a crescer com campos que **só uma regra entende**: um mapa de configurações da regra 16, um contador pré-calculado para a regra 17. Esse é o sinal de que a família está misturando necessidades diferentes e merece ser dividida, como aconteceu no próprio desenho do capítulo, quando as regras de período ganharam uma família separada para não exigir uma sala da consulta de disponibilidade.

**c) O que muda no serviço, e a regra no reagendamento.**

_Com o desenho do livro._ As mudanças são:

1. uma classe nova, `ValidacaoLimiteReservasPendentesStrategy`, com `@Order` e um teste próprio;
2. um método novo no `ReservaRepository`, que conta as reservas pendentes de um usuário (escrita como as consultas do Capítulo 6, com a mesma definição de "pendente" do contrato: `CONFIRMADA` e `fim > agora`);
3. um campo novo em `DadosValidacaoReserva`;
4. uma linha a mais nos dois pontos em que o `ReservaService` monta o `record` (criação e reagendamento).

O item 4 merece honestidade: o serviço **muda**, ainda que pouco. O Princípio Aberto/Fechado é alcançado para as **regras** (nenhuma regra existente é tocada, e a lista injetada recebe a nova automaticamente), mas não para os **dados** de que as regras precisam. Uma regra que precise de um dado novo obriga a ampliar o contrato da família, e quem preenche o contrato precisa mudar. É a consequência negativa que o ADR-003 registrou. Uma vez que o `Solicitante` esteja no `record`, porém, a próxima regra que dependa do dono volta a ser só uma classe nova.

_Com dois_ Transaction Scripts. A regra seria uma condicional a mais no script de criação, com a consulta de contagem escrita ali mesmo. Parece mais barato, e para esta regra isolada até é. O custo aparece nas perguntas que o script não ajuda a responder: a regra deveria estar também no script de reagendamento? E na rota de importação em lote que alguém escreverá na v3? Cada script decide sozinho, e cada decisão é uma chance de divergência. A regra também não tem nome: para encontrá-la, é preciso ler o método de criação inteiro.

_A regra vale no reagendamento?_ **Não**, e é aqui que o Strategy cobra um preço sutil. Reagendar não cria uma reserva pendente: a reserva já existia e já entrava na contagem. Se a regra fosse aplicada, Marina, com exatamente 3 reservas pendentes, não conseguiria mudar o horário de nenhuma delas, porque a contagem daria 3 e a regra recusaria a "quarta". Seria um bloqueio sem nenhum fundamento de negócio.

No _Transaction Script_, o problema não existiria: bastaria não escrever a condicional no script de reagendamento. No desenho do livro, a família `RegraValidacaoReserva` roda nas **duas** operações, e a regra precisa saber em qual delas está. A informação já existe: `idReservaEmEdicao` é `null` na criação e preenchido no reagendamento. A regra o usa para não fazer nada no reagendamento, e um teste deve fixar esse comportamento.

A lição vale para toda regra nova: **a família executa a regra em todas as operações que a usam**. Isso é exatamente o que se quer para a RN07 (o conflito importa na criação e no reagendamento) e exatamente o que não se quer para a regra 16. Quem acrescenta uma regra precisa responder, explicitamente, "em que operações ela vale?", pergunta que o _Transaction Script_ responde por omissão e o Strategy obriga a responder por escrito.

**d) Duas salas, duas travas, nenhuma proteção.**

Marina tem 2 reservas pendentes e envia, ao mesmo tempo, um pedido para a sala 3 e outro para a sala 5:

```text
 Transação A (sala 3)                  Transação B (sala 5)
 ────────────────────────────────────  ────────────────────────────────────
 trava a sala 3                        trava a sala 5
 conta as pendentes de Marina: 2       conta as pendentes de Marina: 2
 2 < 3, a regra 16 passa               2 < 3, a regra 16 passa
 grava a reserva na sala 3             grava a reserva na sala 5
 COMMIT                                COMMIT
 ────────────────────────────────────  ────────────────────────────────────
 resultado: Marina tem 4 reservas pendentes
```

As duas travas são de **linhas diferentes**, e por isso nenhuma transação espera pela outra. Em `READ COMMITTED`, cada contagem enxerga apenas o que já foi confirmado, e nenhuma vê a reserva que a outra está gravando. É um caso de manual de _write skew_: as duas transações leem o mesmo conjunto (as reservas pendentes de Marina), verificam a mesma condição, gravam coisas diferentes, e a combinação viola a regra. É o terceiro _write skew_ do livro, ao lado do _double booking_ e dos dois administradores da RN15.

A trava da sala funciona para a RN07 porque a RN07 é uma regra **sobre a sala**: tudo o que pode violá-la passa pela mesma linha. A regra 16 é uma regra **sobre o usuário**, e a linha que a representa é a de `usuarios`. A proteção correspondente é travar essa linha, com a mesma trava de linha usada para a sala, antes de contar. Os dois pedidos de Marina passariam a ser serializados entre si; pedidos de usuários diferentes continuariam independentes. É o mesmo princípio que o glossário registra para o _write skew_: travar o que representa a condição antes de verificá-la.

Duas consequências dessa trava pertencem ao Capítulo 11:

- **A ordem das travas.** O caso de uso de criação passaria a travar duas linhas, o usuário e a sala. Para evitar _deadlocks_, toda operação que trave as duas precisa fazê-lo na mesma ordem, e a ordem precisa ser compatível com a já adotada no cancelamento e no reagendamento (Reserva antes de Sala).
- **Quem trava.** A linha de `usuarios` pertence ao módulo `usuario`, cujo repositório é interno. Pela mesma lógica do `SalaService.buscarComBloqueio`, a trava seria pedida por um método do `UsuarioService`, que passaria a ter também um dono único para a trava do usuário.

As alternativas existem e têm custos maiores. O isolamento `SERIALIZABLE` detectaria o conflito, mas transformaria a recusa em uma falha de serialização que exige nova tentativa, em todas as transações do sistema. Um contador de reservas pendentes na tabela de usuários, protegido por um `CHECK`, parece elegante e não funciona: uma reserva deixa de ser pendente quando o seu `fim` passa, sem nenhuma gravação que decremente o contador. E travas consultivas (_advisory locks_) do PostgreSQL resolveriam, mas com um mecanismo novo para um problema que a trava de linha já resolve.

A pergunta fecha o ciclo do capítulo: **o Strategy organiza as regras; não as protege da concorrência**. A organização é uma decisão de design de baixo nível. A proteção é uma decisão de transação e de banco, e mora no Capítulo 11.

### Pergunta 2 — Um DTO para tudo

A proposta parte de uma observação verdadeira (os três tipos têm muitos campos em comum) e chega a uma conclusão que troca três classes simples por uma classe com regras escondidas.

**a) Os campos que o cliente não deveria enviar.**

Com um `ReservaDto` de entrada que tenha `status`, `usuarioId` e `canceladoEm`, o Jackson preenche esses campos sempre que o cliente os enviar. O que acontece depois depende de cada linha da conversão para a entidade:

- **`usuarioId`.** Se a conversão copiar o campo, Marina pode criar uma reserva em nome do usuário 12, que nunca pediu nada. A RN08 continua sendo verificada nas rotas de detalhe, reagendamento e cancelamento, mas a criação passaria a aceitar um dono escolhido pelo cliente. É uma falha de autorização produzida por um detalhe de mapeamento.
- **`status` e `canceladoEm`.** Uma reserva poderia nascer `CANCELADA`, sem motivo e sem autor, contornando a RN10. O banco recusaria a combinação incoerente, pela restrição de coerência do cancelamento, mas a defesa passaria a depender do último anteparo, com um erro de banco no lugar de uma resposta clara.
- **`id`.** Em um `PUT`, um `id` no corpo diferente do `id` da rota cria uma ambiguidade: qual dos dois vale?

O risco tem nome: **atribuição em massa** (_mass assignment_), que a OWASP incluiu em 2019 na sua lista de principais riscos de segurança de APIs (na edição de 2023, ele passou a fazer parte do risco de autorização no nível das propriedades do objeto). Ele ocorre sempre que um objeto de entrada aceita mais campos do que o cliente tem direito de definir. O ponto central não é que a falha **vai** acontecer, e sim que a segurança passa a depender de cada desenvolvedor lembrar, em cada conversão, de ignorar cada campo proibido. Com `CriarReservaRequest`, a lista de campos aceitos é a própria definição do tipo: o que não está lá não pode ser enviado com efeito algum.

Uma observação de rigor: por padrão, o Spring Boot configura o Jackson para **ignorar** campos desconhecidos. Um `"status": "CANCELADA"` enviado contra `CriarReservaRequest` é descartado em silêncio, sem erro. Se a API deve recusar esses campos com `400` é uma decisão de contrato, que pertence ao Capítulo 7. A proteção contra a atribuição em massa, porém, já está garantida: o campo descartado nunca chega ao serviço.

**b) O `salaId`, obrigatório em uma operação e proibido em outra.**

No `POST`, o `salaId` é obrigatório (`@NotNull`). No `PUT`, ele não pode ser aceito, porque o reagendamento nunca troca de sala (RN09). Uma classe única tem três saídas, todas piores:

- **Sem anotação.** O `POST` perde a validação, e um pedido sem sala chega ao serviço com `null`, para falhar mais tarde, de um jeito menos claro.
- **Com `@NotNull`.** O `PUT` passa a **exigir** um `salaId` que será ignorado. O cliente envia a sala 5 em um pedido de reagendamento da reserva 42, que está na sala 3, recebe `200` e acredita, razoavelmente, que trocou de sala.
- **Com grupos de validação.** A Bean Validation permite marcar cada restrição com um grupo (`@NotNull(groups = Criacao.class)`, `@Null(groups = Reagendamento.class)`) e escolher o grupo em cada rota com `@Validated`. Funciona, mas espalha a regra "o que cada operação aceita" por anotações condicionais dentro de um único tipo, e cada campo novo exige decidir o seu comportamento em todos os grupos.

O problema é estrutural: o tipo deixa de **descrever** um pedido e passa a **conter** a lógica de quais campos valem em cada pedido. Com dois `record`s, a pergunta "o `PUT` aceita `salaId`?" é respondida olhando a declaração do tipo, e a resposta é não.

**c) O contrato OpenAPI.**

O Capítulo 7 gera a documentação a partir dos tipos usados nas rotas. Com um `ReservaDto` único, o mesmo esquema descreveria o corpo do `POST`, o do `PUT` e a resposta de todas as rotas. Na documentação de entrada, apareceriam `id`, `status`, `motivoCancelamento` e `canceladoEm` como campos aceitos. Os campos obrigatórios não poderiam variar por operação: ou o `salaId` é obrigatório em todo lugar, ou em nenhum. Ferramentas que geram código cliente a partir do OpenAPI produziriam um único tipo com todos os campos opcionais, e o cliente perderia a ajuda do compilador para saber o que enviar.

É possível atenuar o problema marcando campos como somente leitura (`readOnly`) no esquema. A atenuação resolve parte do caso dos campos de saída, mas não o do `salaId`, que muda de papel entre duas entradas. Um contrato que precisa de notas de rodapé para dizer o que vale em cada rota é um contrato ambíguo, e ambiguidade em contrato público é custo pago por todos os clientes.

**d) `CriarSalaRequest` e `AtualizarSalaRequest`: contradição?**

Não, e a distinção é a mesma da Pergunta 4 do Capítulo 4: repetição de **forma** não é repetição de **conhecimento**.

A crítica à proposta do colega não é "classes parecidas devem ser separadas". É que `ReservaDto` funde **conhecimentos diferentes**: o que o cliente pode pedir na criação, o que pode pedir no reagendamento e o que o servidor relata depois. São três decisões, tomadas por razões diferentes, que mudam em momentos diferentes. Fundi-las cria acoplamento: uma mudança na resposta (um campo novo de auditoria, por exemplo) passa a alterar o que a entrada aceita.

`CriarSalaRequest` e `AtualizarSalaRequest` têm hoje os mesmos campos, mas também representam decisões independentes: o que é preciso informar para cadastrar uma sala e o que pode ser alterado depois. Já há uma diferença de comportamento entre as duas operações (a RN14 vale apenas na atualização), e a v2 pode facilmente aprofundá-la: a instituição pode decidir que o nome de uma sala não muda depois do cadastro, ou que a localização só pode ser alterada por um processo próprio. No dia em que isso acontecer, a mudança será local a um tipo. Se os dois fossem um só, a mudança viria acompanhada de grupos de validação, que é o problema do item (b).

A heurística prática: **una tipos quando eles representam a mesma decisão; separe quando representam decisões que poderiam mudar sozinhas**, mesmo que hoje tenham a mesma forma. Repetir três linhas de campos é um custo pequeno e visível. Desfazer um acoplamento entre a entrada e a saída de uma API pública é um custo grande e espalhado.

### Pergunta 3 — A sala como agregado

A proposta é a mais sedutora do capítulo, porque tem uma lógica impecável no papel: a RN07 é uma invariante sobre a agenda de uma sala, e o agregado é a ferramenta que o DDD oferece para proteger invariantes. O problema está na distância entre o papel e o banco.

**a) O que o repositório carregaria.**

A Seção 5.4 estimou cerca de 2 mil reservas por ano na sala 3: oito reuniões por dia útil, em cerca de 250 dias úteis. Como nenhuma reserva é apagada (o cancelamento é uma mudança de status, registrada para a RN10), o agregado cresce sem parar. Depois de dois anos, criar **uma** reserva na sala 3 exigiria:

- ler cerca de 4 mil linhas de `reservas`, com todas as colunas, incluindo títulos e motivos de cancelamento;
- montar 4 mil entidades em memória, cada uma acompanhada da cópia que o contexto de persistência guarda para detectar alterações (_dirty checking_);
- no _commit_, comparar as 4 mil entidades com as suas cópias para descobrir que apenas uma linha é nova.

E o custo não é pago uma vez: é pago a cada pedido, e multiplicado pelo número de salas e de anos. É o oposto da consulta que o livro usa para a RN07, que pergunta ao banco "há alguma reserva confirmada desta sala que se sobreponha a este intervalo?" e recebe, com o índice parcial, uma resposta de uma linha.

_E se a coleção carregar só as reservas futuras?_ O custo cai drasticamente, mas o agregado deixa de ser um agregado. Um agregado é, por definição, a **fronteira de consistência**: tudo o que as suas invariantes envolvem está dentro dele, e nenhuma alteração acontece por fora da raiz. Com uma coleção filtrada:

- **A fronteira passa a depender do relógio.** "Futuras" em relação a quê? A coleção carregada às 9h59 e a carregada às 10h01 são agregados diferentes, e a mesma reserva pode estar dentro ou fora deles conforme o instante.
- **Reservas em andamento ficam de fora, ou entram por uma regra especial.** Uma reserva das 8h30 às 10h, como a de Rafael na quinta-feira, não é futura às 9h, mas continua ocupando a sala e continua contando para a RN11 e a RN14. O filtro teria de ser "`fim > agora`", que é a definição de pendente, e a regra de negócio passaria a morar escondida na configuração da coleção.
- **Há alterações que acontecem fora da fronteira.** Uma reserva encerrada não está na coleção, e qualquer operação sobre ela (uma consulta da RN09, um relatório de auditoria) passa a acontecer por fora da raiz, o que o próprio DDD proíbe.

O agregado filtrado vira **uma consulta disfarçada de coleção**: a sala carrega "as reservas que importam agora", decididas por um critério de consulta, e a invariante continua dependendo de que ninguém mais grave na mesma sala ao mesmo tempo. É exatamente o desenho do livro (consultar o recorte relevante, sob uma trava), com uma camada a mais de vocabulário e de surpresas de mapeamento.

**b) Concorrência otimista no pico de segunda-feira.**

Agregados costumam ser protegidos por uma versão (`@Version`) na raiz: cada gravação incrementa a versão, e uma gravação cuja versão lida já não é a atual falha. Suponha 20 pedidos simultâneos para a sala 3, entre 8h00 e 8h01 da segunda-feira, todos para horários **diferentes** e compatíveis entre si:

1. Os 20 carregam a sala na versão 41.
2. O primeiro a gravar vence, e a sala passa à versão 42.
3. Os outros 19 falham, embora nenhum deles conflite com a reserva gravada. A falha é de versão, e não de regra.
4. Os 19 tentam de novo, recarregando o agregado inteiro (item a). Um vence, 18 falham, e assim por diante.

No pior caso, os 20 pedidos fazem cerca de 200 tentativas para gravar 20 reservas (20 + 19 + ... + 1 = 210), cada uma pagando a carga do agregado. Na prática, as tentativas se espalham no tempo, mas a lógica permanece: **a concorrência otimista transforma contenção em retrabalho**, e o retrabalho cresce com o quadrado da contenção. Ela é excelente quando conflitos são raros. Uma sala disputada às 8h de segunda-feira é o caso oposto.

Há ainda uma armadilha de mapeamento: acrescentar um item a uma coleção mapeada pelo lado inverso de uma associação não altera a linha da sala, e por isso, dependendo do mapeamento, **não incrementa a versão**. Duas reservas sobrepostas, gravadas por transações concorrentes, passariam sem conflito de versão algum. Para que o agregado se proteja, a raiz precisa ter o incremento forçado a cada alteração (no JPA, com o modo `OPTIMISTIC_FORCE_INCREMENT`), um detalhe fácil de esquecer e invisível nos testes que não exercitam concorrência.

_A trava pessimista do livro._ Também serializa os pedidos para a sala 3, e é importante dizer isso: a trava da sala não deixa dois pedidos para a mesma sala avançarem juntos, mesmo para horários diferentes. A diferença está no que acontece com quem perde a vez. Com a trava, o segundo pedido **espera** pela linha, até no máximo 3 segundos, e então verifica as regras sobre o estado já confirmado; o trabalho é feito uma vez. Com a versão, o segundo pedido faz todo o trabalho, descobre no fim que foi inútil e recomeça. Em um ponto de alta contenção, esperar na fila é mais barato do que correr e refazer.

**c) Onde a ideia de agregado já mora.**

Na **trava da linha de `Sala`**. As regras que precisam ver a sala e a sua agenda sem interferência (RN06, RN07, RN11, RN13 e RN14) rodam todas depois de `SalaService.buscarComBloqueio`, que é o único dono da trava. Todas as operações que podem violar essas regras (criar e reagendar reservas, editar e desativar a sala) passam pela mesma linha. Isso é, funcionalmente, o papel de uma raiz de agregado: um ponto único pelo qual todas as alterações de um grupo de dados são serializadas. A diferença é que a fronteira é imposta pelo banco, que vale para todas as instâncias da aplicação, e não por um objeto em memória, que vale apenas para a instância que o carregou.

Há outros traços da mesma ideia:

- **Agregados pequenos, referenciados por identificador.** Cada `Reserva` se comporta como um agregado pequeno, à maneira que Vernon recomenda: guarda os próprios dados e referencia a sala e o dono, sem conter coleções.
- **A raiz guarda a coerência dos próprios dados.** Os métodos de intenção (`cancelar`, `reagendar`) garantem que motivo, autor e instante do cancelamento sejam gravados juntos.
- **A última linha de defesa.** A _exclusion constraint_ do Capítulo 11 é a invariante da RN07 declarada no próprio banco: mesmo que todo o código falhasse, duas reservas confirmadas sobrepostas não chegariam ao disco.

O livro tem, portanto, os efeitos de um agregado sem a sua forma. A forma (a coleção em memória) é justamente a parte que custaria caro.

**d) O que tornaria a proposta atraente.**

As cláusulas "Quando revisitar" do ADR-003 dão o roteiro. Os cenários mais prováveis na v2:

- **Invariantes que envolvem várias entidades e não cabem em uma trava.** Uma instituição com **salas divisíveis**: o auditório pode ser reservado inteiro ou como duas salas independentes, A e B. Reservar o auditório ocupa A e B; reservar A impede o auditório inteiro. A invariante passa a envolver três agendas ao mesmo tempo, e a trava de uma única sala não basta. Um agregado "espaço físico", com as agendas das suas partes, começaria a fazer sentido, ainda que com o mesmo cuidado de carga do item (a).
- **Regras que dependem umas das outras.** **Reservas recorrentes**, em que uma série semanal é aceita inteira ou recusada inteira, e cancelar a série cancela as ocorrências futuras. A série tem invariantes próprias, que atravessam várias reservas e várias datas, e um objeto que as proteja ganha valor.
- **Várias equipes no mesmo domínio.** Se a gestão predial passar a cuidar de manutenção, limpeza e acessibilidade das salas, com regras próprias, os contextos delimitados do DDD estratégico se tornam úteis, e os blocos táticos os acompanham.

Mesmo nesses cenários, a migração seria **pontual**: um agregado onde a invariante o exige, e não o DDD tático completo em todo o sistema. É a mesma lógica da inversão de dependência no Capítulo 4: aplicar a ferramenta onde ela resolve um problema concreto.

### Pergunta 4 — O relatório de ocupação

A pergunta inverte o sinal das anteriores. Desta vez, a forma mais simples é a correta, e o desafio é reconhecer por quê, e até quando.

**a) Um _Transaction Script_ legítimo.**

Sim, a escolha é aceitável, e a Seção 5.3 diz por quê: o _Transaction Script_ brilha quando a operação é independente, não tem regras que se repetem e não altera estado. O relatório:

- é **somente leitura**: não grava nada, não tem invariantes a proteger, não precisa de trava;
- **não tem regras de decisão**: não há o que recusar, só o que calcular;
- **não reaproveita lógica** de outras rotas: nenhuma outra operação calcula taxas de ocupação;
- é **uma agregação**, e agregações são o que bancos relacionais fazem melhor.

Aplicar o caminho escolhido seria cerimônia: uma interface de regras sem regras, uma estratégia com uma única implementação que nunca crescerá. O ADR-003 decidiu usar o Strategy **para as regras de validação**, e não para todo método do sistema.

Duas ressalvas mantêm a escolha dentro da arquitetura. Primeiro, "_Transaction Script_" aqui significa um método de serviço que executa uma consulta e monta um DTO, e não um controller com SQL: as camadas do ADR-002 continuam valendo, e o controller continua apenas traduzindo o HTTP. Segundo, a rota é restrita a administradores, e o mês pedido é um mês **civil**, de São Paulo: os limites do intervalo são convertidos em instantes com o fuso institucional, o bean `ZoneId`, antes da consulta. Dezembro de 2026 começa em 1º/12 às 0h em São Paulo, que são 3h em UTC.

**b) O módulo.**

O relatório combina dois conhecimentos. O **numerador** (horas reservadas por sala) é conhecimento de `reserva`, dono da tabela `reservas`. O **denominador** (horas disponíveis no mês) é conhecimento de salas e do calendário institucional: a janela de funcionamento, das 8h às 20h, de segunda a sexta, a mesma que a RN05 usa e que `ReservasProperties` fornece. Para dezembro de 2026, são 23 dias úteis vezes 12 horas, ou 276 horas por sala. O mapa de dependências do Capítulo 3 permite duas casas, e proíbe uma terceira.

_Casa 1: no módulo `sala`, por meio do contrato._ O relatório é sobre salas, e a rota pode morar junto às outras rotas de sala. O `SalaService` calcula o denominador e pergunta o numerador ao módulo `reserva` por um método novo em `ConsultaOcupacaoSala`, por exemplo "horas confirmadas por sala em um intervalo". O contrato continua falando a língua de quem pergunta (salas e horas, nenhuma reserva), e a consulta agregada fica na implementação, dentro de `reserva`, junto à tabela. É o mesmo padrão da agenda da sala.

_Casa 2: no módulo `reserva`._ `reserva` já depende de `sala`, e o `ReservaService` pode executar a agregação no próprio repositório e pedir ao `SalaService` os nomes das salas ativas. Também é válido.

A casa 1 é a mais coerente com o desenho, porque mantém a pergunta "quão ocupada está a sala 3?" no módulo que fala de salas e a resposta "quantas horas foram reservadas" no módulo que guarda as reservas. A escolha entre as duas, porém, é de organização; as duas respeitam as setas.

_A casa proibida._ Uma consulta no módulo `sala` que leia a tabela `reservas` diretamente, ou um novo módulo `relatorio` que faça `JOIN` entre `salas` e `reservas` por conta própria. As duas quebram a propriedade dos dados do Capítulo 3: a definição de quais reservas contam (`CONFIRMADA`, e não `CANCELADA`) passaria a ter uma segunda cópia, fora do dono, e divergiria no primeiro ajuste, o mesmo problema da Pergunta 1 daquele capítulo.

**c) Por que não carregar as entidades.**

Com cerca de 30 salas e 170 reservas por sala no mês, carregar as entidades significa trazer milhares de linhas do banco, com todas as colunas, montar milhares de objetos gerenciados pelo contexto de persistência e somar as durações em Java, para no fim produzir 30 números. Se a conversão tocar em uma associação `LAZY` para obter o nome da sala, o problema N+1 do Capítulo 6 soma uma consulta por reserva. Os custos são de rede (linhas inteiras trafegando), de memória (objetos e cópias de detecção de alterações) e de tempo, e crescem com o número de reservas, e não com o número de salas.

A consulta agregada devolve exatamente o que o relatório precisa, calculado onde os dados estão:

```sql
SELECT sala_id,
       SUM(EXTRACT(EPOCH FROM (fim - inicio))) / 3600 AS horas
  FROM reservas
 WHERE status = 'CONFIRMADA'
   AND inicio >= :inicioDoMes          -- 01/12/2026 00:00 em São Paulo
   AND inicio <  :inicioDoMesSeguinte  -- 01/01/2027 00:00 em São Paulo
 GROUP BY sala_id;
```

Trinta linhas, uma por sala. Como a RN05 garante que toda reserva começa e termina no mesmo dia civil, nenhuma reserva atravessa a virada do mês, e filtrar pelo início basta. O repositório pode devolver o resultado diretamente como uma projeção (um `record` com `salaId` e `horas`), sem nenhuma entidade no caminho.

A regra geral: **entidades servem para alterar; agregações servem para ler**. Carregar entidades para ler uma soma é pedir ao serviço que refaça, devagar, o trabalho para o qual o banco foi projetado.

**d) Feriados, manutenção e a hora de reorganizar.**

As duas mudanças atingem o **denominador**, e não o numerador.

- **Feriados.** O Natal de 2026 cai em uma sexta-feira. Descontá-lo leva dezembro a 22 dias úteis e 264 horas por sala. O relatório passa a precisar de um calendário institucional, que hoje não existe (feriados estão fora do escopo da v1).
- **Salas em manutenção.** O relatório precisa saber **quando** cada sala esteve inativa. A v1 guarda apenas o estado atual (`ativa`), sem histórico. A mudança é, antes de tudo, de modelo de dados: um registro dos períodos de inatividade, assunto do Capítulo 6.

O _Transaction Script_ ainda suporta essas mudanças enquanto elas forem cálculo de leitura. Os sinais de que chegou a hora de reorganizá-lo são de outra natureza:

- **O mesmo conhecimento passa a ter dois consumidores.** Se a instituição decidir que feriados também **impedem reservas**, a RN05 passa a precisar do mesmo calendário que o relatório. Nesse momento, "o que é um dia útil" deixa de ser um detalhe do relatório e vira uma regra de domínio, que precisa de um único dono (por exemplo, um componente de calendário no módulo `sala`, ao lado das regras de período), usado pelas duas partes. Manter duas cópias repetiria a lição da Pergunta 1 do Capítulo 3.
- **O script acumula condicionais.** Feriados nacionais, feriados municipais, salas com horários próprios, meio expediente às vésperas de feriado: quando o cálculo do denominador começa a ganhar ramos, ele merece ser extraído e testado isoladamente, com casos para cada regra de calendário.
- **O relatório fica lento ou pesado.** Se o volume crescer a ponto de a agregação disputar recursos com as reservas, a resposta é um modelo de leitura próprio, como uma visão materializada atualizada periodicamente. É o ponto em que a ideia de CQRS da Seção 5.4 começa a se pagar, em uma rota de leitura, sem contaminar o resto do sistema.

A pergunta fecha o capítulo com o mesmo princípio com que ele abriu: **a estrutura deve aparecer onde as pressões aparecem**. O relatório começa como um script porque não sofre nenhuma das três pressões da Seção 5.1. Quando começar a sofrer (reuso, crescimento, teste), ele dirá, pelos mesmos sintomas, que chegou a hora de ganhar estrutura.

### Próximos Passos de Evolução

- **O objeto de valor `Periodo`, sem o DDD completo.** A ideia mais barata da Seção 5.4 pode ser adotada sozinha: um `record Periodo(Instant inicio, Instant fim)` com `sobrepoe(Periodo)` e `duracao()`, que valida `inicio < fim` na construção. A fórmula da RN07 ganha um único endereço testável, e as regras de período passam a receber um `Periodo` em vez de dois instantes soltos. É uma refatoração incremental, que não exige agregados, eventos nem mudança na persistência.
- **_Specifications_ e motores de regras.** Quando as regras passarem a ser combinadas ("RN07 **e** regra 16, **exceto** para administradores") ou configuradas por pessoas que não programam, o padrão _Specification_, de Evans e Fowler, permite compor regras como objetos com `e`, `ou` e `não`. Um passo além estão os motores de regras, como o Drools, em que as regras viram dados editáveis. Os dois são respostas às cláusulas "Quando revisitar" do ADR-003, e não ao sistema de hoje.
- **Testes parametrizados para as estratégias.** Cada regra Strategy é uma tabela de casos: para a RN04, 29 minutos, 30 minutos, 4 horas e 4 horas e 1 minuto. Os testes parametrizados do JUnit 5 (`@ParameterizedTest`) expressam essa tabela diretamente, com o `Clock` fixo. O Capítulo 12 os usa.
- **Eventos de domínio dentro do monólito.** Para as notificações da Pergunta 4 do Capítulo 3, o Spring oferece eventos de aplicação (`ApplicationEventPublisher`) e ouvintes que só executam depois do _commit_ (`@TransactionalEventListener`). Sozinhos, eles perdem o evento se o servidor cair entre o _commit_ e o envio. O Spring Modulith acrescenta um registro persistente das publicações, que funciona como a caixa de saída descrita no Apêndice B do Capítulo 3, sem que o projeto precise escrevê-la à mão.
- **Visões materializadas para leitura.** O relatório de ocupação da Pergunta 4, se crescer, pode ler de uma visão materializada do PostgreSQL (`CREATE MATERIALIZED VIEW`), atualizada periodicamente com `REFRESH MATERIALIZED VIEW CONCURRENTLY`. É a forma mais simples de um modelo de leitura separado: o CQRS aplicado a uma única rota, com a defasagem controlada e explícita.
- **Contratos estritos na entrada.** Recusar com `400` campos desconhecidos no corpo, em vez de ignorá-los, torna a atribuição em massa visível para o cliente e ajuda a detectar erros de integração cedo. A configuração é uma linha no Jackson; a decisão de adotá-la, e o seu efeito sobre a evolução compatível da API, são assunto do Capítulo 7.
