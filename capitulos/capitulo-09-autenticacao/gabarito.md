# Gabarito do Capítulo 9 — Autenticação e Controle de Acesso (Spring Security, BCrypt e JWT)

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam a cadeia de filtros da Seção 9.1, o _token_ e o `JwtService` da Seção 9.3, o filtro e as regras de acesso da Seção 9.4 e os dois caminhos de erro da Seção 9.5. Os resultados citados foram reproduzidos no projeto real, com as versões do capítulo (Spring Boot 3.5, Spring Security 6.5, JJWT 0.13 e PostgreSQL 16), inclusive alguns que o capítulo não mostrou: um _token_ forjado com o segredo, a troca do segredo, a queda do banco durante a consulta da RN12 e o tempo de _login_ nas duas configurações do provedor. Os identificadores seguem os do capítulo: o administrador é o usuário 1, Marina é a 2 e Carlos é o 3.

### Pergunta 1 — O segredo vazado

A pergunta mede um segredo pelo que ele permite fazer. A lição: **a chave de assinatura não é a credencial de uma conta; é a fábrica de credenciais de todas elas**.

**a) O que se consegue fazer com o segredo, e por que a RN12 não ajuda.**

Com o segredo, qualquer pessoa emite _tokens_ que o sistema não distingue dos seus. A assinatura HS256 é um HMAC (Caixa-Preta Consciente da Seção 9.3): o servidor confere se a etiqueta foi calculada com a chave, e quem tem a chave calcula a etiqueta de qualquer conteúdo. Não é preciso nem a aplicação nem o JJWT. No projeto, um _script_ de dez linhas em Python, que só conhecia o segredo, montou um _token_ com `sub` igual a `admin@empresa.example` e `exp` um ano à frente, e o sistema o aceitou sem ressalvas:

```text
GET /api/v1/auth/me                 (token forjado, exp em um ano)
HTTP/1.1 200
{"id":1,"nome":"Administrador","email":"admin@empresa.example",
 "papel":"ROLE_ADMIN"}

PATCH /api/v1/usuarios/2/status     {"ativo": false}   (mesmo token)
HTTP/1.1 204
```

Marina perdeu o acesso na requisição seguinte e só o recuperou porque o experimento a reativou com o mesmo _token_. Siga o _token_ forjado pelo filtro da Seção 9.4, e cada verificação passa. A assinatura confere, porque foi calculada com a chave certa. O `exp` está no futuro, porque quem forjou o escolheu. A conta do `sub` existe e está ativa. O filtro, então, monta o contexto com o papel **lido do banco**: `ROLE_ADMIN`.

A RN12 faz exatamente o que promete: impede que uma conta **desativada** continue agindo. Ela não foi feita para impedir que alguém fale em nome de uma conta **ativa**, e é isso que o segredo permite. Ler o papel do banco também não ajuda, porque o atacante escolhe a conta, e o banco lhe entrega o papel dela. O que ainda é recusado é pouco: um _token_ forjado para um e-mail sem conta recebeu `401 nao-autenticado` no experimento, e um _token_ para uma conta desativada receberia `401 usuario-desativado`.

Um detalhe costuma surpreender: a validade de duas horas não limita o estrago. Ela é uma política do **emissor** (`reservas.jwt.validade`), e não uma regra do **leitor**: o `JwtService` confere o `exp` que vem no _token_, e quem tem o segredo escreve o `exp` que quiser. Conferir também o `iat` não resolveria, porque quem forja também o escreve. Nada no conteúdo do _token_ protege contra quem tem a chave.

O que o segredo **não** entrega também importa para dimensionar o incidente: as senhas. Os _hashes_ BCrypt estão no banco e não dependem da chave do _token_; ninguém aprende a senha de Marina com ela. O dano é tudo o que se pode fazer pela API, em nome de qualquer conta ativa, enquanto a chave valer.

**b) O que a equipe deve fazer, e o efeito colateral para os usuários.**

A primeira ação não espera a investigação: **trocar o segredo**. Entre os _tokens_ em circulação, não há como separar os legítimos dos forjados, porque todos foram assinados com a mesma chave, e a ausência de sinais de abuso não prova que ele não aconteceu. A troca tem três passos:

1. Gerar uma chave nova, com `openssl rand -base64 32`, e substituir `RESERVAS_JWT_SEGREDO` em todo ambiente que usava a chave vazada.
2. Reiniciar **todas** as instâncias. Cada instância lê a chave na partida e a guarda na memória, no `JwtService`; uma instância esquecida com a chave antiga continua aceitando os _tokens_ forjados.
3. Conferir o resultado. No projeto, a troca produziu exatamente o efeito esperado:

```text
antes da troca:   GET /auth/me (token de Marina)    → 200
depois da troca:  GET /auth/me (o mesmo token)      → 401 nao-autenticado
                  GET /auth/me (o token forjado)    → 401 nao-autenticado
                  POST /auth/login (Marina)         → 200, token novo
```

O efeito colateral está na segunda linha: todos os _tokens_ emitidos deixam de conferir, e **todos os usuários fazem _login_ de novo**. É o efeito desejado, e não um defeito: a troca invalida os _tokens_ forjados justamente porque invalida todos. O desenho do livro torna esse preço pequeno. Sem _refresh tokens_, não há mais nada a revogar, e o pior caso é um _login_ a mais por usuário; as senhas continuam as mesmas, porque o segredo do _token_ não participa do _hash_ delas.

Depois da troca, a investigação e a causa:

- **O que foi feito com contas de administrador durante a exposição.** A janela começa quando o _log_ ficou legível, e não quando alguém o notou. Os rastros da RN10 ajudam (contas com `atualizado_em` dentro da janela, cancelamentos com `cancelado_por_id` e `cancelado_em`), mas têm um limite incômodo: uma ação feita com um _token_ forjado em nome do administrador aparece no banco **como ação do administrador**. O sistema registra quem o _token_ diz ser, e não quem o enviou. Os Próximos Passos voltam a esse ponto.
- **O mesmo _log_ pode ter outros segredos.** Um _pipeline_ que imprimiu `RESERVAS_JWT_SEGREDO` pode ter impresso `DB_SENHA`; cada segredo exposto segue o mesmo tratamento.
- **A causa.** O defeito não é o vazamento, e sim um processo que permitiu imprimir um segredo. No _pipeline_, a regra é que a ferramenta de integração contínua mascare os valores registrados como secretos. Na aplicação, o Capítulo 14 trata do resto: segredos nunca aparecem em _logs_ (Seção 14.4) e, em produção, saem das variáveis de ambiente e chegam como arquivos montados (Seção 14.1), com um cofre de segredos, que registra os acessos e troca os valores periodicamente, como passo seguinte.

**c) Por que o segredo é muito mais grave que um _token_ de Marina.**

|                   | Um _token_ de Marina                                                               | O segredo                                                                 |
| :---------------- | :--------------------------------------------------------------------------------- | :------------------------------------------------------------------------ |
| Contas alcançadas | só a de Marina                                                                     | todas as ativas, administradores inclusive                                |
| Papel             | `ROLE_USER`                                                                        | o de cada conta escolhida, inclusive `ROLE_ADMIN`                         |
| Prazo             | até o `exp`, no máximo duas horas                                                  | sem prazo, até a troca; e o `exp` é escolhido por quem forja              |
| Como encerrar     | esperar a expiração ou desativar a conta (RN12), com efeito na requisição seguinte | trocar o segredo e reiniciar todas as instâncias; todos refazem o _login_ |

Um _token_ roubado é uma credencial: vale para uma conta, por um tempo curto, e a RN12 oferece um freio de emergência. Desativar a conta de Marina tem um efeito colateral para ela, e uma armadilha: reativá-la antes do `exp` devolveria a validade ao _token_ roubado, como o capítulo mostrou com Carlos; revogar um _token_ específico fica para os Próximos Passos. O segredo, por outro lado, produz credenciais: vale para todas as contas, sem prazo, e o único freio é a troca, que atinge todos os usuários. É por essa assimetria que o livro trata o segredo com mais rigor do que qualquer outra configuração: pelo menos 256 _bits_ aleatórios, nenhum valor padrão, nunca no repositório, nunca em _logs_, e o algoritmo fixado no código (`Jwts.SIG.HS256`), para que nem o tamanho da chave nem o cabeçalho do _token_ decidam por ele.

### Pergunta 2 — A senha errada que revela demais

A lição: **uma resposta de erro responde a uma pergunta, e qualquer pessoa pode fazer a pergunta**. Antes de decidir o que uma recusa diz, vale perguntar a quem ela diz.

**a) O que a configuração padrão responderia, e por quê.**

`401 usuario-desativado`, com `"regra": "RN12"`, **para qualquer senha**. O `DaoAuthenticationProvider` executa três passos depois de carregar a conta: as verificações **prévias** (conta bloqueada, desativada ou expirada), a conferência da senha e as verificações **posteriores** (credenciais expiradas). Na configuração padrão, a conta de Carlos é recusada no primeiro passo, e a `DisabledException` sobe antes de a senha importar. Na lógica do _framework_, a ordem faz sentido: uma conta que não pode entrar não tem por que ter a senha conferida, e a mensagem precisa ajuda o usuário legítimo. O problema é que a mesma mensagem chega a quem não é Carlos.

A medição do projeto acrescenta um detalhe que o enunciado não pede, mas que fecha a análise. No Spring Security 6.5, mesmo na configuração padrão, o provedor ainda calcula o BCrypt quando a conta falha nas verificações prévias, só para gastar o mesmo tempo, e descarta o resultado (o comportamento vem de `setAlwaysPerformAdditionalChecksOnUser`, ligado por padrão). Médias de 15 tentativas, depois de três de aquecimento:

| _Login_ com o e-mail de Carlos (desativado) | Configuração padrão              | Configuração do livro            |
| :------------------------------------------ | :------------------------------- | :------------------------------- |
| Senha errada                                | `usuario-desativado`, 74,3 ms    | `credenciais-invalidas`, 73,0 ms |
| Senha certa                                 | `usuario-desativado`, 74,5 ms    | `usuario-desativado`, 74,4 ms    |
| E-mail desconhecido (referência)            | `credenciais-invalidas`, 73,6 ms | `credenciais-invalidas`, 70,5 ms |

Os números absolutos dependem da máquina (o capítulo mediu cerca de 94 ms em outra carga); o que importa é que são iguais dentro de cada coluna. Na configuração padrão, portanto, o vazamento está na **mensagem**, e não no relógio.

**b) O que o sistema do livro responde, e o que mudou na configuração.**

`401 credenciais-invalidas`: a mesma resposta de uma senha errada e de um e-mail desconhecido. Duas linhas do `SecurityConfig` trocam as verificações de lugar:

```java
provedor.setPreAuthenticationChecks(usuario -> { });
provedor.setPostAuthenticationChecks(
        new AccountStatusUserDetailsChecker());
```

A primeira esvazia as verificações prévias. A segunda põe no lugar das posteriores um verificador que confere **todo** o estado da conta (bloqueio, desativação, expiração da conta e das credenciais), agora **depois** da senha. Quem erra a senha nunca chega a ele. Carlos, com a senha certa, chega e recebe `usuario-desativado` com `regra = RN12`, a mensagem específica que o contrato do Capítulo 7 exigiu para quem tem o direito de saber por que não entra.

**c) "O `409` do cadastro já revela quais e-mails existem."**

O argumento soa econômico, mas confunde duas informações, dois públicos e dois custos.

- **Informações diferentes.** O `409 email-ja-cadastrado` revela **existência**: este e-mail tem conta. O `usuario-desativado` revela **estado**: esta pessoa perdeu o acesso. O segundo é um fato sobre alguém, e não sobre uma conta, e pode ser sensível: um desligamento, um afastamento, uma investigação interna.
- **Revelações que se somam.** Com as duas respostas, um atacante faz em minutos o que nenhuma delas faria sozinha: usa o cadastro para descobrir quais e-mails existem e o _login_ para separar, entre eles, as contas desativadas. Uma lista de ex-funcionários, com e-mail confirmado, é matéria-prima para engenharia social ("sua conta foi desativada por engano; confirme seus dados neste endereço"). Segurança raramente cai por um grande vazamento; cai pela soma de pequenos.
- **Custos diferentes.** O `409` paga a própria conta: quem se cadastra precisa saber que o e-mail já está em uso, e escondê-lo exigiria um fluxo de confirmação por e-mail, como os Capítulos 2 e 7 pesaram. O estado da conta revelado a quem não sabe a senha não serve a ninguém, porque o Carlos legítimo continua recebendo a mensagem específica. E fechar o vazamento custou duas linhas de configuração; como a tabela do item (a) mostrou, nem o tempo de _login_ mudou.

O critério da Caixa de Destaque da Seção 9.6 resolve o impasse: esconder quando a informação é útil a um atacante e não custa nada ao usuário legítimo. "Já vazamos X" não é argumento para vazar Y. E há um efeito de longo prazo: se a equipe um dia fechar o `409` com a confirmação por e-mail, o vazamento de estado, aceito pelo mesmo raciocínio, continuaria lá, agora sem nem a desculpa original.

### Pergunta 3 — A rota que virou `401`

A lição: **uma resposta errada sobre a causa é pior do que uma resposta genérica**. O `401` manda o cliente consertar algo que não está quebrado e esconde o que está.

**a) Por que a resposta é enganosa, e qual seria a honesta.**

Marina **está** autenticada: o _token_ é válido, e a conta está ativa. O problema é um defeito no servidor, que pede um `500`. O `401` erra nas duas metades da mensagem. Erra o **autor**, porque um código `4xx` diz que o cliente errou. E erra a **causa**, porque `nao-autenticado` diz que falta identidade. As consequências se encadeiam:

- O cliente faz o que um `401` pede: descarta o _token_ e leva Marina para um novo _login_. O _login_ funciona, a rota defeituosa responde `401` de novo, e Marina entra em um ciclo sem saída.
- Quem investiga começa pelo lugar errado (o _token_, o relógio, a configuração do segredo), porque a resposta aponta para a autenticação.
- O monitoramento não vê nada. Alertas por taxa de erros costumam olhar as respostas `5xx`, e um defeito disfarçado de `401` não entra na conta.

A resposta honesta é `500`. Até o Capítulo 11, no formato padrão do Spring Boot, como o capítulo mostrou (`"error":"Internal Server Error"`, com o caminho da rota); a partir dele, `500 erro-interno` no catálogo, sem detalhes técnicos. O _log_ do servidor registra a exceção original nos dois casos (`Servlet.service() ... threw exception`, seguida da `IllegalStateException`); a resposta `401` era a única peça que mentia.

**b) O caminho que leva ao `401`.**

```mermaid
sequenceDiagram
    participant C as Marina
    participant T as Tomcat
    participant F as Cadeia de filtros
    participant M as Controller (MVC)
    C->>T: GET /api/v1/... (Bearer válido)
    T->>F: 1º dispatch (REQUEST)
    F->>F: JwtAuthenticationFilter: contexto com Marina
    F->>M: segue
    M--xF: IllegalStateException (não tratada)
    F->>F: fim da 1ª passagem: contexto descartado
    F--xT: a exceção chega ao contêiner
    T->>F: 2º dispatch (ERROR) para /error
    F->>F: JwtAuthenticationFilter não roda (dispatch de erro)
    F->>F: /error exige autenticação: anônimo recusado
    F-->>C: 401 nao-autenticado, "instance": "/error"
```

1. A exceção escapa do controller e do `DispatcherServlet`. Nenhum filtro a trata: o `ExceptionTranslationFilter` só reconhece exceções de autenticação e de acesso negado, e uma `IllegalStateException` não é nenhuma das duas.
2. Na volta pela cadeia, o Spring Security limpa o contexto de segurança, como faz ao fim de toda requisição (é um `ThreadLocal`, que precisa ser limpo antes de a _thread_ voltar ao _pool_). Com `STATELESS`, nada foi guardado em sessão.
3. O Tomcat recebe a exceção e, em vez de responder, encaminha a requisição internamente para a página de erro que o Spring Boot registrou, `/error`: é o **segundo _dispatch_**, do tipo `ERROR`.
4. A cadeia de filtros roda de novo, porque o Spring Security 6 aplica a autorização a todos os tipos de _dispatch_. O `JwtAuthenticationFilter`, um `OncePerRequestFilter`, não roda em _dispatches_ de erro, e não há sessão de onde recuperar Marina. A requisição chega às regras como a de um anônimo.
5. O caminho `/error` não casa com nenhuma regra específica e cai em `anyRequest().authenticated()`. O anônimo é recusado, o `ExceptionTranslationFilter` chama o _EntryPoint_, e ele escreve o `401`, com `WWW-Authenticate: Bearer` e `instance` igual a `/error`, porque é esse o caminho da requisição no segundo _dispatch_. O `500` que o Tomcat preparava é substituído.

O `"instance":"/error"` é a pista que denuncia o caminho: nenhum cliente chama `/error`, e um `ProblemDetail` com esse `instance` sempre nasceu de um encaminhamento interno.

**c) O tratamento genérico do Capítulo 11 torna a linha dispensável?**

Não. O tratamento genérico mora no `@RestControllerAdvice`, e o `@RestControllerAdvice` só vê exceções lançadas **dentro** do MVC: nos controllers e no que eles chamam. Uma falha que acontece **antes** do MVC, em um filtro, nunca passa por ele e continua chegando ao contêiner e ao `/error`.

O exemplo mais provável não é exótico: o próprio `JwtAuthenticationFilter` consulta o banco a cada requisição, por causa da RN12. Com o banco fora do ar, a consulta falha com uma `CannotCreateTransactionException`, dentro do filtro. O projeto reproduziu a situação, com Marina enviando um _token_ válido:

```text
banco fora do ar, GET /api/v1/auth/me com o token válido de Marina

com .requestMatchers("/error").permitAll():
HTTP/1.1 500
{"timestamp":"2026-12-02T13:53:01.257+00:00","status":500,
 "error":"Internal Server Error","path":"/api/v1/auth/me"}

sem a linha:
HTTP/1.1 401
WWW-Authenticate: Bearer
{"type":"https://reservas.example/problemas/nao-autenticado",
 "title":"Não autenticado","status":401,
 "detail":"Envie um token válido no cabeçalho Authorization.",
 "instance":"/error"}
```

Sem a linha, uma queda do banco vira, para todo usuário autenticado e ao mesmo tempo, um "sua sessão expirou". Os clientes descartam os _tokens_, as pessoas tentam entrar de novo, e o incidente de infraestrutura passa a parecer um problema de autenticação, exatamente no momento em que a equipe mais precisa de um diagnóstico rápido. Com a linha, a resposta continua dizendo a verdade: o servidor falhou. O Capítulo 11, além do tratamento genérico, leva o próprio `/error` ao formato do catálogo; a linha continua necessária, e o corpo do `500` melhora.

### Pergunta 4 — Basta o `@PreAuthorize`?

A lição: **duas camadas que parecem redundantes respondem a perguntas diferentes**. A regra de URL decide **quando** recusar; a anotação decide **onde** a intenção fica escrita.

**a) O que Marina recebe com o corpo `{}`, com e sem a regra de URL.**

Com a regra, `403 acesso-negado`, escrito pelo _AccessDeniedHandler_ dos filtros. O `AuthorizationFilter` recusa a requisição pelo caminho e pelo papel, antes de o corpo ser lido: o mesmo `403` sairia com `{}`, com `{"ativo": false}` ou com um JSON malformado.

Sem a regra, o caminho cai em `anyRequest().authenticated()`, Marina está autenticada, e a requisição chega ao MVC. Antes de chamar o método do controller, o Spring MVC resolve os argumentos: desserializa o corpo e aplica o `@Valid`. O `@PreAuthorize` só é avaliado depois, quando o método é efetivamente chamado, pelo _proxy_ que o `@EnableMethodSecurity` colocou em volta do controller. O corpo `{}` falha na validação antes disso:

```text
PATCH /api/v1/usuarios/3/status   {}   (Marina, ROLE_USER, sem a regra)
HTTP/1.1 400
{"type":"https://reservas.example/problemas/requisicao-invalida",
 "title":"Requisição inválida","status":400,
 "detail":"Um ou mais campos são inválidos.",
 "instance":"/api/v1/usuarios/3/status",
 "erros":[{"campo":"ativo","mensagem":"é obrigatório"}]}
```

Marina aprende que a rota existe, que recebe um campo `ativo` e que ele é obrigatório: o formato de uma operação que ela nunca poderá usar. Com `{"ativo": false}`, ela receberia `403 acesso-negado`, agora escrito pelo `GlobalExceptionHandler`. A recusa existe, mas chega tarde, e o que vem antes dela ensina.

**b) Um `@ExceptionHandler(Exception.class)` sem o caso de `AccessDeniedException`.**

Com um corpo válido, Marina passa a receber `500 erro-interno`, como o experimento do capítulo mostrou. A recusa do `@PreAuthorize` é uma `AccessDeniedException` lançada **dentro** do MVC. Diante de uma exceção, o Spring escolhe, entre os métodos `@ExceptionHandler` declarados, o que trata o tipo mais próximo dela na hierarquia de classes. Sem um método para `AccessDeniedException`, o mais próximo passa a ser o genérico, de `Exception`, e a recusa vira um defeito. O _AccessDeniedHandler_ dos filtros nunca a vê, porque a exceção foi tratada no MVC e não chegou de volta à cadeia.

O resultado é a mentira da Pergunta 3, ao contrário: uma recusa legítima, que é um erro do cliente, aparece como falha do servidor. Os alertas de `5xx` disparam, e cada tentativa de Marina registra um erro no _log_. Se o método de `AccessDeniedException` continuasse na classe, o Spring o escolheria, por ser mais específico, e nada mudaria; o risco está em quem escreve o tratamento genérico sem saber que a recusa do `@PreAuthorize` passa por ali, ou em uma refatoração que "simplifica" os tratadores.

E o detalhe mais importante: **com a regra de URL, nada disso alcança Marina**. A recusa acontece nos filtros, antes do MVC, e nenhuma decisão sobre o tratamento de exceções do MVC a afeta. A primeira camada protege a segunda contra os erros de quem mexe no `GlobalExceptionHandler`.

**c) O papel de cada camada.**

- **A regra de URL é a primeira barreira.** É barata, recusa antes de o corpo ser lido, não depende de como o MVC trata exceções e cobre todo o prefixo `/api/v1/usuarios/**`, inclusive rotas que ainda nem existem. Sua fragilidade é a outra face da mesma propriedade: vale para um padrão de caminho, e uma rota de administração criada fora do prefixo, ou movida para fora dele, fica descoberta sem que nada avise.
- **O `@PreAuthorize` é a declaração junto da operação.** Fica escrito onde o método mora, sobrevive a uma rota renomeada ou movida, documenta a intenção para quem lê o código e pode ser testado sem a cadeia de filtros. Suas fragilidades são as que os itens (a) e (b) mostraram: avalia depois da validação e depende de a exceção ser tratada corretamente.
- **Juntas, uma cobre a falha da outra.** Se alguém mover a rota de status para `/api/v1/contas/{id}/status`, a regra de URL deixa de casar, `anyRequest().authenticated()` deixa Marina passar, e só a anotação a recusa. Se alguém quebrar o tratamento de `AccessDeniedException`, a regra de URL continua recusando antes. É a defesa em profundidade aplicada à autorização, e é o par que os Capítulos 10 e 11 repetem nas rotas de salas e de reservas.

### Próximos Passos de Evolução

- **_Refresh tokens_ e revogação de _tokens_.** O livro escolheu duas horas de validade sem _refresh token_ (Seção 9.3). O passo seguinte é um _token_ de acesso curto, de cerca de quinze minutos, acompanhado de um _refresh token_ opaco, guardado no banco como _hash_ e trocado a cada uso; o roubo de um _token_ de acesso passa a valer minutos, e o de um _refresh token_ pode ser detectado, porque o reúso de um valor já trocado denuncia a cópia. Para revogar sem esperar a expiração, há duas famílias. Uma **lista de bloqueio** de identificadores de _token_ (`jti`) exige armazenamento e uma consulta por requisição. Uma **versão do _token_ na conta** (uma coluna inteira em `usuarios`, copiada para o _token_ e comparada pelo filtro) sai quase de graça neste sistema, porque o filtro já lê a conta a cada requisição por causa da RN12: incrementar a versão invalida todos os _tokens_ daquela conta, o "sair de todos os dispositivos" depois de uma troca de senha ou de um roubo, sem afetar mais ninguém.
- **Rotação do segredo com identificador de chave (`kid`).** O Capítulo 14 trata da troca do segredo, em que todos os _tokens_ deixam de valer, o remédio certo para um vazamento como o da Pergunta 1. Para a rotação **planejada**, o emissor escreve no cabeçalho de cada _token_ o identificador da chave usada (`kid`), e o leitor aceita, por uma janela igual à validade, a chave atual e a anterior; o JJWT permite isso com um localizador de chaves no lugar do `verifyWith`. O emissor assina só com a chave nova, e, duas horas depois, a antiga pode ser retirada sem que ninguém precise refazer o _login_.
- **_Resource Server_ com um provedor de identidade da instituição.** É a alternativa que a Análise de Trade-offs da Seção 9.1 deixou de lado. Um provedor de identidade com OAuth 2.0 e OpenID Connect emite _tokens_ RS256, e a aplicação só os verifica, com as chaves públicas do provedor, pelo `spring-boot-starter-oauth2-resource-server`. Senhas, BCrypt e o primeiro administrador da V4 saem do sistema, e as pessoas entram com o mesmo usuário de todos os sistemas da instituição. O preço é a dependência de um serviço externo, a decisão de onde mora o papel (em uma _claim_ do provedor ou no banco local) e a RN12 reinterpretada: desativar a conta no provedor não alcança os _tokens_ já emitidos, e a consulta ao banco local, ou uma validade curta, continua necessária.
- **Argon2id e recodificação no _login_.** O Argon2id, primeira recomendação atual da OWASP, exige memória além de tempo, o que encarece ataques com placas de vídeo. A migração não precisa de uma janela de manutenção: com um `DelegatingPasswordEncoder`, cada _hash_ ganha um prefixo com o algoritmo (`{bcrypt}`, `{argon2}`), os _hashes_ antigos, sem prefixo, continuam conferindo pelo BCrypt, e um `UserDetailsPasswordService` regrava a senha com o algoritmo novo no próximo _login_ bem-sucedido, o único momento em que a senha em texto está disponível. O mesmo mecanismo serve para subir o custo do BCrypt sem trocar de algoritmo, se uma medição como a da Seção 14.1, que manteve o custo 10 no hardware de produção, um dia pedir um custo maior.
- **Limite de tentativas e bloqueio temporário.** O Capítulo 14 limita as tentativas de _login_ por origem. O passo além é o bloqueio temporário da conta depois de várias falhas, que pede dois cuidados. O primeiro: um bloqueio por conta permite a um atacante trancar Marina do lado de fora só errando a senha dela de propósito, e por isso atrasos progressivos costumam ser preferíveis a um bloqueio duro. O segundo é a lição da Pergunta 2: a resposta não pode revelar o bloqueio a quem não sabe a senha. O `AccountStatusUserDetailsChecker` já confere `isAccountNonLocked()` depois da senha; faltaria a coluna, a política e um tipo de problema novo no catálogo, uma mudança de contrato tratada como no Capítulo 7.
- **Verificação de senhas vazadas no cadastro.** O Spring Security 6.5 traz a interface `CompromisedPasswordChecker` e uma implementação que consulta a base pública de senhas vazadas do _Have I Been Pwned_ por anonimato-k: só os cinco primeiros caracteres do _hash_ SHA-1 da senha saem do servidor, e a resposta traz todos os sufixos com aquele início. Uma senha conhecida em vazamentos seria recusada no cadastro com um `400` na lista `erros`, como o `@MaximoBytes`. A decisão difícil é o que fazer quando o serviço externo não responde: recusar todos os cadastros ou aceitar sem verificar.
- **Segundo fator de autenticação.** Um código de seis dígitos gerado por um aplicativo no celular (TOTP), pedido depois da senha, ao menos para os administradores. O _login_ passaria a ter duas etapas: a primeira devolve um _token_ de alcance mínimo, que só serve para a segunda; a segunda, com o código, devolve o _token_ de acesso. O segundo fator protege contra senhas roubadas, mas não contra o vazamento da Pergunta 1: quem tem o segredo pula as duas etapas.
- **_Cache_ curto da consulta da RN12.** O filtro consulta a conta a cada requisição, e o custo medido no capítulo foi de cerca de 9,7 ms de ponta a ponta por `GET /auth/me`, consulta incluída. Um _cache_ em memória por e-mail, com validade de 30 segundos, eliminaria quase todas essas consultas, ao preço de uma janela de até 30 segundos em que uma conta desativada ainda passa. Remover a entrada do _cache_ na desativação fecha a janela com uma só instância, mas não com várias, que exigiriam um _cache_ compartilhado ou uma mensagem de invalidação entre elas. O livro fica sem _cache_: a revogação imediata vale mais do que alguns milissegundos.
- **Trilha de auditoria das ações administrativas.** A Pergunta 1(b) mostrou que o sistema registra quem o _token_ diz ser, e não quem o enviou. Uma tabela de auditoria, gravada na mesma transação de cada ação administrativa, com a conta, a ação, o recurso, o instante, o endereço de origem e o `iat` do _token_ usado, permitiria investigar um incidente: ações com _tokens_ emitidos fora do horário de qualquer _login_ registrado, ou vindas de endereços desconhecidos, são o rastro típico de um _token_ forjado. É uma extensão natural da RN10, que hoje registra só o instante e o autor do cancelamento.
