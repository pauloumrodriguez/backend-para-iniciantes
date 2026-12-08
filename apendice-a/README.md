# Apêndice A — Java & Spring de Sobrevivência

Este livro usa Java 21 e Spring Boot como veículo, e não como assunto. Nos capítulos, cada construção da linguagem ou do *framework* aparece no momento em que resolve um problema do Sistema de Reserva de Salas, e o texto segue adiante sem parar para explicar a sintaxe. As explicações que ficaram de fora foram reunidas aqui.

O apêndice não é um curso de Java nem de Spring. É um guia de sobrevivência: cobre o que os capítulos usam, e só isso, para um leitor que já conhece orientação a objetos e precisa ler o código do livro sem tropeçar. Cada entrada responde a três perguntas, nesta ordem: **que problema** a construção resolve, **como se lê** a sua sintaxe e **onde** o livro a usa. Quando o comportamento de uma ferramenta surpreende, a entrada registra a surpresa.

## Como usar este apêndice

Os capítulos remetem às seções pelo número (por exemplo, "Seção A.1 do Apêndice A"). Chegue pela remissão, leia a entrada e volte ao capítulo; ler o apêndice de ponta a ponta também funciona, mas ele foi escrito para consulta.

Três convenções valem para todas as seções:

- **O código é o do projeto.** Os exemplos vêm do Sistema de Reserva de Salas, que está completo na pasta [`projeto/`](../projeto/) deste repositório. Os capítulos mostram o projeto como ele está em cada etapa (pasta [`marcos/`](../marcos/)); este apêndice mostra a forma final e, quando uma construção só existe em uma etapa, diz qual. Como nos capítulos, as importações foram omitidas e as linhas cabem em 80 colunas.
- **As versões são as do livro.** Java 21, Spring Boot 3.5 (com Spring Framework 6.2, Spring Security 6.5 e Hibernate 6.6), Flyway 11, PostgreSQL 16, Springdoc 2.8, JJWT 0.13 e Mockito 5.17.
- **"Medido" e "verificado" têm sentido literal.** Os comportamentos marcados assim foram observados no projeto do livro, nessas versões. Em outra versão, confira antes de confiar.

| Seção | Assunto | Capítulos que mais a usam |
| :--- | :--- | :--- |
| [A.1](#seção-a1--construções-essenciais-do-java-21) | Construções essenciais do Java 21 | 4 a 13 |
| [A.2](#seção-a2--anatomia-do-spring-boot-e-injeção-de-dependências) | O contêiner do Spring, injeção de dependências e configuração | 6, 7, 9 a 11 |
| [A.3](#seção-a3--camada-web-e-validação-spring-web--validation) | Rotas, parâmetros, validação, JSON, erros e documentação | 9 a 14 |
| [A.4](#seção-a4--persistência-e-transações-spring-data-jpa--flyway) | Entidades, repositórios, travas, transações e migrations | 7, 8, 11 a 13 |
| [A.5](#seção-a5--segurança-e-testes-spring-security-jjwt-junit-5-mockito-assertj--testcontainers) | Spring Security, JWT e as ferramentas de teste | 4, 6, 7, 9, 10, 14 |
| [A.6](#seção-a6--empacotamento-e-execução-em-contêiner-spring-boot-tomcat-e-jvm) | A aplicação atrás de *proxy*, o JAR em camadas e a JVM em contêiner | 15 |
| [A.7](#seção-a7--operação-e-observabilidade-spring-boot-actuator-micrometer-logging-e-jvm) | Actuator, métricas, *logs* e a JVM em produção | 16 |

Os termos de engenharia (transação, idempotência, trava pessimista, teste de fatia e os demais) estão definidos no [Glossário](../glossario/); este apêndice trata das ferramentas, e não dos conceitos.

---

## Seção A.1 — Construções Essenciais do Java 21

O livro pressupõe classes, objetos, herança e interfaces. Esta seção cobre o que vem depois disso e aparece nas listagens: a visibilidade de pacote, que defende as fronteiras entre módulos; os `record`s e os `enum`s, que dão forma aos dados; as construções funcionais, que encurtam conversões; e a API de datas, da qual dependem quase todas as regras de negócio do sistema.

### Pacotes e visibilidade

Um sistema dividido em módulos precisa de alguém que impeça um módulo de usar as peças internas de outro. Em Java, o primeiro guarda é o compilador, e a ferramenta é o modificador de acesso:

| Modificador | Quem enxerga |
| :--- | :--- |
| `public` | Qualquer classe, de qualquer pacote |
| `protected` | O próprio pacote e as subclasses |
| (nenhum) | Só o próprio pacote: é a **visibilidade de pacote** (*package-private*) |
| `private` | Só a própria classe |

O modificador `final` é de outra natureza: em um campo, impede que ele receba um segundo valor; em uma classe, impede a herança. Os serviços do livro guardam as dependências em campos `private final`, o que garante que elas não mudam depois da construção.

Como os pacotes de primeiro nível do projeto são os módulos (`usuario`, `sala`, `reserva`), uma classe sem modificador fica invisível fora do seu módulo. É o caso dos repositórios:

```java
package com.livro.reservas.sala;

interface SalaRepository extends JpaRepository<Sala, Long> {   // sem public
}
```

Uma classe de `reserva` que tente usá-lo não compila, e a mensagem aponta para a linha do `import`:

```text
error: SalaRepository is not public in com.livro.reservas.sala;
cannot be accessed from outside package
```

Essa recusa é a prova de que a fronteira está sendo verificada. A correção nunca é tornar o repositório público, e sim pedir o que se precisa ao serviço do módulo dono (Capítulos 3 e 6).

Dois limites acompanham a ferramenta:

- **Subpacotes não herdam a visibilidade.** Para o Java, `reserva` e `reserva.validacao` são pacotes distintos, sem nenhum parentesco. Por isso o `ReservaRepository`, usado por `ValidacaoConflitoHorarioStrategy` (que mora em `reserva.validacao`), precisa ser `public`, e por isso os testes das regras de `sala.validacao` ficam em `sala.validacao`, e não em `sala` (Capítulo 5).
- **A visibilidade defende módulos, e não camadas.** Dentro de um mesmo pacote, nada impede um *controller* de chamar um repositório. Essa fronteira fica a cargo da revisão de código e de testes de arquitetura.

O pacote de uma classe é definido pela declaração `package`, e não pela pasta física. Um teste em `src/test/java/com/livro/reservas/reserva` está no mesmo pacote do `ReservaController` e o enxerga, sem que ele precise se abrir para o resto do sistema.

### `record`: dados imutáveis em uma linha

Um DTO carrega dados de um lado para o outro e não deveria mudar no caminho. Escrito como classe comum, ele pede campos, construtor, métodos de acesso, `equals`, `hashCode` e `toString`: dezenas de linhas em que um engano passa despercebido. O `record` declara tudo isso de uma vez:

```java
public record CriarReservaRequest(
        @NotNull Long salaId,
        @NotBlank @Size(max = 200) String titulo,
        @NotNull OffsetDateTime inicio,
        @NotNull OffsetDateTime fim,
        @NotNull @Positive Integer numeroParticipantes) {
}
```

Cada item entre parênteses é um **componente**. Para cada um, o compilador gera um campo `private final` e um método de acesso com o mesmo nome (`pedido.titulo()`, sem o prefixo `get`), além de um construtor que recebe todos os componentes, na ordem declarada. Dois `record`s com os mesmos valores são iguais para o `equals`, e o `toString` mostra todos os componentes: `ErroDeCampo[campo=titulo, mensagem=é obrigatório]`. Não existem *setters*: para "mudar" um `record`, cria-se outro.

O livro usa `record` nos DTOs de entrada e de saída, em `DadosValidacaoReserva` (o pedido visto pelas regras de reserva), em `Solicitante`, em `ReservasProperties` e `JwtProperties` (configuração) e em `UserDetailsImpl`. Quatro usos merecem nota:

- **Métodos próprios.** Um `record` aceita métodos de instância e estáticos, como `solicitante.ehAdministrador()` e a fábrica `PaginaResponse.de(...)`, adiante.
- **`record` que implementa uma interface.** `UserDetailsImpl` implementa `UserDetails`, do Spring Security. Os acessores gerados (`email()`, `senhaHash()`) não atendem à interface, que pede `getUsername()`, `getPassword()` e `isEnabled()`, e por isso esses métodos são escritos à mão, com `@Override`. O `toString` também é sobrescrito: o gerado imprimiria todos os componentes, inclusive o *hash* da senha, no primeiro *log* que mostrasse o objeto (RN02, Capítulo 10).
- **`record` aninhado com construtor compacto.** `ReservasProperties.Funcionamento` é declarado dentro de outro `record`. O **construtor compacto**, sem lista de parâmetros, roda antes da atribuição dos campos e serve para validar:

  ```java
  public record Funcionamento(Set<DayOfWeek> dias, LocalTime abertura,
          LocalTime fechamento) {

      public Funcionamento {
          if (!abertura.isBefore(fechamento)) {
              throw new IllegalArgumentException(
                      "a abertura deve ser anterior ao fechamento");
          }
      }
  }
  ```

  Como o objeto é criado na partida da aplicação, a recusa aparece na partida (Capítulo 6; Seção A.2).
- **Ordem no JSON.** O Jackson serializa os componentes de um `record` na ordem de declaração. É o que fixa a ordem `campo`, `mensagem` nos itens de `erros` (ver "`Map.of` não tem ordem", adiante).

### Interfaces e polimorfismo

Uma interface é um contrato: diz o que um objeto sabe fazer, sem dizer como. Quem depende da interface funciona com qualquer implementação, presente ou futura. O padrão *Strategy* do Capítulo 5 é a aplicação direta dessa ideia às regras de negócio:

```java
public interface RegraValidacaoPeriodo {

    /** Lança uma exceção de domínio na primeira violação. */
    void validar(Instant inicio, Instant fim);
}
```

Cada regra (RN03, RN04, RN05) é uma classe que implementa a interface, e o `ReservaService` percorre uma lista delas sem saber quais são nem quantas são. Uma regra nova é uma classe nova, e o serviço não muda. As regras que precisam da sala travada e do banco implementam outro contrato, `RegraValidacaoReserva`, para que nenhuma classe seja obrigada a receber dados de que não precisa (segregação de interfaces). Quem preenche as listas é o Spring (Seção A.2, "Injeção de coleções").

As interfaces são `public`, porque atravessam pacotes; as classes que as implementam não precisam ser.

### `enum`: conjuntos fechados de valores

Quando um campo só admite alguns valores (o status de uma reserva, o papel de um usuário), um `enum` os enumera, e o compilador recusa qualquer outro:

```java
public enum StatusReserva { CONFIRMADA, CANCELADA }
```

`PapelUsuario` (`ROLE_USER`, `ROLE_ADMIN`) tem a mesma forma. Todo `enum` ganha `name()`, o texto da constante, e `valueOf(texto)`, o caminho inverso; é pelo nome que o banco o guarda (Seção A.4).

**`enum` com atributo.** As constantes podem carregar dados. Cada uma chama o construtor do próprio `enum`, que é sempre privado e só pode ser chamado por elas:

```java
public enum Problema {

    CONFLITO_DE_HORARIO("RN07"),
    SALA_INATIVA("RN06"),
    RECURSO_NAO_ENCONTRADO(null);        // e as demais

    private final String regra;

    Problema(String regra) {
        this.regra = regra;
    }

    public String regra() {
        return regra;
    }
}
```

**`switch` exaustivo.** No Java 21, o `switch` pode ser uma **expressão**, que devolve um valor. Sobre um `enum`, o compilador exige que todas as constantes estejam cobertas:

```java
HttpStatus status = switch (problema) {
    case RECURSO_NAO_ENCONTRADO -> HttpStatus.NOT_FOUND;
    case EMAIL_JA_CADASTRADO, NOME_DE_SALA_JA_CADASTRADO,
         CONFLITO_DE_HORARIO -> HttpStatus.CONFLICT;
    // ... um caso para cada constante restante
};
```

Um `case` pode agrupar várias constantes, separadas por vírgulas. Os dois `switch` do `GlobalExceptionHandler` (o do status e o do `title`) **não têm `default`**, de propósito: um valor novo em `Problema` sem o seu caso faz a compilação falhar com `the switch expression does not cover all possible input values`. Com um `default`, o valor novo sairia com um status genérico, e o erro só seria notado por um cliente (Capítulo 9).

**Famílias com `EnumSet`.** `EnumSet.of(...)` cria um conjunto compacto e rápido de constantes de um mesmo `enum`, e `contains` verifica a pertença. Cada subclasse de `ExcecaoDominio` guarda a sua família em uma constante e a confere no construtor:

```java
public class ConflitoException extends ExcecaoDominio {

    private static final Set<Problema> FAMILIA = EnumSet.of(
            EMAIL_JA_CADASTRADO, NOME_DE_SALA_JA_CADASTRADO,
            CONFLITO_DE_HORARIO /* ... */);

    public ConflitoException(Problema problema, String detalhe) {
        super(daFamilia(problema, FAMILIA), detalhe);
    }
}
```

Três detalhes da listagem:

- `daFamilia` é um método **estático** da classe-base, que lança `IllegalArgumentException` para um problema de outra família. Chamar um método estático dentro de `super(...)` é permitido, porque ele não usa o objeto ainda em construção.
- A `IllegalArgumentException` é um defeito de programação, e não uma exceção de domínio: aparece no primeiro teste que percorrer aquele caminho, em vez de chegar a um cliente como um `409` com o tipo errado.
- As constantes aparecem sem o prefixo `Problema.` graças a uma **importação estática** (`import static com.livro.reservas.exception.Problema.*;`), omitida nas listagens como as demais.

Para recusar um argumento nulo logo na entrada de um método, a biblioteca padrão oferece `Objects.requireNonNull(valor)`, que lança `NullPointerException` no ponto exato do engano (Capítulo 4).

### Generics: como ler `<T>`

Um tipo genérico é um molde com uma lacuna: `List<T>` é "lista de alguma coisa", e `List<Sala>` preenche a lacuna. Os que o livro usa:

| Tipo | Leitura |
| :--- | :--- |
| `List<Reserva>`, `Set<Long>` | Lista de reservas; conjunto de identificadores |
| `Optional<Sala>` | Uma sala, ou nada |
| `Page<Reserva>` | Uma página de reservas, com os totais (Spring Data) |
| `PaginaResponse<SalaResponse>` | O DTO de página do livro, preenchido com salas |
| `JpaRepository<Sala, Long>` | Repositório da entidade `Sala`, cuja chave é `Long` |
| `Function<E, T>` | Função que recebe um `E` e devolve um `T` |

Um **método** também pode ter lacunas próprias, declaradas antes do tipo de retorno:

```java
public record PaginaResponse<T>(List<T> conteudo, int pagina, int tamanho,
        long totalElementos, int totalPaginas) {

    public static <E, T> PaginaResponse<T> de(Page<E> pagina,
            Function<E, T> conversor) {
        return new PaginaResponse<>(
                pagina.getContent().stream().map(conversor).toList(),
                pagina.getNumber(), pagina.getSize(),
                pagina.getTotalElements(), pagina.getTotalPages());
    }
}
```

A assinatura se lê assim: "para quaisquer tipos `E` (o que entra) e `T` (o que sai), receba uma página de `E` e uma função de `E` para `T`, e devolva uma página de `T`". Na chamada, o compilador deduz os dois tipos sozinho. O método de fábrica no próprio `record` evita repetir a montagem da página em cada serviço (Capítulo 11). O livro não usa *wildcards* (`? extends`), salvo quando uma interface de terceiros os exige.

### Interfaces funcionais, lambdas e referências de método

Às vezes o argumento que um método precisa receber não é um dado, e sim um **comportamento**: "converta cada item assim". Em Java, isso se faz com uma **interface funcional**, uma interface de um método só, e há duas formas curtas de criar um objeto dela:

```java
// Lambda: parâmetros -> resultado
regrasDePeriodo.forEach(regra -> regra.validar(inicio, fim));

// Referência de método: "use este método que já existe"
return PaginaResponse.de(pagina, this::paraResponse);
```

`this::paraResponse` equivale ao lambda `reserva -> this.paraResponse(reserva)`. No exemplo, ele passa a conversão privada do serviço como o `Function<E, T>` que `PaginaResponse.de` pede (Capítulo 11). As interfaces funcionais que aparecem no livro são `Function<T, R>` (recebe e devolve), `Supplier<T>` (só devolve, como em `orElseThrow`) e `Callable<T>` (uma tarefa que devolve um resultado, nos testes de concorrência). O DSL do Spring Security é escrito com lambdas: `csrf(x -> x.disable())`.

### `Optional` e `Stream`: o essencial

**`Optional<T>`** é o tipo de retorno de uma busca que pode não encontrar nada. Ele obriga quem chama a decidir o que fazer com a ausência, em vez de receber um `null` e descobrir depois, com um `NullPointerException`:

```java
Sala sala = salas.findByIdWithLock(salaId)
        .orElseThrow(() -> new RecursoNaoEncontradoException(
                "Sala " + salaId + " não encontrada."));
```

O livro usa `Optional` apenas como retorno de repositório, quase sempre seguido de `orElseThrow(...)`; `map(...)` converte o valor, se houver, e `isPresent()` pergunta se ele existe. `Optional.ofNullable(valor)` embrulha um valor que pode ser `null`, como o resultado de `mapa.get(id)` no repositório em memória do Capítulo 4.

**`Stream`** percorre uma coleção aplicando operações em sequência. A forma que o livro repete é a conversão de entidades em DTOs:

```java
return salas.findByAtivaTrueOrderByNomeAsc().stream()
        .filter(s -> !ocupadas.contains(s.getId()))   // mantém as livres
        .map(this::paraResponse)                      // converte cada uma
        .toList();                                    // lista imutável
```

`filter(...)` mantém os itens que passam em um teste, `map(...)` converte cada item, e `toList()` junta o resultado. O livro usa ainda `sorted(...)`, que ordena, como em `sorted(Comparator.comparing(ErroDeCampo::campo))`, no tratamento do `400`.

`anyMatch(condição)` responde se **algum** item passa no teste e para no primeiro que passar. É a forma da verificação de conflito da RN07 enquanto as reservas moram em uma coleção na memória (Capítulo 5); `noneMatch` e `allMatch` são as perguntas vizinhas.

### Exceções *unchecked* e as exceções de domínio

O Java tem duas famílias de exceções. As **verificadas** (*checked*), que descendem de `Exception`, precisam ser declaradas com `throws` ou capturadas em todo método por onde passam. As **não verificadas** (*unchecked*), que descendem de `RuntimeException`, sobem pela pilha de chamadas sem cerimônia.

As exceções de domínio do livro são *unchecked*:

```java
public abstract class ExcecaoDominio extends RuntimeException {

    private final Problema problema;

    protected ExcecaoDominio(Problema problema, String detalhe) {
        super(detalhe);
        this.problema = problema;
    }
}
```

As quatro subclasses (`RecursoNaoEncontradoException`, `AcessoNegadoException`, `ConflitoException` e `RegraNegocioException`) herdam essa natureza, por dois motivos. O primeiro é a legibilidade: uma regra violada no fundo de uma *Strategy* sobe até o tratador central (Seção A.3) sem que cada método do caminho precise declará-la. O segundo é transacional: por padrão, o `@Transactional` desfaz a transação em exceções *unchecked* e **não** em *checked* (Seção A.4). Uma exceção de domínio verificada confirmaria no banco o trabalho pela metade.

### Datas e horas com `java.time`

Uma reserva "das 10h às 11h" só tem sentido com um fuso, e o servidor, o banco e o cliente podem estar em fusos diferentes. A API `java.time` separa em tipos distintos as noções que o Capítulo 1 separou em conceitos, e o livro dá a cada tipo um lugar fixo na arquitetura:

```mermaid
flowchart LR
    JSON["JSON<br/>2026-12-07T10:00:00-03:00"]
    ODT["OffsetDateTime<br/>(DTOs)"]
    INS["Instant<br/>(entidades, regras, banco)"]
    ZDT["ZonedDateTime<br/>(regras de calendário)"]
    JSON -- "Jackson" --> ODT
    ODT -- "toInstant()" --> INS
    INS -- "atZone(fuso)" --> ZDT
    ZDT -- "toOffsetDateTime()" --> ODT
```

| Tipo | O que representa | Onde o livro usa |
| :--- | :--- | :--- |
| `Instant` | Um ponto na linha do tempo, sem fuso | Entidades (`TIMESTAMPTZ`), comparações, RN03 e RN07 |
| `OffsetDateTime` | Data e hora com a diferença para o UTC (`-03:00`) | DTOs de entrada e de saída |
| `ZoneId` | Uma zona com as suas regras (`America/Sao_Paulo`) | O fuso institucional, um bean (Seção A.2) |
| `ZonedDateTime` | Um instante visto em uma zona: sabe a data, a hora local e o dia da semana | RN05 (horário de funcionamento) |
| `LocalDate`, `LocalTime` | Data civil e hora do relógio de parede, sem fuso | `?data=2026-12-07`; abertura e fechamento |
| `DayOfWeek` | Dia da semana, um `enum` | Dias de funcionamento |
| `Duration` | Quantidade de tempo medida sobre instantes | RN04 (de 30 minutos a 4 horas); validade do *token* |
| `Clock` | A fonte do "agora" | Injetado em tudo o que pergunta as horas |

As conversões do diagrama, em código:

```java
Instant inicio = pedido.inicio().toInstant();        // do DTO para o instante
ZonedDateTime local = inicio.atZone(fuso);           // o instante em São Paulo
DayOfWeek dia = local.getDayOfWeek();                // MONDAY
OffsetDateTime resposta = local.toOffsetDateTime();  // de volta para o DTO
Duration duracao = Duration.between(inicio, fim);    // PT1H
```

**Comparar e escrever durações.** `Instant`, `OffsetDateTime` e `LocalTime` têm `isBefore` e `isAfter`, ambos estritos: `!fim.isAfter(inicio)` lê-se "o fim não é posterior ao início" e cobre também o fim igual ao início (RN03, Capítulo 4). `Duration` não tem esses métodos; compara-se com `compareTo`, que devolve um número negativo, zero ou positivo, e `duracao.compareTo(MINIMA) < 0` é "mais curta que o mínimo" (RN04). Como texto, uma `Duration` segue a norma ISO 8601: `PT` abre um período de tempo, seguido de horas (`H`), minutos (`M`) e segundos (`S`), como em `PT30M` e `PT4H0M1S`. `Duration.parse` lê esse formato e `toString` o escreve; é ele que os testes parametrizados (Seção A.5) e as propriedades de configuração (Seção A.2) aceitam.

Quatro regras de uso acompanham a tabela:

- **O relógio é injetado.** Nenhuma classe chama `Instant.now()` sem argumento. Todas recebem um `Clock` pelo construtor e perguntam `Instant.now(relogio)`. Em produção, o bean é `Clock.systemUTC()`; nos testes, `Clock.fixed(instante, ZoneOffset.UTC)` para o tempo em uma quinta-feira às 9h, e a RN03 passa a ser testável (Capítulos 4 e 6).
- **`LocalDateTime` não representa um instante.** "07/12/2026 às 10h", sem fuso, são instantes diferentes em São Paulo e em Paris. O livro não usa o tipo em nenhum contrato.
- **`java.util.Date` fica de fora.** A classe antiga é mutável e confunde instante com data civil. Ela só aparece na fronteira com o JJWT, cuja API a exige (Seção A.5).
- **O dia tem fronteiras, e não 24 horas.** `LocalDate.atStartOfDay(ZoneId)` devolve o primeiro instante que **existe** naquela data. Em São Paulo, em 04/11/2018, a meia-noite não existiu, por causa do horário de verão, e o método devolve 1h (verificado). O fim do dia é o início do dia seguinte, `data.plusDays(1).atStartOfDay(fuso)`, e nunca o início mais 24 horas: aquele dia teve 23 (Capítulo 12).

Para escrever o dia da semana em português, `dia.getDisplayName(TextStyle.FULL, Locale.of("pt", "BR"))` devolve "sábado". `Locale.of` é a fábrica do Java 19 em diante, no lugar do construtor depreciado `new Locale(...)`.

### Blocos de texto

Uma consulta JPQL de seis linhas, escrita com `"..." + "..."`, vira um quebra-cabeça de aspas e espaços. O **bloco de texto** (*text block*), delimitado por três aspas, preserva as quebras de linha e descarta a indentação comum a todas as linhas:

```java
@Query("""
        select count(r) > 0 from Reserva r
         where r.sala.id = :salaId
           and r.status =
               com.livro.reservas.reserva.StatusReserva.CONFIRMADA
           and r.fim > :agora""")
boolean existePendenteNaSala(Long salaId, Instant agora);
```

O texto começa na linha seguinte à abertura, e as aspas de fechamento na mesma linha do conteúdo evitam uma quebra de linha no final (a partir do Capítulo 7).

Uma barra invertida no fim de uma linha **junta** essa linha à seguinte, sem quebra. Nos testes do projeto, ela mantém em 80 colunas um JSON esperado que tem uma URI longa, sem mudar o texto comparado:

```java
String esperado = """
        {"type": "https://reservas.example/\
        problemas/conflito-de-horario"}""";
```

### Coleções: `List`, `Map` e as suas implementações

Antes do banco de dados, os repositórios do Capítulo 4 guardam os objetos em coleções da biblioteca padrão:

```java
private final Map<Long, Sala> salas = new HashMap<>();
private final List<Reserva> reservas = new ArrayList<>();
```

`List` (uma sequência, com ordem e repetição) e `Map` (pares de chave e valor, com chave única) são **interfaces**; `ArrayList` e `HashMap` são as implementações de uso geral, que aceitam inclusão e remoção. O campo é declarado pela interface, e só o `new` conhece a implementação. O `<>` vazio, o **diamante**, pede ao compilador que repita os tipos da declaração.

As fábricas `List.of(...)`, `Set.of(...)` e `Map.of(...)` criam coleções **imutáveis**: qualquer tentativa de alterá-las lança `UnsupportedOperationException`. `List.copyOf(lista)` devolve uma cópia imutável, e é o que o repositório em memória entrega em `listarTodas`, para que ninguém altere a coleção sem passar pelo `salvar`. O `HashMap` não garante ordem de iteração, e a entrada seguinte mostra o mesmo cuidado com o `Map.of`.

### `Map.of` não tem ordem

`Map.of("campo", "titulo", "mensagem", "é obrigatório")` cria um mapa imutável, e é tentador usá-lo para montar pequenos corpos JSON. A armadilha: a ordem de iteração de `Map.of` não é garantida. A implementação a embaralha de propósito, com uma semente escolhida a cada execução da JVM, para que nenhum código passe a depender dela. O JSON gerado muda junto, e um teste que compara texto passa em uma execução e falha na seguinte (medido no projeto do livro: as chaves de `erros` saíram como `{"mensagem", "campo"}`).

Quando a ordem importa, um `record` resolve, porque o Jackson respeita a ordem de declaração:

```java
public record ErroDeCampo(String campo, String mensagem) {
}
```

Outra diferença em relação a um `HashMap`: `Map.of(...).get(null)` lança `NullPointerException`, em vez de devolver `null`. Uma busca com chave que pode ser nula, como o nome de uma restrição que o banco não informou, precisa testar o nulo antes (Capítulo 8).

### `instanceof` como teste de tipo

`objeto instanceof Tipo` pergunta se o objeto é daquele tipo. Em uma expressão condicional, escolhe um caminho sem nenhuma conversão:

```java
ProblemDetail corpo = falha instanceof DisabledException
        ? Problemas.usuarioDesativado()
        : Problemas.naoAutenticado();
```

`instanceof` devolve `false` para `null`, o que dispensa a verificação de nulo quando o atributo não existe. A forma com variável, `causa instanceof PSQLException e`, testa e já entrega o objeto convertido em `e`; ela compensa quando o objeto é usado em seguida, como na leitura do nome da restrição violada (Capítulos 8 e 10).

### `ThreadLocal`: um valor por *thread*

O servidor atende cada requisição em uma *thread* de um *pool*. Um `ThreadLocal` é uma variável em que cada *thread* enxerga o seu próprio valor. É o que permite guardar "o usuário desta requisição" em um lugar que qualquer método alcança, sem passá-lo de parâmetro em parâmetro, e sem que duas requisições simultâneas se misturem. O `SecurityContextHolder` do Spring Security (Seção A.5) e o MDC dos *logs* (Seção A.7) funcionam assim.

O preço é a disciplina. Como a *thread* volta ao *pool* e atende outra requisição, o valor precisa ser limpo ao fim de cada uma, ou o usuário de uma requisição apareceria na seguinte. O Spring Security faz essa limpeza; o filtro do livro chama `SecurityContextHolder.clearContext()` quando recusa um *token*, e o filtro do identificador de requisição remove a chave do MDC em um `finally`. Pelo mesmo motivo, o valor não acompanha um trabalho entregue a outra *thread* (Capítulos 10 e 16).

### Concorrência nos testes

Para provar que duas requisições simultâneas não criam duas reservas no mesmo horário, o teste precisa disparar requisições **ao mesmo tempo**. O pacote `java.util.concurrent` fornece as peças, que o livro embrulha em dois ajudantes (Capítulo 8):

- **`ExecutorService`**: um *pool* de *threads*. `Executors.newFixedThreadPool(n)` o cria, `submit(tarefa)` entrega uma tarefa e devolve um `Future` (o resultado que ainda vai chegar; `get()` espera por ele), e `shutdownNow()` o encerra, sempre em um `finally`.
- **`CountDownLatch`**: um contador que bloqueia quem chama `await()` até chegar a zero; `countDown()` o decrementa. O ajudante `Corrida` usa dois. No de prontidão, cada *thread* avisa que está na linha de largada. O de largada, com contagem 1, é aberto pela *thread* do teste quando todas estão prontas, para que as requisições saiam juntas.
- **`CompletableFuture.supplyAsync(tarefa)`**: executa uma tarefa em outra *thread* e devolve um resultado futuro; `isDone()` diz se ele já existe. Sem um *executor* explícito, usa o `ForkJoinPool.commonPool()`. No livro, a requisição que vai ficar parada em uma trava corre assim, para que a *thread* do teste continue livre e possa soltá-la.

### `try` com recursos e `AutoCloseable`

Um teste que abre uma transação paralela e segura uma trava precisa soltá-la mesmo que uma asserção falhe no meio. O `try` com recursos chama `close()` ao sair do bloco, por fim normal ou por exceção, em qualquer objeto cuja classe implemente `AutoCloseable`:

```java
try (var psql = new SessaoParalela(banco)) {
    psql.executar("SELECT id FROM salas WHERE id = 5"
            + " FOR NO KEY UPDATE");
    // ... a requisição que deve esperar, e as asserções
}   // close(): desfaz a transação e libera a trava
```

A palavra `var` pede ao compilador que deduza o tipo da variável local a partir do valor atribuído (Capítulo 8).

### Tamanho de um texto: caracteres ou *bytes*?

"No máximo 72" depende da unidade. `String.length()` conta unidades UTF-16: uma letra conta 1, e um caractere fora do plano básico do Unicode, como um *emoji*, conta 2. `texto.getBytes(StandardCharsets.UTF_8).length` conta os *bytes* que o texto ocupa em UTF-8: uma letra sem acento ocupa 1, "ç" e "ã" ocupam 2, e um *emoji* ocupa 4.

A segunda é a medida certa quando o limite é de *bytes*, como os 72 que o BCrypt considera de uma senha (a restrição `@MaximoBytes`, na Seção A.3). Passar o *charset* explicitamente evita depender da codificação padrão da plataforma (Capítulo 10).

---

## Seção A.2 — Anatomia do Spring Boot e Injeção de Dependências

O Capítulo 6 decidiu que um *controller* fala com um serviço, que fala com um repositório. Falta dizer quem cria esses objetos e quem entrega um ao outro. Se cada classe criasse as suas dependências com `new`, ela ficaria presa a uma implementação, e trocar o relógio por um relógio parado em um teste exigiria mudar o código de produção. O Spring existe para resolver essa montagem.

### O contêiner: inversão de controle e injeção de dependências

No Spring, as classes **declaram** do que precisam, e um terceiro as monta. Esse terceiro é o **contêiner**: um objeto que, na partida, descobre as classes que deve gerenciar, cria uma instância de cada (um ***bean***) e entrega a cada uma as dependências pedidas. A classe deixa de controlar a criação das suas dependências, daí o nome **inversão de controle** (IoC); a entrega se chama **injeção de dependências** (DI).

```mermaid
flowchart TB
    V["Varredura de componentes<br/>@RestController, @Service, @Component"]
    C["Classes @Configuration<br/>métodos @Bean"]
    A["Configuração automática<br/>do Spring Boot"]
    subgraph CT["Contêiner do Spring"]
        RC["ReservaController"] --> RS["ReservaService"]
        RS --> RR["ReservaRepository"]
        RS --> SS["SalaService"]
        RS --> RG["as duas listas de regras"]
        RS --> CK["Clock"]
    end
    V --> CT
    C --> CT
    A --> CT
```

Os beans chegam ao contêiner por três caminhos, que as próximas entradas percorrem: a varredura das classes anotadas do projeto, os métodos `@Bean` das classes de configuração e a configuração automática do Spring Boot, que cria o que as dependências do `pom.xml` pedem (o Tomcat, o `DataSource`, o `ObjectMapper` do Jackson).

No livro, a injeção é sempre **pelo construtor**:

```java
@RestController
@RequestMapping("/api/v1/reservas")
class ReservaController {

    private final ReservaService reservas;

    ReservaController(ReservaService reservas) {
        this.reservas = reservas;
    }
}
```

Quando a classe tem um único construtor, o Spring o usa sem nenhuma anotação. Por padrão, cada bean existe uma só vez e é compartilhado por todas as requisições simultâneas; por isso os serviços do livro não guardam nenhum dado de requisição em campos.

> **Análise de Trade-offs — Injeção pelo construtor vs. `@Autowired` em campos**
>
> **Ganhamos:** campos `final`, que não mudam depois da construção; uma lista de dependências visível na assinatura; e classes que um teste monta com um `new` comum, sem subir o Spring (Capítulos 6 e 7).
>
> **Sacrificamos:** algumas linhas de construtor por classe. Um construtor com oito parâmetros incomoda, e deve incomodar: é o sinal de que a classe faz coisas demais.
>
> **Alternativa descartada:** `@Autowired` sobre campos privados, mais curta, que esconde as dependências e só funciona com o contêiner ou com reflexão.

### A classe principal e a varredura

```java
@SpringBootApplication
@ConfigurationPropertiesScan
public class ReservasApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReservasApplication.class, args);
    }
}
```

`@SpringBootApplication` reúne três instruções: esta é uma classe de configuração; ligue a configuração automática; e varra o pacote desta classe e os seus subpacotes à procura de componentes. Como a classe mora em `com.livro.reservas`, todos os módulos são encontrados. `SpringApplication.run` cria o contêiner e sobe o servidor embutido.

### Estereótipos: as anotações das camadas

A varredura reconhece uma classe pela anotação de **estereótipo**, que também diz a quem lê em que camada ela mora:

| Anotação | Papel | No livro |
| :--- | :--- | :--- |
| `@RestController` | Camada Web: recebe requisições e devolve o retorno dos métodos como JSON | `ReservaController`, `SalaController` |
| `@Service` | Camada de Serviço: regras e fronteira transacional | `ReservaService`, `JwtService` |
| `@Repository` | Camada de Persistência | Dispensada: as interfaces que estendem `JpaRepository` são registradas pelo Spring Data (Seção A.4) |
| `@Component` | Qualquer outra peça gerenciada | As estratégias de validação, os tratadores de erro de segurança |

`@Service` e `@Component` têm o mesmo efeito técnico; a diferença é o que comunicam.

**Componentes sem `public`.** A varredura encontra classes com visibilidade de pacote. As estratégias de validação e as implementações dos contratos entre módulos (`ConsultaOcupacaoSalaImpl`) não têm `public`; só as interfaces que elas implementam precisam ter. O contêiner injeta a implementação em quem pede a interface, e nenhum outro módulo consegue mencionar a classe pelo nome (Capítulos 5 e 11).

### Beans de infraestrutura: `@Configuration` e `@Bean`

Nem todo objeto de que o sistema depende é uma classe do projeto. O `java.time.Clock` é da biblioteca padrão, e não há onde colocar um `@Component` nele. Para esses casos, um método anotado com `@Bean`, dentro de uma classe `@Configuration`, fabrica o objeto, e o contêiner guarda o que o método devolver:

```java
@Configuration
class TempoConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    ZoneId fusoInstitucional(ReservasProperties propriedades) {
        return propriedades.fusoHorario();
    }
}
```

Os parâmetros de um método `@Bean` são injetados como os de um construtor. Três notas sobre as classes de `config`:

- **O bean `ZoneId`.** O fuso institucional é derivado de `reservas.fuso-horario` e publicado ao lado do `Clock`. É injetado onde instantes viram datas para a resposta (`ReservaResponse`, `AgendaSalaItemResponse`, `TokenResponse.expiraEm`) ou o inverso. Quem recebe um `ZoneId` não precisa conhecer a classe de propriedades nem depender do pacote `config` (Capítulo 6).
- **Classes e métodos sem `public`.** A varredura encontra classes `@Configuration` com visibilidade de pacote, e os métodos `@Bean` também dispensam o modificador. Como ninguém menciona `TempoConfig` ou `JacksonConfig` pelo nome, elas ficam fora do alcance dos outros módulos (Capítulos 6 e 9).
- **O nome do bean é o nome do método.** É por esse nome que outras configurações o referenciam, como em `@EnableJpaAuditing(dateTimeProviderRef = "relogioDaAuditoria")`. Renomear o método sem atualizar a referência faz a partida falhar (Capítulo 7).

### Injeção de coleções e `@Order`

O *Strategy* do Capítulo 5 pede que o serviço receba "todas as regras", sem conhecê-las. O contêiner faz isso sozinho: quando um construtor pede uma `List` de uma interface, o Spring a preenche com **todos** os beans que a implementam.

```java
ReservaService(ReservaRepository reservas, SalaService salas,
        UsuarioService usuarios,
        List<RegraValidacaoPeriodo> regrasDePeriodo,
        List<RegraValidacaoReserva> regrasDeReserva,
        LimiteDeEsperaPorTrava limiteDeEspera, Clock relogio, ZoneId fuso) {
```

O mesmo serviço recebe as duas listas, cada uma com as implementações da sua interface. A sequência dentro de cada lista vem de `@Order`, com os valores menores primeiro, de forma independente entre as listas:

```java
@Component
@Order(1)
class ValidacaoDataFuturaStrategy implements RegraValidacaoPeriodo {
```

**Sem `@Order`, a ordem não é garantida.** Nunca dependa da ordem em que as classes foram escritas. No projeto do livro, a ordem sem a anotação coincidiu com a alfabética dos nomes (`Data`, `Duracao`, `Horario`), um acerto por acaso que uma quarta regra desfaria. Como a primeira violação encerra a validação, a ordem decide qual erro o cliente recebe, e por isso é declarada e vigiada por um teste (Capítulo 6).

### *Proxies*: como uma anotação muda o que um método faz

`@Transactional` e `@PreAuthorize` são anotações em métodos, e uma anotação, sozinha, não executa nada. O mecanismo é o ***proxy***: quando um bean tem uma dessas anotações, o contêiner entrega a quem o pede um objeto intermediário, com os mesmos métodos, que faz algo antes e depois de repassar a chamada ao objeto real.

```mermaid
sequenceDiagram
    participant C as ReservaController
    participant P as Proxy do ReservaService
    participant S as ReservaService
    C->>P: criar(pedido, solicitante)
    Note over P: antes: abre a transação
    P->>S: criar(pedido, solicitante)
    S-->>P: resposta ou exceção
    Note over P: depois: commit ou rollback
    P-->>C: resposta ou exceção
```

Do desenho sai a limitação mais importante: **só as chamadas que passam pelo *proxy* são interceptadas**. Quando um método chama outro da mesma classe (autoinvocação), a chamada vai direto ao objeto real, e a anotação do método chamado é ignorada. Vale para as transações (Seção A.4) e para a autorização.

**`@EnableMethodSecurity` e `@PreAuthorize`.** A primeira, em uma classe `@Configuration` (no livro, o `SecurityConfig`), liga a autorização por método. A segunda declara a condição:

```java
@GetMapping
@PreAuthorize("hasRole('ADMIN')")
PaginaResponse<ReservaResponse> todas( /* ... */ ) {
```

Como o *proxy* só age quando o método é chamado, a avaliação acontece **depois** da desserialização e da validação do corpo. A recusa é uma `AccessDeniedException` lançada dentro do Spring MVC e tratada pelo `@RestControllerAdvice` (Seção A.3), e não pelo `AccessDeniedHandler` dos filtros (Seção A.5; Capítulo 11).

### Configuração externalizada

O mesmo JAR roda na máquina de quem desenvolve, nos testes e em produção, e o que muda entre esses lugares (o endereço do banco, as senhas, o fuso) não pode estar no código. O Spring Boot lê **propriedades**, pares de nome e valor, de várias fontes, e as entrega ao código já convertidas.

**O `application.yml`.** O arquivo em `src/main/resources` é a fonte versionada. A indentação do YAML forma o nome da propriedade: o bloco `spring:` / `jpa:` / `open-in-view: false` declara `spring.jpa.open-in-view`.

**`@ConfigurationProperties` sobre um `record`.** Em vez de pedir cada valor avulso, o código declara um objeto com a forma da configuração:

```java
@ConfigurationProperties(prefix = "reservas")
public record ReservasProperties(
        @DefaultValue("America/Sao_Paulo") ZoneId fusoHorario,
        @DefaultValue Funcionamento funcionamento) {
}
```

Cada componente se liga a uma propriedade do prefixo (`fusoHorario` a `reservas.fuso-horario`), e o `@DefaultValue` define o padrão no próprio componente. O texto é convertido no tipo declarado **na partida**. Um valor inválido impede a aplicação de subir, com o relatório `APPLICATION FAILED TO START`, que traz a propriedade, o valor, a **origem** (por exemplo, `System Environment Property "RESERVAS_FUSO_HORARIO"`) e o motivo (Capítulo 6). Detalhes que os capítulos usam:

- **Componente aninhado.** O `@DefaultValue` vazio diante de `Funcionamento` faz o Spring Boot criar o `record` aninhado com os padrões quando nenhuma propriedade do prefixo é informada; sem ele, o componente chegaria `null`. Coleções recebem os padrões em lista: `@DefaultValue({"MONDAY", "TUESDAY", ...}) Set<DayOfWeek> dias`. A variável `RESERVAS_FUNCIONAMENTO_DIAS=MONDAY,...,SATURDAY` sobrescreve a lista, pela ligação flexível. Uma exceção no construtor compacto (Seção A.1) produz `Failed to bind properties under 'reservas.funcionamento'`, com a causa no relatório (Capítulo 6).
- **`Duration`.** Um componente desse tipo aceita o formato ISO 8601 (`PT2H`) e o simplificado do Spring Boot (`2h`, `30m`). No livro, a validade do *token*, `reservas.jwt.validade`, com `@DefaultValue("PT2H")` (Capítulo 10).
- **`@Validated`.** Com a anotação na classe, as restrições da Bean Validation nos componentes são conferidas na partida:

  ```java
  @Validated
  @ConfigurationProperties("reservas.jwt")
  public record JwtProperties(@NotBlank String segredo,
          @DefaultValue("PT2H") Duration validade) {
  }
  ```

  Um segredo ausente produz o mesmo relatório, com `Property`, `Value`, `Origin` e `Reason` ("não pode ficar em branco"). Como o Flyway roda antes, as migrations pendentes já terão sido aplicadas quando a recusa chega (Capítulo 10).
- **A ativação.** O `record` só vira bean quando alguém o registra. `@ConfigurationPropertiesScan`, na classe principal, registra por varredura toda classe `@ConfigurationProperties` dos pacotes da aplicação. `@EnableConfigurationProperties(JwtProperties.class)`, em uma classe `@Configuration`, registra as classes que nomeia, onde estiver. A diferença aparece nos testes: como é varredura, a primeira respeita o filtro das fatias, e as propriedades ficam de fora de um `@WebMvcTest`. No livro, o `SecurityConfig` ativa o `JwtProperties` pela segunda forma, e a configuração da fatia web ativa o `ReservasProperties` (Capítulos 6, 9 e 10).

**`@Value`.** A anotação injeta uma propriedade avulsa em um parâmetro: `@Value("${reservas.fuso-horario}") String fuso`. O critério do livro: `@ConfigurationProperties` para propriedades lidas por mais de uma classe ou que precisem de conversão e validação; `@Value` só para um texto lido em um único lugar (Capítulo 6).

**Ligação flexível (*relaxed binding*).** Variáveis de ambiente são escritas em maiúsculas com sublinhados, e as propriedades, em minúsculas com pontos e hífens. O Spring Boot traduz uma forma na outra. A regra canônica para o nome da variável: trocar os pontos por sublinhados, remover os hífens e usar maiúsculas (`reservas.fuso-horario` vira `RESERVAS_FUSOHORARIO`). A forma com sublinhado no lugar do hífen, `RESERVAS_FUSO_HORARIO`, que o livro usa por legibilidade, também alimenta a propriedade (conferido no Capítulo 6). A regra vale igualmente para as propriedades do próprio Spring Boot (Seção A.6).

***Placeholders* `${VAR:padrão}`.** Dentro do `application.yml`, `${...}` busca o valor em outra fonte:

```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/reservas}
    password: ${DB_SENHA}
reservas:
  jwt:
    segredo: ${RESERVAS_JWT_SEGREDO:}
```

As três linhas mostram os três casos:

- **Com padrão** (`DB_URL`): o texto depois dos dois-pontos é usado quando a variável não existe.
- **Sem padrão e sem variável** (`DB_SENHA`): não há erro de variável ausente. O texto do *placeholder* é usado literalmente, e a falha aparece adiante: no banco, `password authentication failed` (SQL State `28P01`). Senhas nunca recebem padrão (Capítulo 7).
- **Com padrão vazio** (`RESERVAS_JWT_SEGREDO:`): a variável ausente chega como texto vazio. Não é um padrão para o segredo, e sim a forma de levar a ausência até uma restrição que a recuse com mensagem clara (o `@NotBlank` do `JwtProperties`). Sem os dois-pontos, o JJWT receberia o *placeholder* como texto e falharia com `DecodingException: Illegal base64 character: '_'` (Capítulo 10).

**Importar um `.env`.** `spring.config.import: optional:file:.env[.properties]` lê o arquivo da raiz do projeto como fonte de propriedades. `optional:` permite subir sem ele, e `[.properties]` informa o formato `NOME=valor`, que a extensão `.env` não revela. O `.env` fica no `.gitignore`, e um `.env.exemplo` sem segredos é versionado. Uma diferença importante: as chaves do `.env` **não** passam pela ligação flexível, que só vale para variáveis de ambiente de verdade. `RESERVAS_JWT_SEGREDO` no `.env` só alcança `reservas.jwt.segredo` por um *placeholder* no `application.yml`, como o do exemplo acima (verificado no Capítulo 10).

**Ordem de precedência.** Quando a mesma propriedade aparece em mais de uma fonte, vence a de cima:

| Precedência | Fonte | Uso típico |
| :--- | :--- | :--- |
| 1 (maior) | Argumentos de linha de comando (`--reservas.fuso-horario=...`) | Um experimento pontual |
| 2 | Variáveis de ambiente | Contêineres e servidores (Capítulos 15 e 16) |
| 3 | `.env` importado | A máquina de quem desenvolve |
| 4 | `application.yml` | O que é versionado com o código |
| 5 (menor) | `@DefaultValue` | O padrão declarado no código |

Essas são as cinco fontes do Capítulo 6, com a ordem conferida no projeto. O Spring Boot conhece outras, que entram na mesma fila:

- **Propriedades de sistema da JVM** (`java -Dreservas.fuso-horario=... -jar ...`): vencem as variáveis de ambiente e perdem para a linha de comando.
- **`SPRING_APPLICATION_JSON`**: uma variável de ambiente com várias propriedades em um único JSON; vence as propriedades de sistema.
- **Um `application.yml` fora do JAR**, na pasta de onde a aplicação é executada (ou em `./config/`): vence o arquivo empacotado.
- **Arquivos por perfil** (`application-<perfil>.yml`): vencem o `application.yml` comum, quando o perfil está ativo (adiante).
- **Árvores de configuração** (`configtree:`): um arquivo por propriedade, a forma de ler segredos montados no contêiner (Seção A.7).
- **Propriedades declaradas nos testes** (por exemplo, em `@SpringBootTest(properties = ...)`): vencem todas as outras.

**Perfis.** Um arquivo `application-teste.yml` só é lido quando o perfil `teste` está ativo, depois do `application.yml`, e só acrescenta ou sobrepõe as chaves que declara. Nos testes, `@ActiveProfiles("teste")` o ativa. Um `application.yml` colocado na pasta de recursos de teste faz outra coisa: **substitui** o principal inteiro, porque vem antes no *classpath*.

### Configuração automática, e quando ela se retira

A configuração automática é o que faz uma dependência no `pom.xml` virar um componente funcionando: o `spring-boot-starter-web` traz o Tomcat, o Spring MVC e o Jackson já montados, e as propriedades `spring.*` e `server.*` ajustam essa montagem.

Muitas dessas configurações só criam o seu bean se o projeto não declarar outro do mesmo tipo (a condição `@ConditionalOnMissingBean`). A regra é generosa e perigosa. Um `ObjectMapper` próprio, publicado como bean, desliga o do Spring Boot, e com ele as propriedades `spring.jackson.*`, os personalizadores e o tratamento do `ProblemDetail` (medido no projeto do livro: 23 testes falharam). Para **ajustar** um componente do Spring Boot, use os pontos de extensão que ele oferece, como o `Jackson2ObjectMapperBuilderCustomizer` (Seção A.3). Para um objeto diferente, de uso local, crie-o sem publicá-lo como bean.

### Os *starters*: dependências em pacote

Um *starter* é uma dependência sem código próprio: ela traz um conjunto de bibliotecas que funcionam juntas, e a configuração automática as monta. O projeto declara a versão do Spring Boot uma vez, no `spring-boot-starter-parent`, e nenhuma versão nas dependências que ele gerencia; atualizar o Spring Boot atualiza todas de uma vez. Os *starters* do livro, na ordem em que entram:

| *Starter* | O que traz | Capítulo |
| :--- | :--- | :--- |
| `spring-boot-starter-web` | O Spring MVC, o Tomcat embutido e o Jackson | 6 |
| `spring-boot-starter-actuator` | As rotas de gestão, como `/actuator/health`, e o Micrometer | 6 |
| `spring-boot-starter-test` | JUnit 5, AssertJ, Mockito e os utilitários de teste do Spring | 6 |
| `spring-boot-starter-data-jpa` | O Hibernate, o Spring Data JPA e o *pool* de conexões HikariCP | 7 |
| `spring-boot-testcontainers` | A ligação entre o Testcontainers e o Spring (`@ServiceConnection`) | 7 |
| `spring-boot-starter-validation` | A Bean Validation, pelo Hibernate Validator | 9 |
| `spring-boot-starter-security` | O Spring Security | 10 |

Nos Capítulos 4 e 5, antes do Spring, o `pom.xml` declara só o `junit-jupiter` e o `assertj-core`. As demais dependências não são *starters*: o *driver* `postgresql`, o Flyway (`flyway-core` e `flyway-database-postgresql`) e o módulo JUnit do Testcontainers entram no Capítulo 7; o JJWT e o `spring-security-test`, no 10; o Springdoc, no 14; e o `micrometer-registry-prometheus`, no 16. O Spring Boot também gerencia as versões dessas, salvo as do JJWT e do Springdoc, que o `pom.xml` declara em propriedades próprias.

### Beans do tipo `Filter` são registrados duas vezes

O Spring Boot registra no contêiner de *servlets*, por conta própria, todo bean que implementa `jakarta.servlet.Filter`. Um filtro de segurança anotado com `@Component` rodaria, então, duas vezes em cada requisição: uma dentro da cadeia do Spring Security e outra fora dela. Por isso o livro cria o `JwtAuthenticationFilter` com `new`, dentro do `SecurityConfig`, e o entrega à cadeia com `addFilterBefore`. Quando um filtro de segurança precisa ser um bean, a alternativa é declarar um `FilterRegistrationBean` com `setEnabled(false)`, que desliga só o registro no contêiner de *servlets* (Capítulo 10). O caso contrário, um filtro que **deve** rodar fora da cadeia de segurança, em uma posição escolhida, está na Seção A.7.

### Anotações compostas e `@AliasFor`

Quando várias classes repetem o mesmo conjunto de anotações, o conjunto pode ganhar um nome. Uma anotação do projeto, anotada com outras (as **meta-anotações**), vale por todas elas:

```java
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@WebMvcTest
@Import(BordaWebDeTeste.class)
@ActiveProfiles("teste")
public @interface TesteDaBordaWeb {

    @AliasFor(annotation = WebMvcTest.class, attribute = "controllers")
    Class<?>[] value() default {};
}
```

`@interface` declara uma anotação. `@Target(ElementType.TYPE)` a restringe a classes, e `@Retention(RetentionPolicy.RUNTIME)` a mantém visível em tempo de execução; sem `RUNTIME`, ela desapareceria na compilação, e ninguém a leria. O `@AliasFor` repassa o valor de um atributo à meta-anotação: `@TesteDaBordaWeb(ReservaController.class)` equivale a `@WebMvcTest(controllers = ReservaController.class)`. É o Spring, e não o Java, que lê as meta-anotações e os apelidos; a construção só funciona com anotações que o Spring processa. O livro a usa em `@TesteDeIntegracao` e `@TesteDaBordaWeb` (Capítulos 6 e 9) e para agrupar anotações de documentação (Seção A.3).

---

## Seção A.3 — Camada Web e Validação (Spring Web & Validation)

A camada Web traduz: HTTP para objetos na entrada, objetos para HTTP na saída, e exceções para respostas de erro. Quase tudo nela é declarado com anotações, e o trabalho é feito pelo Spring MVC. Para ler essas anotações, ajuda saber por onde uma requisição passa:

```mermaid
flowchart TB
    REQ["Requisição HTTP"] --> FIL["Filtros de servlet<br/>identificador da requisição, cadeia de segurança"]
    FIL --> DS["DispatcherServlet<br/>escolhe o método pela rota"]
    DS --> ARG["Resolvedores de argumentos<br/>o Jackson lê o corpo, a Bean Validation confere"]
    ARG --> CTL["Método do controller"]
    CTL --> SVC["Serviço"]
    CTL --> OUT["O Jackson escreve o retorno como JSON"]
    ARG -. "exceção" .-> ADV["@RestControllerAdvice<br/>GlobalExceptionHandler"]
    SVC -. "exceção" .-> ADV
    FIL -. "exceção fora do MVC" .-> ERR["/error<br/>ErroForaDoMvcController"]
```

As entradas desta seção seguem o desenho, de cima para baixo: rotas, argumentos, respostas, paginação, validação, JSON e erros. As duas últimas tratam dos filtros e da documentação.

### Rotas

`@RequestMapping("/api/v1/reservas")` na classe define o prefixo comum; uma anotação por verbo, em cada método, completa o caminho:

| Anotação no método | Rota atendida |
| :--- | :--- |
| `@PostMapping` | `POST /api/v1/reservas` |
| `@GetMapping("/{id}")` | `GET /api/v1/reservas/42` |
| `@PutMapping("/{id}")` | `PUT /api/v1/reservas/42` |
| `@PatchMapping("/{id}/cancelamento")` | `PATCH /api/v1/reservas/42/cancelamento` |

O trecho entre chaves é uma variável de caminho, entregue ao método pelo `@PathVariable` da próxima entrada. A API do livro não usa `@DeleteMapping`: o cancelamento de uma reserva e a desativação de uma sala são mudanças de estado, feitas com `PATCH` (Capítulo 9).

### De onde vem cada argumento

Os parâmetros de um método de *controller* dizem, por anotação, de que parte da requisição saem:

```java
ReservaResponse reagendar(@PathVariable Long id,
        @Valid @RequestBody AtualizarReservaRequest pedido,
        @AuthenticationPrincipal UserDetailsImpl usuario) {
```

| Anotação | Origem do valor |
| :--- | :--- |
| `@PathVariable` | Um trecho do caminho: o `{id}` de `/reservas/{id}` |
| `@RequestParam` | Um parâmetro da *query string*: `?capacidadeMinima=8`; com `required = false`, opcional |
| `@RequestBody` | O corpo JSON, desserializado pelo Jackson no tipo do parâmetro |
| `@AuthenticationPrincipal` | O usuário autenticado, que o filtro pôs no contexto de segurança |
| `@RequestHeader` | Um cabeçalho, pelo nome: `@RequestHeader("X-Usuario-Id") Long usuarioId`; obrigatório por padrão, e sem ele a resposta é `400`. No livro, só no Capítulo 9, como identificação provisória antes da autenticação |

**Datas na *query string*.** O Spring precisa saber em que formato o texto vem. `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)` em um `OffsetDateTime` pede o ISO-8601 completo, com *offset* obrigatório: `2026-12-07T10:00:00-03:00` é convertido, e `2026-12-07T10:00:00` não, porque não diz a que instante se refere. Em uma URL, o sinal `+` de um *offset* positivo precisa ser escrito como `%2B`, ou é lido como espaço. Para uma data civil, `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` em um `LocalDate` aceita `?data=2026-12-07` e responde `400` a `07/12/2026` (Capítulo 12).

**`@AuthenticationPrincipal`.** O parâmetro já chega com o tipo do livro, e `usuario.solicitante()` produz o `Solicitante` que os serviços recebem, sem consulta extra ao banco. Como não vem da requisição, ele não aparece no contrato OpenAPI (conferido no Capítulo 10). É usado em `GET /auth/me`, nas verificações de propriedade da RN08 e na proibição de autodesativação da RN15 (Seção A.5).

### Respostas

Um método que devolve um objeto responde `200` com o objeto em JSON. Para os outros casos:

- **`@ResponseStatus(HttpStatus.NO_CONTENT)`** em um método `void` responde `204`, sem corpo; com `HttpStatus.CREATED`, `201`. A forma equivalente em código é `ResponseEntity.noContent().build()`.
- **`ResponseEntity<T>`** dá controle sobre o status e os cabeçalhos. `ResponseEntity.created(uri).body(criada)` responde `201` com o cabeçalho `Location`.

O `Location` do livro é absoluto, montado a partir da própria requisição:

```java
URI endereco = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(criada.id()).toUri();
return ResponseEntity.created(endereco).body(criada);
```

`fromCurrentRequest()` parte do esquema, do *host* e do caminho com que a requisição chegou. Atrás de um *proxy*, esses valores são os que o *proxy* usou para falar com a aplicação, e não os que o cliente usou; a correção depende de `server.forward-headers-strategy` (Seção A.6; Capítulos 9 e 15).

### Paginação

Um método que recebe um `Pageable` ganha três parâmetros de consulta, que o Spring Data lê e empacota: `page` (a partir de 0), `size` e `sort` (`campo,direção`).

```java
@GetMapping("/minhas")
PaginaResponse<ReservaResponse> minhas(
        @ParameterObject @OrdenavelPor({"inicio", "fim"})
        @SortDefault(sort = "inicio", direction = Sort.Direction.DESC)
        Pageable pagina,
        @AuthenticationPrincipal UserDetailsImpl usuario) {
```

- **`@SortDefault`** define a ordem quando o cliente não pede nenhuma. A forma curta é `@SortDefault("nome")`.
- **`@ParameterObject`** é do Springdoc: faz `page`, `size` e `sort` aparecerem no Swagger UI. Sem ele, o documento mostra um parâmetro obrigatório chamado `pagina`, do tipo `Pageable`.
- **Por que não `@PageableDefault`.** A anotação tem `size = 10` como padrão próprio, que vence a configuração global mesmo quando só `sort` é preenchido (verificado no Capítulo 11: `"tamanho":10`). `@SortDefault` só define a ordenação e deixa o tamanho com o `application.yml`.
- **Os limites globais** são as propriedades `spring.data.web.pageable.default-page-size` (20, no livro) e `max-page-size` (100). O resolvedor do Spring Data é tolerante: reduz um `size` acima do máximo, troca um `page` negativo por 0 e usa o padrão quando `size` é inválido, sem erro (Capítulo 11).
- **A contagem pode ser dispensada.** O repositório que devolve `Page<T>` executa uma consulta de contagem para preencher os totais; o Spring Data a dispensa quando a primeira página vem com menos itens que o tamanho pedido, e a executa da segunda página em diante.

**A lista de ordenação.** O `sort` é texto do cliente que vira `ORDER BY`, e o Spring Data não o confere. Um atributo inexistente (`sort=senhaHash`, em uma rota de salas) vira `PropertyReferenceException` e `500`; `sort=nome,xyz` é lido como dois atributos, porque `xyz` não é direção. O livro só aceita os campos de uma lista, responde `400` aos demais e acrescenta o `id` como desempate, **na direção do primeiro critério**, para que a ordem das páginas seja estável:

```java
Sort.Direction direcao = pedido.getSort().iterator().next().getDirection();
return PageRequest.of(pedido.getPageNumber(), pedido.getPageSize(),
        pedido.getSort().and(Sort.by(direcao, "id")));
```

No SQL, o resultado é `order by s1_0.capacidade desc,s1_0.id desc`. No livro, essa conferência mora em um resolvedor de argumentos, descrito a seguir (Capítulo 11).

**`HandlerMethodArgumentResolver` e a anotação `@OrdenavelPor`.** O Spring MVC monta cada argumento de um método de *controller* com uma lista de **resolvedores**: o **primeiro** que aceita o parâmetro (`supportsParameter`) o resolve (`resolveArgument`). O `@RequestBody`, o `@PathVariable` e o `Pageable` têm, cada um, o seu. Um resolvedor próprio entra pela interface `WebMvcConfigurer`:

```java
@Configuration
@Order(Ordered.HIGHEST_PRECEDENCE)
class OrdenacaoConfig implements WebMvcConfigurer {

    @Override
    public void addArgumentResolvers(
            List<HandlerMethodArgumentResolver> resolvedores) {
        resolvedores.add(new HandlerMethodArgumentResolver() {
            // supportsParameter: o parâmetro tem @OrdenavelPor?
            // resolveArgument: delega ao resolvedor do Spring Data,
            //                  confere a lista e acrescenta o desempate
        });
    }
}
```

Como o resolvedor do livro serve ao mesmo tipo que o do Spring Data, a configuração recebe `@Order(Ordered.HIGHEST_PRECEDENCE)`, para vir antes. Ele não refaz o trabalho: delega a montagem ao `PageableHandlerMethodArgumentResolver` (os limites e o `@SortDefault` continuam valendo, porque o delegado recebe o mesmo parâmetro) e só confere a lista. A lista vem de uma anotação própria, declarada com `@Target(ElementType.PARAMETER)` e `@Retention(RetentionPolicy.RUNTIME)` e lida com `parametro.getParameterAnnotation(OrdenavelPor.class)` (Capítulo 11; a declaração de anotações está na Seção A.2).

### Bean Validation

Um DTO que chega da rede pode ter qualquer coisa. A Bean Validation declara, no próprio `record`, o que cada campo precisa ter para a requisição seguir adiante, e o `@Valid` diante do `@RequestBody` manda conferir:

| Anotação | Exige |
| :--- | :--- |
| `@NotNull` | Valor presente |
| `@NotBlank` | Texto presente e com algum caractere que não seja espaço |
| `@Size(min, max)` | Tamanho do texto dentro dos limites |
| `@Positive` | Número maior que zero |
| `@Email` | Texto com forma de e-mail |

A violação produz uma `MethodArgumentNotValidException`, que o livro responde com `400 requisicao-invalida` e a lista `erros`. Pontos de atenção:

- **O livro não usa `@Future`.** A anotação consulta o relógio do sistema, e não o `Clock` injetado. "Não pode ser no passado" (RN03) é regra de negócio, vive em `ValidacaoDataFuturaStrategy` e responde `422` (Capítulos 4 e 9).
- **`@NotNull` com tipos *wrapper*.** Os DTOs de entrada usam `Integer` e `Boolean`, e não `int` e `boolean`. Um campo ausente em um primitivo vira, em silêncio, `0` ou `false`; em um *wrapper*, fica `null` e produz um `400` com mensagem clara. As respostas, que nunca têm campos ausentes, usam primitivos (Capítulo 9).
- **`@Size` conta unidades UTF-16.** A anotação mede `String.length()` (Seção A.1), e um *emoji* conta 2, enquanto o `VARCHAR(n)` do PostgreSQL conta caracteres. A diferença joga a favor da segurança: a borda nunca fica mais permissiva que a coluna (Capítulo 9).
- **Parâmetros validados sem `@Validated`.** Desde o Spring Framework 6.1, uma restrição em um `@RequestParam` ou `@PathVariable` (`@Positive Integer capacidadeMinima`) é validada pelo próprio Spring MVC e produz `HandlerMethodValidationException`. Com `@Validated` na classe, a validação passaria a ser feita por um *proxy*, com outra exceção (`ConstraintViolationException`), que o tratador padrão não conhece (Capítulo 11).

**Mensagens em português.** O arquivo `ValidationMessages.properties`, na raiz de `src/main/resources`, define o texto de cada restrição pela chave `jakarta.validation.constraints.<Anotação>.message`:

```properties
jakarta.validation.constraints.NotBlank.message=não pode ficar em branco
jakarta.validation.constraints.Positive.message=deve ser maior que 0
```

Ele substitui as traduções que o Hibernate Validator já traz (o seu `ValidationMessages_pt`), que diferem do contrato do livro: "não deve estar em branco", "tamanho deve ser entre 0 e 200". A mensagem do `@Size` usa uma **expressão**: `${min == 0 ? 'deve ter no máximo ' += max : ...}`. Dentro de `${...}`, a *Expression Language* do Jakarta avalia uma expressão sobre os atributos da anotação: `? :` é o operador condicional e `+=` concatena textos. Sem o cifrão, `{max}` é só uma substituição simples. Assim, uma mensagem serve aos dois usos de `@Size`, com e sem mínimo (Capítulo 9).

**Localidade fixa.** Por padrão, o cabeçalho `Accept-Language` da requisição escolhe o idioma das mensagens, e um cliente com `en` as receberia em inglês. `spring.web.locale=pt_BR` com `spring.web.locale-resolver=fixed` fixa o português (Capítulo 9).

**Uma restrição própria: `@MaximoBytes`.** Quando nenhuma anotação padrão serve, declara-se uma. São duas peças, a anotação e o validador, que no livro mora dentro dela:

```java
@Target({FIELD, PARAMETER, RECORD_COMPONENT})
@Retention(RUNTIME)
@Constraint(validatedBy = MaximoBytes.Validador.class)
public @interface MaximoBytes {

    int value();
    String message() default "{com.livro.reservas.MaximoBytes.message}";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<MaximoBytes, String> {
        private int maximo;

        @Override
        public void initialize(MaximoBytes anotacao) {
            maximo = anotacao.value();
        }

        @Override
        public boolean isValid(String texto, ConstraintValidatorContext c) {
            return texto == null
                || texto.getBytes(StandardCharsets.UTF_8).length <= maximo;
        }
    }
}
```

`@Constraint` liga a anotação ao validador. O `RECORD_COMPONENT` no `@Target` permite usá-la nos componentes de um `record` (as constantes aparecem sem prefixo por importação estática). Os atributos `message`, `groups` e `payload` são exigidos pela especificação, mesmo sem uso; `value` é o próprio da restrição. No validador, `initialize` lê os atributos e `isValid` decide; ele devolve `true` para `null`, porque a obrigatoriedade é assunto do `@NotBlank`. A mensagem padrão é uma chave entre chaves, resolvida no `ValidationMessages.properties`, onde `{value}` é substituído pelo atributo. O erro chega à lista `erros` como o de qualquer anotação padrão (Capítulo 10).

### JSON com o Jackson

O Jackson converte JSON em objetos (desserialização) e objetos em JSON (serialização). Ele já sabe ler e escrever os tipos de `java.time`: um `OffsetDateTime` trafega como texto ISO-8601, e um valor sem *offset* não pode ser convertido, o que gera `400`.

Um detalhe da leitura: `"2026-12-07T14:00:00+01:00"` é entregue ao código como `2026-12-07T13:00Z`. O Jackson **normaliza para UTC**, e o *offset* original se perde. O livro mantém esse padrão, porque o serviço converte tudo para `Instant` antes de qualquer regra; desligar `ADJUST_DATES_TO_CONTEXT_TIME_ZONE` preservaria o *offset* recebido (Capítulo 9).

**Entrada estrita.** Por padrão, o Jackson é tolerante com a entrada, e cada tolerância é um contrato que a API passaria a ter sem querer. Três propriedades o tornam estrito:

| Propriedade (`spring.jackson.`) | Efeito |
| :--- | :--- |
| `deserialization.fail-on-unknown-properties: true` | Um campo desconhecido gera erro, em vez de ser ignorado |
| `deserialization.accept-float-as-int: false` | `8.9` e `8.0` em um campo inteiro são recusados; antes, eram truncados para `8` |
| `mapper.allow-coercion-of-scalars: false` | `"12"` e `"true"` deixam de virar `12` e `true` |

Duas brechas ficam fora do alcance das propriedades e são fechadas em código, no `JacksonConfig` (Capítulo 9):

```java
@Bean
Jackson2ObjectMapperBuilderCustomizer entradaEstrita() {
    return builder -> builder
            .deserializerByType(OffsetDateTime.class,
                    new InstanteSomenteTexto())
            .postConfigurer(mapper -> mapper
                    .coercionConfigFor(LogicalType.Textual)
                    .setCoercion(CoercionInputShape.Integer, Fail)
                    .setCoercion(CoercionInputShape.Float, Fail)
                    .setCoercion(CoercionInputShape.Boolean, Fail));
}
```

- **`Jackson2ObjectMapperBuilderCustomizer`** é o ponto de extensão: um bean que ajusta o construtor do `ObjectMapper` do Spring Boot **sem substituí-lo**, preservando as propriedades `spring.jackson.*` e os módulos já registrados, como o de `java.time` (o risco de substituir está na Seção A.2).
- **`CoercionConfig` para campos de texto.** A configuração recusa número e booleano onde se espera texto: `"titulo": 42` falha com `Cannot coerce Integer value (42) to java.lang.String value`, em vez de virar `"42"`.
- **Um desserializador próprio.** `InstanteSomenteTexto` estende `StdDeserializer<OffsetDateTime>`. Se o valor não é texto (`p.hasToken(JsonToken.VALUE_STRING)` falso), ele chama `ctx.handleUnexpectedToken(...)`, que lança o erro; se é, delega ao leitor padrão, `InstantDeserializer.OFFSET_DATE_TIME`. Com isso, `"inicio": 1796648400` é recusado; o padrão o aceitaria como segundos desde 1970, sem *offset*.

### Tratamento centralizado de exceções

Se cada *controller* capturasse exceções, o formato de erro do Capítulo 9 dependeria da disciplina de cada método. O Spring MVC permite tratar todas em um lugar: uma classe `@RestControllerAdvice`, com um método `@ExceptionHandler` por tipo de exceção, cujo retorno vira a resposta.

```java
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ExcecaoDominio.class)
    ResponseEntity<ProblemDetail> dominio(ExcecaoDominio e) {
        // escolhe o status e o título pelo Problema (os switch da Seção A.1)
    }
}
```

**`ProblemDetail`** é a classe do Spring para o formato da RFC 9457. `ProblemDetail.forStatusAndDetail(status, detalhe)` cria o objeto; `setType` e `setTitle` preenchem os campos padrão; `setProperty("regra", "RN07")` acrescenta um campo de extensão. Quando o retorno é um `ProblemDetail`, a resposta sai como `application/problem+json`.

**`ResponseEntityExceptionHandler`** é uma classe-base que já sabe responder, como `ProblemDetail`, às exceções que o próprio Spring MVC lança. Estendê-la mantém esses erros no formato do contrato e permite sobrescrever só os que precisam de um corpo melhor:

| Exceção do Spring MVC | Quando ocorre | Resposta no livro |
| :--- | :--- | :--- |
| `MethodArgumentNotValidException` | Bean Validation no corpo | `400` com a lista `erros` |
| `HandlerMethodValidationException` | Bean Validation em parâmetros | `400` com a lista `erros` |
| `HttpMessageNotReadableException` | JSON ilegível, campo desconhecido, instante sem *offset* | `400` |
| `TypeMismatchException` | Parâmetro com formato errado | `400` |
| `MissingServletRequestParameterException` | Parâmetro obrigatório ausente | `400` |
| `NoResourceFoundException` | Rota inexistente | `404`, `type: about:blank` |
| `HttpRequestMethodNotSupportedException` | Verbo que a rota não aceita | `405` com o cabeçalho `Allow` |
| `HttpMediaTypeNotAcceptableException` | `Accept` que a rota não atende | `406` |
| `HttpMediaTypeNotSupportedException` | `Content-Type` que a rota não lê | `415` |

Os métodos que o livro sobrescreve, e o que cada exceção oferece para montar a mensagem:

- `handleMethodArgumentNotValid`: `e.getBindingResult().getFieldErrors()`, com `getField()` e `getDefaultMessage()`, ordenados por campo (Capítulo 9).
- `handleTypeMismatch`: `getPropertyName()` e `getRequiredType()`, para escolher a mensagem de formato (Capítulos 11 e 12).
- `handleMissingServletRequestParameter`: `getParameterName()` (Capítulo 12).
- `handleHandlerMethodValidationException`: `getParameterValidationResults()`; em cada resultado, `getMethodParameter().getParameterName()` e `getResolvableErrors()` (Capítulo 11).
- `handleHttpMessageNotReadable`: a causa da exceção (adiante; Capítulo 9).
- `createResponseEntity`: o ponto por onde passam **todas** as respostas que a classe-base monta. O Capítulo 16 o sobrescreve para acrescentar o identificador da requisição a todo `ProblemDetail` (Seção A.7).

**As causas do Jackson.** Em uma `HttpMessageNotReadableException`, `getCause()` diz o que deu errado na leitura do corpo. As causas formam uma hierarquia, do caso particular para o geral:

| Causa | Significado | O que oferece |
| :--- | :--- | :--- |
| `UnrecognizedPropertyException` | Campo desconhecido | `getPropertyName()` |
| `MismatchedInputException` | Valor incompatível com o tipo | `getPath()` (o campo) e `getTargetType()` (o tipo esperado) |
| `JsonProcessingException` | JSON malformado | |
| (sem causa do Jackson) | Corpo ausente | |

Como cada linha é um caso particular da seguinte, os testes com `instanceof` vão do mais específico para o mais geral; na ordem inversa, o primeiro teste capturaria tudo (Capítulo 9).

**Qual `@ExceptionHandler` atende.** Quando mais de um método serve a uma exceção, o Spring escolhe o que declara o tipo **mais próximo** dela na hierarquia de classes, independentemente da ordem dos métodos na classe. Uma `InternalAuthenticationServiceException` cai no método de `AuthenticationServiceException` (um passo acima), e não no de `AuthenticationException` (dois passos). O método de `Exception` só atende quando nenhum outro serve (Seção A.5).

**`ErrorResponseException`.** É uma exceção do Spring que já carrega um `ProblemDetail` pronto: `new ErrorResponseException(HttpStatus.BAD_REQUEST, problema, null)`. A classe-base a responde sem método novo e preenche o `instance`. O livro a usa para recusar o `sort` fora da lista (Capítulo 11).

**Erros de protocolo sem código próprio.** `spring.mvc.problemdetails.enabled=true` registra um tratador do Spring Boot (o `ProblemDetailsExceptionHandler`, uma subclasse de `ResponseEntityExceptionHandler`) que já responde as exceções do Spring MVC como `application/problem+json`. O `detail` de cada uma pode ser escrito no arquivo `messages.properties`, pela chave `problemDetail.<nome completo da classe>`, com argumentos posicionais:

```properties
problemDetail.org.springframework.web.\
    HttpRequestMethodNotSupportedException = \
        O método {0} não é suportado nesta rota.
```

A barra invertida continua a linha, inclusive no meio da chave. Sem o arquivo, o `404` de rota diz `No static resource ...`, em inglês. O tratador do Spring Boot só é registrado enquanto o projeto não declara o seu. No livro, quem responde é o `GlobalExceptionHandler`, e as chaves do `messages.properties` continuam valendo: o `405` sai com `Allow: GET` e o `detail` em português (Capítulo 9).

**O `/error` e as falhas fora do MVC.** Uma exceção que escapa de um **filtro** nunca chega ao `@RestControllerAdvice`, porque o Spring MVC ainda não entrou em cena. O contêiner de *servlets* a registra e encaminha a requisição para `/error`, deixando três atributos na requisição: `RequestDispatcher.ERROR_STATUS_CODE` (o status), `ERROR_EXCEPTION` (a exceção) e `ERROR_REQUEST_URI` (o caminho original). Um `@RestController` que implementa a interface `ErrorController` e mapeia `/error` assume essa resposta, e o Spring Boot deixa de registrar o seu `BasicErrorController`, que só existe quando não há outro. No livro, é o `ErroForaDoMvcController`, anotado com `@Hidden` para ficar fora do documento OpenAPI. O Tomcat registra a exceção no *log* **antes** de fazer esse encaminhamento, detalhe que explica uma medição do Capítulo 16.

### Filtros de *servlet* e `OncePerRequestFilter`

Um **filtro** intercepta a requisição antes do `DispatcherServlet` e decide se ela segue, chamando `cadeia.doFilter(requisicao, resposta)`, ou se termina ali. O que vem depois dessa chamada, no mesmo método, roda na volta, com a resposta já pronta. É o lugar do que vale para todas as rotas e não pertence a nenhum *controller*, como a leitura do *token* e o identificador de requisição.

A classe-base `OncePerRequestFilter`, do Spring, garante uma execução por requisição e pede um único método, `doFilterInternal`. Por padrão, ela **não** roda no encaminhamento de erro (`shouldNotFilterErrorDispatch()` devolve `true`). A consequência: quando uma exceção escapa e o contêiner encaminha a requisição para `/error`, o filtro de autenticação do livro não roda de novo, e o `/error` enxerga um anônimo. É a origem da armadilha que obriga a liberar o `/error` nas regras de URL (Capítulo 10; Seção A.5). O Capítulo 16 sobrescreve o método em outro filtro, para que ele rode também no erro (Seção A.7).

### Regras de URL por método HTTP

Nas regras da cadeia de segurança (Seção A.5), o verbo pode fazer parte do critério:

```java
.requestMatchers(GET, "/api/v1/reservas").hasRole("ADMIN")
```

A regra reserva ao administrador a listagem de todas as reservas e deixa o `POST` do mesmo caminho, a criação, para qualquer usuário autenticado (Capítulo 13). Nos caminhos, `*` casa com **um único** segmento, e `**` com quantos houver: `/api/v1/usuarios/**` cobre também `/api/v1/usuarios/6/status`.

### Documentação com Springdoc (OpenAPI 3)

O Springdoc lê os *controllers*, os DTOs e as anotações de validação e gera o documento OpenAPI do Capítulo 14, servido em `/v3/api-docs`; o Swagger UI, em `/swagger-ui.html`, o mostra em uma página em que cada rota pode ser chamada. O que o código não diz sozinho é acrescentado com anotações do pacote `io.swagger.v3.oas.annotations`:

| Anotação | Uso |
| :--- | :--- |
| `@Operation` | Resumo e descrição de uma rota |
| `@ApiResponse` | Uma resposta possível; é repetível, uma anotação por status |
| `@Content` e `@Schema` | O corpo de uma resposta e o seu esquema; em campos de DTO, `@Schema(nullable = true)` e `requiredMode` |
| `@Tag` | Agrupa as rotas na página |
| `@Hidden` | Tira um *controller* ou uma operação do documento |
| `@SecurityScheme`, `@SecurityRequirement` | Declaram e aplicam um esquema de segurança por anotação; o livro faz o mesmo em código, no bean a seguir |
| `@SecurityRequirements` | Vazia, marca uma operação como pública |

**O bean `OpenAPI`**, declarado no `OpenApiConfig`, fornece o que o código não diz sozinho: os dados gerais e o esquema de segurança.

```java
@Bean
OpenAPI documento() {
    return new OpenAPI()
            .info(new Info().title("Sistema de Reserva de Salas")
                    .version("1.0.0"))
            .components(new Components().addSecuritySchemes("bearerAuth",
                    new SecurityScheme().type(SecurityScheme.Type.HTTP)
                            .scheme("bearer").bearerFormat("JWT")))
            .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
}
```

`addSecuritySchemes` declara o esquema (HTTP *bearer*, com JWT), e `addSecurityItem` o aplica a todas as operações. As públicas (`registrar` e `login`) levam `@SecurityRequirements` vazio e saem no documento com `security: []`. No Swagger UI, o botão "Authorize" recebe o *token* e o envia nas chamadas seguintes (Capítulos 10 e 14). O Springdoc 2.8 gera o documento na versão **3.1.0** da especificação (`springdoc.api-docs.version=openapi_3_0` voltaria à 3.0) e avisa, na partida, que `/v3/api-docs` e o Swagger UI estão ligados por padrão; a decisão de expô-los ou não é tratada no Capítulo 16.

**Respostas comuns em um só lugar.** Um bean `OpenApiCustomizer` recebe o documento já gerado e pode alterá-lo. O livro o usa para registrar uma única vez as respostas que quase toda rota tem (`400`, `401`, `500`), em vez de repeti-las em cada método: ele percorre `api.getPaths()` e `readOperations()` e acrescenta cada resposta com `putIfAbsent`. O mesmo bean ajusta os esquemas: `setAdditionalProperties(false)` nos pedidos, para que o documento também recuse campos desconhecidos, e `setRequired(...)` nas respostas. Para agrupar as anotações de uma família de rotas, valem as anotações compostas da Seção A.2 (Capítulo 14).

**Comportamentos verificados no projeto do livro**, que poupam tempo de quem for estender o documento:

- Sem `springdoc.default-produces-media-type: application/json`, toda resposta sai com o tipo `*/*`.
- Declarar qualquer `@ApiResponse` desliga o `200` que o Springdoc inferiria do tipo de retorno; por isso o livro sempre declara também o sucesso.
- Um erro declarado sem conteúdo herda o esquema do sucesso; o personalizador corrige isso ao atribuir o esquema do problema a toda resposta `4xx` e `5xx`.
- No personalizador, `operation.getSecurity()` é `null` nas operações que herdam o requisito global e uma lista vazia nas públicas.
- `@Positive` em um campo de `record` de pedido **não** vira restrição no esquema; em um parâmetro, vira `exclusiveMinimum: 0`. `@Size(max)` gera também `minLength: 0`.
- Dois métodos com o mesmo nome em *controllers* diferentes recebem `operationId` com sufixo (`alterarStatus_1`).
- Sem `@Hidden`, o `/error` sairia no documento como sete operações, uma por verbo (Capítulo 14).

---

## Seção A.4 — Persistência e Transações (Spring Data JPA & Flyway)

O Capítulo 7 decidiu o esquema do banco e o papel de cada ferramenta: o **Flyway** cria e altera as tabelas, a **JPA** (implementada pelo Hibernate) converte linhas em objetos e objetos em linhas, e o **Spring Data** escreve os repositórios. Esta seção cobre a sintaxe das três, as travas e, no centro, o `@Transactional`, de que dependem as garantias dos Capítulos 8 e 13.

### Mapeamento objeto-relacional

Uma **entidade** é uma classe cujos objetos correspondem a linhas de uma tabela. As anotações dizem qual tabela, qual chave e como cada atributo vira coluna:

```java
@Entity
@Table(name = "reservas")
@EntityListeners(AuditingEntityListener.class)
public class Reserva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sala_id", updatable = false)
    private Sala sala;

    private String titulo;
    private int numeroParticipantes;
    private Instant inicio;

    @Enumerated(EnumType.STRING)
    private StatusReserva status;

    @CreatedDate
    private Instant criadoEm;

    protected Reserva() {
    }
}
```

| Anotação | O que declara |
| :--- | :--- |
| `@Entity`, `@Table(name = ...)` | A classe é uma entidade; a tabela correspondente |
| `@Id` | O atributo da chave primária |
| `@GeneratedValue(strategy = GenerationType.IDENTITY)` | O banco gera o valor, pela coluna `BIGSERIAL`; o `id` só existe depois do `INSERT` |
| `@ManyToOne(fetch = FetchType.LAZY)` | Muitas reservas para uma sala; a sala só é lida do banco quando for usada |
| `@JoinColumn(name = ..., updatable = false)` | A coluna da chave estrangeira; com `updatable = false`, ela nunca entra em um `UPDATE` (uma reserva não muda de sala) |
| `@Enumerated(EnumType.STRING)` | O `enum` é gravado pelo nome (`CONFIRMADA`) |

Decisões e convenções por trás da listagem:

- **`LAZY` declarado.** O padrão da JPA para `@ManyToOne` é `EAGER`, que traz a sala em toda leitura de uma reserva, inclusive nas que não a usam. O livro declara `LAZY` nas três associações de `Reserva` e pede a junção só onde a resposta precisa dela (Capítulo 13; adiante, "O problema N+1").
- **Nunca `EnumType.ORDINAL`.** A posição da constante (0, 1, 2) mudaria de significado no dia em que alguém inserisse uma constante no meio do `enum`, e os dados antigos passariam a dizer outra coisa, sem nenhum erro.
- **`Instant` para `TIMESTAMPTZ`.** O Hibernate mapeia um no outro diretamente; a coluna guarda o instante, e o fuso só existe na apresentação (Seção A.1).
- **Nomes de coluna.** A estratégia de nomes do Spring Boot converte *camelCase* em *snake_case*: `numeroParticipantes` é a coluna `numero_participantes`, sem `@Column`.
- **Sem `nullable`, `length` ou `unique` nas anotações.** Essas opções servem à geração do esquema pelo Hibernate, que o livro não usa: o esquema vem das migrations, e repeti-lo nas entidades criaria duas fontes para a mesma verdade (Capítulo 7).
- **O construtor sem argumentos `protected`.** A JPA o exige para materializar as linhas lidas. Com `protected`, o Hibernate consegue usá-lo, e o código de negócio não consegue criar uma entidade vazia.
- **Sem *setters*.** As entidades mudam por métodos de intenção (`reagendar`, `cancelar`, `desativar`), para que toda alteração tenha nome (Capítulos 4 e 13).

**Auditoria.** As colunas `criado_em` e `atualizado_em` são preenchidas pelo Spring Data: `@EntityListeners(AuditingEntityListener.class)` na entidade, `@CreatedDate` e `@LastModifiedDate` nos atributos e, uma vez no projeto, `@EnableJpaAuditing`. Para que o "agora" venha do `Clock` injetado, a anotação aponta para um bean `DateTimeProvider`:

```java
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "relogioDaAuditoria")
class AuditoriaConfig {

    @Bean
    DateTimeProvider relogioDaAuditoria(Clock clock) {
        return () -> Optional.of(Instant.now(clock));
    }
}
```

O `@EnableJpaAuditing` mora em uma classe de configuração própria, e nunca na classe principal: os testes de fatia carregam a classe principal sem a JPA, e a anotação ali os faria falhar (Capítulos 7 e 9).

### Repositórios do Spring Data

Um repositório do livro é uma **interface**. O Spring Data gera a implementação na partida e a registra como bean:

```java
interface SalaRepository extends JpaRepository<Sala, Long> {

    List<Sala> findByAtivaTrueOrderByNomeAsc();

    boolean existsByNomeAndIdNot(String nome, Long id);
}
```

`JpaRepository<Sala, Long>` (entidade e tipo da chave) já traz `save`, `findById`, `findAll`, `existsById` e outros. As consultas próprias se escrevem de duas formas.

**Consultas derivadas.** O Spring Data lê o **nome** do método e monta a consulta. O livro usa estas palavras:

| Trecho do nome | Significado |
| :--- | :--- |
| `findBy...`, `existsBy...` | Buscar; perguntar se existe (retorno `boolean`) |
| `And` | Junta duas condições |
| `AtivaTrue` | `ativa = true` |
| `CapacidadeGreaterThanEqual` | `capacidade >= ?` |
| `IdNot` | `id <> ?` |
| `OrderByNomeAsc` | Ordena por `nome`, crescente |

Assim, `findByAtivaTrueAndCapacidadeGreaterThanEqual(int capacidadeMinima, Pageable pagina)` é "as salas ativas com capacidade a partir do mínimo, paginadas" (Capítulo 11). Nos SQLs gerados, o `existsBy...` busca uma só linha (`select s1_0.id ... fetch first ? rows only`), e o `existsById` herdado conta (`select count(*) ...`).

**JPQL em `@Query`.** Quando o nome ficaria ilegível, a consulta é escrita em JPQL, a linguagem da JPA, que fala de entidades e atributos, e não de tabelas e colunas:

```java
@Query("""
        select count(r) > 0 from Reserva r
         where r.sala.id = :salaId
           and r.status =
               com.livro.reservas.reserva.StatusReserva.CONFIRMADA
           and r.inicio < :fim and r.fim > :inicio
           and (:idReservaEmEdicao is null
                or r.id <> :idReservaEmEdicao)""")
boolean existeConflito(Long salaId, Instant inicio, Instant fim,
                       Long idReservaEmEdicao);
```

Como ler a consulta (Capítulos 7 e 13):

- **Parâmetros nomeados.** `:salaId` é associado ao argumento de mesmo nome, sem a anotação `@Param`, porque o Spring Boot compila o projeto com a opção `-parameters`, que preserva os nomes.
- **Constante de `enum`** pelo nome completo da classe; ela vira um literal no SQL.
- **`select count(r) > 0`** devolve um `boolean`.
- **O filtro opcional** `(:id is null or r.id <> :id)` só se aplica quando o argumento não é nulo: na criação, não há reserva a excluir da comparação; no reagendamento, há.
- Outras construções das consultas do livro: `coalesce(max(r.numeroParticipantes), 0)`, que devolve 0 quando não há linhas, e a subconsulta `exists (select 1 from Reserva r where r.sala = s ...)`.

A busca por e-mail usa `lower(u.email) = lower(:email)` em `@Query`, e não o sufixo `IgnoreCase` de uma consulta derivada, para que o texto gerado seja o que o índice funcional sobre `LOWER(email)` atende.

**Paginação.** Um método que recebe `Pageable` e devolve `Page<T>` executa a consulta da página e uma contagem (Seção A.3).

**O problema N+1 e os seus remédios.** Uma associação `LAZY` só é lida quando usada. Listar 20 reservas e pedir o nome da sala de cada uma dispara 1 consulta para a lista e até 20 para as salas. Os remédios (Capítulo 13):

- **`join fetch`** na JPQL: traz a associação na mesma consulta.
- **`@EntityGraph(attributePaths = "sala")`** sobre o método do repositório: o mesmo efeito, por anotação; o SQL ganha `left join salas`.
- **Projeções:** a consulta devolve só as colunas necessárias, sem entidades.

Para aplicar o `@EntityGraph` a um método **herdado** de uma interface do Spring Data, o repositório o redeclara com `@Override`, só para anotá-lo (Capítulo 13):

```java
@Override
@EntityGraph(attributePaths = "sala")
Page<Reserva> findAll(Specification<Reserva> filtros, Pageable pagina);
```

**Referências e *proxies*.** Três comportamentos do Hibernate que as rotas de reserva exploram (Capítulos 10 e 13):

- **`getReferenceById(id)`** (equivalente ao `EntityManager.getReference` da JPA) devolve um *proxy* da entidade **sem executar `SELECT`**. É suficiente para preencher uma associação, como o dono de uma reserva nova, em `UsuarioService.referencia`. Se o `id` não existir, o erro só aparece no primeiro acesso a um atributo (`EntityNotFoundException`) ou na gravação, por violação de chave estrangeira.
- **`getId()` de um *proxy* `LAZY` não consulta o banco.** O identificador já está no *proxy*, porque veio da chave estrangeira da linha lida. `reserva.getUsuario().getId()` (a verificação da RN08) não causa consulta; `reserva.getSala().getNome()` causa.
- **Consulta derivada por caminho de associação.** `findByUsuarioId` é lido como a navegação `usuario.id`, e o Hibernate 6.6 gerou `left join usuarios ... where u1_0.id = ?`: uma junção inútil, porque `usuario_id` está na própria tabela. A `@Query("select r from Reserva r where r.usuario.id = :usuarioId")`, escrita à mão, usa a coluna diretamente.

**`Specification`: filtros opcionais.** Uma listagem com três filtros opcionais pediria oito consultas, uma por combinação. Uma `Specification<T>` embrulha **uma** condição em um objeto que se combina com outros:

```java
static Specification<Reserva> comStatus(StatusReserva status) {
    return (r, consulta, cb) -> status == null ? null
            : cb.equal(r.get("status"), status);
}
```

O lambda recebe a raiz da consulta (`r`, a entidade), a consulta e um construtor de condições (`cb`, da Criteria API da JPA). O repositório estende `JpaSpecificationExecutor<Reserva>`, que acrescenta `findAll(Specification, Pageable)`. `Specification.allOf(a, b, c)` combina com "e", e uma `Specification` que devolve `null` é ignorada, o que resolve o filtro ausente. O preço: os atributos são escritos como texto (`"status"`, `"inicio"`), e um erro de digitação só aparece na execução, e não na compilação. No livro, `reserva.FiltrosReserva` (Capítulo 13).

**SQL nativo sem resultado.** O `EntityManager` é a interface da JPA por trás dos repositórios, injetado pelo construtor como qualquer bean. `createNativeQuery(...)` envia SQL do PostgreSQL sem tradução, na transação corrente, e `executeUpdate()` é o método para comandos que não devolvem linhas (`getResultList` esperaria um resultado):

```java
public void aplicar() {
    em.createNativeQuery("SET LOCAL lock_timeout = '3000'")
            .executeUpdate();
}
```

É a classe `comum.LimiteDeEsperaPorTrava`, que limita a 3 segundos a espera por qualquer trava da transação (Capítulo 8).

### Travas pessimistas com `@Lock`

`@Lock`, sobre um método de repositório, pede que as linhas lidas sejam travadas até o fim da transação:

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("select s from Sala s where s.id = :id")
Optional<Sala> findByIdWithLock(Long id);
```

Os modos de `LockModeType`:

| Modo | Efeito |
| :--- | :--- |
| `PESSIMISTIC_WRITE` | Trava de escrita: outra transação que peça a mesma trava ou tente alterar a linha espera. É o modo do livro; no PostgreSQL, com o Hibernate 6, o SQL sai como `for no key update` (verificado no Capítulo 8) |
| `PESSIMISTIC_READ` | Trava compartilhada: várias transações podem tê-la ao mesmo tempo, e nenhuma altera a linha enquanto isso |
| `PESSIMISTIC_FORCE_INCREMENT` | Trava de escrita que também incrementa a coluna de versão da entidade |
| `OPTIMISTIC`, `OPTIMISTIC_FORCE_INCREMENT` | Não travam nada no banco: conferem, no *commit*, uma coluna `@Version`. É o versionamento otimista, alternativa discutida e descartada no Capítulo 8 |

Notas sobre o uso no livro:

- **Por que o `@Query`.** Sem ele, o Spring Data leria `findByIdWithLock` como uma consulta derivada pelo atributo `idWithLock`, que não existe.
- **Onde há trava.** Nos `findByIdWithLock` de `SalaRepository`, `ReservaRepository` e `UsuarioRepository`, e na consulta dos administradores ativos, que tem `order by u.id` para travar as linhas sempre na mesma ordem e evitar *deadlock* (RN15).
- **Sem `@QueryHints` para o tempo limite.** No PostgreSQL com o Hibernate 6, a dica `jakarta.persistence.lock.timeout`, global ou por consulta, não é traduzida para o SQL da trava (verificado no projeto do livro: uma requisição esperou 5 s com 3000 ms configurados). O limite efetivo é o `SET LOCAL lock_timeout` da entrada anterior.
- **Uma entidade já carregada não é relida.** Se a entidade já está no contexto de persistência (adiante), uma segunda leitura com trava trava a linha, mas devolve o objeto antigo. A primeira carga de uma entidade que será travada já precisa vir com a trava.

**Observando travas no PostgreSQL.** Duas visões do catálogo mostram uma espera enquanto ela acontece:

- `pg_stat_activity` mostra **quem** espera: as colunas `state`, `wait_event_type`, `wait_event` e `query`.
- `pg_locks` mostra **o quê**: `locktype`, `mode`, `granted` e `pid`. Uma linha travada é esperada pelo `transactionid` de quem a travou (um `ShareLock` não concedido), e o `tuple ExclusiveLock` concedido marca o lugar na fila.

**Índice único também faz esperar.** Um `INSERT` que colide com uma linha ainda não confirmada por outra transação **espera** o fim dela e só então falha com `23505` (Capítulo 11: `uq_salas_nome`, resposta em 2 s).

### Transações com `@Transactional`

Criar uma reserva são vários passos: travar a sala, conferir as regras, gravar. Ou todos acontecem, ou nenhum. `@Transactional` sobre um método de serviço declara essa fronteira, e o *proxy* da Seção A.2 a executa:

```mermaid
sequenceDiagram
    participant P as Proxy (@Transactional)
    participant S as ReservaService
    participant H as Hibernate
    participant B as PostgreSQL
    P->>B: BEGIN
    P->>S: cancelar(42, pedido, solicitante)
    S->>H: findByIdWithLock(42)
    H->>B: SELECT ... FOR NO KEY UPDATE
    Note over H: guarda a entidade e uma cópia do estado lido
    S->>S: reserva.cancelar(motivo, autor, agora)
    Note over S: só o objeto muda, nenhum SQL é enviado
    S-->>P: retorno
    Note over H: flush: compara cada entidade com a cópia
    H->>B: UPDATE reservas SET status = ...
    P->>B: COMMIT
```

O que a anotação faz, passo a passo (Capítulo 8):

- **Abre e encerra a transação.** Se o método termina normalmente, *commit*. Se lança uma exceção *unchecked*, *rollback*. Uma exceção *checked*, por padrão, **não** desfaz a transação, e é por isso que as exceções de domínio do livro são `RuntimeException` (Seção A.1).
- **Mantém o contexto de persistência.** Durante a transação, o Hibernate guarda as entidades lidas ou gravadas, chamadas **gerenciadas**. Cada linha corresponde a um único objeto: pedir a reserva 42 duas vezes devolve o mesmo objeto, com o estado da primeira leitura.
- **Detecta alterações (*dirty checking*).** Ao carregar uma entidade, o Hibernate guarda uma cópia do estado lido; antes do *commit*, compara e gera um `UPDATE` para as que mudaram. Por isso o cancelamento não chama `save`. Uma entidade **nova** precisa do `save`, que gera o `INSERT`. Quando nada mudou, nenhum `UPDATE` é enviado: a reativação repetida de uma sala só executa o `select ... for no key update` (Capítulo 11).
- **Envia o SQL no *flush*.** O envio das alterações acumuladas acontece antes do *commit* e antes de uma consulta que dependa delas.

**`@Transactional(readOnly = true)`.** Nas operações que só leem, o Hibernate não guarda as cópias para comparação nem faz *flush*, o que economiza memória e processamento, e o PostgreSQL recebe a transação como somente leitura: uma gravação acidental falha, em vez de acontecer.

**Propagação.** O que acontece quando um método transacional chama outro? O padrão, `Propagation.REQUIRED`, é participar: se já existe uma transação, o método entra nela; se não, abre uma. É o que mantém `SalaService.buscarComBloqueio` na transação do `ReservaService`, e a trava da sala até o *commit* da reserva (Capítulo 8). Duas outras opções servem de contraste:

| Propagação | Com uma transação aberta | Sem transação |
| :--- | :--- | :--- |
| `REQUIRED` (padrão) | Participa dela | Abre uma |
| `REQUIRES_NEW` | Abre outra, separada, confirmada ao fim do método: a trava seria liberada antes da hora | Abre uma |
| `MANDATORY` | Participa dela | Lança `IllegalTransactionStateException` |

Com `REQUIRED`, um método de trava chamado **fora** de uma transação abre uma só para si, trava a linha e a libera no `return`: a trava não protege nada. E a limitação dos *proxies* vale aqui: uma chamada entre métodos do mesmo bean não passa pelo *proxy*, e o `@Transactional` do método chamado é ignorado (Seção A.2).

### *Open Session in View* desligado

Por padrão, o Spring Boot mantém o contexto de persistência aberto até o fim da requisição, inclusive durante a serialização da resposta, o que permite a um *controller* disparar consultas sem perceber. O livro o desliga com `spring.jpa.open-in-view=false` (quando a propriedade não é configurada, o Spring Boot emite um aviso na partida). Com ele desligado, acessar uma associação `LAZY` fora da transação lança `LazyInitializationException`. O sintoma tem uma causa só: uma conversão em DTO feita fora da camada de Serviço (Capítulos 7 e 9).

### Exceções de acesso a dados

O Spring traduz os erros do banco em uma hierarquia própria, independente do banco. As que o livro trata:

| SQLSTATE | Situação | Exceção do Spring | Resposta |
| :--- | :--- | :--- | :--- |
| `23505` | Violação de unicidade | `DataIntegrityViolationException` | `409` |
| `23P01` | Violação da restrição de exclusão | `DataIntegrityViolationException` | `409` |
| `55P03` | Tempo limite de trava | `CannotAcquireLockException` | `409 recurso-ocupado` |
| `40P01` | *Deadlock* | `CannotAcquireLockException` | `409 recurso-ocupado`, com registro no *log* |

O tempo limite chega do Hibernate como `LockTimeoutException`, e o Spring o traduz para `CannotAcquireLockException`, da família `PessimisticLockingFailureException`, que o tratador captura; o *deadlock* chega como a mesma exceção, e o tratador os distingue pelo SQLSTATE (verificado no Capítulo 8).

**Qual restrição foi violada?** Um `23505` pode ser o e-mail duplicado ou o nome de sala duplicado, e a resposta depende de saber qual. O PostgreSQL envia o **nome da restrição** em um campo próprio da mensagem de erro, separado do texto e independente do idioma do servidor, nas violações de unicidade, de chave estrangeira, de `CHECK` e de exclusão (para um índice único, o nome do índice). O *driver* JDBC o expõe, e o tratador o lê assim:

```java
if (e.getMostSpecificCause() instanceof PSQLException causa) {
    ServerErrorMessage erro = causa.getServerErrorMessage();
    return erro == null ? null : erro.getConstraint();
}
```

`getMostSpecificCause()` percorre a cadeia de causas até a exceção original. O *handler* traduz `ux_usuarios_email_lower`, `uq_salas_nome` e `ex_reservas_sem_sobreposicao` para os seus tipos de problema e trata qualquer outro nome como defeito (`500`).

O caminho pelo Hibernate, o `getConstraintName()` da sua `ConstraintViolationException`, **não** serve. Ele vem de um extrator do dialeto PostgreSQL que lê o **texto** da mensagem com moldes em inglês, só para `23505`, `23503`, `23514` e `23502`, e devolve `null` no `23P01` (verificado no projeto do livro, com o Hibernate 6.6: 14 respostas `500` em 20 rodadas de uma corrida sem trava); falharia também no `23505` com o servidor em português (`lc_messages`). Para o código mencionar a `PSQLException`, a dependência `org.postgresql:postgresql` perde o `<scope>runtime</scope>` no `pom.xml` e entra no escopo de compilação (Capítulo 8).

### Flyway

O Flyway aplica ao banco, em ordem, os arquivos SQL que ainda não foram aplicados, e registra o que fez. Os termos da convenção (Capítulo 7):

- **Nome:** `V<n>__descricao.sql`, com **dois** sublinhados, na pasta `src/main/resources/db/migration`. O livro vai de `V1__criar_tabela_usuarios.sql` a `V5__inserir_admin_inicial.sql`. A V4, `V4__adicionar_exclusao_sobreposicao_reservas.sql`, usa `CREATE EXTENSION` (Capítulo 8).
- **Histórico:** a tabela `flyway_schema_history`, uma linha por migration aplicada.
- **Imutabilidade:** cada linha guarda um *checksum* do arquivo. Um arquivo já aplicado que seja editado depois é recusado na partida seguinte. Para mudar o esquema, escreve-se uma migration nova.

As colunas do histórico, que uma consulta com `psql` mostra em cada ambiente:

| Coluna | Conteúdo |
| :--- | :--- |
| `installed_rank` | Ordem de aplicação |
| `version`, `description` | Tirados do nome do arquivo |
| `type`, `script` | Tipo (`SQL`) e nome do arquivo |
| `checksum` | Calculado sobre o conteúdo; igual em qualquer máquina |
| `installed_by`, `installed_on` | Usuário do banco e momento |
| `execution_time` | Duração, em milissegundos |
| `success` | Se terminou bem |

**Comportamentos na partida** (Capítulo 7, salvo indicação):

- **Ordem.** O Flyway roda assim que algo precisa do banco, antes do `EntityManagerFactory` e da validação do Hibernate. Uma falha posterior não desfaz as migrations já aplicadas.
- **Nome fora da convenção.** Com `spring.flyway.validate-migration-naming=true`, um arquivo como `V6_criar_tabela_teste.sql` (um sublinhado só) faz a partida falhar com `Invalid versioned migration name format`. Sem a propriedade, ele é ignorado em silêncio, com uma linha de nível INFO no *log*.
- **Migration com falha é desfeita inteira.** No PostgreSQL, cada migration roda em uma transação, e uma falha no meio desfaz também os comandos anteriores do mesmo arquivo, inclusive um `CREATE EXTENSION`. O histórico não ganha linha de falha, e a aplicação não sobe (`Migration ... failed! Changes successfully rolled back.`). Não há migration pela metade para consertar: corrigem-se os dados, ou o arquivo, que ainda não foi aplicado, e reinicia-se (verificado no Capítulo 10, com a guarda da V5).
- **Versões "do futuro".** Quando o histórico tem uma versão mais nova que a última migration que a aplicação conhece, o Flyway apenas avisa (`Schema "public" has a version (6) that is newer than the latest available migration (3) !`), e a aplicação sobe.
- **`flyway repair`.** O comando, executado pelo *plugin* Maven ou pela linha de comando do Flyway, realinha os *checksums* e as descrições do histórico com os arquivos locais e remove registros de migrations que falharam (em bancos sem DDL transacional, o que não é o caso do PostgreSQL); não executa nem desfaz nenhum SQL. No livro, só serve a uma diferença comprovadamente inofensiva, de propósito e registrada em cada ambiente; nunca como reflexo para "fazer subir".

***Placeholders*.** Um texto `${nome}` dentro de uma migration é substituído, antes da execução, pelo valor de `spring.flyway.placeholders.nome`. A V5 recebe assim o e-mail e o *hash* da senha do administrador inicial, que vêm de variáveis de ambiente. Os valores substituídos **não entram no *checksum***: depois do *bootstrap*, a partida sem `ADMIN_EMAIL` e `ADMIN_SENHA_HASH` mostra apenas `Successfully validated 5 migrations`, e as variáveis podem sair do ambiente (verificado no Capítulo 10).

**Uma guarda em PL/pgSQL.** Uma migration roda uma vez, e um valor errado nela é definitivo. A V5 confere os valores antes de inserir:

```sql
DO $$
BEGIN
    IF '${admin_email}' NOT LIKE '_%@_%'
       OR '${admin_senha_hash}' !~ '^\$2[aby]\$[0-9]{2}\$[./A-Za-z0-9]{53}$'
    THEN
        RAISE EXCEPTION 'V5: defina ADMIN_EMAIL e ADMIN_SENHA_HASH (BCrypt)';
    END IF;
END $$;
```

- **`DO $$ ... $$;`** executa um bloco de lógica procedural (PL/pgSQL) no meio de um *script* SQL. Os `$$` delimitam o corpo sem que as aspas simples internas precisem de escape.
- **`RAISE EXCEPTION`** interrompe o bloco. Sem código próprio, o erro sai com o SQLSTATE `P0001`; o Flyway desfaz a migration, e o histórico fica na versão anterior.
- **`NOT LIKE '_%@_%'`** exige um `@` com pelo menos um caractere antes e depois: `_` é exatamente um caractere, e `%`, qualquer sequência.
- **`!~`** significa "não casa com a expressão regular" (POSIX), com distinção de maiúsculas. O operador `~` casa; `~*` e `!~*` ignoram maiúsculas. A expressão do exemplo descreve a forma de um *hash* BCrypt e recusa um *placeholder* não resolvido ou uma senha em texto (Capítulo 10).

### O Hibernate confere, mas não cria: `ddl-auto`

`spring.jpa.hibernate.ddl-auto` diz o que o Hibernate faz com o esquema na partida:

| Valor | Efeito |
| :--- | :--- |
| `create`, `create-drop` | Apaga e recria as tabelas a partir das entidades |
| `update` | Tenta alterar as tabelas para acompanhar as entidades |
| `validate` | Só confere; recusa a partida se houver divergência |
| `none` | Nada |

O livro usa `validate`, e nunca `update`: uma alteração de esquema decidida por uma ferramenta, na partida, não é revisada, não é versionada e não se repete igual em cada ambiente (Capítulo 7). O `validate` tem um alcance preciso. Ele recusa uma coluna ausente (`Schema-validation: missing column`) e um tipo de outra família (`wrong column type`), mas aceita restrições e índices removidos, um `VARCHAR` menor, colunas a mais e `TIMESTAMP` no lugar de `TIMESTAMPTZ` (Capítulo 7). O que ele não vê fica por conta das migrations e dos testes.

Para ver, no desenvolvimento, os comandos SQL que o Hibernate gera, `logging.level.org.hibernate.SQL=DEBUG` (Capítulo 7).

---

## Seção A.5 — Segurança e Testes (Spring Security, JJWT, JUnit 5, Mockito, AssertJ & Testcontainers)

Esta seção reúne duas caixas de ferramentas. A primeira metade trata do Spring Security e do JJWT, que materializam as decisões do Capítulo 10. A segunda trata das bibliotecas de teste, que chegam aos poucos: o JUnit e o AssertJ no Capítulo 4, a aplicação montada pelo Spring no 6, o Mockito e o Testcontainers no 7, a fatia web no 9, e a suíte inteira, organizada, no 14.

### A cadeia de filtros e a sua configuração

O Spring Security trabalha **antes** do Spring MVC, em uma cadeia de filtros de *servlet* pela qual toda requisição passa. (O que é um filtro, e a classe-base `OncePerRequestFilter` que o livro usa, estão na Seção A.3; por que o filtro do livro não é um bean, na Seção A.2.) A cadeia é declarada como um bean do tipo `SecurityFilterChain`, a partir do `HttpSecurity`, com o DSL de lambdas do Spring Security 6:

```java
@Bean
SecurityFilterChain cadeia(HttpSecurity http, JwtService jwt,
        UserDetailsService usuarios,
        ProblemDetailAuthenticationEntryPoint naoAutenticado,
        ProblemDetailAccessDeniedHandler negado) throws Exception {
    return http
            .csrf(x -> x.disable())
            .httpBasic(x -> x.disable())
            .formLogin(x -> x.disable())
            .logout(x -> x.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(r -> r
                    .requestMatchers(POST, "/api/v1/auth/registrar",
                            "/api/v1/auth/login").permitAll()
                    .requestMatchers("/v3/api-docs/**", "/swagger-ui/**",
                            "/swagger-ui.html", "/error").permitAll()
                    .requestMatchers("/api/v1/usuarios/**").hasRole("ADMIN")
                    .anyRequest().authenticated())
            .exceptionHandling(e -> e.authenticationEntryPoint(naoAutenticado)
                    .accessDeniedHandler(negado))
            .addFilterBefore(new JwtAuthenticationFilter(jwt, usuarios),
                    UsernamePasswordAuthenticationFilter.class)
            .build();
}
```

Como ler cada bloco (Capítulo 10):

- **O que é desligado.** `csrf`, `httpBasic`, `formLogin` e `logout` atendem aplicações com sessão, formulário de *login* ou senha enviada a cada requisição; uma API *stateless* com *token* não usa nenhum deles.
- **`SessionCreationPolicy.STATELESS`.** O Spring Security não cria sessão nem guarda nela o usuário: cada requisição prova de novo quem é.
- **`authorizeHttpRequests`.** As regras são avaliadas **em ordem**, e a primeira que casa vence; por isso as exceções vêm antes da regra geral. `permitAll()` libera, `hasRole(...)` exige um papel, e `anyRequest().authenticated()` fecha o resto. Um `requestMatchers` pode incluir o verbo (Seção A.3).
- **`exceptionHandling`** registra quem escreve as respostas `401` e `403` (adiante).
- **`addFilterBefore(filtro, Referencia.class)`** posiciona o filtro próprio na cadeia, usando outro filtro como ponto de referência.

**`hasRole` vs. `hasAuthority`.** `hasRole("ADMIN")` acrescenta o prefixo `ROLE_` e compara com `ROLE_ADMIN`; `hasAuthority("ROLE_ADMIN")` compara o texto exato. No livro, o `enum` `PapelUsuario` já carrega o prefixo (`ROLE_USER`, `ROLE_ADMIN`), e as regras usam `hasRole`. Escrever `hasRole("ROLE_ADMIN")` em uma regra de URL impede a partida, com `ROLE_ADMIN should not start with ROLE_ since ROLE_ is automatically prepended` (verificado).

### O contexto de segurança

Depois que um filtro autentica a requisição, o *controller* e os serviços precisam saber quem é o usuário. O Spring Security o guarda no **contexto de segurança**, acessível pelo `SecurityContextHolder`:

```java
SecurityContext contexto = SecurityContextHolder.createEmptyContext();
contexto.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(
                usuario, null, usuario.getAuthorities()));
SecurityContextHolder.setContext(contexto);
```

O armazenamento é um `ThreadLocal`: uma variável em que cada *thread* enxerga o seu próprio valor (Seção A.1). Como cada requisição é atendida por uma *thread*, qualquer método alcança "o usuário atual" sem que ninguém o passe como parâmetro, e duas requisições simultâneas não se misturam. O Spring Security limpa o contexto ao fim da requisição, e o filtro do livro chama `SecurityContextHolder.clearContext()` quando recusa um *token*. Com `STATELESS`, nada vai para a sessão.

**`UsernamePasswordAuthenticationToken`.** O mesmo tipo representa o pedido e o resultado de uma autenticação. `unauthenticated(email, senha)` é o **pedido**, entregue ao gerenciador no *login*. `authenticated(usuario, null, papeis)` é o **usuário já autenticado**, que o filtro coloca no contexto: o segundo argumento seria a credencial, e fica nulo para que a senha não circule.

**`UserDetailsService` e `UserDetails`.** São os contratos pelos quais o Spring Security conhece as contas do sistema. O primeiro tem um método, `loadUserByUsername`, que busca uma conta pelo nome de usuário (no livro, o e-mail); o segundo descreve a conta: `getUsername()`, `getPassword()`, `getAuthorities()` e `isEnabled()`. No livro, `UserDetailsServiceImpl` devolve um `UserDetailsImpl`, um `record` (Seção A.1) preenchido dentro de uma transação `readOnly` própria. Como o `record` é uma cópia, e não a entidade, o filtro consulta a conta a cada requisição sem `LazyInitializationException`, mesmo com o *Open Session in View* desligado. O `isEnabled()` é o que faz um usuário desativado perder o acesso imediatamente (RN12).

Nos *controllers*, o usuário chega por `@AuthenticationPrincipal` (Seção A.3).

### Autenticação por e-mail e senha

O *login* é a única rota em que a senha é conferida. O serviço monta o pedido e o entrega ao `AuthenticationManager`, que devolve um usuário autenticado ou lança uma `AuthenticationException`:

```mermaid
flowchart LR
    AS["AuthService<br/>autenticar"] -- "pedido: e-mail e senha" --> AM["AuthenticationManager<br/>ProviderManager"]
    AM --> DP["DaoAuthenticationProvider"]
    DP -- "busca a conta" --> UDS["UserDetailsService"]
    DP -- "confere a senha" --> PE["PasswordEncoder<br/>BCrypt"]
```

- **`ProviderManager`** é a implementação comum do `AuthenticationManager`: delega a um ou mais **provedores**, cada um capaz de um tipo de autenticação. No livro, há um só.
- **`DaoAuthenticationProvider`** autentica com conta e senha: pede a conta ao `UserDetailsService` e compara a senha com o `PasswordEncoder`. O livro o cria com `new DaoAuthenticationProvider(userDetailsService)` e `setPasswordEncoder(...)`; no Spring Security 6.5, o construtor que recebe o `PasswordEncoder` e o `setUserDetailsService` estão depreciados.
- **`PasswordEncoder`** é um `BCryptPasswordEncoder` com o custo padrão, 10. `encode` gera o *hash* no cadastro, e `matches` confere a senha no *login*.

**A ordem das verificações.** Na configuração padrão, o provedor confere o estado da conta (bloqueada, desativada, expirada) **antes** da senha, nas verificações prévias, e as credenciais expiradas depois, nas posteriores. Com isso, a resposta "conta desativada" apareceria com qualquer senha, revelando a quem não é dono que a conta existe. O livro troca as verificações de lugar:

```java
provedor.setPreAuthenticationChecks(u -> { });
provedor.setPostAuthenticationChecks(new AccountStatusUserDetailsChecker());
```

Uma conta desativada só é revelada a quem acertou a senha. O tempo de resposta já era igual nas duas ordens: quando o e-mail não existe, o provedor calcula um *hash* de mentira, e, quando a conta falha nas verificações prévias, ele ainda calcula o BCrypt e descarta o resultado (`setAlwaysPerformAdditionalChecksOnUser`, ligado por padrão no Spring Security 6.5; verificado). E-mail desconhecido, senha errada e conta desativada levam o mesmo tempo, menos de um décimo de segundo com custo 10, na medição do livro. A configuração padrão vaza o estado da conta pela mensagem, e não pelo relógio (Capítulo 10).

**As falhas de *login*.**

| Exceção | Situação | Resposta |
| :--- | :--- | :--- |
| `BadCredentialsException` | E-mail inexistente ou senha incorreta, com a mesma resposta para os dois | `401 credenciais-invalidas` |
| `DisabledException` | Conta desativada, com a senha certa | `401 usuario-desativado` (RN12) |
| `InternalAuthenticationServiceException` | Falha de infraestrutura durante a busca da conta | `500 erro-interno` |

A terceira linha merece atenção. O provedor embrulha em `InternalAuthenticationServiceException` qualquer exceção do `UserDetailsService` que não seja de autenticação, como o banco fora do ar. A hierarquia é `InternalAuthenticationServiceException` → `AuthenticationServiceException` → `AuthenticationException`, e um tratador só de `AuthenticationException` responderia `401 credenciais-invalidas` a quem digitou a senha certa. O livro declara um `@ExceptionHandler(AuthenticationServiceException.class)`, que vence por estar mais próximo na hierarquia (Seção A.3).

**O limite de 72 *bytes*.** O `BCryptPasswordEncoder` considera no máximo 72 *bytes* da senha em UTF-8. No Spring Security 6.5, `encode` lança `IllegalArgumentException` (`password cannot be more than 72 bytes`) acima disso, e `matches` ignora o excedente. Por isso o cadastro verifica o limite com `@MaximoBytes(72)` (Seção A.3), e o *login* não (RN02; Capítulos 2 e 10).

### Erros de segurança em `ProblemDetail`

As recusas que nascem nos filtros acontecem antes do Spring MVC e não passam pelo `@RestControllerAdvice`. O Spring Security as entrega a duas interfaces, registradas no `exceptionHandling` da cadeia:

- **`AuthenticationEntryPoint`**, método `commence`: a requisição não está autenticada. Responde `401`.
- **`AccessDeniedHandler`**, método `handle`: está autenticada, mas o papel não basta. Responde `403`.

Fora do MVC, não há conversão automática do `ProblemDetail` em JSON, e as duas classes do livro **escrevem a resposta à mão**:

```java
resp.setStatus(401);
resp.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
resp.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
resp.setCharacterEncoding("UTF-8");
json.writeValue(resp.getOutputStream(), corpo);
```

O `json` é o `ObjectMapper` da aplicação, injetado, para que o corpo saia com a mesma configuração das outras respostas. O motivo da recusa (o *token* expirou? a conta foi desativada?) chega do filtro por um **atributo da requisição**, que o filtro grava e o *EntryPoint* lê (Capítulo 10).

**Autorização por método.** `@PreAuthorize("hasRole('ADMIN')")`, ativado por `@EnableMethodSecurity`, é avaliado depois da validação do corpo, e a sua recusa é uma `AccessDeniedException` lançada **dentro** do MVC: quem a trata é o `GlobalExceptionHandler`, e não o `AccessDeniedHandler` (Seção A.2).

### JJWT: emissão e leitura de *tokens*

O JJWT 0.13 é a biblioteca que assina e confere os JWTs. Ela vem em três artefatos: `jjwt-api` na compilação, e `jjwt-impl` e `jjwt-jackson` só em tempo de execução (`<scope>runtime</scope>`), para que o código do projeto enxergue apenas a API pública.

```java
// A chave, a partir do segredo em Base64
SecretKey chave = Keys.hmacShaKeyFor(Decoders.BASE64.decode(segredo));

// A emissão
String token = Jwts.builder().subject(email)
        .issuedAt(Date.from(agora)).expiration(Date.from(expiraEm))
        .signWith(chave, Jwts.SIG.HS256).compact();

// O leitor, montado uma vez
JwtParser leitor = Jwts.parser().verifyWith(chave)
        .clock(() -> Date.from(clock.instant())).build();

// A leitura: confere a assinatura e a validade, e devolve o e-mail
String email = leitor.parseSignedClaims(token).getPayload().getSubject();
```

- **A chave.** `hmacShaKeyFor` lança `WeakKeyException` para um segredo com menos de 256 *bits*.
- **O algoritmo explícito.** Sem `Jwts.SIG.HS256`, o tamanho da chave escolhe o algoritmo: uma chave de 512 *bits* produziria HS512.
- **O relógio.** O leitor recebe o `Clock` da aplicação, para que a expiração seja testável. O JJWT usa `java.util.Date` na sua API; o livro converte de e para `Instant` nessa fronteira (Seção A.1).
- **As recusas.** Todas descendem de `JwtException`: `ExpiredJwtException` (a expiração é inclusiva, com tolerância zero por padrão), `SignatureException` (a assinatura não confere), `UnsupportedJwtException` (por exemplo, `"alg": "none"`) e `MalformedJwtException`. Um *token* vazio lança `IllegalArgumentException`, que o filtro captura junto (Capítulo 10).

### Os três níveis de teste e as suas ferramentas

O Capítulo 14 organiza os testes em três níveis. A tabela resume o que cada um carrega e que ferramentas usa; as entradas seguintes detalham cada linha.

| Nível | O que sobe | Ferramentas |
| :--- | :--- | :--- |
| Unitário | Só a classe testada, montada com `new` | JUnit 5, Mockito, AssertJ |
| Fatia web | O Spring MVC, a segurança e os *controllers* escolhidos; serviços são dublês | `@WebMvcTest`, `@MockitoBean`, `MockMvcTester` |
| Integração | A aplicação inteira, o Tomcat e um PostgreSQL real em contêiner | `@SpringBootTest`, Testcontainers, `TestRestTemplate` |

Todas chegam pelo `spring-boot-starter-test`, salvo o Testcontainers e o `spring-security-test`, declarados à parte no `pom.xml`.

### JUnit 5

O JUnit executa os métodos de teste e relata o resultado. As anotações que o livro usa:

| Anotação | Uso |
| :--- | :--- |
| `@Test` | Marca um método de teste |
| `@BeforeEach` | Roda antes de cada teste; monta o objeto testado |
| `@ParameterizedTest` | Um método executado uma vez para cada valor de uma lista |
| `@ValueSource` | A lista de valores de um teste parametrizado |
| `@CsvSource` | Várias colunas por linha, uma por parâmetro do método |
| `@RepeatedTest(20)` | Repete o teste; usado nas corridas, que dependem de sorte |
| `@Timeout(10)` | Falha o teste que passar do limite, em segundos; usado nos testes que seguram uma trava de propósito |
| `@Tag("integracao")` | Rotula a classe, para filtrar a execução (adiante) |

Um teste parametrizado, com a análise de valores-limite da RN04:

```java
@ParameterizedTest(name = "{0} é recusada")
@ValueSource(strings = {"PT29M59S", "PT4H0M1S", "PT4H1M"})
void recusaDuracoesForaDosLimites(Duration duracao) {
    assertThatThrownBy(() -> regra.validar(INICIO, INICIO.plus(duracao)))
            .isInstanceOf(ExcecaoDominio.class)
            .extracting("problema")
            .isEqualTo(Problema.DURACAO_FORA_DOS_LIMITES);
}
```

O JUnit converte cada texto no tipo do parâmetro (aqui, `Duration`). O atributo `name` compõe o nome de cada execução no relatório, com `{0}`, `{1}` para os argumentos; no `@CsvSource`, uma coluna de descrição pode entrar no nome (`name = "{0} às {1}: {2}"`).

### Mockito

Um **dublê de teste** ocupa o lugar de uma dependência real, para que o teste de um serviço não precise de banco. O Mockito 5 cria dublês em tempo de execução:

```java
@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {

    @Mock ReservaRepository reservas;
    @Mock SalaService salas;
    @Mock RegraValidacaoPeriodo regraDePeriodo;
    // ... os demais dublês

    ReservaService servico;

    @BeforeEach
    void montar() {
        servico = new ReservaService(reservas, salas, usuarios,
                List.of(regraDePeriodo), List.of(regraDeReserva),
                limiteDeEspera, Clock.fixed(AGORA, ZoneOffset.UTC), SP);
    }
}
```

`@ExtendWith(MockitoExtension.class)` liga a extensão, que cria um dublê para cada campo `@Mock` antes de cada teste. O vocabulário:

| Construção | Significado |
| :--- | :--- |
| `when(dublê.metodo(...)).thenReturn(valor)` | **Programa** uma resposta |
| `thenAnswer(i -> i.getArgument(0))` | Responde com o próprio argumento recebido; usado no `save`, que devolve o objeto salvo |
| `doThrow(excecao).when(dublê).metodo(...)` | Programa uma exceção em um método `void` |
| `any()` | Aceita qualquer argumento na programação ou na verificação |
| `verify(dublê).metodo(...)` | **Verifica** que a chamada aconteceu |
| `verify(dublê, never()).metodo(...)` | Verifica que não aconteceu |
| `verifyNoInteractions(dublê)` | Verifica que o dublê não foi tocado |
| `inOrder(a, b)` e `ordem.verify(...)` | Verifica a **ordem** das chamadas |
| `ArgumentCaptor.forClass(Reserva.class)` | Captura o argumento recebido, para inspecioná-lo |

**`@InjectMocks`.** A anotação, em um campo do tipo testado, pede ao Mockito que crie o objeto e passe os dublês declarados ao construtor. É mais curta, e o `UsuarioServiceTest` a usa. O `ReservaServiceTest` monta o serviço à mão, no `@BeforeEach`, porque o construtor recebe listas e um relógio fixo, que não são dublês.

> **Análise de Trade-offs — Montar o objeto à mão vs. `@InjectMocks`**
>
> **Ganhamos com o `new`:** a lista de dependências à vista no teste, erro de compilação quando o construtor muda e liberdade para misturar dublês com objetos reais (o `Clock.fixed`, as listas de regras).
>
> **Sacrificamos:** algumas linhas por classe de teste.
>
> **Quando o `@InjectMocks` basta:** serviços cujas dependências são todas dublês. O cuidado é que ele falha em silêncio: quando não encontra um dublê para um parâmetro do construtor, passa `null`, e o erro só aparece adiante, como um `NullPointerException`.

**Dublês estritos.** Com a extensão, uma resposta programada e nunca usada falha o teste (`UnnecessaryStubbingException`), o que mantém os testes sem preparação morta. Uma chamada **não** programada devolve o valor vazio do tipo: `null`, `0`, `false`, lista vazia. O primeiro `NullPointerException` do `ReservaServiceTest` veio daí, de um `usuarios.referencia(2L)` sem programação.

**O agente do Mockito.** Para criar dublês de classes concretas, o Mockito modifica o código das classes na memória. No JDK 21, ele se anexa à JVM em tempo de execução, e a JVM avisa que esse auto-anexo será proibido em versões futuras. O `pom.xml` do livro declara o agente explicitamente: o objetivo `properties` do `maven-dependency-plugin` publica o caminho de cada dependência como uma propriedade, e o `argLine` do `maven-surefire-plugin` recebe `-javaagent:${org.mockito:mockito-core:jar} -Xshare:off` (a segunda opção silencia um aviso sobre o compartilhamento de classes).

### AssertJ

O AssertJ escreve as verificações como frases encadeadas a partir de `assertThat(valor)`:

| Asserção | Verifica |
| :--- | :--- |
| `isEqualTo(x)`, `isBetween(a, b)` | Igualdade; intervalo (serve a `Duration`) |
| `containsExactly(...)`, `containsExactlyInAnyOrder(...)` | Os itens de uma lista, com ou sem ordem |
| `extracting("campo")` | Troca o objeto por um dos seus atributos, e segue |
| `filteredOn(condição)` | Mantém os itens que passam em um teste |
| `assertThatThrownBy(() -> ...).isInstanceOf(Tipo.class)` | O código lança a exceção esperada |
| `assertThatCode(() -> ...).doesNotThrowAnyException()` | O código não lança nada |

Os testes do livro conferem o **tipo** da exceção e o valor de `Problema` que ela carrega, e não o texto da mensagem, que pode mudar sem que a regra mude.

### Utilitários do `spring-test` nos testes unitários

- **`ReflectionTestUtils.setField(entidade, "id", 42L)`** atribui o `id` de uma entidade que não tem *setter*, porque em produção quem o atribui é o banco. Só nos testes.
- **O filtro sem servidor.** `MockHttpServletRequest`, `MockHttpServletResponse` e `MockFilterChain` são implementações de teste das interfaces de *servlet*. Com elas, o teste chama `filtro.doFilter(...)` diretamente e inspeciona o contexto de segurança e a cadeia. Com um `Clock.fixed`, ele prova a borda exata da expiração do *token*: válido em `exp`, recusado 1 segundo depois.

### A fatia web

`@WebMvcTest(controllers = ...)` sobe só a camada Web: o Spring MVC, os filtros, o Jackson e os *controllers* nomeados. Serviços, repositórios e banco ficam de fora (o verbete Teste de Fatia, no Glossário, lista o que entra). O que falta é trazido ou substituído:

- **`@Import`** traz as classes de configuração que a fatia não encontra sozinha. No livro, a `BordaWebDeTeste`, uma `@TestConfiguration(proxyBeanMethods = false)` que importa a segurança, o Jackson, o relógio e os tratadores de erro.
- **`@EnableConfigurationProperties`** registra as propriedades que a varredura da fatia não registra (Seção A.2).
- **`@ActiveProfiles("teste")`** ativa o perfil (Seção A.2).
- **`@MockitoBean`** substitui um bean do contexto por um dublê do Mockito: é o `@Mock` dentro do Spring. A anotação é do Spring Framework 6.2 e sucede o `@MockBean` do Spring Boot, depreciado desde o Boot 3.4. Na fatia, os serviços e o `UserDetailsService` são dublês. Cada `@MockitoBean` entra na chave do cache de contextos (Glossário).

As quatro anotações estão reunidas na anotação composta `@TesteDaBordaWeb` (Seção A.2).

**`MockMvcTester`.** É o cliente da fatia (Spring Framework 6.2), que executa a requisição sem rede e devolve um resultado com asserções do AssertJ:

```java
assertThat(mvc.post().uri("/api/v1/reservas")
        .header("Authorization", marina)
        .contentType(MediaType.APPLICATION_JSON).content(PEDIDO))
        .hasStatus(201)
        .hasHeader("Location", "http://localhost/api/v1/reservas/43")
        .bodyJson().extractingPath("$.inicio")
        .isEqualTo("2026-12-08T14:00:00-03:00");
```

`extractingPath` recebe uma expressão JsonPath: `$.erros[*].campo` é "o campo `campo` de cada elemento de `erros`", e `asArray().containsExactly(...)` confere a lista. `bodyJson().isLenientlyEqualTo(...)` compara o corpo inteiro no modo tolerante: campos a mais na resposta e a ordem dos itens de uma lista não importam; os valores declarados, sim.

***Tokens* reais.** O `spring-security-test` oferece atalhos como `@WithMockUser`, que põem um usuário no contexto sem passar pelo filtro. A fatia do livro emite *tokens* reais com o `JwtService`, porque o filtro é parte do que se testa.

**O que fica de fora.** Em um `@WebMvcTest`, o Springdoc não é carregado, e `/v3/api-docs` responde `404`; trazê-lo exige `@ImportAutoConfiguration` com as configurações do Springdoc. O Actuator também não: a `BordaWebDeTeste` declara um `MeterRegistry` em memória para o tratador de erros (Seção A.7).

### Testes de integração

**`@SpringBootTest(webEnvironment = RANDOM_PORT)`** sobe a aplicação inteira, com o Tomcat em uma porta livre. O `TestRestTemplate` faz requisições HTTP reais a ela; no livro, ele fica embrulhado no `ClienteDaApi`, que também mede o tempo de cada resposta.

**Testcontainers com `@ServiceConnection`.** O banco dos testes é um PostgreSQL de verdade, em um contêiner que o próprio teste sobe:

```java
@TestConfiguration(proxyBeanMethods = false)
public class PostgresDeTeste {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine");
    }
}
```

O contêiner é um bean: sobe com o contexto do Spring, e o `@ServiceConnection` entrega a URL, o usuário e a senha ao `DataSource`, sem nenhuma propriedade escrita à mão (a forma antiga usava `@DynamicPropertySource`). A alternativa comum, `@Testcontainers` com `@Container` em um campo estático, amarra o contêiner a uma classe de teste. Como bean, ele vive com o contexto e é compartilhado por todas as classes que usam o mesmo contexto. Um contêiner auxiliar, o Ryuk, remove o do banco quando a JVM termina.

**Trocar um bean nos testes: `@TestConfiguration` e `@Primary`.** O "agora" dos testes é um relógio congelado, publicado por uma configuração de teste:

```java
@TestConfiguration(proxyBeanMethods = false)
public class RelogioDeTeste {

    @Bean
    @Primary
    Clock relogioFixo() {
        return Clock.fixed(AGORA, ZoneOffset.UTC);
    }
}
```

Uma `@TestConfiguration` difere de uma `@Configuration` comum por não ser encontrada pela varredura: só entra no contexto de quem a importa, com `@Import`. Importada, ela deixa o contexto com dois beans do tipo `Clock`, o de produção e o congelado, e a injeção ficaria ambígua. `@Primary` desempata: quem pede um `Clock` recebe o congelado, e o outro continua existindo sem uso (Capítulo 6).

**`@DirtiesContext`: um contexto novo por teste.** O Spring reaproveita o contexto montado entre os testes. Enquanto os repositórios guardavam os dados na memória, a reserva criada por um teste sobrevivia para o seguinte, e `@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)` mandava descartar o contexto e montar outro antes de cada teste. O isolamento era garantido e caro: a suíte foi de cerca de 1 para cerca de 10 segundos (Capítulo 6). Com o banco, a anotação sai, e o isolamento passa a ser feito nos próprios dados, apagados e recarregados antes de cada teste (Capítulo 7).

**Uma configuração só.** As anotações de integração estão reunidas em `@TesteDeIntegracao` (Seção A.2). A regra que a acompanha é não variar a configuração por classe: o Spring reaproveita o contexto entre classes com a mesma configuração, e cada variação sobe outra aplicação e outro contêiner (Glossário, Cache de Contextos de Teste).

**`@Tag` e a execução por grupo.** `@Tag("integracao")` marca as classes que precisam do Docker. `mvn test -DexcludedGroups=integracao` roda só a base rápida (55 testes em 7 s, sem Docker, na medição do Capítulo 14), e `mvn test -Dgroups=integracao`, só o topo. O Surefire repassa os filtros ao JUnit.

**Contando consultas com as estatísticas do Hibernate.** Para provar que o número de comandos SQL de uma rota não cresce com o tamanho da página (a assinatura do N+1), o perfil de teste liga `hibernate.generate_statistics: true`, e o teste lê o contador antes e depois de cada requisição:

```java
Statistics estatisticas = entityManagerFactory
        .unwrap(SessionFactory.class).getStatistics();

private long comandosSql(String token, String uri) {
    estatisticas.clear();
    assertThat(api.get(token, uri).status()).isEqualTo(200);
    return estatisticas.getPrepareStatementCount();
}
```

Os contadores são globais, de todas as *threads*, e só valem com uma requisição por vez. O *logger* `StatisticalLoggingSessionEventListener` vai para `warn`, para não imprimir um resumo a cada sessão.

**`JdbcTemplate` nos testes.** A classe do Spring executa SQL direto, sem JPA. Os testes a usam para montar o elenco (`TRUNCATE ... RESTART IDENTITY`, `ALTER SEQUENCE ... RESTART WITH 42`), para ler o banco sem passar pela API e, nos testes de mecanismo, para consultar `pg_stat_activity` e saber quando uma requisição parou em uma trava (Seção A.4). As construções de concorrência que esses testes usam estão na Seção A.1.

---

## Seção A.6 — Empacotamento e Execução em Contêiner (Spring Boot, Tomcat e JVM)

O Capítulo 15 empacota a aplicação em uma imagem e a põe atrás de um *proxy*. Quase todo o trabalho é do Docker, mas quatro comportamentos do Spring Boot, do Tomcat e da JVM mudam quando o processo vai para um contêiner. Esta seção os resume.

### A aplicação atrás de um *proxy*: `server.forward-headers-strategy`

Atrás de um *proxy* reverso, a aplicação recebe a requisição de segunda mão: quem se conecta a ela é o *proxy*, por HTTP, em um nome interno.

```mermaid
flowchart LR
    CLI["Cliente"] -- "https, endereço público" --> PX["nginx<br/>proxy reverso"]
    PX -- "http://api:8080<br/>+ cabeçalhos X-Forwarded-*" --> API["API<br/>Tomcat"]
```

Tudo o que a aplicação monta a partir da requisição sai com o endereço interno: o `Location` de `ServletUriComponentsBuilder.fromCurrentRequest()` (Seção A.3) e o campo `servers` do documento OpenAPI. O *proxy* informa o endereço original nos cabeçalhos `X-Forwarded-*` (Glossário), e a propriedade `server.forward-headers-strategy` diz ao Spring Boot se e como lê-los:

| Valor | Quem interpreta os cabeçalhos | Observações |
| :--- | :--- | :--- |
| `none` (padrão) | Ninguém | Atrás do nginx, **medido:** `servers` com `http://api:8080`; o `Location` sai com `http://api:8080/...` ou, quando o nginx o reescreve (o `proxy_redirect` padrão), com o *host* do cliente e sem a porta (Capítulo 15) |
| `native` | O servidor embutido | No Tomcat, o Spring Boot liga a `RemoteIpValve`, que só aceita os cabeçalhos de conexões vindas de *proxies* de confiança |
| `framework` | O filtro `ForwardedHeaderFilter`, do Spring | Aceita os cabeçalhos de **qualquer** origem e entende também o `Forwarded` da RFC 7239; só é seguro quando ninguém além do *proxy* alcança a aplicação |

Detalhes do modo `native`, o do livro:

- **Quem é de confiança.** A lista é `server.tomcat.remoteip.internal-proxies`, uma expressão regular cujo padrão cobre as faixas privadas (`10/8`, `172.16/12`, `192.168/16`), a própria máquina e outras faixas locais. Para restringi-la, a propriedade aceita o endereço exato do *proxy* ou do balanceador, com os pontos escapados (`10\.0\.0\.5`), o que exige endereço fixo. Na produção do livro, a rede da borda ganha uma sub-rede fixa, e a lista aceita só ela: `172\.30\.0\.\d{1,3}` (Capítulo 16).
- **`X-Forwarded-For`** é lido da direita para a esquerda, parando no primeiro endereço que não é de um *proxy* de confiança: esse é o cliente.
- **A porta.** Sem `X-Forwarded-Port`, com `https`, a porta assumida é 443 (**medido**).

Esses cabeçalhos são texto que qualquer cliente pode enviar. Ligar a estratégia em uma aplicação alcançável diretamente permitiria a um cliente forjar o próprio endereço. Por isso, no livro, ela não fica no `application.yml`: é ligada só na sobreposição `compose.proxy.yaml`, em que a API não tem porta publicada (ADR-011).

**Ligada por variável de ambiente.** A ligação flexível da Seção A.2 vale para as propriedades do próprio Spring Boot. A variável `SERVER_FORWARD_HEADERS_STRATEGY=native`, declarada no `environment:` do Compose, alimenta `server.forward-headers-strategy` sem nenhuma linha no `application.yml`. É o que permite ligar um comportamento por topologia, sem reconstruir a imagem. Como antes, isso só vale para variáveis de ambiente de verdade, e não para chaves do `.env` importado.

### As camadas do JAR do Spring Boot

O `spring-boot-maven-plugin` gera um JAR executável, com as dependências dentro. Copiado inteiro para a imagem, ele vira uma única camada, refeita e reenviada a cada mudança de uma linha de código. O JAR sabe se desmontar em partes, das mais estáveis às mais voláteis:

```bash
java -Djarmode=tools -jar target/reservas-0.0.1-SNAPSHOT.jar \
     extract --layers --destination extraido
```

| Diretório | Conteúdo | Muda quando |
| :--- | :--- | :--- |
| `dependencies` | As bibliotecas de versão fixa | O `pom.xml` muda |
| `spring-boot-loader` | O lançador do Spring Boot | O Spring Boot muda |
| `snapshot-dependencies` | Dependências *SNAPSHOT* | A cada nova publicação delas |
| `application` | O código do projeto | A cada compilação |

No `Dockerfile`, cada diretório é copiado por um `COPY` próprio e vira uma camada da imagem (Glossário, Imagem de Contêiner e Camada); uma mudança no código refaz só a última. Notas do Capítulo 15:

- **Execução.** Juntos, os quatro diretórios formam o JAR da aplicação extraído e a pasta `lib/` com as dependências. O manifesto do JAR extraído lista os JARs de `lib/`, e um `java -jar reservas-0.0.1-SNAPSHOT.jar` comum os carrega, sem o lançador do Spring Boot.
- **Camadas vazias.** Sem dependências *SNAPSHOT*, `snapshot-dependencies` e `spring-boot-loader` saem com 4,1 kB. Os dois `COPY` continuam no `Dockerfile`, para que uma dependência *SNAPSHOT* futura não falte na imagem.
- **`jarmode=tools`** é o modo do Spring Boot 3.3 em diante; o antigo `-Djarmode=layertools ... extract` está depreciado. A forma extraída também é a que permite os recursos de partida acelerada da JVM (CDS; Apêndice B).

### Desligamento gracioso

Parar um contêiner é enviar ao processo o sinal `SIGTERM` (Glossário, PID 1 e Sinais de Encerramento). Se a aplicação morresse na hora, as requisições em andamento seriam cortadas no meio. Desde o Spring Boot 3.4, `server.shutdown` vale `graceful` por padrão: ao receber o sinal, o Tomcat para de aceitar conexões, espera as requisições em andamento por até `spring.lifecycle.timeout-per-shutdown-phase` (padrão: 30 s), e só então o contexto fecha, com o *pool* de conexões. No *log*:

```text
Commencing graceful shutdown. Waiting for active requests to complete
Graceful shutdown complete
HikariPool-1 - Shutdown completed.
```

**Medido** no Capítulo 15: 0,37 s, com código de saída 143. O prazo da aplicação precisa caber no de quem a para: o `docker stop` espera 10 s antes do `SIGKILL`. O Capítulo 16 alinha os dois, com 30 s no Spring e `stop_grace_period: 35s` no Compose (Glossário, Desligamento Gracioso). `server.shutdown: immediate` desliga a espera.

### A JVM em contêiner

- **`JAVA_TOOL_OPTIONS`.** Toda JVM lê essa variável de ambiente na partida e a trata como opções da linha de comando. Ela permite ajustar a JVM sem mudar o `ENTRYPOINT` da imagem (que, na forma *exec*, não expande variáveis) e sem reconstruí-la: `docker run -e JAVA_TOOL_OPTIONS=...`. A JVM avisa no início do *log*: `Picked up JAVA_TOOL_OPTIONS: -XX:MaxRAMPercentage=75`.
- **Ergonomia de memória.** Desde o Java 10, a JVM lê o limite de memória do contêiner (dos *cgroups*). Por padrão, o *heap* máximo é 25% dele. `-XX:MaxRAMPercentage=75` eleva a fração e deixa o resto para o que a JVM usa fora do *heap*: classes, pilhas das *threads*, código compilado, *buffers*. **Medido** com `docker run -m 512m`: 128 MiB sem a opção, 384 MiB com ela. Sem limite no contêiner, a fração vale sobre a memória da máquina (11,8 GiB em uma máquina de 16 GB).
- **`-XX:+PrintFlagsFinal`** imprime o valor efetivo de cada opção da JVM, com a origem (`{ergonomic}`, `{command line}`). Combinada com `-version` e um `grep ' MaxHeapSize'`, confere a ergonomia sem subir a aplicação.

---

## Seção A.7 — Operação e Observabilidade (Spring Boot Actuator, Micrometer, Logging e JVM)

O Capítulo 16 prepara a aplicação para ser operada: responder se está viva, contar o que acontece, escrever *logs* que uma máquina consiga ler e se comportar de forma previsível quando a memória acaba. Esta seção reúne as peças do Spring Boot e da JVM que ele usa.

### O Actuator e as propriedades `management.*`

O `spring-boot-starter-actuator` acrescenta à aplicação as **rotas de gestão** (sob `/actuator`) e o Micrometer, a biblioteca de métricas. A dependência `micrometer-registry-prometheus` entra com `<scope>runtime</scope>`, porque nenhuma classe do projeto a menciona: o Spring Boot detecta o registro no *classpath* e cria a rota `/actuator/prometheus`.

Rotas de gestão revelam o interior do sistema e não podem ficar ao lado das rotas públicas. O livro as separa por porta:

```mermaid
flowchart LR
    CLI["Clientes"] --> PA["Porta 8080<br/>API"]
    MON["Sondas e coletor de métricas<br/>rede interna"] --> PG["Porta 8081<br/>gestão"]
    subgraph JVM["Uma JVM, dois Tomcat"]
        PA --> C2["Cadeia @Order(2)<br/>JWT e papéis"]
        PG --> C1["Cadeia @Order(1)<br/>health e prometheus liberados<br/>o resto, negado"]
    end
```

| Propriedade | Efeito |
| :--- | :--- |
| `management.server.port: 8081` | Sobe um segundo Tomcat só para a gestão, na mesma JVM; as rotas do Actuator saem da porta da API |
| `management.endpoints.web.exposure.include: health,prometheus` | Lista de permissão das rotas expostas na web; as demais não existem. O padrão expõe só `health` |
| `management.endpoint.health.probes.enabled: true` | Cria `/actuator/health/liveness` e `/actuator/health/readiness`, que só se ligam sozinhas quando o Spring Boot detecta o Kubernetes |
| `management.endpoint.health.group.readiness.include: readinessState,db` | Acrescenta o indicador do banco ao grupo de prontidão |
| `management.metrics.distribution.percentiles.http.server.requests: 0.95,0.99` | Percentis de latência calculados na aplicação |

Três complementos: a rota de prontidão responde `503` com `{"status":"DOWN"}` quando o grupo não está pronto; para um histograma que possa ser somado entre réplicas, a propriedade é `percentiles-histogram`; e o Spring Boot 3.5 deixa o `heapdump` desligado por padrão (`access=none`), mesmo com a exposição `*`.

### Várias cadeias do Spring Security

O Spring Security protege todas as portas da aplicação, inclusive a de gestão. Em vez de misturar as regras das duas portas, o livro declara **duas cadeias**. Cada `SecurityFilterChain` é um bean, `@Order` define a ordem em que são testadas, e a **primeira** cujo `securityMatcher(...)` reconhece a requisição a atende sozinha:

```java
@Bean
@Order(1)
SecurityFilterChain gestao(HttpSecurity http) throws Exception {
    return http
            .securityMatcher(EndpointRequest.toAnyEndpoint())
            .csrf(x -> x.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(r -> r
                    .requestMatchers(EndpointRequest.to("health",
                            "prometheus")).permitAll()
                    .anyRequest().denyAll())
            .build();
}
```

`EndpointRequest`, do Actuator, reconhece as rotas de gestão na porta e no prefixo configurados: `toAnyEndpoint()` casa com todas, e `to("health", "prometheus")`, com as nomeadas. Uma cadeia sem `securityMatcher` reconhece tudo e, por isso, deve ser a última; é a do Capítulo 10, que passa a ter `@Order(2)`.

### `FilterRegistrationBean`: um filtro em posição escolhida

O identificador de requisição precisa existir antes de qualquer outra coisa, inclusive antes do Spring Security, para que até um `401` o carregue. Um filtro anotado com `@Component` seria registrado pelo Spring Boot com a ordem padrão, **depois** da segurança. O `FilterRegistrationBean` registra um filtro de *servlet* com ordem e tipos de despacho explícitos:

```java
@Bean
FilterRegistrationBean<IdDaRequisicaoFilter> idDaRequisicao() {
    var registro = new FilterRegistrationBean<>(new IdDaRequisicaoFilter());
    registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
    registro.setDispatcherTypes(DispatcherType.REQUEST,
            DispatcherType.ERROR);
    return registro;
}
```

`DispatcherType.ERROR` inclui o filtro no encaminhamento para `/error` (Seção A.3). Compare com a Seção A.2, em que o mesmo tipo de objeto servia para o oposto: impedir o registro de um filtro que só deveria rodar dentro da cadeia de segurança.

**`OncePerRequestFilter` no despacho de erro.** Por padrão, a classe-base não roda no despacho para `/error`, porque `shouldNotFilterErrorDispatch()` devolve `true`. O `IdDaRequisicaoFilter` sobrescreve o método para devolver `false`, e passa a rodar também no erro. Para que o segundo despacho reuse o mesmo identificador, em vez de gerar outro, o filtro o guarda como **atributo da requisição** (`req.setAttribute`), que sobrevive aos despachos, ao contrário do MDC, limpo no `finally`.

### MDC: contexto nos *logs*

Em um servidor com muitas requisições simultâneas, as linhas de *log* de requisições diferentes se intercalam. O **MDC** (*Mapped Diagnostic Context*) do SLF4J associa pares de chave e valor à *thread* corrente, e toda linha de *log* escrita por ela os carrega:

```java
MDC.put(CHAVE, id);
try {
    cadeia.doFilter(req, resp);
} finally {
    MDC.remove(CHAVE);
}
```

`MDC.get(chave)` lê o valor em qualquer ponto da mesma *thread*. O MDC é um `ThreadLocal` (Seção A.1), e o `finally` é a disciplina que esse tipo exige: sem ele, o identificador de uma requisição apareceria nos *logs* da seguinte. O formato estruturado, a seguir, escreve cada chave do MDC como um campo do evento.

### *Logs* estruturados

`logging.structured.format.console` troca o texto livre do *log* por um JSON por evento, em um formato que as ferramentas de coleta entendem: `ecs`, `logstash` ou `gelf`, sem dependências extras, do Spring Boot 3.4 em diante. No livro, é ligado só em produção, pela variável `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`.

`logging.level.<logger>: off` desliga um *logger*. O livro desliga o `org.hibernate.engine.jdbc.spi.SqlExceptionHelper`, que registra em nível de erro todo erro de SQL, inclusive os `409` esperados de uma disputa por horário.

### Métricas próprias com o Micrometer

O Actuator já mede as requisições HTTP, a JVM e o *pool* de conexões. Para contar um evento do domínio, o código pede o `MeterRegistry` que o Spring Boot publica, injetado pelo construtor, e registra um contador:

```java
private static Counter conflitos(MeterRegistry metricas, String tipo) {
    return Counter.builder("reservas.conflitos")
            .description("Reservas recusadas com 409, por tipo")
            .tag("tipo", tipo)
            .register(metricas);
}
```

`register` cria o contador ou reaproveita o que já existe com o mesmo nome e as mesmas etiquetas; `increment()` soma um. No formato do Prometheus, os pontos do nome viram sublinhados, e os contadores ganham o sufixo `_total`: `reservas_conflitos_total{tipo="conflito-de-horario"}`. Registrar o contador no construtor, e não na primeira ocorrência, faz a série existir com zero desde a partida, o que distingue "nenhum conflito" de "métrica ausente".

**`SimpleMeterRegistry` na fatia web.** O `@WebMvcTest` não carrega o Actuator. Um componente que exige `MeterRegistry`, como o `GlobalExceptionHandler`, derruba a fatia até que a configuração de teste declare um `@Bean MeterRegistry` com `new SimpleMeterRegistry()`, que guarda as métricas em memória (Seção A.5).

### O identificador em todas as respostas de erro

`ResponseEntityExceptionHandler.createResponseEntity` é o ponto de extensão por onde passam todas as respostas que a classe-base monta sozinha (o `404` de rota, o `405`, o `415`). O `GlobalExceptionHandler` o sobrescreve para acrescentar o `requestId` a todo `ProblemDetail`, antes de chamar `super`:

```java
@Override
protected ResponseEntity<Object> createResponseEntity(Object corpo,
        HttpHeaders cabecalhos, HttpStatusCode status, WebRequest req) {
    if (corpo instanceof ProblemDetail p) {
        Problemas.comIdDaRequisicao(p);
    }
    return super.createResponseEntity(corpo, cabecalhos, status, req);
}
```

### Segredos em arquivo: `configtree:`

`spring.config.import: optional:configtree:/run/secrets/` lê cada arquivo do diretório como uma propriedade: o nome do arquivo é o nome da propriedade, e o conteúdo é o valor (a quebra de linha final é descartada). É como a aplicação lê os segredos que o orquestrador monta no contêiner, sem que eles passem pelo ambiente do processo. `optional:` ignora o diretório ausente, e variáveis de ambiente têm precedência sobre ele (Seção A.2).

### Versões gerenciadas, e como sobrescrevê-las

O `spring-boot-starter-parent` define a versão de cada dependência que gerencia como uma propriedade do Maven (`tomcat.version`, `jackson-bom.version`, `postgresql.version`). Declarar a propriedade no `<properties>` do projeto troca a versão sem mexer nas dependências:

```xml
<properties>
    <!-- Cap. 16: correções de segurança acima das versões que o
         Spring Boot 3.5.16 gerencia (varredura de 04/12/2026) -->
    <tomcat.version>10.1.62</tomcat.version>
</properties>
```

É um remendo de segurança, e não uma prática de rotina: a combinação sai do conjunto testado pelo Spring Boot. Por isso leva um comentário com data e motivo, para ser removida quando o Spring Boot alcançar a versão.

### A JVM em produção

| Opção ou comando | Para que serve |
| :--- | :--- |
| `-XX:MaxRAMPercentage=45.0` | A fração do limite de memória dada ao *heap*; o valor do livro para 512 MB, **medido** (Glossário, OOMKilled, RSS e NMT) |
| `-XX:+ExitOnOutOfMemoryError` | Termina a JVM no primeiro `OutOfMemoryError`; por padrão, só a *thread* que o recebe morre, e a aplicação segue em estado incerto |
| `-XX:+AlwaysPreTouch` com `-XX:InitialRAMPercentage` igual ao máximo | Faz a memória residente (RSS) incluir o *heap* inteiro desde a partida: o pior caso, para dimensionar o limite |
| `-XX:NativeMemoryTracking=summary` e `jcmd 1 VM.native_memory summary scale=MB` | O NMT mostra quanto a JVM usa fora do *heap*, por categoria |
| `jcmd <pid> GC.heap_dump <arquivo>` | Um *heap dump* sob demanda |
| `-XX:+HeapDumpOnOutOfMemoryError` com `-XX:HeapDumpPath` | Um *heap dump* na falha |
| `-XX:+UseG1GC` | Força o coletor G1 |

Três observações do Capítulo 16 acompanham a tabela:

- **O `jcmd` vem com o JDK.** Em uma imagem só com o JRE, como a do livro, usa-se um contêiner auxiliar com o JDK.
- **O caminho do *heap dump*** precisa ser um diretório gravável pelo usuário do processo; o diretório de trabalho `/app` da imagem do livro pertence ao `root`.
- **A escolha do coletor.** Com menos de 2 processadores ou menos de cerca de 1,8 GB, a JVM escolhe o Serial GC (nas métricas, os coletores `Copy` e `MarkSweepCompact`). O G1 só entra sozinho acima disso (Apêndice B).

---

Este apêndice termina onde o livro termina: nas construções que o Sistema de Reserva de Salas usa. Para ir além delas, os **Próximos Passos de Evolução** de cada capítulo, no [Apêndice B](../apendice-b/), apontam os caminhos.
