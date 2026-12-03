# Inventário — Aula 16

## Marco publicado

Em 03/12/2026, antes do encerramento documental, o HEAD de `main`, a referência local `origin/main` e a `main` consultada diretamente no GitHub apontavam para `c1675ba8f0124b6cee8568f294a310d3d8eb93f1`, commit de 02/12/2026. A árvore de trabalho e o staging estavam limpos, com zero commits à frente ou atrás. [Commit publicado](https://github.com/Siunne/Jogos/commit/c1675ba8f0124b6cee8568f294a310d3d8eb93f1) · [Branch main](https://github.com/Siunne/Jogos/tree/main)

A tag anotada `aula-16-refresh-token` foi confirmada localmente e no GitHub. Em ambos, o objeto `cc5cd72c61ffcd964768d77a5bac03b59636df7a` aponta para o commit publicado. [Tag no GitHub](https://github.com/Siunne/Jogos/tree/aula-16-refresh-token)

O commit publicou os 49 arquivos listados abaixo. A Aula 16 foi concluída tecnicamente em 02/12/2026 com 450 testes Maven e 35 testes Node aprovados, Newman padrão e temporal aprovados e portão JaCoCo aprovado. [Evidências da validação final](aula-16-evidencias.md)

## Registro histórico anterior à publicação

O inventário contém 25 arquivos modificados e 24 novos, 49 candidatos. A branch é `main` e o HEAD continua no commit `c3a1b4d6844c5c9266e209eb69580ccb647de1c7`. A tag de partida `aula-15-testes-cobertura` e `origin/main` apontam para o mesmo commit. O staging está vazio. `.env` e `target` permanecem ignorados. Os changelogs 001–006, o POM e as coleções e documentos históricos mantêm a versão de partida.

O validador compartilhado passou a integrar os candidatos para reconhecer o `anyOf` usado por Newman. Dos candidatos anteriores, a rodada final alterou a configuração e o controller OpenAPI, os testes `OpenApiAutenticacaoTest`, `OpenApiDocumentationTest` e `CicloTokenApiTest`, o script `aula16-ciclo-tokens.test.cjs` e os documentos de ciclo, concorrência, conformidade, evidências, inventário e snapshot.

### Modificados

- `.env.example`
- `README.md`
- `scripts/aula09-schema-validator.cjs`
- `src/main/java/br/com/emilly/jogos/application/AutenticacaoService.java`
- `src/main/java/br/com/emilly/jogos/application/ContaAcessoService.java`
- `src/main/java/br/com/emilly/jogos/application/TokenService.java`
- `src/main/java/br/com/emilly/jogos/config/OpenApiSegurancaConfig.java`
- `src/main/java/br/com/emilly/jogos/controller/AutenticacaoController.java`
- `src/main/java/br/com/emilly/jogos/dto/TokenResponse.java`
- `src/main/java/br/com/emilly/jogos/exception/ApiExceptionHandler.java`
- `src/main/java/br/com/emilly/jogos/repository/ContaAcessoRepository.java`
- `src/main/java/br/com/emilly/jogos/repository/PessoaRepository.java`
- `src/main/java/br/com/emilly/jogos/security/ClaimsOriginaisJwtDecoder.java`
- `src/main/java/br/com/emilly/jogos/security/SecurityConfig.java`
- `src/main/resources/application.properties`
- `src/main/resources/db/changelog/db.changelog-master.yaml`
- `src/test/java/br/com/emilly/jogos/MigracaoContaAcessoTest.java`
- `src/test/java/br/com/emilly/jogos/PersistenciaJpaTest.java`
- `src/test/java/br/com/emilly/jogos/api/OpenApiAutenticacaoTest.java`
- `src/test/java/br/com/emilly/jogos/api/OpenApiComercialTest.java`
- `src/test/java/br/com/emilly/jogos/api/OpenApiConcorrenciaTest.java`
- `src/test/java/br/com/emilly/jogos/api/OpenApiDocumentationTest.java`
- `src/test/java/br/com/emilly/jogos/application/AutorizacaoTest.java`
- `src/test/java/br/com/emilly/jogos/security/ContaAcessoSecurityTest.java`
- `src/test/java/br/com/emilly/jogos/security/JwtSecurityTest.java`

### Novos

- `docs/aula-16-arquitetura.md`
- `docs/aula-16-ciclo-tokens.md`
- `docs/aula-16-concorrencia.md`
- `docs/aula-16-conformidade.md`
- `docs/aula-16-diagramas.md`
- `docs/aula-16-evidencias.md`
- `docs/aula-16-inventario.md`
- `docs/aula-16-openapi.yaml`
- `postman/Jogos-Aula16-Tempo.postman_collection.json`
- `postman/Jogos-Aula16.postman_collection.json`
- `scripts/aula16-ciclo-tokens.test.cjs`
- `scripts/aula16-newman.cjs`
- `src/main/java/br/com/emilly/jogos/application/CredencialRefreshToken.java`
- `src/main/java/br/com/emilly/jogos/application/SessaoAutenticacaoService.java`
- `src/main/java/br/com/emilly/jogos/domain/MotivoRevogacaoRefreshToken.java`
- `src/main/java/br/com/emilly/jogos/domain/SessaoRefreshToken.java`
- `src/main/java/br/com/emilly/jogos/dto/RefreshTokenRequest.java`
- `src/main/java/br/com/emilly/jogos/exception/RefreshTokenInvalidoException.java`
- `src/main/java/br/com/emilly/jogos/repository/SessaoRefreshTokenRepository.java`
- `src/main/java/br/com/emilly/jogos/security/RefreshTokenProperties.java`
- `src/main/resources/db/changelog/changes/007-sessoes-refresh-token.yaml`
- `src/test/java/br/com/emilly/jogos/application/CicloTokenApiTest.java`
- `src/test/java/br/com/emilly/jogos/application/CredencialRefreshTokenTest.java`
- `src/test/java/br/com/emilly/jogos/domain/SessaoRefreshTokenTest.java`
