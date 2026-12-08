# Gabarito do Capítulo 6 — O Esqueleto Andante

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — A sétima regra

**a) Uma classe e o seu teste são criados; só o catálogo de problemas é alterado.**

A regra nova é uma classe em `sala.validacao`, digamos `ValidacaoAntecedenciaMinimaStrategy`, com `@Component` e `@Order`, e ganha uma classe de teste própria. Ela precisa de um valor novo em `Problema`, com o código da regra, e esse é o único arquivo existente que muda. O `ReservaService` não é aberto, nem as outras regras, nem qualquer classe de montagem: o contêiner encontra a regra pela interface.

No fim do Capítulo 5, a mesma mudança exigia também uma linha na `OrdemDasRegrasDePeriodo`, a classe que montava a lista à mão. É a diferença que a Análise de *Trade-offs* da Seção 6.2 registra: acrescentar uma regra passou a ser criar um arquivo.

**b) Nada.**

A regra declara um `Clock` no construtor, e o contêiner entrega o *bean* que o `TempoConfig` fabrica; nos testes com a aplicação montada, entrega o relógio congelado do `RelogioDeTeste`, que tem `@Primary`. No teste da própria regra, ela é criada com `new` e um `Clock.fixed`, como as outras. No Capítulo 5, quem precisava repassar o relógio era a `OrdemDasRegrasDePeriodo`, que já o recebia.

**c) Na lista de período, logo depois da RN03.**

A regra pergunta pelo intervalo e pelo relógio, e mais nada: é uma regra de período, e vale também para a consulta de salas livres. A posição natural é logo depois da RN03, porque as duas fazem a mesma pergunta ("quão longe de agora?") e a mais básica, "está no passado?", deve responder primeiro. Para ficar ali, a regra teria `@Order(2)`, e a RN04 e a RN05 passariam a 3 e 4, o que reabre duas classes. Uma equipe que espera mais regras pode numerar com intervalos (10, 20, 30) para inserir sem renumerar. A alternativa de não tocar em nada é `@Order(4)`, depois da RN05, ao preço de mudar qual regra responde quando um pedido viola várias.

Com o mesmo número de uma regra existente, nada avisa: as duas ficam em ordem indefinida entre si, sem erro na partida, e a resposta a um pedido que viole as duas pode mudar quando alguém renomear uma classe. É a fragilidade que a Seção 6.2 admite: a proteção é o teste da ordem, e não a ferramenta.

**d) Um caso no teste da ordem que viole a regra nova e a vizinha.**

Com o relógio congelado na quinta-feira às 9h, dois pedidos bastam, acrescentados a `aPrimeiraRegraVioladaEAQueResponde`:

- começa às 9h10 e dura 15 minutos: viola a regra nova e a RN04, e a resposta esperada é o `Problema` da regra nova;
- começa às 8h e dura 15 minutos: viola a RN03, a regra nova e a RN04, e a resposta esperada continua `PERIODO_INCONSISTENTE`.

Trocar o `@Order` de qualquer uma das três passa a derrubar o teste.

### Pergunta 2 — A unidade de Manaus

**a) Três variáveis de ambiente, e o mesmo `.jar`.**

```bash
export RESERVAS_FUSO_HORARIO=America/Manaus
export RESERVAS_FUNCIONAMENTO_ABERTURA=07:00
export RESERVAS_FUNCIONAMENTO_FECHAMENTO=19:00
java -jar target/reservas-0.0.1-SNAPSHOT.jar
```

Os dias úteis continuam no padrão. O artefato é o mesmo que foi testado: só o ambiente muda.

**b) O sistema não sobe, na partida.**

O construtor de `Funcionamento` recusa uma abertura que não seja anterior ao fechamento, e o Spring interrompe a partida com `APPLICATION FAILED TO START`, dizendo que não conseguiu ligar as propriedades sob `reservas.funcionamento` e por quê. Nenhuma requisição chega a ser atendida.

A alternativa seria pior: o sistema subiria normalmente e recusaria **todas** as reservas com `422` e a RN05, uma mensagem de regra de negócio que manda as pessoas procurarem o erro no lugar errado. Um erro de configuração deve parar a implantação, onde só quem implanta o vê, e não chegar aos usuários. Nos Capítulos 15 e 16, o efeito fica ainda melhor: o contêiner novo nunca fica saudável, e a versão anterior continua no ar.

**c) Contra, salvo se a duração variar de verdade por unidade.**

O critério da Análise de *Trade-offs* da Seção 6.3: vai para a configuração o que **varia por unidade ou por ambiente**; fica no código o que é **decisão do negócio**, igual para todos, que deve ser versionada, revisada e testada junto com a regra. Pesam contra levar a duração máxima: ela é uma decisão da instituição, e não do ambiente; cada propriedade é um ponto em que produção pode diferir do que foi testado; e "para ficar flexível" é flexibilidade sem consumidor, o oposto do YAGNI. Pesa a favor só um fato que ainda não existe: se Manaus precisar de reuniões de 6 horas e São Paulo não, a duração passa a variar por unidade, e a configuração vira o lugar certo. Nesse dia, ela entra com tipo, padrão e conferência na partida, como a janela.

**d) Que não, pela exposição mínima.**

A rota entregaria a configuração inteira, incluindo variáveis de ambiente, a qualquer um que alcançasse a porta, e o Capítulo 6 a deixou fechada de propósito. No Spring Boot 3, ela ainda mostra os valores mascarados por padrão; para ver o que interessa, seria preciso ligar a exibição dos valores, e aí as senhas aparecem também. As alternativas:

- **olhar o ambiente pelo lado de quem opera**, com as ferramentas da plataforma (no Capítulo 15, `docker inspect` e `docker compose config`), que já exigem acesso à máquina;
- **registrar na partida** as propriedades do sistema que não são secretas, como o fuso e a janela, uma linha no *log*;
- se a rota for mesmo necessária, **expô-la só na porta de gestão**, fora do alcance dos clientes, como o Capítulo 16 faz com a saúde e as métricas, e nunca com os valores à mostra.

### Pergunta 3 — O atalho

**a) "Os módulos se comunicam apenas pela camada de Serviço; os repositórios são internos ao módulo dono."**

O `ReservaService` passaria a conhecer como `sala` guarda os seus dados, e a decisão sobre o que responder quando a sala não existe voltaria a ter dois donos.

**b) Hoje, não.**

No Capítulo 6, o `SalaRepository` ainda é `public`, porque os testes o usam para cadastrar salas (Seção 6.5). O compilador passa a impedir o atalho quando o repositório ganha **visibilidade de pacote**, e isso acontece no Capítulo 7, quando os repositórios viram interfaces do Spring Data e os testes passam a cadastrar salas pelo banco. A partir dali, uma classe de `reserva` que tente usar o `SalaRepository` não compila. Para o `ReservaRepository`, que é usado pela regra da RN07 em um subpacote, a proteção continua dependendo de revisão, ou de um teste de arquitetura (Próximos Passos do Capítulo 3).

**c) É, e o livro o aceita enquanto for exceção.**

`SalaService.buscar` só repassa a chamada ao repositório e transforma a caixa vazia em "não encontrada". Richards e Ford chamam de sumidouro a camada cujos métodos apenas repassam, e sugerem tolerá-lo enquanto for a **minoria** dos casos. Aqui há uma razão a mais: o método é a única porta para a sala, e o livro já sabe que a porta vai ganhar trabalho.

**d) A trava do Capítulo 8.**

No Capítulo 8, buscar a sala para criar uma reserva passa a ser **travá-la**, com um limite de espera, por uma porta única, `buscarComBloqueio`. E no Capítulo 11, editar e desativar a sala passam pela mesma porta, e por isso entram na mesma fila que a criação. Com o atalho, o `ReservaService` continuaria lendo a sala direto do repositório, sem trava, e a proteção contra reservas duplicadas teria um buraco que nenhum teste de um pedido por vez revela. Outros exemplos: um filtro de salas desativadas, ou um *cache* das salas, que precisariam ser lembrados em dois lugares.

### Pergunta 4 — O segundo canal

**a) Na camada de cima, ao lado do *controller*; o `ReservaService` não muda.**

O leitor do arquivo é uma porta de entrada, como a rota HTTP do Capítulo 9: traduz um formato externo (as linhas do arquivo) para o pedido que o serviço entende, chama o `ReservaService` e traduz o resultado de volta. Como o serviço não recebe nem devolve tipos do protocolo (ADR-002), ele serve ao arquivo do mesmo jeito que servirá ao HTTP. Duas decisões ficam com o leitor, e não com o serviço: **quem é o solicitante** de cada reserva, já que o dono é quem está autenticado (uma conta técnica do sistema acadêmico, ou o professor da aula), e **o que fazer com as recusas**, que não têm uma resposta HTTP para viajar: um relatório das linhas recusadas, com o problema de cada uma.

**b) Toca a condição, sem dispará-la ainda.**

O ADR-002 manda revisitar "quando surgir uma segunda porta de entrada **com fluxo próprio**". A porta surgiu, mas o fluxo é o mesmo: criar reservas com as mesmas regras, uma a uma. As camadas acomodam o arquivo como mais um componente no topo. A condição dispara se o arquivo pedir um fluxo diferente: aceitar o arquivo inteiro ou nada, reprocessar linhas com falha, ou regras que só valem para aulas. Aí o serviço começaria a ganhar ramos por canal, que é o sinal de que o núcleo precisa de uma porta de entrada explícita.

**c) Um segundo adaptador de entrada para o mesmo núcleo, ao preço de mais que o dobro de peças.**

É o cenário em que a Seção 6.6 diz que a hexagonal brilha: um núcleo alcançado por vários caminhos. O leitor do arquivo seria um adaptador de entrada que chama a mesma porta "criar reserva", e o núcleo não saberia de onde o pedido veio. O custo, pela tabela da seção, é de cerca de 14 peças por caso de uso, contra 6 nas camadas, boa parte dedicada a copiar dados entre formatos, e a independência do banco continuaria parcialmente ilusória pela razão da seção: a garantia contra reservas duplicadas vem do comportamento do banco. Com dois canais que usam o mesmo fluxo, o livro ainda não paga esse preço; com três canais e fluxos diferentes, pagaria.

**d) Os que gravam reservas e os que conferem o conteúdo dos repositórios.**

Sem `@DirtiesContext`, o Spring reaproveita a mesma aplicação entre os testes, inclusive entre as duas classes, que têm a mesma configuração. Os repositórios são objetos únicos em memória, e as reservas de um teste continuam lá no seguinte. Passam a depender da ordem:

- **os que criam a reserva de segunda-feira, das 10h às 11h, na sala 3**: `criaAReservaDeMarina`, `oMesmoInstanteEscritoEmOutroFusoGeraAMesmaReserva` e o `@BeforeEach` de `ConflitoDeHorarioTest`. Só o primeiro a rodar consegue; os outros recebem `CONFLITO_DE_HORARIO`, e no caso do `@BeforeEach`, toda a classe falha junto;
- **os que conferem o que está guardado**: `recusaSalaQueNaoExiste` e `asRegrasDeReservaValemDepoisDeASalaSerEncontrada` (esperam a lista vazia), `criaAReservaDeMarina` (espera só a sua reserva) e `intervaloSobrepostoConflita` (espera uma reserva só).

Os que recusam o pedido antes de gravar e só conferem o problema, como `aPrimeiraRegraVioladaEAQueResponde`, e os 22 testes de regra, que nem usam o Spring, continuam estáveis. O motivo é estado mutável compartilhado: o resultado de um teste passa a depender do que os anteriores deixaram, e a ordem de execução, que ninguém escolheu, muda quando um teste é renomeado ou acrescentado. O Capítulo 7 resolve o problema por outro caminho, limpando o banco antes de cada teste.

### Próximos Passos de Evolução

- **Validação das propriedades com Bean Validation.** Em vez de conferir à mão no construtor, `@Validated` no `record` e anotações como `@NotNull` nos campos fazem o Spring recusar a partida com uma lista de todos os problemas de configuração de uma vez.
- **Configuração por unidade em uma única instalação.** O livro roda uma instalação por fuso. Atender várias unidades no mesmo sistema exige levar o fuso e a janela para a sala ou para o prédio, e as regras de período passam a depender da sala (Próximos Passos do Capítulo 2).
- **Testes de arquitetura para as camadas.** As cláusulas do ADR-002, como "nenhum módulo usa o repositório de outro" e "a camada de Serviço não importa tipos da Web", podem virar testes do ArchUnit, que fecham as brechas que a visibilidade de pacote deixa.
