# Evidências e atividades — Aula 16

## Validação final das correções em 02/12/2026

O `401` de login e refresh publica `anyOf` com `ApiError` e `ErroAutenticacao`. O corpo MVC tem seis campos e o filtro tem dois. O cabeçalho `WWW-Authenticate` acompanha o erro do filtro. O schema curto admite propriedades adicionais, então o corpo completo pode satisfazer as duas alternativas. Os corpos, status e cabeçalhos da aplicação foram preservados. O contrato antigo rejeitou o exemplo curto no teste negativo.

| Execução atual | Resultado |
|---|---|
| Maven `clean verify` | 450 testes, zero falhas, erros e ignorados. BUILD SUCCESS. |
| JaCoCo 0.8.16 | `prepare-agent`, `report` e `check` executados. Limites de 70% de linhas e 40% de branches aprovados. |
| Newman padrão | 140 requisições, 358 verificações, 47 operações, zero falhas Newman e de contrato. |
| Newman temporal | 7 requisições, 14 verificações, duas operações, zero falhas Newman e de contrato. |
| Node | 35 testes aprovados, zero falhas e ignorados. A execução leu os relatórios atuais e o CSV temporal completo. |
| Sonda no JAR | 22 respostas compatíveis com os schemas e 148 exemplos explícitos de mídia válidos no subconjunto verificado. |
| OpenAPI | JSON, YAML servido e snapshot estruturalmente equivalentes nos campos do contrato. 47 operações, 33 caminhos, 40 schemas e 10 tags funcionais. |
| Concorrência | 26 invocações, 22 cenários distintos, sete métodos. Cinco repetições do uso concorrente da mesma geração. [Ordens verificadas](aula-16-concorrencia.md) |
| Migração | 51 changeSets aplicados no esquema novo. Upgrade 49 → 51, rollback 51 → 49 e Hibernate em validate verificados. |

O Maven e as duas instâncias HTTP usaram esquemas isolados do PostgreSQL `jogos_test`. Newman usou o JAR do build final e os arquivos atuais. Os manifestos locais registram SHA-256 do JAR, executor, validador, coleções, snapshot e saídas. A exportação por SQL confirmou uma geração com INATIVIDADE e quatro com EXPIRACAO_ABSOLUTA. Os laboratórios foram encerrados após a captura. As execuções Newman antigas da tabela histórica continuam identificadas pelas suas versões. Os testes Node que dependem delas leram os artefatos preservados antes do clean.

Na primeira rodada de correção, 12 asserções falharam. Uma ainda exigia referência direta no OpenAPI e 11 consultas de isolamento usavam um `OR` sem os parênteses que o restringem à família. Foram corrigidos os testes, e uma nova execução completa em esquema limpo passou. A falha antiga do CSV de três colunas pertence à auditoria anterior. A rodada Node desta correção validou previamente as seis colunas.

| Métrica JaCoCo | Auditoria anterior | Validação final |
|---|---:|---:|
| Linhas | 1699/1751 (97,03%) | 1707/1759 (97,04%) |
| Branches | 668/752 (88,83%) | 668/752 (88,83%) |
| Instruções | 7949/8232 (96,56%) | 7991/8274 (96,58%) |
| Métodos | 485/502 (96,61%) | 486/503 (96,62%) |
| Classes | 114/115 (99,13%) | 114/115 (99,13%) |

| Classe crítica | Linhas | Branches | Instruções | Métodos |
|---|---:|---:|---:|---:|
| OpenApiSegurancaConfig | 148/148 | 68/70 | 666/668 | 8/8 |
| AutenticacaoController | 11/11 | 4/4 | 57/57 | 6/6 |
| SessaoAutenticacaoService | 52/53 | 13/16 | 273/297 | 14/14 |
| SessaoRefreshToken | 30/30 | 32/32 | 159/159 | 12/12 |
| CredencialRefreshToken | 9/11 | 6/6 | 45/52 | 4/4 |
| RefreshTokenProperties | 8/8 | 14/14 | 48/48 | 1/1 |
| ClaimsOriginaisJwtDecoder | 42/42 | 26/28 | 194/196 | 5/5 |
| TokenService | 24/24 | — | 74/74 | 2/2 |
| RefreshTokenRequest | 2/3 | 4/4 | 19/21 | 2/3 |

## Base, checkpoints e validação de 30/11/2026

A árvore inicial estava limpa em main, no commit c3a1b4d6844c5c9266e209eb69580ccb647de1c7, com aula-15-testes-cobertura e origin/main apontando para o mesmo commit. A referência remota também foi consultada diretamente. Java 21.0.12, Spring Boot 4.0.8 e PostgreSQL 17.11 foram usados na execução atual. Toda persistência passou pelo PostgreSQL jogos_test. Os laboratórios usaram esquemas isolados com aplicação local, e a migração foi testada em esquema vazio e na transição de 49 para 51 changeSets.

| Ponto | O que foi executado | Resultado observado |
|---|---|---|
| Base | .\mvnw.cmd clean verify | 395 testes, zero falhas, erros e ignorados. JaCoCo aprovado. |
| A / checkpoint 1 | .\mvnw.cmd "-Dtest=PersistenciaJpaTest" test | 5 testes aprovados. A aplicação executou os dois novos changeSets sobre os 49 anteriores. |
| B / checkpoint 2 | .\mvnw.cmd "-Dtest=SessaoRefreshTokenTest" test | 12 testes aprovados de domínio. A rodada combinada também aprovou 2 testes de geração, hash e duração. |
| C / checkpoint 3 | .\mvnw.cmd "-Dtest=SessaoRefreshTokenTest,CredencialRefreshTokenTest,CicloTokenApiTest,PersistenciaJpaTest" test | Primeira rodada combinada com 46 testes aprovados. Validou login, rotação, expiração, replay, commit após 401, logout e as primeiras disputas. |
| D | Compilação, captura do OpenAPI servido e primeira suíte completa | A captura confirmou a contagem prevista. A primeira suíte sinalizou asserções que ainda esperavam o contrato antigo. Foram atualizadas para validar sid, 47 operações, rotas públicas, exemplos e respostas do contrato vigente. |
| E | .\mvnw.cmd clean verify, coleções Newman e suíte Node | BUILD SUCCESS, 439 testes Maven, zero falhas, erros e ignorados. JaCoCo 0.8.16 executou prepare-agent, report e check. |

Para parte dos checkpoints A, C e D, o histórico disponível consiste neste registro documental. O checkpoint de domínio tem log de execução preservado. Os artefatos finais de 30/11 e da correção posterior comprovam os respectivos estados do código. Eles não recompõem os logs intermediários ausentes.

Os testes atuais incluem 12 de domínio, 2 de geração/configuração, 29 de ciclo HTTP, 5 de persistência JPA e dois testes de migração com constraints, índices, FK, unicidade, cascade e rollback. O total de 439 preserva os 86 casos JWT, 20 de autorização e bootstrap e 19 de concorrência de estoque. A matriz percorreu 47 operações × 3 identidades, totalizando 141 combinações de status e seleção de handler. O Newman e os testes de ciclo exercitam os casos de uso com corpos e credenciais válidos. A equivalência estrutural entre OpenAPI JSON e YAML servidos e o snapshot corrente está coberta pela suíte. O contrato tem 47 operações, 33 caminhos, 40 schemas e dez tags.

Os cenários de concorrência somam cinco métodos JUnit e 17 invocações na suíte final. O caso de dois refreshes de R1 teve cinco repetições por execução, 15 ao longo das três execuções que rodaram a classe. As demais invocações cobrem replay antigo, logout local e global, bloqueio, Pessoa inativa, promoção e perda de perfil, os dois ordenamentos de login e logout global, login após bloqueio, troca de senha e medição do instante após espera. Os testes verificam espera por lock via pg_blocking_pids e consultam o banco após os resultados HTTP. As combinações aceitas em cada ordem estão descritas no [guia de concorrência](aula-16-concorrencia.md).

## JaCoCo

| Métrica | Base | Final | Portão |
|---|---:|---:|---:|
| Linhas | 1548/1594 (97,11%) | 1699/1751 (97,03%) | 70% |
| Branches | 581/660 (88,03%) | 668/752 (88,83%) | 40% |
| ContaAcesso | 46/46 linhas, 30/30 branches | 46/46 linhas, 30/30 branches | BUNDLE |

A contagem final acrescentou 157 linhas e 92 branches ao denominador. A cobertura de linhas baixou 0,08 ponto percentual, com seis linhas descobertas a mais. Os branches subiram 0,80 ponto percentual. Os relatórios HTML, XML e CSV do mesmo clean verify estão em target/site/jacoco, com dados frescos de target/jacoco.exec.

| Classe | Linhas | Branches |
|---|---:|---:|
| SessaoRefreshToken | 30/30 | 32/32 |
| SessaoAutenticacaoService | 52/53 | 13/16 |
| CredencialRefreshToken | 9/11 | 6/6 |
| RefreshTokenProperties | 8/8 | 14/14 |
| AutenticacaoController | 11/11 | 4/4 |
| AutenticacaoService | 17/19 | — |
| TokenService | 24/24 | — |
| ClaimsOriginaisJwtDecoder | 42/42 | 26/28 |
| ApiExceptionHandler | 41/41 | 2/2 |

O serviço cobre as decisões de replay, revogação, expiração absoluta, inatividade e indisponibilidade da conta. A suíte provoca uma falha de emissão e confirma em transação independente que marca de uso e sucessor foram desfeitos. O fallback para indisponibilidade de SHA-256 fica fora do cenário normal de Java 21.

## Newman e Node

| Coleção e versão executada | Requisições | Verificações | Falhas |
|---|---:|---:|---:|
| Original da raiz na tag Aula 07 | 10 | 10 | 0 |
| Coleção da raiz na tag Aula 08 | 30 | 43 | 0 |
| Coleção da raiz vigente, revisão Aula 10 | 30 | 43 | 0 |
| Aula 10 na tag Aula 10 | 81 | 135 | 0 |
| Aula 12 na tag Aula 12 | 94 | 239 | 0 |
| Aula 13 na tag Aula 13 | 98 | 250 | 0 |
| Aula 14 na tag Aula 14 | 112 | 278 | 0 |
| Aula 16 padrão | 140 | 358 | 0 |
| Aula 16 com tempo reduzido | 7 | 14 | 0 |

Os verificadores históricos das Aulas 10, 12, 13 e 14 passaram com as versões correspondentes. Na Aula 16, a verificação do subconjunto de JSON Schema cobriu 47 operações na rodada padrão e duas na rodada temporal, sem falhas. O reporter da Aula 16 valida os corpos em memória e grava somente método, rota do OpenAPI, código, nome fixo de cenário e, quando aplicável, identificador não secreto da família e limite absoluto. A suíte Node aprovou 34 testes, incluindo os 30 anteriores, com zero falhas ou ignorados.

## Atividade orientada (§26)

A [linha do tempo](aula-16-diagramas.md#limites-e-atividade-orientada) mostra quais gerações podem renovar. A execução Newman padrão observou estes resultados:

| Itens | Operação | HTTP observado |
|---|---|---:|
| 16-01 a 16-03 | Login do administrador, Pessoa e conta de teste | 200, 201, 201 |
| 16-04 a 16-06 | Login do operador, consulta da própria conta, administração negada | 200, 200, 403 |
| 16-07 a 16-08 | Rotação R1 → R2 e R2 → R3 | 200, 200 |
| 16-09 a 16-10 | Replay de R1 e tentativa com R3 | 401, 401 |
| 16-11 a 16-15 | Novo login, logout local com repetição, refresh recusado, JWT residual | 200, 204, 204, 401, 200 |
| 16-16 a 16-21 | Duas famílias, logout global, duas rejeições e renovação da outra conta | 200, 200, 204, 401, 401, 200 |
| 16-22 a 16-25 | Login, bloqueio, refresh recusado e uso do JWT anterior | 200, 200, 401, 200 |
| 16-26 a 16-28 | JSON inválido, logout global anônimo e logout local desconhecido | 400, 401, 204 |

Família fictícia da rodada padrão 91a3f8a7-393f-4e72-a45e-b4cd5de0bd0c. Todas as marcas são UTC em 30/11/2026.

| Geração | ID | criada_em | utilizada_em | revogada_em | motivo_revogacao |
|---|---:|---|---|---|---|
| R1 | 7 | 17:53:40.388762 | 17:53:40.684563 | 17:53:40.904489 | REUTILIZACAO |
| R2 | 8 | 17:53:40.684563 | 17:53:40.785832 | 17:53:40.904489 | REUTILIZACAO |
| R3 | 9 | 17:53:40.785832 | — | 17:53:40.904489 | REUTILIZACAO |

Após o segundo refresh, R3 era a geração atual. Sua inatividade atingiria o limite às 18:23:40.785832 UTC, e o absoluto fixado no login seria 01:53:40.388762 UTC do dia seguinte. O replay encerrou a família antes de ambos. O JWT anterior continuou aceito após logout nas requisições 16-15 e 16-25. Revogação imediata por denylist de SID exigiria consultar estado a cada chamada protegida, acrescentando disponibilidade, latência e decisões de cache à validação.

O laboratório com inatividade de 8 s e absoluto de 18 s exercitou os dois motivos em um esquema separado. O segundo cenário fez três rotações antes de ultrapassar o limite absoluto. Os testes Java cobrem o microssegundo imediatamente anterior e o próprio limite com relógio controlado.

| Família fictícia | Gerações | Login UTC | Limite absoluto UTC | Revogação UTC | Motivo confirmado |
|---|---:|---|---|---|---|
| 619b3605-ecfe-4227-9a7e-cd37dc0f69f4 | 1 | 17:59:17.279720 | 17:59:35.279720 | 17:59:25.618271 | INATIVIDADE |
| 79d8b013-1562-499d-81a7-182534214efc | 4 | 17:59:25.818272 | 17:59:43.818272 | 17:59:44.106727 | EXPIRACAO_ABSOLUTA |

A comprovação de participação em dupla depende de registro humano.

## Atividade autônoma (§27)

CicloTokenApiTest cria conta ativa, autentica com senha, bloqueia a conta pela API com JWT administrativo e recebe 401 ao renovar. A consulta independente comprova CONTA_INATIVA após a resposta. A repetição com Pessoa inativa percorre a regra equivalente. Reativar permite novo login, e a família anteriormente revogada continua impedida de renovar. A extensão concorrente confirma um único sucessor de R1, que fica revogado ao término da disputa.

## Reprodução

Execute a suíte em jogos_test. Para o laboratório, use instâncias separadas com o perfil test, loopback, schema isolado selecionado em DB_TEST_URL e administrador inicial fictício. Ao iniciar o JAR, a configuração de teste pode ser carregada com --spring.config.additional-location=file:./src/test/resources/application-test.properties. Provisione as credenciais fictícias do administrador local por variáveis INITIAL_ADMIN_* na instância e no processo Newman. Informe AULA16_BASE_URL e AULA16_BANCO_TESTE_CONFIRMADO=jogos_test. Confirme o banco e o esquema pela conexão da aplicação. A variável de confirmação representa uma declaração do operador do laboratório.

~~~powershell
.\mvnw.cmd clean verify
npm.cmd exec --offline --package=newman -- node scripts/aula16-newman.cjs
~~~

A coleção [temporal](../postman/Jogos-Aula16-Tempo.postman_collection.json) exige outra instância de teste com REFRESH_TOKEN_IDLE_TIMEOUT=PT8S e REFRESH_TOKEN_ABSOLUTE_EXPIRATION=PT18S. Aponte AULA16_BASE_URL para ela. Com o diretório de executáveis do Newman no PATH, use `node scripts/aula16-newman.cjs --tempo`. Confirme que a execução usa a coleção temporal pelas 7 requisições e 14 verificações. Exporte as seis colunas abaixo antes de executar Node. Antes de encerrar as instâncias, confirme jogos_test e o esquema escolhido na conexão SQL e capture somente metadados.

~~~sql
SELECT current_database(), current_schema();
SET TIME ZONE 'UTC';

-- Informe a família publicada por 16-04 no relatório Newman.
SELECT familia_id, id, criada_em, utilizada_em, revogada_em, motivo_revogacao
FROM sessao_refresh_token
WHERE familia_id = :'familia'::uuid
ORDER BY criada_em, id;

-- Na instância temporal, exporte o resultado CSV para target/aula16-tempo-familias.csv.
SELECT familia_id, count(*) AS geracoes, min(criada_em) AS login,
       max(expira_em) AS limite_absoluto, max(revogada_em) AS encerrada,
       max(motivo_revogacao) AS motivo
FROM sessao_refresh_token
GROUP BY familia_id ORDER BY min(criada_em);
~~~

Reproduza as coleções históricas a partir de arquivos das tags correspondentes, cada um com schema próprio. Copie para target os JSONs OpenAPI e relatórios das Aulas 10, 12, 13 e 14 produzidos pelos seus scripts nas árvores históricas. A suíte Maven produz target/aula10-unicode-equivalencia.json. Execute Node depois de gerar esses artefatos e o CSV temporal.

~~~powershell
$testes = (Get-ChildItem scripts -Filter '*.test.cjs').FullName
node --test $testes
~~~

O inventário registra o marco publicado e preserva a lista de candidatos da auditoria anterior à publicação. [Inventário e referências do GitHub](aula-16-inventario.md)
