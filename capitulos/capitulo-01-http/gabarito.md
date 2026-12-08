# Gabarito do Capítulo 1 — Como a Web e o HTTP Funcionam na Prática

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — A resposta que se perdeu

**a) A segunda chamada recebe `409 Conflict`, com `"regra": "RN09"`.**

A primeira chamada foi processada: a reserva 57 está `CANCELADA`, com o motivo, o instante e o autor registrados (RN10). A repetição encontra uma reserva que já foi cancelada, e uma reserva cancelada não pode ser cancelada de novo. Pela fronteira da Seção 1.5, o pedido era razoável e colide com algo que já aconteceu: é um conflito com o estado atual, e não uma regra violada pelo pedido em si.

**b) Não viola.**

A idempotência fala do **estado em que o servidor fica**, e não das respostas. Depois da primeira chamada, a reserva 57 está cancelada, com o motivo, o instante e o autor da primeira chamada. Depois da segunda, o estado é exatamente o mesmo: a repetição foi recusada antes de gravar qualquer coisa, e nem o motivo foi sobrescrito, mesmo que o segundo corpo trouxesse outro. Respostas diferentes (`204` e depois `409`) não importam, como no `DELETE`, que responde `204` e depois `404` e é idempotente.

Para o aplicativo de Rafael, um `409` com `RN09` recebido **depois de uma repetição** quase sempre confirma que a primeira tentativa funcionou. Antes de mostrar um erro, o aplicativo consulta `GET /api/v1/reservas/57`: se a reserva está cancelada com o motivo que o próprio Rafael informou, deu certo. Se o motivo é outro, alguém cancelou antes, e é isso que o aplicativo deve dizer.

**c) A repetição não cria uma duplicata, mas produz um erro enganoso.**

Se a primeira tentativa criou a reserva (digamos, a 58), a repetição pede **outra** reserva, para a mesma sala e o mesmo intervalo. A RN07 proíbe duas reservas confirmadas que se sobrepõem na mesma sala, e a repetição recebe `409` com `"regra": "RN07"`: um conflito com a reserva do próprio Rafael. O sistema continua íntegro, mas o aplicativo mostra "horário ocupado" a quem acabou de conseguir o horário. O efeito colateral provável é Rafael reservar outra sala, e a 58 bloquear uma sala que ninguém vai usar.

A proteção é **acidental**: vem de uma regra de negócio, e não do verbo. Um `POST` sem uma regra equivalente criaria uma duplicata a cada repetição.

**d) Diante de um resultado incerto, consultar antes de repetir.**

1. **Não repetir um `POST` às cegas.** Repetições automáticas são seguras para verbos idempotentes (`GET`, `PUT` e, no nosso sistema, os `PATCH`, que declaram um estado desejado), e não para o `POST`.
2. **Consultar o estado.** Chamar `GET /api/v1/reservas/minhas` e procurar uma reserva com a mesma sala, o mesmo início e o mesmo fim. A comparação é entre **instantes**, e não entre textos, porque a API devolve as datas no *offset* institucional, possivelmente com um texto diferente do enviado (regra 3 da Seção 1.6).
3. **Decidir pelo que encontrou.** Se a reserva existe, a operação teve sucesso, e o aplicativo usa o `id` dela. Se não existe, reenviar é seguro.
4. **Ler um `409` com `RN07` depois de uma repetição como um possível conflito consigo mesmo**, e conferir a lista antes de dizer ao usuário que o horário está ocupado.

A solução do lado do servidor é a chave de idempotência da Caixa-Preta Consciente da Seção 1.3, listada nos próximos passos.

### Pergunta 2 — Classificando respostas

| Situação | Resposta | Justificativa |
| :--- | :--- | :--- |
| a) `"numeroParticipantes": 0` | `400 Bad Request` | A mensagem falha na primeira pergunta da Seção 1.5. Zero participantes é inválido em qualquer sala, e basta olhar a mensagem para saber. A resposta é `requisicao-invalida`, sem o campo `regra`. |
| b) Sábado, das 10h às 11h | `422 Unprocessable Entity` | A mensagem pode ser lida: datas com *offset*, no futuro, uma hora de duração. Mas sábado está fora do horário de funcionamento, que só admite dias úteis: uma regra de negócio violada, `"regra": "RN05"`. |
| c) Cancelar uma reserva já cancelada | `409 Conflict` | O pedido colide com o cancelamento anterior, que já aconteceu (RN09). É o cenário da Pergunta 1. |
| d) `GET /api/v1/reservas/42` com *token* expirado | `401 Unauthorized` | A identidade não está comprovada. A resposta traz `WWW-Authenticate: Bearer`, e o cliente se autentica de novo. O servidor nem procura a reserva 42: dizer `404` ou `403` a quem ainda não provou quem é revelaria algo a um desconhecido. |
| d) A mesma requisição, de outro usuário comum, com *token* válido | `403 Forbidden` | Agora o servidor sabe quem pede, e por isso recusa: a reserva 42 é de Marina, e só o dono ou um administrador a consulta, `"regra": "RN08"`. Um administrador receberia `200`. |

Dois detalhes. Em (a), o número de participantes pertence à RN13, e a resposta ainda assim é `400`: a metade "pelo menos 1" se confere só com a mensagem, e a metade "no máximo a capacidade" exige ler a sala, e por isso dá `422`. A fronteira entre `400` e `422` não é "há uma regra de negócio envolvida?", e sim **"a violação aparece olhando só a mensagem?"**. Em (d), a ordem importa: a autenticação é conferida antes da autorização, e um `403` só existe para quem já passou pelo `401`. A troca do `403` pelo `404`, para não confirmar que a reserva existe, é discutida no Capítulo 10.

### Pergunta 3 — A memória que parecia inofensiva

**a) A instância seguinte não conhece o *token*.**

O mapa vive na memória da instância que processou o *login*. Se a requisição seguinte cai em outra, há dois desfechos, e os dois são ruins:

- **a instância recusa com `401`.** Com três instâncias e distribuição uniforme, cerca de duas em cada três requisições falham, e o usuário parece "deslogado" ao acaso;
- **a instância recorre à verificação normal** (assinatura e consulta ao banco). O mapa não economiza nada nas outras duas, e o único efeito da proposta é o problema do item b.

Para o mapa "funcionar", seria preciso prender cada cliente a uma instância, ou mover o mapa para um armazenamento compartilhado. São exatamente os remédios da sessão na memória, com os custos da Seção 1.4: a proposta reintroduz, como otimização, o estado de sessão que o servidor *stateless* foi escolhido para evitar.

**b) A desativação imediata de uma conta (RN12).**

Um usuário desativado precisa perder o acesso na requisição seguinte, e não quando o *token* expirar. Com o mapa, a instância responde "quem é este *token*" pela memória, sem consultar o banco. Cenário: no último dia de um contrato, às 10h, um administrador desativa a conta de um colaborador. O colaborador, com o *token* ainda válido e já no mapa, continua criando e cancelando reservas até o *token* expirar ou a instância reiniciar. O mesmo vale para o papel: as permissões viriam da memória, e não do banco.

O ganho seria pequeno, porque a consulta evitada é uma leitura por chave, barata (Análise de *Trade-offs* da Seção 1.4).

**c) Estado de sessão e estado dos recursos.**

- **Estado de sessão** é a memória da conversa com um cliente: "Marina fez *login* às 9h na instância A", o próprio mapa da proposta, "o cliente está na página 2 da lista". Um servidor *stateless* não guarda nada disso entre requisições: a identidade viaja no cabeçalho `Authorization`, e a página viaja na *query string*.
- **Estado dos recursos** é o estado do domínio: a reserva 42 está confirmada para a sala 3, na segunda-feira, das 10h às 11h; a conta de Marina está ativa, com papel de usuária comum. Vive no banco, compartilhado por todas as instâncias.

Um teste prático: **se a instância que atendeu a última requisição desaparecer agora, algo se perde?** Se sim, havia estado de sessão no servidor.

**d) Depende do que acontece quando a entrada falta, e o problema do item b continua.**

Pelo teste do item c: se a instância que não encontra o *token* responde `401`, o mapa é a **única** cópia daquela informação, e perdê-lo desconecta o usuário. É estado de sessão. Se a instância recorre à verificação normal, o mapa é uma **cópia** de algo que vive no banco, que pode ser jogada fora e refeita. É um *cache*.

Como *cache*, o problema muda de natureza: não é mais *onde* o estado vive, e sim *quão velha* pode estar a cópia. Com uma instância só, há conserto: a operação que desativa a conta apaga a entrada do mapa no mesmo processo, e a RN12 volta a valer, desde que **todo** caminho que muda a conta faça o mesmo (um esquecido, e a falha volta em silêncio). Com três instâncias, a desativação acontece em uma e precisa apagar a entrada nas outras duas, o que exige coordenação entre instâncias. Um tempo de vida curto diminui a janela, mas não a fecha, e "imediatamente" é o que a regra pede. Para economizar uma leitura por chave, o preço não compensa.

### Pergunta 4 — Um parceiro em Paris

**a) `400 Bad Request`, do tipo `requisicao-invalida`, sem o campo `regra`.**

Sem *offset*, `2026-12-07T14:00:00` é uma leitura de relógio sem lugar: pode ser 14h em Paris, em São Paulo ou no UTC, três instantes diferentes. A API não adivinha (Seção 1.6), e o corpo nem chega às regras de negócio: o problema é de forma. O detalhe da resposta diz o que fazer: o campo `inicio` deve ser um instante ISO-8601 com *offset*, como `2026-12-07T10:00:00-03:00`.

**b) Segunda-feira, das 10h às 11h, em São Paulo.**

`14:00+01:00` é `13:00Z`, que é `10:00-03:00`; o fim, `15:00+01:00`, corresponde às 11h de São Paulo. O horário de funcionamento é conferido no relógio de São Paulo porque descreve **quando as salas podem ser usadas**, e as salas ficam em São Paulo: importa o horário do lugar, e não o de quem pede. Conferir no relógio do cliente produziria os dois erros possíveis:

- uma reserva das 21h às 22h em Paris (17h às 18h em São Paulo, prédio aberto) seria **recusada** sem motivo;
- uma das 9h às 10h em Paris (5h às 6h em São Paulo, prédio fechado) seria **aceita**.

**c) A suposição troca um erro barulhento por um silencioso.**

Um desenvolvedor de Paris envia `"inicio": "2026-12-07T14:00:00"` pensando em 14h de Paris (10h em São Paulo). A API lê 14h em São Paulo, 18h em Paris. O pedido passa por todas as regras (dia útil, dentro do horário, no futuro, uma hora) e a reserva é criada **sem erro, no horário errado**. Na segunda-feira, a equipe se conecta às 14h de Paris e encontra a sala ocupada por outra reunião, enquanto o horário reservado, quatro horas depois, bloqueia a sala para quem precisava dela. O defeito aparece no dia, e ninguém sabe de onde veio. Com o *offset* obrigatório, o mesmo engano teria dado `400` no primeiro teste.

Há ainda dois argumentos. O significado do contrato passaria a depender de uma configuração do servidor: se o fuso institucional mudasse, todos os clientes mudariam de significado sem perceber. E "horário de Brasília" é, ele próprio, ambíguo: já designou mais de um *offset*, nos anos de horário de verão.

**d) Porque `data` não é um instante: é um dia do calendário.**

`?data=2026-12-07` significa "o dia 7 de dezembro no calendário da instituição", de meia-noite a meia-noite em São Paulo. Um dia civil não aponta para um ponto da linha do tempo, e sim para um período, definido pelo fuso institucional, que o servidor já conhece. A regra da Seção 1.6 é **todo instante precisa de *offset***, e não toda data. Os horários das reservas listadas na agenda, por outro lado, são instantes, e chegam com o *offset* institucional; para exibi-los no horário de Paris, o cliente converte.

### Próximos Passos de Evolução

- **Chaves de idempotência para o `POST`.** Com o cabeçalho `Idempotency-Key`, em padronização na IETF, repetir `POST /api/v1/reservas` fica seguro: o servidor guarda cada chave processada com a resposta original e, diante de uma repetição, devolve essa resposta em vez de executar de novo. Exige decidir onde as chaves ficam, por quanto tempo valem e o que fazer com duas requisições simultâneas com a mesma chave (Caixa-Preta Consciente da Seção 1.3).
- **Requisições condicionais com `ETag` e `If-Match`.** O servidor identifica cada versão de uma representação com um `ETag`, e o cliente condiciona um `PUT` a essa versão. Se a reserva mudou desde a última leitura, a resposta é `412 Precondition Failed`. É um controle de concorrência no nível do HTTP, complementar às travas que o Capítulo 8 usa dentro do servidor.
- **`404` no lugar do `403` para a reserva de outra pessoa**, para não confirmar a um curioso quais identificadores existem. O Capítulo 10 discute a troca.
