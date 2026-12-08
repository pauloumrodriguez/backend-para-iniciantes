# Gabarito do Capítulo 11 — O Catálogo de Salas

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — A ordenação por localização

**a) Uma palavra na anotação, e um teste que precisa de outro exemplo.**

A lista da rota passa a ser `@OrdenavelPor({"nome", "capacidade", "localizacao"})`. O serviço e o repositório não mudam: o `Pageable` já carrega a ordenação até a consulta, e o desempate continua sendo acrescentado pela `OrdenacaoConfig`. A mensagem de erro se ajusta sozinha, porque é montada a partir da lista.

O que muda junto é um teste. O `ordenacaoForaDaListaERecusada`, do `SalaControllerTest`, usa justamente `sort=localizacao` como exemplo de campo recusado, e passaria a falhar. Ele deve trocar de exemplo, para um atributo que continua fora da lista, como `recursos`, e ganhar um irmão que confirma que `localizacao` agora é aceita.

Vale um aviso à recepção: `localizacao` é texto livre, e a ordem é **alfabética**, conforme a ordenação de texto do banco. "Bloco A, 10º andar" vem antes de "Bloco A, 2º andar". Se o pedido real é "por andar", a resposta certa é um dado estruturado, com bloco e andar em colunas próprias, e não uma ordenação por texto.

**b) Porque cada campo aceito vira promessa e pode revelar o que não deveria.**

A Seção 11.2 deu os dois motivos. O nome de um atributo interno passaria a fazer parte do contrato no dia em que um cliente o usasse, e renomeá-lo quebraria esse cliente. E a ordem dos itens revela informação, mesmo quando o campo não aparece na resposta. Há um terceiro, de custo: ordenar por uma coluna sem índice, em uma tabela grande, obriga o banco a ordenar tudo a cada página. A lista fechada torna as três coisas uma decisão de quem escreve a rota, e não de quem chama.

**c) O desempate pelo `id`.**

Duas salas com a mesma `localizacao` empatam no critério pedido, e o SQL não garante a ordem entre elas. A `OrdenacaoConfig` acrescenta `id` como último critério, na direção do primeiro, e a ordem passa a ser total: as duas salas aparecem sempre na mesma posição relativa, e nenhuma delas troca de página entre duas leituras do mesmo conjunto.

**d) O nome `localizacao` como chave de ordenação, e o significado dessa ordem.**

Um cliente pode, a partir de agora, guardar `sort=localizacao` em um código ou em um favorito. Retirar a chave, ou renomear o atributo da entidade sem manter a chave, passa a ser uma mudança incompatível. O critério também é promessa: ordem alfabética, com o `id` como desempate.

Há um detalhe que o Capítulo 14 torna visível: o documento OpenAPI descreve `sort` apenas como uma lista de textos, sem os valores aceitos. O teste do instantâneo não percebe a mudança. Escrever os campos aceitos na descrição do parâmetro faz a lista aparecer no contrato publicado e, com ela, no instantâneo.

### Pergunta 2 — A sala que apareceu duas vezes

**a) O conjunto andou por baixo do deslocamento.**

A página 0, ordenada por `nome`, traz as 20 primeiras salas. Antes de o administrador pedir a página 1, o outro cadastra a "Sala Angico", que entra no começo da ordem alfabética. Tudo se desloca uma posição: a 20ª sala da leitura anterior passa a ser a 21ª. A página 1 pede "pule 20, traga 20", e começa por ela. A mesma sala aparece no fim de uma página e no começo da seguinte. O caso inverso, uma sala desativada que sai da lista, faz uma sala ser **pulada**, e esse ninguém percebe.

**b) Ele marca a posição por um valor, e não por uma contagem.**

Com cursor, o cliente pede "as 20 salas depois de (`nome` = 'Sala Ipê', `id` = 7)", e a consulta usa uma condição, e não um deslocamento:

```sql
select ... from salas
 where ativa and (nome, id) > ('Sala Ipê', 7)
 order by nome, id
 fetch first 20 rows only
```

Uma sala cadastrada antes do ponto já lido não empurra nada: a próxima página continua começando depois da Ipê. A consulta também é barata em qualquer profundidade, porque o índice vai direto ao ponto, sem percorrer e descartar as linhas anteriores.

**c) O salto e o total.**

Não há mais "ir para a página 7", nem `totalPaginas`. O cliente só anda para a frente (e, com mais trabalho, para trás), a partir de um cursor que o servidor devolve. A ordenação passa a exigir uma combinação única de campos, e mudar o critério no meio do caminho invalida o cursor.

**d) Para o catálogo, não. Para a auditoria, sim.**

O catálogo tem dezenas de salas, muda raramente e cabe inteiro em uma página de 100. O problema existe, mas é raro e inofensivo, e quem lê é uma pessoa que se beneficia do total e do salto. Um registro de auditoria com milhões de linhas é o caso oposto: recebe linhas novas o tempo todo, é lido em sequência por programas e por pessoas que investigam, e as páginas profundas ficariam cada vez mais caras. É o "Quando essa escolha deixa de valer" da Análise de Trade-offs da Seção 11.2, e a cláusula de revisão do acréscimo ao ADR-005.

### Pergunta 3 — O atalho pelo repositório

**a) A seta de `sala` para `reserva`, que já existia ao contrário.**

O `SalaService` passa a importar o `ReservaRepository`, que só se entende junto da entidade `Reserva`. E `reserva` já depende de `sala`: a `Reserva` aponta para a `Sala`, e o `ReservaService` trava a sala. Com as duas setas, nenhum dos módulos pode mais ser lido, testado ou separado sem o outro.

O perigo é que nada falha. O projeto compila, o Spring monta os objetos sem reclamar (o repositório não depende de nenhum serviço) e os testes passam. O ciclo só aparece no mapa de dependências, e é por isso que ele costuma entrar por um atalho "de uma consulta só".

**b) O teste passa a conhecer `reserva` por dentro.**

Hoje, o teste da RN14 combina uma resposta com o dublê da interface: "a maior reunião pendente tem 10 participantes". Com o repositório, o teste precisa saber que método de consulta o serviço chama, com que parâmetros, inclusive o instante de agora, e o que conta como "pendente". O significado de "pendente" (confirmada e com fim posterior a agora) muda de módulo e passa a ser decidido no `SalaService`. Uma mudança na consulta de `reserva` quebra um teste de `sala`, e a mesma definição passa a existir em dois lugares, prontos para divergir.

**c) Não. O ciclo volta pela porta dos fundos.**

Uma interface em `sala` que devolve `List<Reserva>` obriga `sala` a conhecer a classe `Reserva` para compilar. A seta de volta reaparece, agora escondida em uma assinatura. E a decisão do que é "pendente" volta para quem pergunta, que teria de filtrar a lista. As duas propriedades da Seção 11.4 andam juntas: a interface fala a língua de quem pergunta e faz perguntas. Se a regra precisar de mais dados, o tipo de retorno é um `record` declarado em `sala`, com só o que a pergunta exige.

**d) Quando a fronteira está no lugar errado.**

Juntar os módulos é a resposta certa quando tudo muda junto: cada funcionalidade nova acrescenta métodos à interface nos dois sentidos, as regras de um módulo precisam sempre dos dados do outro, e a interface se torna um espelho do repositório. Nesse ponto, a separação só custa, e o corte por domínio do Capítulo 3 indica que os dois módulos são um só. Não é o caso aqui: o catálogo é cuidado por administradores, com regras próprias, e as reservas são de todos, com outras regras. A interface tem duas perguntas, e o Capítulo 12 acrescenta mais duas, todas na mesma direção.

### Pergunta 4 — A sala em reforma

**a) Quem trava primeiro decide.**

As duas operações passam pela porta única `buscarComBloqueio`, na linha da Buriti:

- **Bruno primeiro.** Ele trava a sala, a RN11 não encontra reservas pendentes, a sala é desativada e a transação confirma. O pedido de Rafael, que esperava a trava, lê a sala já inativa, e a RN06 responde `422 sala-inativa`. Nada é gravado.
- **Rafael primeiro.** A reserva é gravada e confirmada. Bruno recebe a trava, e a consulta da RN11, que roda **depois** da trava, enxerga a reserva nova: `409 sala-com-reservas-pendentes`.

Em qualquer dos dois, se a trava ficasse presa por mais de 3 segundos, quem espera receberia `409 recurso-ocupado`.

**b) Não existe.**

As duas operações entram na mesma fila, e cada uma faz a sua verificação depois de entrar. A segunda sempre enxerga o efeito da primeira: a reserva confirmada, ou a sala inativa. No PostgreSQL, com o isolamento padrão, cada comando lê o que já foi confirmado no momento em que começa, e a consulta da RN11 começa depois de a trava ser concedida.

**c) As duas teriam sucesso, e a sala ficaria inativa com uma reunião marcada.**

Sem a trava, Bruno lê a sala e pergunta pela RN11 enquanto Rafael ainda não gravou: não há pendências. Rafael, que trava a sala, a lê ativa, passa pela RN06 e confirma a reserva. Quando a transação de Bruno grava `ativa = false`, ela espera a trava de Rafael terminar e grava em seguida. Resultado: `204` para Bruno, `201` para Rafael, e uma reserva confirmada em uma sala que não aparece mais no catálogo. Nenhuma restrição do banco liga o estado da sala às reservas, e o defeito passaria em silêncio.

Também nenhum teste do projeto o pegaria: a fila da Seção 11.5 foi medida à mão, no `psql`. Um teste com a `Corrida` do Capítulo 8, disparando a desativação e a reserva juntas, afirmaria a invariante: nunca as duas com sucesso.

**d) Cancelar as reservas pendentes primeiro, com a operação do Capítulo 13.**

Bruno lista as reservas confirmadas da sala na rota dos administradores, `GET /api/v1/reservas?salaId=2&status=CONFIRMADA`, e cancela as que ainda não terminaram com `PATCH /api/v1/reservas/{id}/cancelamento`, informando o motivo. A RN08 permite que o administrador cancele a reserva de outra pessoa. As reservas já encerradas também aparecem na lista, mas não contam para a RN11, e cancelá-las responde `422 reserva-encerrada`. Depois, a desativação responde `204`.

Entre o último cancelamento e a desativação, alguém pode reservar a sala de novo. Nesse caso a desativação responde `409` outra vez, o que é correto: a regra continua valendo. Uma operação única de "desativar e cancelar tudo" fecharia essa janela, ao preço discutido no Capítulo 2: perde-se a reversibilidade, e as pessoas afetadas, sem notificações no sistema, não ficariam sabendo.

### Próximos Passos de Evolução

- **A lista aceita no contrato publicado.** Escrever os campos de `sort` na descrição de cada parâmetro faz a lista aparecer no documento OpenAPI e no teste do instantâneo.
- **Busca por nome.** Um filtro `nome` com busca parcial (`ILIKE` ou um índice de trigramas) resolve o "onde está a sala do diretor?" sem percorrer o catálogo.
- **Localização estruturada.** Bloco e andar em colunas próprias permitem filtrar e ordenar por andar, coisa que o texto livre não faz.
- **Paginação por cursor** para listas longas e mutáveis, como o histórico de reservas de uma sala ou um registro de auditoria.
- **Fotos e planta da sala**, guardadas em um serviço de arquivos, com o endereço na sala, e não os *bytes* no banco.
- **Desativação agendada.** "Fechar a sala a partir do dia 15" recusaria reservas novas depois da data e deixaria as anteriores seguirem, dando tempo para a reforma ser comunicada.
