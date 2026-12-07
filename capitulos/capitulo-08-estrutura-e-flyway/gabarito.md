# Gabarito do Capítulo 8 — Estrutura do Projeto, Configuração e Migrations com Flyway

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam o arranjo de pacotes da Seção 8.1, a configuração externalizada da Seção 8.2 e o versionamento do esquema da Seção 8.4, com os experimentos de "Quatro recusas" e a Caixa de Destaque sobre o que o `validate` vê. Todos os resultados citados foram reproduzidos no projeto real, com as versões do capítulo (Spring Boot 3.5, Hibernate 6.6, Flyway 11 e PostgreSQL 16). Vale a convenção dos capítulos anteriores: "agora" é quinta-feira, 3 de dezembro de 2026, 9h em São Paulo.

### Pergunta 1 — A migration "inofensiva"

A pergunta parece tratar de uma ferramenta, mas trata do que um histórico de migrations promete. A lição: **uma migration aplicada é um fato consumado**, e corrigir o passado significa escrever o próximo passo.

**a) Por que o Flyway recusa uma mudança que não altera nenhuma tabela.**

Para cada migration aplicada, o Flyway guarda na `flyway_schema_history` um _checksum_: um número calculado sobre o conteúdo do arquivo, comentários inclusive. A cada partida, ele recalcula o número a partir dos arquivos e compara os dois. A correção de Bruno muda o conteúdo, e a partida falha com a mesma mensagem do primeiro experimento da Seção 8.4:

```text
Migration checksum mismatch for migration version 2
-> Applied to database : -1052621099
-> Resolved locally    : 1529472664
```

O Flyway não interpreta o SQL para decidir se a diferença importa, e não deveria. O histórico existe para sustentar uma afirmação forte: **todo ambiente que está na versão 2 executou exatamente o mesmo arquivo**. Para aceitar "só um comentário", alguém (ou alguma ferramenta) teria de julgar cada diferença, e, no dia em que o julgamento errasse, a afirmação deixaria de valer para todos os ambientes, sem que ninguém soubesse. O preço da recusa é pequeno: uma partida que falha com uma mensagem clara. O preço de um histórico que já não prova nada é a deriva de esquema.

**b) As saídas corretas, e em que condição o `repair` é aceitável.**

A própria mensagem do Flyway sugere duas saídas ("_Either revert the changes to the migration, or run repair_"), e a ordem em que aparecem é a ordem de preferência.

- **Desfazer a edição.** É a saída certa para um comentário. O Git guarda o conteúdo aplicado, o arquivo volta a ele, com o erro de digitação, e a partida seguinte passa. O erro fica onde está, como fica um erro de digitação em uma ata já assinada. Se o comentário engana quem lê e precisa mesmo ser corrigido, a explicação correta vai para a documentação ou para o comentário da migration seguinte, e não para a V2.
- **Escrever a migration seguinte.** É a saída para qualquer mudança real de estrutura ou de dados, como mostra o item (c).
- **Executar o `repair`.** O comando realinha o histórico com os arquivos locais: grava os _checksums_ novos no lugar dos antigos e, em bancos sem DDL transacional (não é o caso do PostgreSQL), remove os registros de migrations que falharam. Ele **não executa nenhum SQL** das migrations; só reescreve o histórico. Por isso, é aceitável em uma situação estreita: a diferença é **comprovadamente** inofensiva (comentários, espaços, quebras de linha), a decisão é deliberada, o comando roda **em cada ambiente**, porque cada banco tem o próprio histórico, e a execução fica registrada, na nota da implantação ou no pedido de mudança. Um caso legítimo é o de um editor que trocou as quebras de linha de um arquivo antigo, quando reverter a troca custaria mais do que registrá-la.

O que transforma o `repair` em problema é usá-lo como reflexo para "fazer subir". A forma mais perigosa é automatizá-lo: um _bean_ `FlywayMigrationStrategy` que chama `repair()` antes de cada `migrate()`, ou a propriedade `spring.flyway.validate-on-migrate: false`. Qualquer uma das duas desliga a proteção para todas as migrations futuras, e não só para o comentário de Bruno: a próxima V2 editada, com um `CHECK` a mais, passaria do mesmo jeito.

**c) E se Bruno tivesse acrescentado um `CHECK` à V2.**

Agora a diferença importa, e a recusa do _checksum_ é o que impede um estrago silencioso. Suponha que a restrição fosse `ck_salas_nome_preenchido CHECK (btrim(nome) <> '')`. O Flyway nunca reexecuta uma versão já aplicada. Se a recusa fosse contornada com um `repair`, homologação e produção continuariam **sem** a restrição, enquanto todo banco criado do zero dali em diante a teria: o da máquina de quem entra na equipe, o dos testes do Capítulo 12, o de um ambiente de demonstração. Seriam dois esquemas com o mesmo número de versão, e o histórico afirmaria que são iguais. É a definição exata de **deriva de esquema**: os testes passariam contra um banco que recusa nomes vazios, e a produção continuaria a aceitá-los.

O caminho correto tem dois passos. O primeiro é conferir os dados existentes, porque a restrição nova será verificada contra todas as linhas, e uma única linha fora da regra faz a migration falhar:

```sql
SELECT id, nome FROM salas WHERE btrim(nome) = '';   -- precisa voltar vazio
```

Se a consulta devolver linhas, corrigi-las é uma decisão à parte (qual nome dar a uma sala sem nome não é uma pergunta de SQL). O segundo passo é a próxima versão livre, aqui chamada de V6:

```sql
-- V6__exigir_nome_de_sala_preenchido.sql
ALTER TABLE salas
    ADD CONSTRAINT ck_salas_nome_preenchido CHECK (btrim(nome) <> '');
```

Para `salas`, com algumas dezenas de linhas, isso é instantâneo. Em uma tabela grande, como `reservas` com as cerca de 313 mil linhas do banco de testes do Capítulo 6, o detalhe passa a importar: o `ADD CONSTRAINT` confere todas as linhas segurando a trava mais forte do PostgreSQL (`AccessExclusiveLock`), que bloqueia até as leituras. A alternativa é a forma em dois tempos. Primeiro, `ADD CONSTRAINT ... NOT VALID`, que passa a valer para as linhas novas e alteradas e termina em instantes. Depois, `VALIDATE CONSTRAINT`, que confere as linhas antigas com uma trava mais branda (`ShareUpdateExclusiveLock`), sem bloquear leituras nem escritas. As duas travas foram conferidas em `pg_locks` durante o experimento.

### Pergunta 2 — O ponto cego do `validate`

Esta é a pergunta mais importante do capítulo, porque o erro que ela descreve **não falha em lugar nenhum**: nem na partida, nem nos testes, nem nas respostas da API. Antes da resposta, um esclarecimento sobre o cenário: ele supõe o esquema deste capítulo, ainda sem a V5. O item (c) mostra por que a restrição de exclusão do Capítulo 11 muda o desfecho.

**a) Por que o `validate` não recusou a mudança.**

O `validate` responde a uma pergunta estreita: **"consigo ler e gravar cada atributo das entidades nas colunas que existem?"**. Para respondê-la, ele confere se cada coluna mapeada existe e se o tipo pertence a uma família compatível. Uma coluna `TIMESTAMP` sem fuso passa nas duas verificações: o driver grava um `Instant` nela e lê um `Instant` de volta, e o Hibernate 6.6 trata os dois tipos como compatíveis (é a terceira linha da tabela da Caixa de Destaque). A pergunta que importava era outra: **a coluna continua guardando a mesma coisa?** Ela não faz parte do mapeamento, e nenhuma ferramenta de mapeamento a faz.

**b) O que passa a estar errado, e quando alguém perceberia.**

Com `TIMESTAMPTZ`, a coluna guarda um **instante**: um ponto na linha do tempo, o mesmo para quem está em São Paulo ou em Paris. Com `TIMESTAMP`, ela guarda um **relógio de parede**, uma data e uma hora sem fuso, e o significado sai do dado e passa a morar na convenção de quem grava e de quem lê.

Para ver o que isso significa na prática, o cenário foi reproduzido no projeto real. A reserva 42 de Marina (sala 3, segunda-feira, 7 de dezembro, das 10h às 11h em São Paulo, ou das 13h às 14h UTC) já estava no banco quando a V6 foi aplicada por uma instância com a JVM no fuso de São Paulo. Em seguida, a aplicação gravou uma reserva nova para o mesmo horário.

| Reserva                    | O que a coluna `inicio` guarda | O que o Hibernate lê   | Em São Paulo |
| :------------------------- | :----------------------------- | :--------------------- | :----------- |
| 42, gravada antes da V6    | `2026-12-07 10:00:00`          | `2026-12-07T10:00:00Z` | 7h (errado)  |
| Nova, gravada depois da V6 | `2026-12-07 13:00:00`          | `2026-12-07T13:00:00Z` | 10h (certo)  |

Três fatos explicam a tabela.

1. **A V6 converte os dados existentes no fuso da sessão que a executa.** Para transformar um instante em relógio de parede, o PostgreSQL precisa escolher um fuso, e escolhe o da sessão. O driver JDBC define esse fuso a partir da JVM. A instância que migrou estava em São Paulo, e as 13h UTC viraram "10:00"; com a JVM em UTC, teriam virado "13:00". **O resultado da migration depende da máquina que a executou.**
2. **O Hibernate grava e lê um `Instant` como UTC.** A reserva nova foi guardada como "13:00" tanto com a JVM em São Paulo quanto em UTC (os dois casos foram testados), e o "10:00" da reserva 42 é lido como 10h UTC. A reunião de Marina foi para as 7h da manhã, sem erro e sem aviso.
3. **A tabela passa a misturar duas convenções**, e nada na linha diz qual vale: as reservas anteriores à V6 estão no relógio de São Paulo; as posteriores, no de UTC.

As consequências aparecem em todos os lugares que leem horários. A agenda da sala 3 e o `GET /reservas/minhas` de Marina mostram a reunião às 7h. A RN07 deixa de proteger o passado: um pedido para a sala 3 na segunda, das 10h às 11h, procura sobreposição com o intervalo gravado como 13h–14h, não encontra a reserva 42, guardada como 10h–11h, e é confirmado. No experimento, a verificação de conflito para esse horário encontrou apenas as reservas gravadas depois da V6. E todo leitor que não é o Hibernate, como uma consulta no `psql` ou um relatório em SQL, vê "13:00" para uma reunião das 10h e precisa adivinhar a convenção.

**Quando alguém perceberia** depende de sorte, e esse é o pior traço do defeito:

- **Nunca nos testes.** Uma suíte que cria o banco do zero, como a do Capítulo 12, executa a V6 em tabelas vazias e grava e lê tudo pelo Hibernate, com uma única convenção. Até o teste óbvio, que grava uma reserva e a lê de volta, **passa**: a ida e a volta são coerentes entre si, nos dois fusos testados.
- **Nunca na partida.** O `validate` aprovou o esquema, como visto em (a).
- **Em produção, cedo ou tarde demais.** Se a instância que migrou estava em São Paulo, os primeiros usuários percebem em horas, quando as reuniões existentes aparecem três horas antes, e as reservas duplicadas surgem ao longo da semana. Se estava em UTC, a conversão dos dados antigos sai "certa" por acaso, a aplicação funciona, e o defeito fica latente até que a convenção se quebre: um relatório em SQL, uma consulta nativa, uma migration executada da máquina de alguém em São Paulo. Aí ele aparece semanas ou meses depois, longe da causa.

Desfazer o estrago é mais caro do que evitá-lo. Uma V7 que volte as colunas para `TIMESTAMPTZ` precisa dizer, para cada linha, em que fuso o relógio de parede foi gravado, e a resposta muda de acordo com o momento em que a linha foi escrita em relação à V6. É arqueologia de dados, com a agenda de pessoas reais em jogo.

**c) Que defesa deveria ter barrado a mudança antes da produção.**

- **A revisão da migration como código.** A regra do Capítulo 6 é que todo instante é `TIMESTAMPTZ`. Uma migration que muda o tipo de uma coluna com dados é uma decisão de arquitetura, e não uma simplificação. A expressão "para simplificar" no pedido de mudança deveria acender o alerta.
- **Uma verificação do catálogo nos testes de integração.** O defeito não aparece no comportamento, então a defesa precisa olhar o **esquema**, e o esquema está descrito no catálogo do próprio PostgreSQL. O teste abaixo cabe nos testes de integração do Capítulo 12, contra um PostgreSQL real, e foi verificado nos dois bancos do experimento:

```java
@Test
void todoInstanteTemFuso() {
    List<String> semFuso = jdbc.queryForList("""
        SELECT table_name || '.' || column_name
          FROM information_schema.columns
         WHERE table_schema = 'public'
           AND table_name <> 'flyway_schema_history'
           AND data_type = 'timestamp without time zone'
        """, String.class);

    assertThat(semFuso).as("colunas de instante sem fuso")
                       .isEmpty();
}
```

Contra o banco com a V6, a construção falha e aponta as colunas:

```text
[colunas de instante sem fuso]
Expecting empty but was: ["reservas.inicio", "reservas.fim"]
```

Contra o banco correto, a lista volta vazia. A exclusão da `flyway_schema_history` não é cosmética: a coluna `installed_on` da tabela do Flyway é, ela própria, um `timestamp without time zone`, uma escolha da ferramenta, e não do livro. O teste não depende de nenhuma convenção de fuso, porque lê o lugar onde o significado mora.

- **Uma defesa que viria por acaso.** Com a V5 do Capítulo 11 aplicada, essa V6 nem chegaria a rodar. A restrição de exclusão compara `tstzrange(inicio, fim, '[)')`, e, com colunas sem fuso, a conversão de `TIMESTAMP` para `TIMESTAMPTZ` passaria a depender do fuso da sessão. O PostgreSQL recusa um índice cujo resultado depende da sessão:

```text
ERROR:  functions in index expression must be marked IMMUTABLE
```

É uma proteção real, mas acidental: cobre `inicio` e `fim` de `reservas`, e não `cancelado_em`, `criado_em` ou qualquer coluna de instante criada no futuro. O teste do catálogo cobre todas, por construção.

### Pergunta 3 — A cerca do compilador

**a) Que garantia o compilador deixaria de dar.**

A visibilidade de pacote só vale dentro do mesmo pacote. Com pacotes por camada, o `SalaService` mora em `service` e o `SalaRepository` em `repository`; para que o primeiro enxergue o segundo, o repositório precisa ser `public`, e, a partir daí, **qualquer** classe do sistema também o enxerga, inclusive o `ReservaService`. No arranjo do livro, a mesma linha não compila:

```text
ReservaService.java:3: error: SalaRepository is not public in
com.livro.reservas.sala; cannot be accessed from outside package
```

A regra que se perde é a do Capítulo 4 (ADR-002): o acesso entre módulos acontece só pela camada de serviço, e cada repositório é interno ao módulo dono. O que muda não é a regra, que continua escrita no Capítulo 4, e sim **o momento em que a violação aparece**. Com a cerca, ela aparece na compilação, na máquina de quem a escreveu, antes de qualquer revisão. Sem a cerca, aparece na revisão de código, se alguém notar, ou meses depois, como defeito. E o defeito típico não é de estilo: um `ReservaService` que lê a sala pelo repositório alheio pula o `SalaService.buscarComBloqueio` e, com ele, a trava e a leitura de `ativa` e `capacidade` de que a RN06 e a RN13 dependem.

Há uma perda secundária, de coesão: cada módulo passa a ficar espalhado por três pacotes, e uma mudança em `sala` toca `controller`, `service` e `repository`, misturada com as classes de todos os outros módulos.

**b) Por que o `ReservaRepository` já é público, e o que continua protegendo a fronteira.**

A regra de conflito de horário, `ValidacaoConflitoHorarioStrategy`, mora no subpacote `reserva.validacao` e usa o `ReservaRepository`. Como o Java não tem visibilidade de subpacote, `reserva` e `reserva.validacao` são, para o compilador, pacotes tão distintos quanto `reserva` e `sala`, e o repositório precisa ser público.

O que continua protegendo a fronteira são três coisas, em camadas:

1. **A regra escrita** nos Capítulos 4 e 8: nenhum outro módulo referencia o `ReservaRepository`.
2. **A direção das dependências**, que protege mais do que parece. Como `reserva` depende de `sala` e de `usuario`, qualquer uso do `ReservaRepository` a partir desses dois módulos cria um **ciclo**, e um teste de ciclos o recusa. No experimento dos Próximos Passos, um `SalaService` que injetava o `ReservaRepository` foi barrado exatamente assim. Sobram, sem proteção estrutural, os módulos de que `reserva` não depende, como `security`.
3. **A revisão de código e um teste de arquitetura** com uma regra explícita para o caso que os ciclos não pegam (veja os Próximos Passos).

**c) Uma regra do Capítulo 4 que nem o arranjo do livro permite ao compilador verificar.**

A principal são as **camadas fechadas dentro de um mesmo módulo**. O `SalaController` e o `SalaRepository` estão no mesmo pacote, e a visibilidade de pacote existe justamente para que se enxerguem; nada impede o controller de chamar o repositório diretamente, pulando o serviço, a transação e as regras. Outras regras do Capítulo 4 estão na mesma situação:

- **Entidades entre módulos:** só `SalaService.buscarComBloqueio` e `UsuarioService.referencia` entregam entidades a outro módulo. As entidades são públicas, porque a `Reserva` referencia a `Sala` e o `Usuario`, e o compilador não distingue um uso documentado de um atalho.
- **Entidades não saem da camada de serviço:** nada impede um controller de devolver uma entidade em vez de um DTO.
- **Serviços sem tipos HTTP:** nada impede um serviço de receber um `ResponseEntity` ou a requisição.

Todas têm algo em comum: são regras sobre **papéis** (controller, serviço, repositório, DTO), e o Java só conhece pacotes e modificadores. É o terreno dos testes de arquitetura.

### Pergunta 4 — A implantação que falha pela metade

**a) Em que estado está o banco.**

Na **V6**, com a migration registrada como bem-sucedida. A ordem da partida, mostrada no diagrama da Seção 8.4, explica o resultado: o Flyway roda assim que algo precisa do banco, antes de as classes de configuração do livro terminarem de ser montadas. No experimento, a sequência no _log_ foi exatamente esta: primeiro, `Successfully applied 1 migration to schema "public", now at version v6`; depois, a falha da configuração (`Unknown time-zone ID: America/Sao_Paul`). A tabela `salas` tem a coluna `andar`, obrigatória, e as salas existentes estão no térreo.

A lição de fundo é que **uma implantação não é atômica**. Ela tem pelo menos dois passos com efeitos independentes, migrar o banco e subir a aplicação, e o primeiro pode dar certo quando o segundo falha.

**b) A versão 1.2 sobe? E funciona?**

**Sobe.** O Flyway encontra no histórico uma versão que não conhece e, na configuração padrão, a trata como uma versão "do futuro": apenas avisa.

```text
Schema "public" has a version (6) that is newer than the latest
available migration (3) !
```

No experimento, feito com o projeto deste capítulo, a migration disponível mais recente era a 3; na versão 1.2 da pergunta, o aviso citaria a 5. Em seguida, o `validate` ignora a coluna a mais, como a Caixa de Destaque mostrou, e a aplicação termina de subir. O monitoramento da partida fica verde.

**Mas não funciona por inteiro.** As leituras de salas funcionam, porque o Hibernate só seleciona as colunas que conhece, e as atualizações também, porque o `UPDATE` não toca em `andar`. O cadastro de salas, porém, falha em toda tentativa, porque o `INSERT` da 1.2 não preenche a coluna nova:

```text
ERROR:  null value in column "andar" of relation "salas" violates
not-null constraint
```

Pelo contrato do Capítulo 7, uma violação de restrição não mapeada é um defeito, e o cliente recebe `500 erro-interno`, sem nenhum detalhe técnico. É uma falha parcial, pior do que uma falha total, porque nada a anuncia: só quem tenta cadastrar uma sala a descobre.

A saída imediata é **ir para a frente**: corrigir a variável de ambiente e implantar a 1.3 de novo; o banco já está pronto para ela, e o Flyway não terá nada a fazer. A tentação contrária, remover a coluna à mão para "voltar" o banco, é pior: o histórico continuaria dizendo que a V6 foi aplicada, o Flyway nunca a executaria de novo, e a próxima tentativa de subir a 1.3 falharia no `validate`, por falta da coluna `andar`. Seria a deriva de esquema da Pergunta 1, agora criada de propósito.

**c) Que regra para escrever migrations teria evitado o problema.**

**Toda migration deve ser compatível com a versão anterior da aplicação**, porque a versão anterior pode voltar a rodar sobre ela a qualquer momento. O padrão que realiza essa regra é **expandir e contrair** (_expand and contract_): uma mudança incompatível é dividida em passos compatíveis, distribuídos por versões sucessivas.

```mermaid
flowchart LR
    V12["1.2<br/>não conhece andar"]
    V13["1.3 + V6 (expandir)<br/>andar anulável<br/>1.3 passa a gravar"]
    V14["1.4 + V7 (contrair)<br/>andar NOT NULL"]
    V12 --> V13 --> V14
    V13 -. "volta segura:<br/>1.2 roda sobre a V6" .-> V12
```

1. **Expandir (versão 1.3, com a V6):** a coluna nasce **anulável**, e as salas existentes recebem o térreo. A 1.3 passa a gravar `andar` em todo cadastro e atualização. Se a implantação falhar e a 1.2 voltar, ela roda normalmente sobre a V6: os cadastros feitos nesse intervalo ficam com `andar` nulo, que significa "não informado", e não com um valor falso.
2. **Contrair (versão 1.4, com a V7):** quando nenhuma instância da 1.2 estiver no ar, uma V7 torna a coluna obrigatória (`ALTER COLUMN andar SET NOT NULL`). Antes dela, as salas cadastradas na janela precisam de um andar, e esse valor é uma decisão de negócio, e não de SQL.

Vale comparar com o atalho de criar a coluna já obrigatória, com um valor padrão (`ADD COLUMN andar INT NOT NULL DEFAULT 0`). Ele também faz a 1.2 funcionar sobre a V6, e o experimento confirmou isso; mas a Sala Jatobá, cadastrada pela 1.2 no 3º andar, foi gravada no térreo. O valor padrão faz a versão antiga funcionar **inventando um fato**. Um padrão só é seguro quando é verdadeiro para tudo o que a versão antiga grava.

Duas práticas completam a regra. A primeira é rodar a configuração de produção em homologação antes de migrar, o que teria pegado o fuso digitado errado antes de qualquer mudança no banco. A segunda, tratada nos Próximos Passos, é migrar em uma etapa própria do _pipeline_. Nenhuma das duas substitui o padrão: uma implantação pode falhar por motivos que nenhuma homologação antecipa, e é a compatibilidade com a versão anterior que torna a volta segura.

### Próximos Passos de Evolução

- **Testes de arquitetura com ArchUnit.** O capítulo deixou explícito o que a visibilidade de pacote não alcança; o ArchUnit transforma essas regras em testes comuns, que leem o _bytecode_ do projeto e falham a construção quando uma regra é violada. Três regras cobrem as Perguntas 3(b) e 3(c):

```java
@AnalyzeClasses(packages = "com.livro.reservas",
                importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule controllersNaoUsamRepositorios =
        noClasses().that().haveSimpleNameEndingWith("Controller")
            .should().dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository");

    @ArchTest
    static final ArchRule modulosSemCiclos =
        slices().matching("com.livro.reservas.(*)..")
            .should().beFreeOfCycles();

    @ArchTest
    static final ArchRule repositorioDeReservasSoNoModulo =
        noClasses().that()
            .resideOutsideOfPackage("com.livro.reservas.reserva..")
            .should().dependOnClassesThat()
            .haveSimpleName("ReservaRepository");
}
```

As três foram verificadas em uma cópia do projeto, com violações plantadas de propósito. Um `SalaController` que injetava o `SalaRepository` violou a primeira, que o compilador aceita. Um `SalaService` que injetava o `ReservaRepository` violou a segunda, com o ciclo `reserva -> sala -> reserva` descrito campo a campo. Uma classe em `security` que usava o `ReservaRepository` passou pelas duas primeiras, porque não forma ciclo, e só a terceira a recusou: é o caso que a Pergunta 3(b) deixou sem proteção estrutural. Um detalhe prático: por padrão, uma regra que não encontra nenhuma classe a verificar **falha** (`failed to check any classes`), o que denuncia um nome de pacote digitado errado em vez de aprovar o vazio.

- **Spring Modulith como alternativa de mais alto nível.** Em vez de regras escritas à mão, o Spring Modulith trata cada subpacote direto de `com.livro.reservas` como um módulo e verifica a estrutura inteira com uma linha, `ApplicationModules.of(ReservasApplication.class).verify()`. Ele recusa ciclos entre módulos e, ponto mais interessante, considera **internos** os subpacotes de cada módulo: uma classe de `security` que usasse um repositório movido para `reserva.persistencia` foi recusada com `Module 'security' depends on non-exposed type ... within module 'reserva'`. É a visibilidade de subpacote que falta ao Java, verificada por teste em vez de compilação. Os limites também apareceram no experimento: o Modulith não vê as camadas dentro de um módulo (o `SalaController` com o `SalaRepository` passou) e considera o `ReservaRepository`, que mora no pacote-base de `reserva`, parte da interface pública do módulo. Adotá-lo plenamente pediria mover os repositórios para subpacotes internos, trocando a cerca do compilador por uma cerca de teste. A linha 1.4 do Modulith acompanha o Spring Boot 3.5; a 2.x, o Spring Boot 4.
- **Validação do esquema e do catálogo em CI.** O teste da Pergunta 2 é o primeiro de uma família que o Capítulo 12 reúne em uma classe só, a `EsquemaDoBancoTest`, executada contra um PostgreSQL real com todas as migrations aplicadas. As outras verificações da classe são do mesmo tipo: as restrições nomeadas que o contrato traduz (`ux_usuarios_email_lower`, `uq_salas_nome` e `ex_reservas_sem_sobreposicao`) existem com esses nomes, em `pg_constraint` e `pg_indexes`, porque um nome trocado quebraria a tradução para `409` sem quebrar nenhum teste funcional; o índice parcial de `reservas` mantém o predicado `status = 'CONFIRMADA'`. Um passo além é guardar no repositório o retrato do esquema (`pg_dump --schema-only`) e comparar, a cada construção, o esquema gerado pelas migrations com o retrato: toda mudança de esquema passa a aparecer como diferença revisável no pedido de mudança, como o instantâneo do contrato OpenAPI do Capítulo 12. Para a deriva causada por mudanças manuais em produção, a mesma comparação pode rodar periodicamente contra uma réplica do banco de produção.
- **Migrar em uma etapa própria do _pipeline_.** Em vez de o Flyway rodar na partida de cada instância, uma etapa dedicada executa o `migrate` (com a linha de comando do Flyway ou o plugin Maven) **antes** da implantação, e a aplicação passa a só validar o esquema (`spring.flyway.enabled: false`, mantendo o `ddl-auto: validate`). A falha da Pergunta 4 muda de forma: a migration roda uma vez, com credenciais próprias, mais amplas que as da aplicação, e uma falha nela interrompe a implantação antes de qualquer instância nova subir. Com várias instâncias, a migração também deixa de acontecer na partida de cada uma, à espera da trava com que o Flyway impede duas execuções simultâneas. O padrão expandir e contrair continua necessário, porque a versão anterior segue no ar durante a implantação.
- **`baseline` para adotar migrations em um banco existente.** Quando o sistema substitui uma planilha ou um banco legado que já tem tabelas, o comando `baseline` registra no histórico uma versão inicial (por exemplo, a 1) sem executá-la, e as migrations seguintes partem dali. É a porta de entrada do Flyway em projetos que não nasceram com ele.
- **Metadados de configuração com o `spring-boot-configuration-processor`.** Acrescentado como dependência opcional, o processador lê o `ReservasProperties` durante a compilação e gera a descrição das propriedades `reservas.*`. As IDEs passam a autocompletar e documentar as chaves no `application.yml`, e um nome digitado errado ganha um sublinhado antes de virar uma propriedade ignorada.
- **Módulos de _build_ separados quando a equipe crescer.** A Análise de Trade-offs da Seção 8.1 deixou essa opção para depois. Com módulos Maven separados (`reservas-sala`, `reservas-reserva` e assim por diante), as dependências entre módulos passam a ser declaradas no `pom.xml`, e um ciclo deixa de compilar. O custo é a cerimônia de construção e de versão, que só se paga quando várias equipes trabalham em módulos diferentes.
- **Um cofre de segredos no lugar das variáveis de ambiente.** As variáveis de ambiente resolvem o essencial (nenhum segredo no Git), mas ficam visíveis para quem inspeciona o processo e não têm rotação nem auditoria de acesso. Um cofre de segredos entrega a senha do banco à aplicação na partida, com acesso registrado e troca periódica, e o Spring Boot o integra como mais uma fonte de configuração. O Capítulo 14 retoma o tema na implantação.
