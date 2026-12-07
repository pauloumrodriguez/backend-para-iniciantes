# Gabarito do Capítulo 1 — Como a Web e o HTTP Funcionam na Prática

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — A resposta que se perdeu

**a) A segunda chamada recebe `409 Conflict`.**

A primeira chamada foi processada: a reserva 57 passou para `status = CANCELADA`, e o servidor registrou o motivo, o instante e o autor do cancelamento (RN10). Quando a repetição chega, o servidor encontra uma reserva já cancelada, e a RN09 determina que uma reserva cancelada não pode ser cancelada novamente. Pela convenção da Seção 1.5, trata-se de um conflito com o estado atual do recurso: o pedido seria válido em outro momento, mas colide com algo que já aconteceu. A resposta vem no formato `ProblemDetail`, com `"status": 409` e `"regra": "RN09"`.

Um detalhe de precedência: o `status` da reserva é verificado antes do tempo. Mesmo que a reserva 57 já estivesse encerrada no momento da repetição, a resposta continuaria sendo `409`, e não `422`.

**b) Não há violação de idempotência.**

Pela definição adotada no capítulo, uma operação é idempotente quando o **efeito no estado do servidor** é o mesmo, seja ela executada uma ou várias vezes. Respostas diferentes não importam. Compare os dois momentos:

- depois da primeira chamada: reserva 57 `CANCELADA`, com o motivo, o instante e o autor da primeira chamada;
- depois da segunda: exatamente o mesmo estado. A repetição foi recusada antes de gravar qualquer coisa, e nem o motivo foi sobrescrito (o que aconteceria mesmo se o segundo corpo trouxesse um motivo diferente).

É o mesmo comportamento do `DELETE`, que a especificação classifica como idempotente embora responda `204` na primeira chamada e `404` nas seguintes.

A consequência prática para o aplicativo de Rafael é que um `409` com `regra: "RN09"`, recebido **após uma repetição**, provavelmente não é uma falha: é a confirmação de que a primeira tentativa funcionou. Antes de mostrar uma mensagem de erro, o aplicativo deve consultar `GET /api/v1/reservas/57`. Se a resposta trouxer `"status": "CANCELADA"` com o motivo que o próprio Rafael informou, o cancelamento foi bem-sucedido. Se o motivo for outro, alguém (um administrador, por exemplo) cancelou a reserva antes, e é isso que o aplicativo deve informar.

**c) Repetir o `POST` não cria uma duplicata, mas produz um erro enganoso.**

Se a primeira tentativa já tinha criado a reserva (digamos, a reserva 58), a repetição pede a criação de **outra** reserva, para a mesma sala e o mesmo intervalo. A RN07 proíbe duas reservas `CONFIRMADA` sobrepostas na mesma sala, e a repetição recebe `409 Conflict` com `regra: "RN07"`, em conflito com a reserva do próprio Rafael. O sistema permanece íntegro, mas o aplicativo mostra "horário ocupado" a quem acabou de conseguir o horário. O efeito colateral mais provável é Rafael procurar outra sala e reservá-la também, deixando a reserva 58 bloqueando uma sala que ninguém vai usar.

Note que a proteção é **acidental**: vem de uma regra de negócio, e não do verbo. Na nossa API, os outros `POST` também têm proteções naturais (`POST /api/v1/salas` esbarra na unicidade do nome; `POST /api/v1/auth/registrar`, na RN01), mas um `POST` sem uma regra equivalente criaria uma duplicata a cada repetição.

Um comportamento mais adequado para o cliente:

1. **Não repetir um `POST` às cegas.** Repetições automáticas são seguras para verbos idempotentes (`GET`, `PUT` e, no nosso sistema, os `PATCH`), mas não para o `POST`.
2. **Diante de um resultado incerto, consultar o estado.** Chamar `GET /api/v1/reservas/minhas` (ordenada por `inicio`, do mais recente para o mais antigo) e procurar uma reserva com o mesmo `salaId`, `inicio` e `fim`. A comparação deve ser feita entre **instantes**, e não entre strings, porque a API devolve as datas no _offset_ institucional, possivelmente com um texto diferente do enviado (regra 3 da Seção 1.6).
3. **Decidir com base no que encontrou.** Se a reserva existe, a operação teve sucesso: o aplicativo exibe a reserva encontrada e usa seu `id`. Se não existe, reenviar o `POST` é seguro.
4. **Interpretar um `409` com `regra: "RN07"` após uma repetição** como um possível conflito consigo mesmo, e verificar a lista de reservas antes de dizer ao usuário que o horário está ocupado.

### Pergunta 2 — Classificando respostas

| Situação                                                   | Resposta                   | Justificativa                                                                                                                                                                                                                                                                                                                                            |
| :--------------------------------------------------------- | :------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| a) `"numeroParticipantes": 0`                              | `400 Bad Request`          | A mensagem falha na primeira pergunta da Seção 1.5: um número de participantes menor que 1 é inválido em qualquer circunstância, e isso pode ser verificado olhando apenas a mensagem, sem consultar a sala.                                                                                                                                             |
| b) Sábado, `2026-12-12`, das `10:00` às `11:00` (`-03:00`) | `422 Unprocessable Entity` | A mensagem é impecável: datas com _offset_, no futuro (RN03) e com uma hora de duração (RN04). Mas `2026-12-12` é um sábado (o dia 7 é uma segunda-feira), e a janela de funcionamento admite apenas dias úteis: regra de negócio violada, `regra: "RN05"`.                                                                                              |
| c) Cancelar uma reserva já cancelada                       | `409 Conflict`             | O pedido colide com algo que já aconteceu: o cancelamento anterior (RN09). É exatamente o cenário da Pergunta 1.                                                                                                                                                                                                                                         |
| d) `GET /api/v1/reservas/42` com token expirado            | `401 Unauthorized`         | A identidade não está comprovada. A resposta traz `WWW-Authenticate: Bearer`, e o cliente precisa autenticar-se de novo (`POST /api/v1/auth/login`) e repetir a requisição. O servidor nem chega a verificar se a reserva 42 existe ou a quem pertence: responder `404` ou `403` a quem ainda não provou quem é revelaria informações a um desconhecido. |
| e) Reagendar uma reserva em andamento                      | `422 Unprocessable Entity` | Pela RN09, uma reserva em andamento (`inicio <= agora < fim`) não pode ser reagendada, embora possa ser cancelada antecipadamente. É uma regra sobre a fase da reserva, e não um conflito com outra operação. Se a reserva estivesse também cancelada, a resposta seria `409`, porque o `status` é verificado antes do tempo.                            |
| f) `ROLE_USER` em `PATCH /api/v1/salas/3/status`           | `403 Forbidden`            | O usuário está autenticado (o servidor sabe quem ele é), mas a rota exige `ROLE_ADMIN`. Se o token estivesse ausente ou inválido, a resposta seria `401`, porque a autenticação é avaliada antes da autorização.                                                                                                                                         |

**Em qual caso uma regra de negócio é aplicada, mas a resposta não é `422`?**

O caso central é o **(a)**. A exigência de pelo menos um participante faz parte da RN13 (lotação da sala), e ainda assim a resposta é `400`. A RN13 tem duas metades de natureza diferente:

- o **limite inferior** (`numeroParticipantes >= 1`) pode ser verificado só com a mensagem, porque zero participantes não faz sentido em nenhum estado do sistema. É uma validação de **forma**, que o servidor faz antes de qualquer consulta: `400`;
- o **limite superior** (`numeroParticipantes <= capacidade da sala`) depende de um dado que a mensagem não carrega, a capacidade da sala, lida do banco. É uma validação de **regra de negócio**: `422`.

A lição é que a fronteira entre `400` e `422` não é "existe uma regra de negócio envolvida?", e sim "**a violação pode ser detectada olhando apenas a mensagem?**". Uma mesma regra pode ter partes dos dois lados da fronteira.

O caso **(c)** acrescenta uma segunda lição. A RN09 produz `409` quando a reserva já foi cancelada e `422` quando ela está em andamento ou encerrada (caso **e**). O código de status classifica a **natureza do obstáculo** (um conflito com o que já aconteceu ou uma regra sobre o pedido), e não o número da regra. É por isso que o `ProblemDetail` carrega o campo `regra`: o status diz como reagir; a `regra` diz exatamente o que aconteceu.

### Pergunta 3 — A memória que parecia inofensiva

**a) A requisição chega a uma instância que não conhece o token.**

O mapa vive apenas na memória da instância que processou o _login_. Se a requisição seguinte cair em outra instância, há duas possibilidades, e ambas são ruins:

- **a instância recusa a requisição com `401`.** Com três instâncias e uma distribuição uniforme, cerca de duas em cada três requisições falham, e o usuário parece ser "deslogado" ao acaso;
- **a instância recorre à verificação normal** (assinatura do token mais consulta ao banco). Nesse caso, o mapa não economiza nada nas outras instâncias, e o único efeito da proposta é a inconsistência descrita no item (b).

Para que o mapa "funcione", seria preciso afinidade de sessão (com carga mal distribuída, e todos os usuários de uma instância perdendo o acesso a cada reinício ou implantação) ou um armazenamento compartilhado (um componente do qual toda requisição passaria a depender). Em outras palavras, a proposta reintroduz, disfarçado de otimização, exatamente o **estado de sessão** que o modelo _stateless_ foi escolhido para evitar.

**b) A RN12 fica comprometida, mesmo com uma única instância.**

A RN12 exige que um usuário desativado perca o acesso **imediatamente**, na requisição seguinte. Com o mapa, a instância responde "quem é este token" a partir da memória, sem consultar o banco. Cenário concreto: no último dia de um contrato, às 10h, um administrador desativa a conta de um colaborador (`PATCH /api/v1/usuarios/{id}/status`). O colaborador, com um token ainda válido e já presente no mapa, continua criando, reagendando e cancelando reservas até o token expirar ou a instância reiniciar. O mesmo vale para o papel: as autoridades viriam da memória, e não do banco.

Corrigir isso exigiria invalidar a entrada do mapa no momento da desativação, em **todas** as instâncias, o que significa coordenar as instâncias entre si: um problema bem mais difícil do que aquele que a proposta tenta resolver. E o ganho seria pequeno, porque a consulta evitada é uma leitura por chave indexada, barata (Análise de _Trade-offs_ da Seção 1.4). Um _cache_ com tempo de vida curto reduziria a janela de exposição, mas não a eliminaria, e "imediatamente" é o que a RN12 exige.

**c) Estado de sessão e estado dos recursos.**

- **Estado de sessão** é a memória da conversa com um cliente específico. Exemplos: "o usuário 2 fez _login_ às 9h na instância A", o próprio mapa "token → usuário" da proposta, ou "o cliente está vendo a página 2 da lista de reservas". Um servidor _stateless_ não guarda nada disso entre requisições: na nossa API, a identidade viaja no cabeçalho `Authorization` e a página viaja na _query string_ (`?page=1&size=20`).
- **Estado dos recursos** é o estado do domínio. Exemplos: a reserva 42 está `CONFIRMADA` para a sala 3, na segunda-feira, das 10h às 11h; a sala 3 está ativa; o usuário 2 está ativo, com papel `ROLE_USER`. Esse estado vive no PostgreSQL e é compartilhado por todas as instâncias.

Um teste prático para distinguir os dois: **se a instância que atendeu a última requisição desaparecer agora, algo se perde?** Se sim, havia estado de sessão guardado no servidor.

### Pergunta 4 — Um parceiro em Paris

**a) O `+` da _query string_ foi lido como espaço.**

Em _query strings_, o caractere `+` é tradicionalmente interpretado como um espaço codificado. O servidor recebeu `inicio=2026-12-07T14:00:00 01:00`, que não é uma data ISO-8601 válida, e respondeu `400` (um `ProblemDetail` sem o campo `regra`, porque o problema é de forma, e não de negócio). A correção é codificar o sinal como `%2B`:

```http
GET /api/v1/salas/disponiveis
    ?inicio=2026-12-07T14:00:00%2B01:00
    &fim=2026-12-07T15:00:00%2B01:00
```

Na prática, o melhor caminho é deixar que a biblioteca HTTP do cliente monte e codifique os parâmetros, em vez de concatenar strings à mão. Também seria válido enviar os mesmos instantes com outro _offset_, como `2026-12-07T13:00:00Z` ou `2026-12-07T10:00:00-03:00`. No corpo JSON, esse problema não existe.

**b) O intervalo corresponde a segunda-feira, das 10h às 11h, em São Paulo.**

`14:00+01:00` equivale a `13:00Z`, que equivale a `10:00-03:00`; da mesma forma, `15:00+01:00` corresponde a 11h em São Paulo. A janela de funcionamento é verificada no relógio de São Paulo porque descreve **quando as salas podem ser usadas**, e as salas ficam em São Paulo: o horário que importa é o do lugar, e não o de quem pede. Avaliar a RN05 no relógio do cliente produziria os dois erros possíveis:

- uma reserva das 21h às 22h em Paris (17h às 18h em São Paulo, com o prédio aberto) seria **recusada** sem motivo;
- uma reserva das 9h às 10h em Paris (5h às 6h em São Paulo, com o prédio fechado) seria **aceita** indevidamente.

**c) "Assumir o horário de Brasília" troca um erro barulhento por um erro silencioso.**

Imagine que a API aceite datas sem _offset_ e as interprete no fuso institucional. Um desenvolvedor da equipe de Paris, pensando no próprio relógio, envia `"inicio": "2026-12-07T14:00:00"` querendo dizer 14h em Paris (10h em São Paulo). A API lê 14h em São Paulo (18h em Paris). A reserva passa por todas as regras (é segunda-feira, está dentro da janela de funcionamento, está no futuro, dura uma hora) e é criada **sem nenhum erro, no horário errado**. Na segunda-feira, a equipe se conecta à sala às 14h de Paris e pode encontrá-la ocupada por outra reunião, enquanto o horário reservado, quatro horas depois, bloqueia a sala para quem realmente precisava dela. O defeito só aparece no dia, e ninguém sabe de onde veio.

Com o _offset_ obrigatório, o mesmo engano teria produzido um `400` já no primeiro teste de integração, quando corrigi-lo custa minutos. Há ainda dois argumentos estruturais: o significado do contrato passaria a depender de uma configuração do servidor (se a instituição mudar o fuso institucional, por exemplo ao abrir uma unidade em outro estado, todos os clientes mudam de significado sem perceber); e "horário de Brasília" é, ele próprio, uma expressão ambígua, que já designou mais de um _offset_ ao longo dos anos de horário de verão.

**d) O parâmetro `data` não é um instante: é um dia do calendário.**

`?data=2026-12-07` significa "o dia 7 de dezembro no calendário da instituição", isto é, de meia-noite a meia-noite em São Paulo. Uma data civil não aponta para um ponto da linha do tempo, e sim para um período definido pelo fuso institucional, que o servidor já conhece. Exigir um _offset_ não faria sentido, porque "7 de dezembro às `-03:00`" não designa nada. A regra da Seção 1.6 é precisamente esta: **todo instante precisa de _offset_**, e não toda data.

Para a equipe de Paris, isso é exatamente o desejado: a agenda é da sala, e a sala vive no calendário de São Paulo. Os horários das reservas listadas, por outro lado, são instantes, e chegam com o _offset_ institucional (`-03:00`); se quiser exibi-los no horário de Paris, o cliente faz a conversão.

### Próximos Passos de Evolução

- **Chaves de idempotência para o `POST`.** O cabeçalho `Idempotency-Key`, em processo de padronização na IETF, torna seguro repetir um `POST /api/v1/reservas`: o servidor guarda cada chave já processada com a resposta original e, diante de uma repetição, devolve essa resposta em vez de executar de novo. Implementá-lo exige decidir onde as chaves ficam armazenadas, por quanto tempo valem e como tratar duas requisições simultâneas com a mesma chave (Caixa-Preta Consciente da Seção 1.3).
- **Requisições condicionais com `ETag` e `If-Match`.** O servidor pode identificar cada versão de uma representação com um `ETag`, e o cliente pode condicionar um `PUT` a essa versão. Se a reserva mudou desde a última leitura do cliente, a resposta é `412 Precondition Failed`, e o cliente sabe que estava trabalhando com dados desatualizados. É um controle de concorrência no nível do HTTP, complementar ao lock pessimista que o livro adota dentro do servidor (Capítulo 11).
- **`404` anti-enumeração.** A alternativa ao `403` para reservas de terceiros, discutida nas Caixas de Destaque dos Capítulos 9 e 11.
