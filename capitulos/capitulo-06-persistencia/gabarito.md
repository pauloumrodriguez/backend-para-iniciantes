# Gabarito do Capítulo 6 — Modelagem Relacional e Persistência: PostgreSQL + JPA/Flyway vs. Documentos vs. Em Memória/Arquivo

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam o esquema e os índices da Seção 6.2, o mapeamento e os repositórios da mesma seção, as alternativas das Seções 6.3 e 6.4 e o ADR-004 da Seção 6.5. Os números de páginas e de comandos SQL vêm do mesmo banco de testes do capítulo (trinta salas, cinco anos de reservas, cerca de 313 mil linhas). Vale a convenção dos capítulos anteriores: "agora" é quinta-feira, 3 de dezembro de 2026, às 9h, no fuso institucional de São Paulo (`-03:00`).

### Pergunta 1 — O parâmetro que parecia mais elegante

A pergunta mostra um defeito que não aparece no código, nem nos testes, nem nas primeiras horas de produção: a consulta continua **certa** e deixa de ser **garantidamente rápida**.

**a) Resultados e desempenho.**

_Os resultados não mudam._ Com `StatusReserva.CONFIRMADA` no parâmetro, o predicado `r.status = :status` filtra exatamente as mesmas linhas que o literal filtrava. A RN07 continua recusando os mesmos conflitos.

_O desempenho deixa de ser garantido._ O índice `idx_reservas_sala_periodo` só contém as reservas confirmadas. Para usá-lo, o planejador precisa **provar**, no momento em que monta o plano, que toda linha procurada satisfaz `status = 'CONFIRMADA'`; caso contrário, o índice deixaria de fora linhas que a consulta deveria encontrar. Com o literal, a prova é imediata. Com um parâmetro, depende do plano:

- Um **plano personalizado** (_custom plan_) é montado para os valores daquela execução. O planejador vê `'CONFIRMADA'` e pode usar o índice parcial.
- Um **plano genérico** (_generic plan_) é montado uma vez e reutilizado para **qualquer** valor, inclusive `'CANCELADA'`. Ele não pode usar o índice parcial, e a única alternativa que resta é a varredura completa.

O driver JDBC do PostgreSQL passa a usar comandos preparados no servidor depois de algumas execuções do mesmo SQL, e o PostgreSQL decide, por heurística, entre continuar montando planos personalizados e passar ao genérico. No banco de testes, as duas situações ficaram visíveis:

```text
-- comando preparado, planos personalizados (o padrão até aqui)
Index Only Scan using idx_reservas_sala_periodo on reservas
                                        planos personalizados: 7

-- o mesmo comando com plan_cache_mode = force_generic_plan
Parallel Seq Scan on reservas
  Filter: (inicio < $4) AND (fim > $3) AND (sala_id = $1)
          AND (status = $2)
                                        páginas lidas: 5.328
```

Na configuração padrão, a heurística manteve os planos personalizados, porque o genérico custaria muito mais; o preço foi planejar a consulta a cada execução. Mas basta uma configuração diferente (`plan_cache_mode`, ajustada por um administrador de banco ou por uma ferramenta de conexões), uma mudança nas estatísticas da tabela ou uma versão nova do PostgreSQL com outra heurística para que a consulta mais frequente do sistema passe a ler a tabela inteira. É o que o capítulo chamou de desempenho que depende de heurística: ele não é uma propriedade do código.

**b) Por que ninguém percebe a tempo.**

- **Os testes têm poucas linhas.** Com três reservas na tabela, a varredura completa é o plano **mais barato**, e o planejador a escolheria de qualquer jeito, com ou sem índice. Os tempos são iguais, e nenhum teste funcional mede plano de execução.
- **O resultado está certo.** Todos os testes da RN07 passam, porque a semântica não mudou.
- **As primeiras execuções são personalizadas.** Mesmo em produção, os primeiros comandos de cada conexão são planejados com o valor real e usam o índice. O problema, quando aparece, aparece depois, em produção, e cresce com a tabela: com 5 mil páginas por verificação de conflito e várias reservas por minuto, a degradação é gradual, e não um erro.

Por isso, a regra do livro é taxativa ("toda consulta que deve usar o índice parcial escreve o status como literal") e vale como item de revisão de código, e não como algo que os testes vão apontar.

**c) O relatório sem prejudicar a RN07.**

A causa do problema é **reaproveitar uma consulta de domínio para uma pergunta diferente**. A RN07 pergunta "há reserva que **ocupa** este horário?"; o relatório pergunta "quais reservas **canceladas** caíam neste horário?". São perguntas distintas, com consumidores distintos, e merecem métodos distintos:

```java
// RN07: intocada, com o literal
boolean existeConflito(Long salaId, Instant inicio, Instant fim,
                       Long idReservaEmEdicao);

// Relatório: outra pergunta, com o seu próprio literal
@Query("""
        select r from Reserva r
        where r.sala.id = :salaId
          and r.status = com.livro.reservas.reserva.StatusReserva.CANCELADA
          and r.inicio < :fim and r.fim > :inicio
        order by r.inicio
        """)
List<Reserva> canceladasDaSalaEntre(Long salaId, Instant inicio,
                                    Instant fim);
```

A consulta do relatório não usa o índice parcial, nem precisa: é uma rota administrativa, executada raramente, e pode conviver com uma varredura enquanto o volume for pequeno. Se ficar frequente, ganha um índice próprio, decidido com `EXPLAIN`. Se o relatório precisar de vários status, o serviço do relatório escolhe entre consultas com literais, ou uma consulta própria do relatório aceita o status como parâmetro, sem que a RN07 dependa dela. O que não se faz é trocar a garantia de desempenho da operação mais frequente do sistema pela economia de um método.

### Pergunta 2 — O sufixo que economizava uma anotação

**a) Resultado, desempenho e o motivo.**

_O resultado do login não muda_ para os e-mails do dia a dia: `findByEmailIgnoreCase` gera `upper(u.email) = upper(?)`, e comparar em maiúsculas ou em minúsculas dá o mesmo resultado para letras sem acento. (Há casos raros de Unicode em que maiúsculas e minúsculas não são simétricas, mais um motivo para usar sempre a mesma expressão do índice.) A **garantia** da RN01 também não muda, porque quem impede a duplicata é o índice único em `LOWER(email)`, e não a consulta.

_O desempenho muda._ O índice guarda os resultados de `LOWER(email)`. O planejador só o usa quando a consulta contém **a mesma expressão**; ele não sabe que `upper(a) = upper(b)` equivale, na prática, a `lower(a) = lower(b)`. No banco de testes, com 500 usuários:

```text
-- findByEmailIgnoreCase
Seq Scan on usuarios
  Filter: (upper(email) = 'MARINA@EXEMPLO.COM')
  Rows Removed by Filter: 500
```

Com 500 linhas, o custo é imperceptível; o problema é a tendência. O login roda a cada nova sessão, e a tabela só cresce, porque usuários são desativados, e não apagados. A busca passa a custar uma varredura completa por login.

**b) Três formas de unicidade sem distinção de maiúsculas.**

| Abordagem                                           | Ganhamos                                                                                                     | Sacrificamos                                                                                                                                                                                                                  |
| :-------------------------------------------------- | :----------------------------------------------------------------------------------------------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Índice funcional em `LOWER(email)` (adotada)**    | Guarda o e-mail como foi digitado; tipo padrão (`VARCHAR`); funciona com qualquer cliente do banco.          | Toda consulta precisa repetir a expressão `lower(...)`, uma disciplina que esta pergunta mostra ser frágil.                                                                                                                   |
| **E-mail gravado em minúsculas + `UNIQUE` simples** | Qualquer consulta, inclusive `findByEmail`, usa o índice; nenhuma expressão a lembrar.                       | Perde a grafia original; depende de **todo** caminho de escrita normalizar o valor. Um script que grave maiúsculas cria uma duplicata, a menos que um `CHECK (email = LOWER(email))` transforme a normalização em invariante. |
| **Tipo `citext` (extensão do PostgreSQL)**          | A comparação ignora maiúsculas por construção; `UNIQUE` e `=` comuns funcionam; nenhuma expressão a lembrar. | Exige `CREATE EXTENSION`, como a V5; é um tipo não padrão, que o mapeamento JPA e a validação do Hibernate tratam como `VARCHAR` apenas com ajuste explícito; amarra o esquema ao PostgreSQL.                                 |

A segunda opção com o `CHECK` é a mais robusta contra o erro desta pergunta, e é uma alternativa legítima. O livro ficou com o índice funcional por preservar o dado digitado e por ser o exemplo didático de índice funcional que o capítulo precisava; o preço é a regra de revisão "`lower` em toda busca por e-mail".

**c) Nomes de sala sem distinção de maiúsculas.**

A V2 já foi aplicada em produção e **nunca** é editada. A mudança é uma migration nova, e a primeira pergunta é sobre os dados, e não sobre o esquema: **já existem nomes que colidem?**

```sql
-- Antes de escrever a migration: há colisões?
SELECT LOWER(nome) AS nome_normalizado, COUNT(*)
FROM salas
GROUP BY LOWER(nome)
HAVING COUNT(*) > 1;
```

Se houver, a decisão é de negócio: "Sala 3" e "sala 3" podem ser a mesma sala cadastrada duas vezes ou duas salas que precisam de nomes melhores. A migration não deve escolher sozinha. O caminho seguro é resolver as colisões antes (renomeando pela própria API, com o administrador) e deixar a migration falhar se ainda restar alguma, o que ela fará naturalmente, porque a criação do índice único falha diante de duplicatas e o DDL transacional desfaz tudo:

```sql
-- V6__nome_de_sala_sem_distincao_de_maiusculas.sql
CREATE UNIQUE INDEX ux_salas_nome_lower ON salas (LOWER(nome));
ALTER TABLE salas DROP CONSTRAINT uq_salas_nome;
```

O resto do sistema acompanha:

- **`SalaRepository`:** `existsByNome` e `existsByNomeAndIdNot` viram consultas com `@Query`, `lower(s.nome) = lower(:nome)`, pelo mesmo motivo da Pergunta 2a.
- **Tratamento de erros:** o `GlobalExceptionHandler` reconhecia o nome duplicado por `uq_salas_nome`; agora precisa reconhecer `ux_salas_nome_lower`. É a consequência prática de nomear as restrições: a troca é visível e localizável, e não um texto de mensagem de erro que mudou.
- **Documentação:** o esquema da Seção 6.2 e o catálogo de erros do Capítulo 7 registram a nova restrição.

### Pergunta 3 — O nome da sala na listagem

**a) Quantos comandos.**

Com as três associações em `EAGER`, cada consulta JPQL que devolve reservas é seguida de uma consulta por sala, por dono e por autor de cancelamento distintos que ainda não estejam no contexto de persistência. A contagem da paginação não carrega entidades e não muda.

_Página de Marina (20 reservas, 8 salas):_

```text
1  consulta da página
1  contagem
8  salas distintas
1  dono (Marina, o mesmo nas 20 reservas)
--
11 comandos, mais um por administrador distinto que tenha
   cancelado alguma delas (um autor que já está em memória,
   como a própria Marina, não gera consulta)
```

_Listagem administrativa (100 reservas, 30 salas, 60 donos):_ 1 + 1 + 30 + 60 = **92 comandos**, mais os autores de cancelamento que não estejam entre os donos (no elenco do livro, no máximo Ana e Bruno). Com páginas de 100 itens e mais salas, o número cresce com a página, como a caixa N+1 previu. E o efeito não fica na listagem: a agenda da sala, que devolve entidades e só precisa de `inicio`, `fim` e `titulo`, passa a carregar os donos de todas as reservas do dia.

**b) O que a exceção revelava.**

A `LazyInitializationException` acontece quando um substituto `LAZY` é tocado **depois** que a transação e o contexto de persistência foram fechados. Com o _Open Session in View_ desligado (Capítulo 4), isso significa que alguém leu `getSala().getNome()` fora da transação do serviço: a conversão em `ReservaResponse` estava sendo feita no controller, ou o teste lia a entidade fora de uma transação. A exceção era um **diagnóstico** fiel da regra do Capítulo 4 ("entidades não saem da camada de Serviço; a conversão acontece dentro da transação").

O `EAGER` **esconde** o problema. A exceção some porque os dados já chegam carregados, mas a conversão continua no lugar errado, e o sistema passa a pagar consultas extras em todas as rotas de reservas. Pior: a próxima associação acrescentada ao modelo voltaria a lançar a exceção, e a "solução" da equipe já estaria decidida.

**c) A correção.**

Primeiro, devolver a conversão ao serviço, dentro da transação, como o Capítulo 5 desenhou (`ReservaService.paraResponse`). Depois, pedir a sala **na própria consulta** da listagem. A forma mais simples, com paginação, é um grafo de entidades no método derivado:

```java
// ReservaRepository: a sala chega na mesma consulta da página
@EntityGraph(attributePaths = "sala")
@Query("select r from Reserva r where r.usuario.id = :usuarioId")
Page<Reserva> findByUsuarioId(Long usuarioId, Pageable pagina);
```

O Hibernate passa a gerar uma junção com `salas` na consulta da página, e o Spring Data mantém a contagem sem a junção. O `@Query` não é enfeite: escrito como consulta derivada, o método gera também uma junção com `usuarios`, inútil, porque `usuario_id` já está em `reservas`; é a forma que o Capítulo 11 adota, pelo mesmo motivo. A página custa **2 comandos**, com 20 ou com 100 itens. Duas alternativas equivalentes:

- **`join fetch` na JPQL**, com uma `countQuery` declarada à parte, porque a contagem não pode conter a junção com carregamento;
- **projeção**, uma consulta que devolve diretamente os campos da resposta (`r.id`, `r.titulo`, `s.nome`, ...), sem entidades no meio. É a opção mais econômica para listagens grandes e somente leitura.

As associações continuam `LAZY`; o que muda é que **este caso de uso** declara, na sua consulta, de que dados precisa. É a regra da caixa N+1: a decisão é por caso de uso, e não para sempre, na entidade.

### Pergunta 4 — Quatro problemas, quatro armazenamentos

**a) Contador de tentativas de login: Redis.**

É o caso de manual do Redis: um contador por chave (`login:falhas:marina@exemplo.com`, com o e-mail normalizado), incrementado atomicamente a cada falha, com expiração de 15 minutos definida na primeira falha. Todas as instâncias da API enxergam o mesmo contador, e a expiração apaga o dado sozinha. Pelo Quadro Radar: não há integridade referencial a proteger, a concorrência é resolvida pela atomicidade de cada comando, e a perda do último segundo numa queda é aceitável (no pior caso, alguém ganha algumas tentativas a mais). Uma tabela no PostgreSQL também funcionaria em volume pequeno, ao custo de uma escrita por falha e de uma rotina de limpeza.

Um cuidado de projeto, independente do armazenamento: bloquear **por e-mail** permite que qualquer pessoa bloqueie a conta de Marina errando a senha cinco vezes. Sistemas reais combinam o contador por conta com um contador por origem da requisição e com atrasos crescentes. O Capítulo 14 retoma o assunto com um limite de tentativas por endereço de cliente, na borda.

**b) Catálogo de equipamentos com atributos variáveis: PostgreSQL com `JSONB`.**

Este é o cenário em que o MongoDB brilha (estrutura variável por tipo), e a escolha dele seria defensável em um sistema novo e isolado. Aqui, porém, o catálogo nasce dentro de um sistema que já opera um PostgreSQL e que, cedo ou tarde, vai **reservar** esses equipamentos, com as mesmas regras de sobreposição, chaves estrangeiras e travas das salas. A cláusula "Quando revisitar" do ADR-004 aponta o primeiro passo: colunas comuns como colunas (`id`, `tipo`, `patrimonio`, `ativo`) e os atributos próprios de cada tipo em uma coluna `JSONB`, com índice GIN se forem filtrados. Pelo Quadro Radar, ganha-se a flexibilidade do documento sem perder a integridade referencial e sem um segundo banco para operar. O MongoDB passaria a valer a pena se o catálogo crescesse como produto independente, sem relação com reservas.

**c) Ferramenta de linha de comando sem conexão: SQLite.**

Um único processo, no computador de uma pessoa, sem servidor e sem rede: é o território do banco embarcado. O arquivo fica com o professor, pode ser copiado como qualquer arquivo e oferece SQL e transações. Os cuidados vêm da Seção 6.4: gravar os instantes em ISO-8601 UTC, por convenção explícita; ligar `PRAGMA foreign_keys = ON` em toda conexão; e nunca compartilhar o arquivo com o sistema central. O envio das turmas planejadas acontece pela **API**, que aplica as RN03 a RN07 como para qualquer outro cliente. A ferramenta é um rascunho local; a fonte da verdade continua sendo o PostgreSQL.

**d) Rede com 400 unidades, três fusos e 200 mil reservas por dia.**

A escolha do ADR-004 **continua valendo**. Duzentas mil reservas por dia são, em média, pouco mais de duas inserções por segundo, com picos que um único PostgreSQL bem dimensionado absorve. A trava continua por sala, e salas de unidades diferentes nunca disputam a mesma linha. O que muda é o volume acumulado (cerca de 73 milhões de reservas por ano) e a leitura. O que mudaria primeiro, na ordem da cláusula "Quando revisitar":

1. **Particionar a tabela `reservas`** (veja os Próximos Passos), para que consultas e manutenção trabalhem sobre fatias menores e o histórico antigo possa ser arquivado.
2. **Réplicas de leitura** para listagens, agendas e relatórios, mantendo as escritas e as travas no servidor principal.
3. Só então, se nada disso bastar, **distribuir por unidade**: as reservas de uma unidade nunca dependem das de outra, o que faz da unidade uma chave natural de distribuição, com um banco por região ou uma extensão de distribuição do PostgreSQL.

Os três fusos horários **não** são um problema de banco, e é aqui que o `TIMESTAMPTZ` mostra o seu valor: os instantes já estão em UTC, e nenhuma coluna muda. O problema é de domínio: o Capítulo 2 limita a v1 a um fuso institucional por instalação, e a rede exigiria um `ZoneId` **por unidade**, usado nas RN03 a RN05 e na conversão das datas civis. É uma mudança de modelo (uma tabela de unidades, com o fuso de cada uma, referenciada pelas salas), e não de tecnologia de armazenamento.

### Próximos Passos de Evolução

- **Redis como _cache_ do catálogo de salas.** O catálogo (`GET /salas`, `GET /salas/{id}`) muda pouco e é lido muito, o perfil ideal de um _cache_. Com a abstração de _cache_ do Spring e o Redis como armazenamento compartilhado entre as instâncias, as leituras deixam de ir ao banco, e as escritas (`POST`, `PUT /salas/{id}`, `PATCH /salas/{id}/status`) invalidam as entradas afetadas, com um tempo de expiração curto como rede de segurança. Dois limites precisam ficar explícitos: **nunca** colocar em _cache_ a disponibilidade, a agenda ou qualquer dado de ocupação, que mudam a cada reserva; e **nunca** usar o _cache_ no caminho das regras, porque a RN06 e a RN13 leem `ativa` e `capacidade` da linha travada, no banco. O _cache_ serve às respostas, e não às decisões.
- **Particionamento da tabela `reservas` por data.** O particionamento declarativo do PostgreSQL divide a tabela em partições por faixa de `inicio` (por ano, por exemplo). Consultas com intervalo leem apenas as partições relevantes, índices e manutenção trabalham sobre fatias menores, e o histórico antigo pode ser desanexado e arquivado sem `DELETE` (a desativação lógica continua valendo dentro de cada partição). Dois custos aparecem: a chave primária passa a incluir a coluna de partição (`(id, inicio)`), o que é viável porque nenhuma tabela referencia `reservas`; e a restrição de exclusão da V5 precisa ser repensada, porque o PostgreSQL só aceita restrições de exclusão em tabelas particionadas quando elas comparam a chave de partição por igualdade. Particionar por sala (lista ou _hash_ de `sala_id`) preservaria a V5; particionar por data favorece o arquivamento. A escolha entre as duas é um _trade-off_ a registrar em um ADR novo.
- **Colunas `JSONB` para atributos variáveis das salas.** O campo `recursos`, hoje texto livre, pode evoluir para uma coluna `atributos JSONB` com dados estruturados (`{"projetor": true, "videoconferencia": "integrada", "lugaresAcessiveis": 2}`), consultável por conteúdo com o operador `@>` e um índice GIN. Um `CHECK (jsonb_typeof(atributos) = 'object')` garante o formato mínimo, e o Hibernate 6 mapeia a coluna para um `Map` ou um `record` com `@JdbcTypeCode(SqlTypes.JSON)`. O critério de evolução é o da regra invariante vs. política: quando um atributo passa a ser filtrado sempre e a ter regras próprias (como a capacidade tem), ele deixa o JSON e vira coluna, com tipo e `CHECK`.
- **Contagem automática de comandos SQL nos testes de integração (Capítulo 12).** O problema N+1 não falha nenhum teste funcional; ele só aparece quando alguém conta. As estatísticas do Hibernate (`hibernate.generate_statistics`) ou um _proxy_ de `DataSource` que registra cada comando permitem que um teste de integração, com Testcontainers e um volume realista, afirme que `GET /api/v1/reservas/minhas` custa o mesmo número de comandos com 5 ou com 20 itens por página. O Capítulo 12 faz exatamente isso, com as estatísticas do Hibernate, e mede três comandos por página: o usuário que o filtro de segurança carrega, a página com as salas e a contagem. Com essa asserção, a troca para `EAGER` da Pergunta 3, ou um `getSala().getNome()` acrescentado a uma conversão, quebra o _build_ no dia em que acontece, e não meses depois, em produção.
