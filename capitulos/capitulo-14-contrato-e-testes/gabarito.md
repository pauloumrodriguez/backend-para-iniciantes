# Gabarito do Capítulo 14 — O Contrato Publicado e a Suíte de Testes

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — O campo renomeado

**a) Cumpriu. Ele obrigou alguém a decidir, e não decide por ninguém.**

O instantâneo garante que o contrato não muda **sem que um arquivo de contrato mude junto**, e que essa mudança fique visível. Ele não garante que a mudança seja compatível, nem que quem copiou o arquivo tenha entendido o que estava aprovando. A Seção 14.2 disse isso com todas as letras: o teste não impede a mudança, impede que ela aconteça sem que alguém decida. Aqui, a decisão foi tomada por quem fez a mudança, sozinha, e com o critério errado ("para a suíte voltar a passar").

**b) Na revisão de código.**

A cópia aparece no *diff* como uma linha de `src/test/resources/contrato/openapi.json` em que `salaNome` vira `nomeDaSala`. Quem revisa consulta a tabela de compatibilidade: "Remover ou renomear campo da resposta" é incompatível. Depois da revisão, a próxima barreira são os clientes, e aí já é tarde. Para que a revisão não dependa de atenção, o repositório pode exigir a aprovação de uma pessoa responsável pelo contrato sempre que o instantâneo mudar (no GitHub, um arquivo `CODEOWNERS`).

**c) Acrescentar antes de remover.**

1. A resposta ganha `nomeDaSala` e mantém `salaNome`, com o mesmo valor, marcado como obsoleto no documento (`@Schema(deprecated = true)`). É um campo novo na resposta: compatível. O instantâneo muda, e a revisão aprova.
2. A obsolescência é anunciada com um prazo.
3. Depois do prazo, e de conferir nos *logs* que nenhum cliente depende mais do campo antigo, `salaNome` é retirado, ou fica para a `/api/v2`, se um cliente não puder mudar.

A melhoria de nome tem um custo real, um campo duplicado por um tempo, e vale perguntar se ela o paga.

**d) Uma mudança de significado, ou de regra.**

O documento descreve formas, e não comportamentos. Passariam sem mudar uma linha:

- `inicio` e `fim` devolvidos no fuso de quem pergunta, e não no do prédio, o exemplo da Seção 14.2;
- a RN04 passar a aceitar no máximo três horas: o campo continua o mesmo, e pedidos que passavam passam a receber `422`;
- `/reservas/minhas` deixar de mostrar as canceladas;
- `numeroParticipantes` passar a contar o organizador.

Essas quebras só são vistas pelos testes de comportamento e pela revisão, e é por isso que a tabela da Seção 14.2 as chama de piores.

### Pergunta 2 — O teste verde demais

**a) Porque o resultado é o mesmo com uma camada a menos.**

A corrida confere o desfecho: uma reserva criada, um `409 conflito-de-horario` com `"regra": "RN07"`, uma linha confirmada no banco. Sem a trava, os dois pedidos passam pelas regras ao mesmo tempo, os dois gravam, e a restrição de exclusão da V4 recusa o segundo. O tratador reconhece o nome da restrição e responde o mesmo `409`. Do lado de fora, nada mudou.

**b) Os dois testes de mecanismo.**

- `pedidoEsperaATravaDaSalaEEnxergaQuemChegouAntes` segura a linha da sala em outra conexão e confere que o pedido **espera** e, ao ser liberado, é recusado pela RN07 do serviço, com o horário do conflito no `detail`.
- `travaPresaAlemDoLimiteViraRecursoOcupado` confere que a espera esgotada vira `409 recurso-ocupado` entre 3 e 3,5 segundos.

Eles conferem **que a trava existe e funciona**, e não que o resultado final está certo. É a única forma de ver uma camada que a outra cobre.

**c) Mensagens piores e regras desprotegidas.**

- **O `409` fica menos útil.** A recusa vinda da restrição usa a mensagem genérica do tratador, "A sala já possui reserva confirmada que se sobrepõe ao intervalo pedido.", sem o horário que conflitou.
- **As outras regras perdem a fila.** A trava da sala não protege só a RN07. A desativação (RN11) e a redução de capacidade (RN14) do Capítulo 11 só são corretas porque a criação passa pela mesma trava. Sem ela, uma reserva pode ser confirmada em uma sala que acabou de ser desativada, ou com mais participantes do que a capacidade que acabou de ser reduzida. Nenhuma restrição do banco cobre esses casos, e nenhum teste do projeto os dispara.
- **O banco registra cada recusa como erro.** Na abertura de reservas do auditório, cada pedido perdedor vira uma violação de restrição no *log* do PostgreSQL, e o trabalho das regras é feito em todos os pedidos antes de a restrição decidir.

**d) Em defesa em profundidade, cada camada precisa de um teste que só ela faça passar.**

Uma camada cobre a falta da outra também nos testes. Um teste de resultado mostra que o sistema, como um todo, se comporta; ele não mostra que cada defesa existe. E um teste verde depois de remover uma camada não prova que ela era inútil. Prova apenas que o teste não olhava para ela. É a lição da Seção 14.3, e a razão de o ADR-010 pedir "um teste de mecanismo para cada camada de defesa".

### Pergunta 3 — A meta de cobertura

**a) As linhas que os testes executam.**

A ferramenta marca cada linha (ou cada desvio de um `if`) por onde algum teste passou. Ela não sabe se algum teste conferiu o efeito daquela linha. Uma linha executada e não verificada conta igual a uma linha testada.

**b) O `JacksonConfig` sem `@Configuration`.**

A fatia web importa a classe pelo nome e executa todas as suas linhas. A cobertura é total. E, sem a anotação, a aplicação de verdade não carrega a configuração, e instantes numéricos passam a ser aceitos. Só o `BordaDeProducaoTest`, que confere a borda na aplicação montada, pega o defeito.

**c) Se os testes pegam defeitos, ao preço de rodar a suíte muitas vezes.**

O teste de mutação planta defeitos pequenos, um de cada vez (trocar `<` por `<=`, apagar uma chamada, inverter uma condição), e roda os testes contra cada variante. Uma variante que nenhum teste derruba aponta uma linha executada e não verificada. É o que a Seção 14.3 fez à mão, com doze variantes. O custo vem da multiplicação: centenas de variantes, cada uma com a sua execução. Com uma suíte cujo topo sobe um contêiner, rodar tudo a cada entrega seria inviável. Na prática, a mutação roda sobre os testes rápidos e sobre os pacotes das regras, de vez em quando, e algumas variantes sobreviventes são equivalentes ao original e exigem que uma pessoa as examine.

**d) Escrever testes para a métrica, e não para os defeitos.**

Toda medida que vira meta deixa de medir bem (a lei de Goodhart). Com 100% exigidos, a equipe tende a:

- escrever testes que executam código sem afirmar nada;
- testar o trivial, como construtores e conversões, porque é barato;
- excluir arquivos da medição, ou tirar do código tratamentos de erro difíceis de exercitar;
- gastar o tempo da próxima regra cobrindo as últimas linhas de configuração.

A cobertura é útil como lanterna: mostra onde **não** há testes, como as duas rotas do Capítulo 12. Como placar, ela premia a aparência.

### Pergunta 4 — O banco em memória

**a) Quase toda a integração, a começar pelas *migrations*.**

As migrações usam `TIMESTAMPTZ`, a extensão `btree_gist`, a restrição `EXCLUDE USING gist` com `tstzrange` e um índice parcial. Um banco em memória não as executa, e o esquema teria de ser gerado de outro jeito: a suíte passaria a testar um banco que a produção não tem. Deixariam de fazer sentido:

- o `EsquemaDoBancoTest`, que confere a restrição de exclusão e o intervalo semiaberto;
- os testes de mecanismo da trava, que dependem do `FOR NO KEY UPDATE`, do `SET LOCAL lock_timeout` e do código `55P03`;
- a tradução das restrições pelo nome, como `ex_reservas_sem_sobreposicao`;
- as corridas, cuja correção depende do comportamento do PostgreSQL no `READ COMMITTED`, como a releitura das linhas esperadas na RN15.

É a alternativa descartada no ADR-010: uma suíte verde sobre um sistema diferente.

**b) Uma parte da subida.**

Dos 23,6 segundos, 14,8 são da integração, e cerca de 7 deles são a subida da aplicação e do contêiner. A troca economizaria a parte do contêiner. A partida do Spring, as vinte repetições de cada corrida e as esperas medidas de propósito, como os 3 segundos do limite de trava, continuariam lá. Cinco segundos para a suíte inteira não são alcançáveis por esse caminho.

**c) Os dois níveis de baixo, sem Docker.**

`mvn test -DexcludedGroups=integracao` roda os 55 testes unitários e da fatia web em cerca de 7 segundos, contando a partida do Maven. É o ciclo de quem está escrevendo uma regra. A integração contínua do Capítulo 6 roda tudo, com o PostgreSQL de verdade, a cada envio.

**d) Onde o banco é só um lugar para guardar.**

Ele se defende em um sistema que usa SQL portável, sem restrições, travas, tipos ou índices próprios de um fornecedor, e em que nenhuma garantia importante mora no banco. Também quando o banco em memória **é** o banco de produção, como em uma ferramenta embarcada que usa o H2 ou o SQLite de verdade. Fora disso, ele troca segundos de espera por garantias que deixam de ser testadas.

### Próximos Passos de Evolução

- **Comparação automática de contratos.** Ferramentas de comparação de OpenAPI classificam cada diferença entre o instantâneo e o documento novo como compatível ou não, e podem barrar o *pull request* que quebra o contrato. É o provisório que o capítulo deixou com uma pessoa.
- **Dono do contrato.** Um `CODEOWNERS` que exige a aprovação de quem responde pela API sempre que o instantâneo mudar.
- **Testes de contrato orientados ao consumidor**, quando houver integradores externos: cada consumidor publica o que usa, e a suíte do servidor confere que continua atendendo. É a segunda cláusula do "Quando revisitar" do ADR-010.
- **Contêineres reutilizáveis e execução em paralelo**, quando a subida pesar no ciclo de desenvolvimento.
- **Teste de mutação periódico**, com o PIT, sobre os pacotes das regras, para encontrar linhas executadas e não verificadas.
- **Os testes que faltam**: a disponibilidade e a agenda (Pergunta 4 do Capítulo 12), a desativação de sala em corrida com uma reserva (Pergunta 4 do Capítulo 11) e a correção do teste dos administradores (Pergunta 4 do Capítulo 13).
