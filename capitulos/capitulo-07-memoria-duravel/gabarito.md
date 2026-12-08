# Gabarito do Capítulo 7 — A Memória Durável

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — O horário "errado"

**a) Não há defeito.**

`TIMESTAMPTZ` não guarda fuso: o PostgreSQL converte o valor recebido para UTC e grava o instante absoluto. Na leitura, o `psql` exibe esse instante no fuso **da sessão**, e a sessão da analista, como costuma acontecer em servidores, está em UTC. `2026-12-07 13:00:00+00` é o mesmo instante que `2026-12-07 10:00:00-03`: a reunião das 10h de Marina, exatamente como deveria.

**b) Mudar o fuso da sessão.**

```sql
SET TIME ZONE 'America/Sao_Paulo';
SELECT inicio, fim FROM reservas WHERE id = 42;
```

O comando vale só para a sessão dela. Nada muda no banco nem na aplicação.

**c) O instante, e com ele a garantia de que o valor significa uma coisa só.**

Um `TIMESTAMP` guarda `10:00:00` sem referência, e o significado passa a depender de uma convenção não escrita ("está em São Paulo"). O que se perde:

- **A conversão passa a depender de configuração.** O driver traduz entre o valor sem fuso e o `Instant` da aplicação usando o fuso da máquina ou da sessão; um servidor configurado em UTC grava e lê horários deslocados em 3 horas, sem erro algum.
- **O relógio de parede pode saltar.** Se o horário de verão voltar, uma hora do ano se repete e outra não existe, e um valor de parede deixa de identificar um instante.
- **A unidade de Manaus**, ou qualquer mudança do fuso institucional, faria os dados antigos mudarem de significado.
- **A defesa existente cai.** O teste `todoInstanteTemFuso`, do `EsquemaDoBancoTest`, falharia, e é para isso que ele existe.

Para ler o banco no horário de São Paulo, basta o comando do item b. A legibilidade é um problema de exibição, e se resolve na exibição.

**d) Porque o dia civil passaria a depender de quem está conectado.**

`inicio::date` extrai o dia no fuso **da sessão**. Uma reserva das 22h de segunda-feira em São Paulo é terça-feira em uma sessão em UTC. Uma consulta "as reservas do dia 7" daria resultados diferentes conforme a configuração de quem a executa. Por isso o banco só compara instantes, e o dia civil é calculado na aplicação, com o `ZoneId` institucional: a agenda de um dia vira um intervalo de instantes, do início do dia ao início do dia seguinte, no fuso da instituição. De quebra, uma comparação direta com a coluna aproveita o índice, e uma expressão aplicada à coluna em geral não.

### Pergunta 2 — Esquema ou aplicação?

A regra de bolso: se uma linha que viola a condição é **dado corrompido**, a condição pertence ao esquema; se é apenas um **pedido recusado**, pertence à aplicação. Muitas pertencem às duas, cada uma com o seu papel: a aplicação para **responder bem**, o esquema para **nunca falhar em silêncio**.

**a) Às duas.**

Toda reserva tem um título: ele aparece na agenda pública e diz a quem procurar para negociar um horário. Uma linha sem título é dado corrompido. O esquema tem `titulo VARCHAR(200) NOT NULL`, e a aplicação recusa o título ausente ou em branco com `400`, por Bean Validation (Capítulo 9). O `NOT NULL` não pega o texto em branco; um `CHECK (btrim(titulo) <> '')` completaria a defesa no esquema.

**b) À aplicação.**

A duração máxima é uma **política** da instituição. Uma reunião de 5 horas gravada não é dado corrompido: se a política mudar para 6 horas, ela passa a ser válida, e as reservas aceitas sob a política antiga continuam legítimas. Uma restrição no esquema obrigaria a uma migration a cada mudança de política.

**c) À aplicação.**

Um `CHECK` enxerga só a linha gravada, e a capacidade está em outra tabela. Além disso, a relação muda pelo outro lado: a capacidade de uma sala pode ser editada depois (RN14 decide quando), e uma reserva aceita ontem não se torna corrompida porque alguém editou a sala hoje.

**d) À aplicação, e a restrição recusaria dados legítimos.**

Um `CHECK` deve dar sempre o mesmo resultado para a mesma linha, e este muda com o relógio. O banco o confere em toda gravação da linha, e não só na primeira. Três momentos em que ele recusaria um dado legítimo:

- **o cancelamento de uma reserva em andamento.** Às 9h, Rafael cancela a reunião que começou às 8h30, o que a RN09 permite. O `UPDATE` grava a linha de novo, `inicio > now()` é falso, e o cancelamento falha;
- **a restauração de um *backup***, em que todas as reservas passadas seriam recusadas;
- **qualquer correção** em uma reserva que já aconteceu.

A RN03 é uma condição do **momento do pedido**, como o Capítulo 4 já tinha concluído, e não uma propriedade da linha.

### Pergunta 3 — A migration editada

**a) Produção não sobe; um banco novo sobe diferente.**

Na partida, o Flyway compara o *checksum* de cada migration aplicada com o do arquivo. O da V3 mudou, a validação falha com uma divergência de *checksum*, e a aplicação não inicia. Em um banco novo, vazio, a V3 editada é aplicada inteira, com a coluna nova. Os dois ambientes passam a ter esquemas diferentes sob o mesmo número de versão, que é exatamente o que as migrations existem para impedir.

**b) Uma migration nova.**

O arquivo aplicado não se altera; corrige-se com uma migration nova, com a próxima versão livre (no projeto final, a V6):

```sql
-- V6__adicionar_observacoes_reservas.sql
ALTER TABLE reservas ADD COLUMN observacoes VARCHAR(500);
```

Ela roda uma vez em cada ambiente, em ordem, e deixa rastro no histórico.

**c) Dois problemas, entre os três da Seção 7.2.**

O `ddl-auto: update` **só acrescenta**: renomear um atributo cria uma coluna nova e vazia e abandona a antiga, sem erro algum. Ele **não conhece** `CHECK`s nem índices parciais, que o esquema do livro usa. E **não deixa rastro** do que mudou, nem permite revisar a mudança antes de ela acontecer em produção.

**d) Exige, se a aplicação for usar a coluna.**

A entidade ganha o campo, e o resto da fatia decide se ele entra no pedido e na resposta. Se a entidade ganhar o campo e a migration for esquecida, a conferência da partida (`ddl-auto: validate`) não encontra a coluna, e a aplicação **não inicia**, com uma mensagem que nomeia a coluna e a tabela. É o erro barulhento na hora certa. O caso inverso, a coluna sem o campo, passa sem aviso: a conferência só olha o que a entidade declara.

### Pergunta 4 — Testes mais rápidos

**a) Os três.**

- `todoInstanteTemFuso` consulta o catálogo de colunas do banco **dos testes**. Em outro banco, os tipos têm outros nomes, e a resposta nada diz sobre o PostgreSQL de produção.
- `indiceParcialMantemOStatusLiteral` lê `pg_indexes`, que só existe no PostgreSQL, e confere a sintaxe de um índice parcial que outro banco pode nem aceitar.
- `tresMigrationsAplicadasComSucesso` confere que as migrations rodaram, e elas usam `TIMESTAMPTZ` e índice parcial. Ou não rodam no banco em memória, ou rodam versões adaptadas, e o teste passa a provar algo sobre arquivos que não vão para produção.

**b) Que o PostgreSQL responde do mesmo jeito.**

O teste verde provaria que a consulta de conflito funciona **naquele** banco: a comparação de instantes, o filtro de status e o tratamento das reservas encostadas. Deixaria de provar que funciona com o `TIMESTAMPTZ`, o índice parcial e o planejador do PostgreSQL. E, a partir do Capítulo 8, o que mais importa: travas, limite de espera e restrição de exclusão são comportamentos do PostgreSQL, com outra semântica, ou nenhuma, em um banco em memória. Um teste verde ali não diz nada sobre a produção.

**c) A partida repetida.**

Com um contexto por classe, cada classe sobe a aplicação de novo, e o `PostgresDeTeste`, que é um *bean* do contexto, sobe um contêiner novo junto. Volta o custo que o `@DirtiesContext` cobrava no Capítulo 6, uma partida que cresce com o número de testes, agora multiplicado pelos 6 segundos do contêiner. A economia proposta viraria uma perda.

**d) Uma coluna `JSONB` no próprio PostgreSQL.**

O ADR-004 manda revisitar "quando surgirem dados de estrutura variável sem relações fortes", e diz o primeiro passo: **antes de trocar de banco, colunas `JSONB` no próprio PostgreSQL**. Os equipamentos de cada sala, com formatos diferentes, cabem em uma coluna `JSONB` da tabela `salas`, que o PostgreSQL consegue indexar e consultar. As reservas, as travas e as restrições continuam onde estão. Um banco de documentos só entraria se o volume ou a natureza desses dados passassem a dominar o sistema.

### Próximos Passos de Evolução

- **Migrations sem parada.** Mudanças de esquema em uma tabela grande podem travá-la durante a migration. O padrão *expand and contract* faz a mudança em passos compatíveis (acrescentar, copiar, trocar a leitura, remover), um por versão da aplicação.
- **Auditoria de esquema na esteira.** Ferramentas que comparam o esquema gerado pelas migrations com o esperado, ou que recusam migrations perigosas (como um `ALTER TABLE` que reescreve a tabela inteira), completam o `EsquemaDoBancoTest`.
- **Dados de referência por migration.** Hoje o elenco dos testes é criado por SQL no `CenarioDeTeste`. Dados que precisam existir em todos os ambientes, como tipos de sala, entrariam por migrations de dados, separadas das de estrutura.
