# Inventário — Aula 17

A branch é main e o marco publicado da Aula 16 foi preservado. O incremento da Aula 17 está na árvore de trabalho local, com staging vazio. A tag futura aula-17-auditoria-seguranca depende de revisão e autorização.

## Alterações documentais preexistentes da Aula 16

Os valores abaixo foram capturados antes da implementação.

| Arquivo | SHA-256 |
|---|---|
| `docs/aula-16-inventario.md` | `80041bf6de673b085fe5ad37fc872f3c12c61db415e27fc1caad58f2bb9294fc` |
| `docs/aula-16-conformidade.md` | `fdb42a88485424b26d6b0df79280876c3163f7be715ac8dfd725422482ecd734` |
| `docs/aula-16-evidencias.md` | `f4f2cd2b04794c5b19d89d9e2d74c398e541b360a908fc27af85b106562bf2e0` |

## Arquivos modificados da Aula 17 (24)

- `.env.example`
- `README.md`
- `src/main/java/br/com/emilly/jogos/application/AdministradorInicialService.java`
- `src/main/java/br/com/emilly/jogos/application/AutenticacaoService.java`
- `src/main/java/br/com/emilly/jogos/application/ContaAcessoService.java`
- `src/main/java/br/com/emilly/jogos/application/SessaoAutenticacaoService.java`
- `src/main/java/br/com/emilly/jogos/config/OpenApiSegurancaConfig.java`
- `src/main/java/br/com/emilly/jogos/controller/AutenticacaoController.java`
- `src/main/java/br/com/emilly/jogos/domain/ContaAcesso.java`
- `src/main/java/br/com/emilly/jogos/exception/ApiExceptionHandler.java`
- `src/main/java/br/com/emilly/jogos/security/ContaAcessoUserDetailsService.java`
- `src/main/java/br/com/emilly/jogos/security/SecurityConfig.java`
- `src/main/resources/application.properties`
- `src/main/resources/db/changelog/db.changelog-master.yaml`
- `src/test/java/br/com/emilly/jogos/MigracaoComercialTest.java`
- `src/test/java/br/com/emilly/jogos/MigracaoContaAcessoTest.java`
- `src/test/java/br/com/emilly/jogos/PersistenciaJpaTest.java`
- `src/test/java/br/com/emilly/jogos/api/OpenApiAutenticacaoTest.java`
- `src/test/java/br/com/emilly/jogos/api/OpenApiComercialTest.java`
- `src/test/java/br/com/emilly/jogos/api/OpenApiConcorrenciaTest.java`
- `src/test/java/br/com/emilly/jogos/api/OpenApiDocumentationTest.java`
- `src/test/java/br/com/emilly/jogos/application/AutorizacaoTest.java`
- `src/test/java/br/com/emilly/jogos/application/CicloTokenApiTest.java`
- `src/test/java/br/com/emilly/jogos/security/ContaAcessoSecurityTest.java`

## Arquivos novos da Aula 17 (28)

- `docs/aula-17-auditoria-seguranca.md`
- `docs/aula-17-conformidade.md`
- `docs/aula-17-diagramas.md`
- `docs/aula-17-evidencias.md`
- `docs/aula-17-inventario.md`
- `docs/aula-17-modelo-ameacas.md`
- `docs/aula-17-openapi.yaml`
- `postman/Jogos-Aula17.postman_collection.json`
- `scripts/aula17-auditoria.test.cjs`
- `scripts/aula17-laboratorio.ps1`
- `scripts/aula17-newman.cjs`
- `src/main/java/br/com/emilly/jogos/application/AuditoriaSegurancaService.java`
- `src/main/java/br/com/emilly/jogos/application/ProtecaoAutenticacaoService.java`
- `src/main/java/br/com/emilly/jogos/controller/AuditoriaSegurancaController.java`
- `src/main/java/br/com/emilly/jogos/domain/EventoSeguranca.java`
- `src/main/java/br/com/emilly/jogos/domain/ProtecaoAutenticacao.java`
- `src/main/java/br/com/emilly/jogos/domain/TipoEventoSeguranca.java`
- `src/main/java/br/com/emilly/jogos/dto/EventoSegurancaResponse.java`
- `src/main/java/br/com/emilly/jogos/exception/AuditoriaIndisponivelException.java`
- `src/main/java/br/com/emilly/jogos/exception/FalhaVerificacaoSenhaException.java`
- `src/main/java/br/com/emilly/jogos/repository/EventoSegurancaRepository.java`
- `src/main/java/br/com/emilly/jogos/repository/ProtecaoAutenticacaoRepository.java`
- `src/main/java/br/com/emilly/jogos/security/ProtecaoAutenticacaoProperties.java`
- `src/main/resources/db/changelog/changes/008-auditoria-protecao-autenticacao.yaml`
- `src/test/java/br/com/emilly/jogos/application/ProtecaoAutenticacaoApiTest.java`
- `src/test/java/br/com/emilly/jogos/domain/EventoSegurancaTest.java`
- `src/test/java/br/com/emilly/jogos/domain/ProtecaoAutenticacaoTest.java`
- `src/test/java/br/com/emilly/jogos/support/SchemaTemporario.java`

Os ajustes em testes históricos refletem a inclusão da operação de auditoria no contrato e na autorização, os três changeSets adicionais, a restauração do esquema da conexão em testes de migração e a verificação de ausência de auditoria falsa quando a emissão de sessão falha.

## Diferença em relação ao manifesto auditado

O manifesto anterior tinha 52 candidatos. As correções preservaram todos os caminhos anteriores, acrescentaram dois arquivos novos e modificaram um arquivo que estava igual ao HEAD. O total agora é 55, com três documentos preexistentes da Aula 16, 24 modificados da Aula 17 e 28 novos da Aula 17.

| Correção | Arquivos revistos desde a auditoria |
|---|---|
| A17-01 | `ContaAcesso.java`, `SecurityConfig.java`, `ApiExceptionHandler.java`, novo `FalhaVerificacaoSenhaException.java` e regressão em `ProtecaoAutenticacaoApiTest.java`. |
| A17-02 | `SecurityConfig.java` e regressão em `ProtecaoAutenticacaoApiTest.java`. |
| A17-03 | `MigracaoContaAcessoTest.java`, `MigracaoComercialTest.java` e novo `support/SchemaTemporario.java`. |
| Registros | `README.md`, `docs/aula-17-evidencias.md`, `docs/aula-17-conformidade.md` e este inventário. |
