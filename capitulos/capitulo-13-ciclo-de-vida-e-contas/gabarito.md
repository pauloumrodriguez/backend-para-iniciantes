# Gabarito do Capítulo 13 — O Ciclo de Vida da Reserva e a Gestão de Contas

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — A troca de sala

**a) A reserva e duas salas.**

A reserva continua sendo a primeira trava, pela atualização perdida da Seção 13.3. As regras da sala de destino (RN06, RN07, RN13) exigem a trava da **sala nova**, como na criação. E o código de hoje trava a sala **atual** da reserva; mantido esse passo, o reagendamento passaria a segurar duas salas, a antiga e a nova.

**b) Dois reagendamentos cruzados.**

Marina move a reserva 42 da Cedro para a Peroba. No mesmo instante, Carlos move a reserva 45 da Peroba para a Cedro.

```text
 Marina (42: Cedro -> Peroba)          Carlos (45: Peroba -> Cedro)
 ──────────────────────────────        ──────────────────────────────
 trava a reserva 42                    trava a reserva 45
 trava a Cedro (a sala atual)          trava a Peroba (a sala atual)
 pede a Peroba ... espera Carlos       pede a Cedro ... espera Marina
```

Cada um segura o que o outro pede. Depois de um segundo de espera (o `deadlock_timeout` padrão), antes do limite de 3 segundos do Capítulo 8, o PostgreSQL detecta o ciclo e cancela uma das transações com `40P01` (*deadlock detected*). O tratador responde `409 recurso-ocupado` ao perdedor, mas registra um aviso no *log*: no projeto, um *deadlock* é sempre defeito, porque a ordem global existe para que ele nunca apareça.

**c) "Duas salas são travadas sempre em ordem de `id`."**

É a mesma regra que a Seção 13.6 aplicou aos administradores: quando uma operação precisa de várias linhas da mesma tabela, ela as pede em uma ordem fixa. Com a Cedro (3) antes da Peroba (5) para os dois, Carlos esperaria a Cedro sem segurar a Peroba, e a fila se formaria sem ciclo.

Há uma saída mais simples, que vem do argumento do cancelamento: sair de uma sala é liberar um horário, e liberar não viola nenhuma regra da sala. Basta travar a **sala de destino**. A ordem global continua com uma linha só para o reagendamento: a reserva, depois uma sala.

**d) A operação deixa de ser uma só.**

- **A atomicidade.** Entre cancelar e criar, outra pessoa pode ocupar a sala nova, e o usuário fica sem nenhuma das duas. A ordem segura, para o cliente, é **criar a nova antes de cancelar a antiga**: se a criação falhar, nada se perdeu. Por um instante a pessoa tem duas reservas, o que nenhuma regra proíbe.
- **A identidade.** A reserva nova tem outro `id`. Convites, *links* e integrações que apontavam para `/reservas/42` passam a mostrar uma reserva cancelada.
- **O histórico.** O registro mostra um cancelamento e uma criação, sem nada que diga que foram a mesma mudança de planos.
- **A simplicidade do cliente**, que passa a lidar com dois pedidos e com a falha do segundo.

### Pergunta 2 — O cancelamento que sumiu

**a) O reagendamento grava por cima de um estado que já mudou.**

É a sequência da Seção 13.3:

1. Marina pede o reagendamento da 42. O serviço lê a reserva, sem trava: `CONFIRMADA`.
2. O serviço pede a trava da Cedro e espera, porque outro pedido a segura.
3. O administrador cancela a 42. O cancelamento trava a reserva (a trava de Marina não existe mais para impedi-lo), grava `CANCELADA`, o motivo e o autor, e confirma: `204`.
4. Marina recebe a trava da sala, a RN07 não encontra conflito, e o Hibernate grava **todas** as colunas a partir do estado que leu no passo 1: `CONFIRMADA`, sem motivo, sem autor. `200`.

A variante medida no capítulo terminou assim: `PATCH` com `204` em 0,07 s, `PUT` com `200` em 1,79 s, e a reserva confirmada, sem vestígio do cancelamento.

**b) Porque o estado final é válido.**

As restrições conferem **estados**, e não **transições**. Uma reserva confirmada, com os três campos de cancelamento nulos, satisfaz a `ck_reservas_cancelamento_coerente`; a restrição de exclusão só olha sobreposições entre confirmadas. O erro está na história da linha, em que um cancelamento aconteceu e foi apagado, e nenhuma restrição enxerga história.

**c) Uma recusa no lugar de uma espera.**

Com uma coluna de versão (`@Version`), o `UPDATE` de Marina leva a condição `where versao = ?` com a versão que ela leu. O cancelamento já mudou a versão, o comando não atualiza nenhuma linha, e o Hibernate lança uma exceção que o tratador precisaria traduzir para `409`. O cancelamento sobrevive, como com a trava. A diferença é para Marina: com a trava, o pedido espera e é atendido (ou recusado pela RN09) sem que ela faça nada; com a versão, ela recebe um `409` e precisa ler a reserva de novo e decidir se repete. A versão vale a pena quando a edição é longa, e o cliente leva a versão no pedido, com `ETag` e `If-Match` (Capítulo 1).

**d) Porque liberar um horário não viola nenhuma regra da sala.**

A trava da sala protege as regras que dependem do conjunto das reservas confirmadas da sala: a RN07 e, nas escritas do catálogo, a RN11 e a RN14. Cancelar só diminui esse conjunto. Nenhuma sobreposição nova pode surgir, nenhuma capacidade é excedida. O que o cancelamento muda é a linha da própria reserva, e a trava dela basta. Com uma trava só, ele também não participa de nenhum ciclo.

### Pergunta 3 — A página lenta

**a) N+1, causado pela associação `LAZY` lida item a item.**

A consulta da página traz as reservas sem as salas. Ao montar cada item, o `paraResponse` lê `reserva.getSala().getNome()`, e o Hibernate busca a sala nesse momento, com um `select` por sala distinta da página. Uma consulta para a lista, mais *N* para as associações. Com três reservas em desenvolvimento, ninguém nota; com páginas de cem itens e dezenas de salas, a rota fica lenta.

**b) Porque ele troca o problema de lugar e o espalha.**

Com `EAGER`, a sala é carregada em **toda** leitura de uma reserva, inclusive nas que não a usam, como o cancelamento, e a escolha não pode ser desligada caso a caso. E ela nem sempre resolve: em consultas escritas em JPQL, como as do projeto, o Hibernate costuma carregar a associação `EAGER` com consultas separadas, e o N+1 continua. O `@EntityGraph` diz, no método que precisa, que a sala vem junto, e só ali.

**c) Porque a contagem é determinística, e o tempo não.**

O número de comandos SQL é o mesmo em qualquer máquina, com qualquer carga. O tempo varia com o processador, o *cache* do banco e o que mais roda no servidor de integração contínua. Um limite de tempo seria frouxo, para não falhar à toa, ou instável. E a contagem mede a **causa**: o teste compara uma página de 5 com uma de 20, e afirma que o custo não cresce com a página. É esse crescimento, e não um número absoluto de milissegundos, que define o N+1.

**d) A segunda associação entra no grafo, e o teste precisa de donos diferentes.**

O nome do dono vem de `reserva.getUsuario().getNome()`, outra associação `LAZY`, e o problema volta com os usuários no lugar das salas. A correção é acrescentar `usuario` ao `@EntityGraph` da listagem administrativa (`attributePaths = {"sala", "usuario"}`).

O cuidado está no teste. O `ConsultasPorRotaTest` cria as 25 reservas **todas de Marina**. Com um dono só, o N+1 de usuários custaria no máximo uma consulta, igual nas páginas de 5 e de 20, e o teste continuaria verde sem a correção. Ele precisa passar a criar reservas de donos diferentes, para que o defeito apareça quando a anotação faltar. Um teste que vigia um problema deve ser capaz de vê-lo.

### Pergunta 4 — O teste que falha uma vez em cem

**a) Um dos pedidos foi autenticado depois que o outro terminou.**

A RN12 é conferida no filtro, a cada requisição, antes do serviço. A `Corrida` dispara os dois pedidos juntos, mas "juntos" é uma janela de microssegundos, e não uma garantia. Quase sempre os dois passam pelo filtro antes de qualquer *commit*, chegam ao serviço e disputam a trava: `204` e `422`. Raramente, um dos pedidos atravessa o filtro, o serviço e o *commit* antes de o outro ser autenticado. Quando o segundo chega ao filtro, a conta de quem o enviou já está desativada, e a resposta é `401 usuario-desativado`.

**b) Não.**

Um administrador foi desativado, e o outro continua ativo. A terceira afirmação do teste, a contagem de administradores ativos, continua valendo. O segundo pedido foi recusado mais cedo, por outra regra, e a RN15 nem precisou ser consultada.

**c) Afirmar o que vale nos dois desfechos.**

O teste separa o pedido que perdeu e confere o par de status e tipo:

```java
        assertThat(r).extracting(Resposta::status).containsOnlyOnce(204);
        Resposta perdedor = r.stream()
                .filter(x -> x.status() != 204).findFirst().orElseThrow();
        assertThat(tuple(perdedor.status(), perdedor.tipo())).isIn(
                tuple(422, "ultimo-administrador-ativo"),   // fila na trava
                tuple(401, "usuario-desativado"));          // RN12 no filtro
        // e, nos dois casos, exatamente um administrador ativo
```

É o mesmo raciocínio do teste da corrida do reagendamento: o teste não sabe quem chega primeiro e afirma o que vale em cada ordem. A invariante, um administrador ativo, fica como a afirmação principal.

**d) Porque o teste estava certo sobre o sistema e errado sobre si mesmo.**

A falha revelou um desfecho real e correto que ninguém tinha previsto. Apagar o teste joga fora a única vigilância automática da RN15 sob concorrência. Reduzir as repetições até a falha sumir esconde o desfecho raro e, junto, a capacidade de pegar um defeito raro de verdade: as vinte repetições existem justamente para encontrar ordens improváveis. E um teste que falha de vez em quando sem defeito ensina a equipe a rodar a suíte de novo até ficar verde, o hábito que um dia vai esconder uma falha real (Capítulo 14). A correção é ajustar a **expectativa**, e não a **amostra**.

### Próximos Passos de Evolução

- **Promoção a administrador por uma rota**, no lugar do SQL. É a rota de maior risco do sistema: pede a confirmação por um segundo administrador, o registro de quem promoveu quem e a mesma trava dos administradores ativos da RN15, para que promoções e desativações façam fila juntas.
- **Mudar de sala em uma operação só**, com as duas salas travadas em ordem de `id`, se o produto pedir, preservando o `id` da reserva.
- **Tradução da concorrência otimista.** Se um dia houver uma coluna de versão, a exceção que o Hibernate lança quando a versão não confere precisa de um método no tratador, que a traduza para `409`; sem ele, a resposta é `500`.
- **Notificações de cancelamento**, para que Carlos saiba que o administrador cancelou a reunião dele sem precisar abrir a lista. A forma segura de disparar avisos a partir de uma transação é o *outbox* (Apêndice B, Capítulo 3).
- **Índice para a listagem dos administradores**, quando a observabilidade do Capítulo 16 mostrar a rota entre as lentas.
- **Fechar a janela da RN15**, travando a linha do dono ao criar uma reserva, se um requisito de auditoria exigir. O preço é uma trava a mais na operação mais usada do sistema.
