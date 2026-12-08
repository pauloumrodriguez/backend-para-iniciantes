# O projeto no estado do Capítulo 15

O Capítulo 15 não muda nenhuma linha de código: acrescenta ao projeto do Capítulo 14 os arquivos que o empacotam e o descrevem. Esta pasta traz esses arquivos na forma em que o capítulo os imprime. O Capítulo 16 ainda divide o `compose.yaml` em três arquivos e revisa o `nginx.conf`, e o resultado final está em [`projeto/`](../../../projeto/).

Para montar o estado do capítulo, a partir da raiz do repositório:

```bash
cp -r marcos/cap-14 ../reservas-cap15
cp -r capitulos/capitulo-15-docker/estado-do-capitulo/. ../reservas-cap15/
rm ../reservas-cap15/README.md
cd ../reservas-cap15
```

| Arquivo | Seção |
| :--- | :--- |
| `Dockerfile` | 15.3 |
| `.dockerignore` | 15.4 |
| `compose.yaml` | 15.5 |
| `.env.exemplo` e `.gitignore` | 15.6 |
| `compose.proxy.yaml` e `proxy/nginx.conf` | 15.7 |

O roteiro de verificação desta pasta, [`../roteiro-de-verificacao.md`](../roteiro-de-verificacao.md), parte desse estado.
