# Marcos do projeto

Cada pasta é o projeto no estado em que um capítulo de construção o deixa, compilado e com os testes passando. O código impresso no livro é copiado destes arquivos. O estado final, dos Capítulos 15 e 16, é a pasta [`projeto/`](../projeto/).

| Pasta | Estado ao fim do capítulo | Testes |
| :--- | :--- | ---: |
| [`cap-04/`](cap-04/) | O núcleo em Java puro: a reserva de Marina, a RN03 e a RN04 no serviço, repositórios em memória. | 12 |
| [`cap-05-passo-1/`](cap-05-passo-1/) | Seção 5.2: as seis regras da criação em um único método. | 34 |
| [`cap-05-passo-2/`](cap-05-passo-2/) | Seção 5.4: uma classe por regra, com os mesmos testes. | 34 |
| [`cap-05/`](cap-05/) | Os testes reorganizados, um arquivo por regra. | 36 |
| [`cap-06/`](cap-06/) | O esqueleto andante: o Spring Boot monta o núcleo, configuração tipada, rota de saúde e integração contínua. Os dados ainda moram em memória. | 36 |
| [`cap-07/`](cap-07/) | PostgreSQL, JPA e Flyway (V1 a V3), com os testes rodando em um banco de verdade. | 34 |
| [`cap-08/`](cap-08/) | Transação, trava da sala com limite de espera e a restrição de exclusão (V4). | 60 |
| [`cap-09/`](cap-09/) | A API: `POST /reservas` e `GET /reservas/{id}`, DTOs, validação e o formato de erros. Quem pede ainda é informado pelo cabeçalho provisório `X-Usuario-Id`. | 65 |
| [`cap-10/`](cap-10/) | Cadastro, *login*, senhas com BCrypt, *tokens* JWT e o primeiro administrador (V5). A primeira fatia fica completa. | 74 |
| [`cap-11/`](cap-11/) | O catálogo de salas, com paginação e as rotas de administrador. | 80 |
| [`cap-12/`](cap-12/) | Disponibilidade e agenda. | 80 |
| [`cap-13/`](cap-13/) | Reagendar, cancelar, as listas de reservas e a gestão de contas. | 133 |
| [`cap-14/`](cap-14/) | O contrato publicado e o teste que o confere. | 134 |

Para conferir um marco: `mvn test` dentro da pasta. Do `cap-07` em diante, o Docker precisa estar em execução.

O número de testes não cresce sempre. No Capítulo 7, a suíte é reorganizada em torno do banco, e dois testes do núcleo saem, porque a pergunta que conferiam passou a ser respondida pelo PostgreSQL. No Capítulo 12, as duas rotas novas não ganham teste próprio, uma lacuna que o capítulo assume e que as perguntas do fim dele discutem.
