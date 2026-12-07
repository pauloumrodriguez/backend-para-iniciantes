# Gabarito do Capítulo 12 — Pirâmide de Testes: JUnit 5, Mockito, `@WebMvcTest` e Testcontainers

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam a pirâmide e a decisão contra o H2 da Seção 12.1, a borda web da Seção 12.3, os testes de mecanismo e as corridas da Seção 12.4 e a matriz de mutações da Seção 12.5. Os números foram medidos no projeto real (Spring Boot 3.5.16, JUnit 5.12, Mockito 5.17 e Testcontainers 1.21 com PostgreSQL 16.16) e no H2 2.3.232. Duas respostas trazem medições feitas para este gabarito, fora do capítulo: o documento OpenAPI publicado por uma fatia (Pergunta 4) e a espera filtrada por `pg_blocking_pids` (Pergunta 2). Vale a convenção dos capítulos anteriores: "agora" é quinta-feira, 3 de dezembro de 2026, 9h em São Paulo; no elenco dos testes, Marina é a usuária 2, Rafael o 4 e a Peroba a sala 5.

### Pergunta 1 — O H2 para os testes de repositório

A pergunta parece de infraestrutura, e é sobre o que um teste prova. A lição: **um teste prova o comportamento do sistema contra o qual roda; trocar o banco troca a coisa provada**.

**a) A primeira execução e as duas saídas.**

Com o H2 no _classpath_, o `@DataJpaTest` substitui o `DataSource` da aplicação pelo banco embutido (é o que o `@AutoConfigureTestDatabase` faz por padrão), e o Flyway roda sobre ele as migrations do livro. A execução para na primeira linha que importa: a V1 falha com `Unknown data type: "TIMESTAMPTZ"`, o contexto não sobe, e todos os testes da classe falham antes de executar a primeira asserção. Trocar o tipo por `TIMESTAMP WITH TIME ZONE` só leva o erro para a linha seguinte, o índice em `LOWER(email)`, que o H2 também recusa. Na Seção 12.1, o H2 2.3.232, mesmo no modo de compatibilidade com o PostgreSQL, recusou sete construções do esquema e das travas: `TIMESTAMPTZ`, o índice funcional, o índice parcial, `FOR NO KEY UPDATE`, `SET LOCAL lock_timeout`, `CREATE EXTENSION` e `EXCLUDE`.

O colega tem duas saídas, e as duas custam mais do que parecem:

- **Migrations próprias para o H2.** O Flyway aceita uma pasta por fornecedor de banco (`db/migration/{vendor}`), e o colega escreveria uma V1 a V5 "traduzidas". A tradução não existe para tudo: o índice funcional, o índice parcial e a restrição de exclusão não têm equivalente no H2 e simplesmente desaparecem. O projeto passa a manter dois esquemas, cada migration nova é escrita duas vezes, e a cópia testada nunca é a que vai para produção.
- **Esquema gerado pelo Hibernate.** Desligar o Flyway nos testes e usar `ddl-auto: create-drop` dispensa a tradução, mas o esquema testado passa a ser o que as entidades descrevem. E as entidades do livro, de propósito, não repetem o esquema (Capítulo 6): nenhum `nullable`, nenhum `unique`, nenhum índice, nenhum `CHECK`, nenhum nome de restrição, nenhuma V5. É a negação da fonte única do esquema que o ADR-004 adotou.

Nas duas saídas, o degrau novo testaria justamente o que depende do dialeto: consultas, restrições e travas.

**b) Um teste verde no H2 que prova outra coisa.**

O primeiro exemplo nasce na preparação. Um teste da paginação de `findByUsuarioId` cria, por comodidade, três reservas de Marina na Peroba, todas de terça, 8 de dezembro, das 14h às 15h, mudando só o título. No H2, sem a V5, o teste passa. No PostgreSQL, o segundo `save` falha com `23P01`, antes de qualquer asserção. O teste estava verde porque o banco aceitou um mundo que a produção nunca aceita: a preparação descrevia dados impossíveis.

O segundo exemplo é a trava. Um teste do `findByIdWithLock` abre duas transações e verifica que a segunda espera a primeira. No H2, o dialeto do Hibernate escreve `FOR UPDATE`, porque o H2 não conhece `FOR NO KEY UPDATE`, e o teste passa: ele prova a trava do H2. O raciocínio do livro depende do que o PostgreSQL faz com o `FOR NO KEY UPDATE` ao lado do `FOR KEY SHARE` que a chave estrangeira pede em cada `INSERT`: é o que deixa a criação de reservas de um usuário seguir enquanto o usuário está travado (Capítulo 11) e o que abre o caminho até o `23P01` (Seção 12.4). Nada disso existe no H2. O teste é verde, e a prova é de outro sistema.

**c) A alternativa sem trocar de banco.**

O problema original é a integração contínua sem Docker, e não o banco. O capítulo já dividiu a suíte em duas velocidades com a etiqueta `@Tag("integracao")`. A base rápida roda em qualquer máquina:

```text
$ mvn test -DexcludedGroups=integracao
[INFO] Tests run: 55, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total time:  6.637 s
```

Nenhuma linha do Testcontainers aparece no _log_ dessa execução. O desenho da integração contínua fica com dois trabalhos: a base rápida a cada envio, em qualquer executor, e o grupo de integração (79 execuções, cerca de 15 segundos depois da subida) em um executor com Docker antes da integração ao ramo principal. A maioria dos executores Linux hospedados já tem Docker, e o Testcontainers também aceita um Docker remoto, pela variável `DOCKER_HOST`.

Se o colega quiser mesmo um degrau de repositório, ele cabe no Docker: `@DataJpaTest` com `@AutoConfigureTestDatabase(replace = NONE)` e `@Import(PostgresDeTeste.class)` sobe só a JPA, sem Tomcat nem segurança, contra o mesmo PostgreSQL 16 do resto da suíte. O degrau existe; ele só não roda sem Docker.

### Pergunta 2 — O teste intermitente

A pergunta é sobre sincronização. A lição: **um teste de concorrência espera por um fato, nunca por um tempo, e o fato precisa ser o fato certo**.

**a) As causas.**

Para a espera **não aparecer** no prazo, duas causas:

1. **A requisição demora mais de 5 segundos para chegar à trava.** O executor da integração contínua tem poucos processadores, divididos entre a JVM dos testes, o Tomcat embutido e o contêiner do PostgreSQL; a primeira requisição a uma rota paga carregamento de classes e compilação; uma pausa do coletor de lixo cai no meio. Na máquina dos desenvolvedores, o mesmo caminho leva milissegundos: na suíte medida, o teste inteiro levou 0,05 segundo.
2. **A requisição nunca chega à trava.** Ela termina antes, com uma resposta de erro, e o ajudante só percebe depois de 5 segundos, com uma mensagem que esconde o que aconteceu. Uma fonte típica de diferença entre as máquinas é a ordem: o Surefire roda as classes, por padrão, na ordem do sistema de arquivos, que não é a mesma no macOS dos desenvolvedores e no Linux da integração contínua, e um estado deixado por outra classe (um valor estático, um dado fora do elenco) pode mudar a resposta de Marina.

Para a espera aparecer **antes** de Marina chegar à trava, uma causa: a consulta conta **qualquer** conexão parada em **qualquer** trava do banco. Se a integração contínua ligar a execução paralela do JUnit para ganhar tempo, um teste de outra classe que segura ou espera uma trava no mesmo contêiner satisfaz o ajudante, e a sessão confirma cedo demais. Essa causa não produz a falha do enunciado; produz algo pior, como a próxima resposta mostra.

**b) O `Thread.sleep(2000)`.**

Melhora pouco: o teste fica mais simples e deixa de depender da visão `pg_stat_activity`, e a mensagem `nenhuma espera por trava em 5 s` desaparece.

Piora o custo e a confiança. Cada execução paga 2 segundos fixos, contra os 0,05 segundo medidos. E a falha intermitente não some: ela troca de sinal. Em um executor lento, a sessão confirma antes de Marina chegar à sala. Marina, então, não espera nada: a regra RN07 enxerga a reserva de Rafael já confirmada e responde `409` com o intervalo no detalhe, exatamente a resposta que o teste espera. O teste passa sem que a requisição tenha esperado.

É isso que ele deixa de provar: a espera. Com a variante da colega, a da trava removida, o teste com o `sleep` continua pegando a regressão quando Marina chega a tempo (ela passa pela RN07, espera na V5, e o detalhe sai do _handler_), e passa a deixá-la escapar sempre que o executor estiver lento. O teste troca um vermelho às vezes sem motivo por um verde às vezes sem motivo, e um verde que mente é pior que um vermelho barulhento: ninguém investiga um verde.

**c) Um `aguardarEsperando` mais preciso.**

Três refinamentos, nenhum deles com prazo maior.

O primeiro pergunta pelo fato certo: não "alguém espera alguma trava", e sim "alguém espera **esta sessão**". A função `pg_blocking_pids(pid)` do PostgreSQL devolve, para cada conexão, as conexões que a bloqueiam. A sessão guarda o próprio número de processo ao nascer (`SELECT pg_backend_pid()`), e o ajudante conta só quem está bloqueado por ela:

```java
            Integer esperando = observador.queryForObject("""
                    SELECT count(*) FROM pg_stat_activity
                     WHERE ? = ANY (pg_blocking_pids(pid))""",
                    Integer.class, pid);
```

Medido para este gabarito: os dois testes de mecanismo passam com a consulta nova, tanto a espera na trava da sala quanto a espera na V5, que é uma espera pela transação da sessão; e a variante sem a trava da sala continua falhando, no detalhe, como na Seção 12.4. A documentação do PostgreSQL avisa que chamadas frequentes à função têm custo, porque ela consulta o estado do gerenciador de travas; uma chamada a cada 20 milissegundos, durante um teste, é irrelevante.

O segundo falha cedo quando a requisição já terminou: o ajudante recebe o `CompletableFuture` da requisição e, se `isDone()` for verdadeiro antes de a espera aparecer, falha na hora, com o status e o corpo da resposta. A causa 2 deixa de se esconder atrás de 5 segundos de silêncio.

O terceiro tira o caminho frio da janela medida: uma requisição de aquecimento antes da sessão travar a sala paga o carregamento de classes e a primeira conexão fora do prazo.

### Pergunta 3 — A rota nova sem trava

A pergunta mostra o limite de uma suíte verde. A lição: **um teste protege o código que exercita; uma rota nova nasce sem testes, e as defesas em profundidade escondem o que falta**.

**a) Os testes que falham.**

Um só: o `ContratoOpenApiTest`, porque a operação nova muda o documento OpenAPI. E falha pelo motivo errado: ele diz "o contrato mudou", e não "a trava sumiu", e quem implementou vai, corretamente, regenerar o instantâneo no mesmo _pull request_.

O resto continua verde. O `ReservaServiceTest` verifica a ordem de `criar` e de `reagendar`, e não a do método novo. Os testes de fatia simulam o serviço. Os testes de mecanismo e as corridas disparam `POST /api/v1/reservas`, que continua travando. Até uma corrida copiada para a rota nova passaria: na Seção 12.4, sem a trava da sala, as 20 rodadas da corrida ficaram verdes, porque a V5 segurou o _double booking_ e o _handler_ traduziu o `23P01` para `409`.

**b) A recorrente contra a avulsa.**

A recorrente não espera a trava da avulsa. Os quatro `INSERT`s dela verificam a chave estrangeira `sala_id` com `FOR KEY SHARE`, compatível com o `FOR NO KEY UPDATE` que a avulsa segura. O desfecho depende de quem chega primeiro a cada ponto:

- **A avulsa confirma antes de a recorrente checar a terceira semana.** A regra RN07 da recorrente enxerga a avulsa e recusa: `409 conflito-de-horario`, com o detalhe da regra citando a terceira semana. A transação inteira é desfeita, e nenhuma das quatro reservas fica. A avulsa recebe `201`.
- **As duas passam pela RN07 antes de qualquer confirmação.** O segundo `INSERT` da terceira semana espera, na V5, a transação do primeiro. Quando ela confirma, o segundo falha com `23P01`, e o _handler_ responde `409 conflito-de-horario` com `regra = RN07` e o detalhe genérico. Se a perdedora for a recorrente, a série inteira é desfeita, inclusive as semanas 1, 2 e 4; se for a avulsa, a recorrente fica com as quatro.

No banco, as duas reservas conflitantes nunca coexistem, e a recorrente é tudo ou nada. A RN07 resiste graças à V5 e ao nome da restrição lido do _driver_; com o `getConstraintName()` do Hibernate, a perdedora receberia `500` (mutação da Seção 12.5). Há ainda um detalhe de tempo: a espera na V5 é uma espera por trava, e a avulsa, que passou pela porta da sala, carrega o `lock_timeout` de 3 segundos; se a recorrente segurasse a transação por mais tempo que isso, a avulsa receberia `409 recurso-ocupado`.

O dano real está no que a V5 não cobre. A restrição protege só a RN07 (Seção 11.5). Sem a trava da sala, uma desativação (RN11) ou uma redução de capacidade (RN14) pode acontecer entre a leitura da sala pela recorrente e a confirmação dela: a verificação de reservas pendentes do administrador não enxerga as quatro reservas ainda não confirmadas, e o resultado são quatro reservas em uma sala inativa, ou acima da nova capacidade. Nenhuma restrição do banco pega esse caso. A trava esquecida não custa um _double booking_; custa as regras que só a trava protege.

**c) O teste que pega a trava esquecida.**

O nome diz o mecanismo: `recorrenteEsperaATravaDaSalaEEnxergaQuemChegouAntes`. Ele mora no topo, em uma classe `@TesteDeIntegracao` do pacote `reserva`, ao lado do teste equivalente da rota avulsa:

- **Preparar:** o elenco; uma `SessaoParalela` trava a Peroba (`SELECT id FROM salas WHERE id = 5 FOR NO KEY UPDATE`) e insere, sem confirmar, uma reserva de Rafael na terceira semana, terça, 22 de dezembro, das 14h às 15h.
- **Agir:** Marina pede, em outra _thread_, a série de quatro terças das 14h às 15h a partir de 8 de dezembro; `aguardarEsperando(1)` confirma que a requisição parou; a sessão confirma.
- **Verificar:** `409 conflito-de-horario` com `regra = RN07` e o detalhe contendo `2026-12-22T14:00-03:00`, porque só a regra cita o intervalo; e nenhuma reserva de Marina naquelas terças, porque a série é tudo ou nada.

Com a trava esquecida, a requisição não para na sala, e sim na V5 (o ajudante enxerga a espera, inclusive com o filtro por `pg_blocking_pids`, porque quem bloqueia é a transação da sessão). O `409` sai do _handler_, sem o intervalo, e o teste falha no detalhe, como falhou com a variante da colega.

Um complemento mais barato mora na base: um teste do serviço com `InOrder`, que exige `salas.buscarComBloqueio(5L)` depois das regras de período e antes das regras de reserva, pega a omissão em milissegundos e sem Docker. Ele prova a ordem das chamadas, e não que a trava funciona; os dois degraus juntos repetem o par que a rota avulsa já tem.

### Pergunta 4 — O contrato que muda de propósito

A pergunta separa duas coisas que o teste de instantâneo junta. A lição: **o instantâneo não proíbe mudanças; ele transforma cada mudança de contrato em uma diferença que alguém precisa ler**.

**a) A mudança não é compatível.**

Pelos critérios da Seção 7.6, remover ou renomear um campo da resposta é incompatível: um cliente que lê `numeroParticipantes`, como o aplicativo da equipe de Paris, passa a ler um campo que não existe, e o que acontece depende da linguagem (um `null`, um zero, uma exceção). O benefício, "fica mais curto", é estético; o custo cai sobre quem não pediu. Se a troca chegasse também aos pedidos, a entrada estrita pioraria o quadro: um cliente antigo que ainda envia `numeroParticipantes` receberia `400` por campo desconhecido. Na matriz da Seção 12.5, essa mesma troca compilou e passou em todos os outros testes; só o instantâneo falhou.

**b) Os caminhos.**

- **Desistir.** O nome fica, e o instantâneo também. Quando o motivo é estético, costuma ser a resposta certa.
- **Expandir sem contrair, na v1.** A resposta ganha `participantes` ao lado de `numeroParticipantes`, um campo novo e, portanto, compatível, e o antigo é marcado como depreciado no documento (`@Schema(deprecated = true)`, que sai como `deprecated: true`). O instantâneo falha, e a diferença mostra só acréscimos: a propriedade nova, a marca de depreciação, o item novo na lista de obrigatórios. O revisor confirma que nada foi removido, e o instantâneo é regenerado no mesmo _pull request_. A contração nunca acontece na v1, porque remover o campo antigo é incompatível: os dois nomes convivem até uma v2.
- **Uma v2.** `/api/v2/reservas` usa o nome novo, em uma camada Web nova sobre os mesmos serviços (ADR-002), e a v1 responde com os cabeçalhos `Deprecation` e `Sunset` durante o prazo anunciado. O instantâneo ganha os caminhos e os esquemas da v2, só acréscimos; na data do `Sunset`, perde os caminhos da v1, uma remoção aprovada porque o prazo venceu.

Nos três caminhos, o instantâneo faz o mesmo trabalho: falha, quem mudou copia o `target/openapi-atual.json` sobre o arquivo versionado, e a diferença no _pull request_ é a lista de mudanças do contrato, para revisão. Uma linha removida ou renomeada em um caminho existente é o sinal de incompatibilidade.

**c) O instantâneo em uma fatia.**

Medido para este gabarito. Na fatia como o capítulo a montou (`@TesteDaBordaWeb` com todos os controladores e os quatro serviços e o `UserDetailsService` como `@MockitoBean`), `GET /v3/api-docs` responde `404`: o Springdoc não registra a sua configuração automática para o `@WebMvcTest`. Trazida à mão, do jeito que a fatia traz o que falta, ela funciona:

```java
@TesteDaBordaWeb                       // todos os controladores
@Import(OpenApiConfig.class)
@ImportAutoConfiguration({ SpringDocConfiguration.class,
        SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class,
        SpringDocSpecPropertiesConfiguration.class,
        SpringDocPageableConfiguration.class,
        SpringDocSortConfiguration.class,
        SpringDocSecurityConfiguration.class })
class ContratoNaFatiaTest {
    // @MockitoBean: ReservaService, SalaService, UsuarioService,
    // AuthService e UserDetailsService
}
```

O documento saiu idêntico ao instantâneo, nas 1.816 linhas; o teste levou 0,62 segundo, e a classe, 3,4 segundos com o contexto frio. Como o `OpenApiConfig` tem visibilidade de pacote, a classe precisa morar em `config`, como a `BordaWebDeTeste`.

O ganho é o tempo até a resposta: a verificação do contrato entra na base rápida, sem Docker. No topo, o custo extra já é quase nulo (0,37 segundo, com o contexto compartilhado); o que a fatia antecipa é só o momento em que a falha aparece.

A perda é a garantia. O documento da fatia é montado a partir de uma lista feita à mão; o de produção, a partir da aplicação inteira. Tudo o que contribui para o documento fora da lista (um segundo personalizador em outra classe de configuração, uma propriedade `springdoc.*` em outro perfil, uma dependência nova de um controlador) faz a fatia divergir da produção sem ficar vermelha. É a mesma máscara do `JacksonConfig` na Seção 12.5: a fatia o importava pelo nome, e só o teste da borda de produção percebeu a anotação removida. O teste do topo compara o documento que **o servidor de verdade publica**, que é a definição de contrato. A recomendação é mantê-lo no topo; uma cópia na fatia pode somar velocidade, mas não o substitui.

### Próximos Passos de Evolução

- **Testes de mutação automatizados (PIT).** A matriz da Seção 12.5 foi feita à mão, com 17 variantes. O PIT (`pitest-maven`, objetivo `mutationCoverage`, com o _plugin_ do JUnit 5) gera mutantes automaticamente no _bytecode_ (troca `<` por `<=`, nega condições, remove chamadas a métodos `void`, troca valores de retorno), roda os testes que cobrem cada linha mutada e informa quantos mutantes sobreviveram. Rende mais na base, onde cada execução custa milissegundos; a análise incremental limita o trabalho às classes que mudaram. O limite apareceu neste capítulo: as mutações mais perigosas do livro não estavam no _bytecode_ (uma anotação `@Lock` ou `@Configuration`, uma migration SQL, uma propriedade do YAML), e o PIT não as produz. A matriz manual continua para essas; o PIT cobre o resto em escala.
- **Testes de contrato orientados ao consumidor (Pact ou Spring Cloud Contract).** O instantâneo diz que o contrato mudou; não diz se alguém usava o que mudou. Com o Pact, o cliente da equipe de Paris escreve as suas expectativas (as rotas que chama, os campos que lê) em um arquivo de contrato publicado em um repositório compartilhado (_broker_), e o _build_ do servidor verifica cada contrato contra a aplicação de verdade: renomear um campo que ninguém lê passa; renomear um que Paris lê falha, com o nome do consumidor. O Spring Cloud Contract inverte a autoria: o provedor escreve os contratos, dos quais saem testes para o servidor e simulações para os clientes. Os dois pagam quando os consumidores são muitos e conhecidos, ao custo de um _broker_ e de disciplina dos dois lados.
- **Testcontainers Reuse e perfis de integração contínua.** Na máquina do desenvolvedor, 7,1 segundos de cada execução são a subida do contexto e do contêiner. Com a reutilização (`withReuse(true)` no contêiner e `testcontainers.reuse.enable=true` no `~/.testcontainers.properties` do desenvolvedor, nunca no do projeto), o contêiner sobrevive entre execuções. A documentação ainda a trata como experimental e não indicada para a integração contínua: o contêiner não é removido ao fim, e o banco guarda estado entre execuções, o que torna o `TRUNCATE` do elenco obrigatório. Na integração contínua, o caminho é outro: um perfil Maven que separe a base rápida (a cada envio) do grupo de integração (antes da integração ao ramo principal), ou a divisão convencional por _plugin_, com o Surefire para a base e o Failsafe (classes `*IT`, `mvn verify`) para a integração. O que não fazer: repetir automaticamente os testes que falham (`rerunFailingTestsCount`), que transforma o vermelho intermitente da Pergunta 2 em verde sem corrigir a causa.
- **Testes de carga com k6 ou Gatling.** A suíte prova a correção com duas requisições ao mesmo tempo; não mede o comportamento com 150, a abertura do auditório da Pergunta 4 do Capítulo 11. O k6 e o Gatling disparam centenas de usuários virtuais contra a API rodando em contêiner (Capítulo 13) e medem percentis de latência, vazão e erros por tipo: quantos `409 recurso-ocupado` aparecem quando a fila da sala passa de 3 segundos, em que ponto as 10 conexões do Hikari viram o gargalo. Esses números são a matéria-prima do Capítulo 14: as métricas a observar em produção (tempo de posse das travas, espera por conexão, `409` por tipo) e os limites dos alarmes. Um teste de carga é um experimento, com ambiente próprio, e não uma etapa de cada _commit_.
