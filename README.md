# Jogos

Projeto desenvolvido em Java com Spring Boot para gerenciamento de jogos.

## Tema

Sistema para cadastrar e organizar jogos por gênero.

## Entidades

- Jogo
- GeneroJogo

## Relacionamento

GeneroJogo 1:N Jogo

Um gênero pode possuir vários jogos e cada jogo pertence a um gênero.

## Tecnologias

- Java 21
- Spring Boot
- Maven
- Spring Web
- Validation
- Spring Data JPA
- PostgreSQL
- Liquibase

## Perfis

O projeto possui configurações separadas para os ambientes:

- dev
- test
- prod

As credenciais reais do banco de dados são mantidas fora do versionamento.

## Banco de dados

O PostgreSQL é utilizado nos ambientes de desenvolvimento e teste.

O Liquibase é responsável pela criação e evolução do esquema do banco de dados, enquanto o Hibernate valida o esquema por meio de `ddl-auto=validate`.

## Teste da aplicação

Endpoint:

```text
GET /api/health
```

Resultado esperado:

```text
OK
```

Para executar os testes:

```powershell
.\mvnw.cmd test
```

## Aula 04

A documentação da persistência, diagrama, restrições e evidências dos testes está disponível em:

`docs/aula-04-persistencia.md`

## Aula 05

Nesta aula foram implementados repositories com Spring Data JPA, serviços transacionais, consultas derivadas, tratamento de exceções, rollback e dirty checking.

Foram criados:

- `GeneroJogoRepository`
- `JogoRepository`
- `GeneroJogoService`
- `JogoService`
- `RecursoNaoEncontradoException`
- `RecursoDuplicadoException`

A documentação da Aula 05 está disponível em:

`docs/aula-05-repositories-servicos-transacoes.md`

Ao final da aula, foram executados 20 testes com sucesso.

## Aula 09 — OpenAPI

O contrato da Jogos API está documentado com springdoc 3.0.3, compatível com Spring Boot 4.0.8. A [documentação da Aula 09](docs/aula-09-openapi.md) contém execução segura, matriz das 18 operações, ficha de contrato, laboratório visual, segurança e resultados reais. Consulte também o [YAML gerado](docs/aula-09-openapi.yaml), as [evidências](docs/aula-09-evidencias.md) e a [auditoria](docs/aula-09-auditoria.md).

Em dev/test: `/v3/api-docs`, `/v3/api-docs.yaml` e `/swagger-ui.html`. Em prod, os endpoints documentais ficam desabilitados. Para a instância segura de testes e as variáveis locais necessárias, siga o guia antes de executar os exemplos.

A Aula 09 foi publicada no commit `96fd68ff7964bc8e351d54c9a097be4110fe3e7e`, com a tag `aula-09-openapi`.

## Aula 10 — Pessoas, papéis e vendas de jogos

O [guia da Aula 10](docs/aula-10-pessoas-vendas.md) reúne modelagem por composição, validação fiscal, migração 005, 20 novas operações, preço histórico e finalização transacional. Consulte o [contrato atual](docs/aula-10-openapi.yaml), a [coleção completa](postman/Jogos-Aula10.postman_collection.json), as [evidências](docs/aula-10-evidencias.md) e a [auditoria](docs/aula-10-auditoria.md).

A Aula 10 foi publicada no commit `0a7b201c5b61ae13a2832f734aac70bcd196e301`, tag `aula-10-pessoas-vendas`. Seu contrato e suas evidências são históricos. Exemplos e coleções devem utilizar o banco de testes.

## Aula 11 — Concorrência de estoque

O [guia da Aula 11](docs/aula-11-concorrencia.md) documenta locking pessimista, ordem de aquisição, cuidados com refresh e atualizações de cadastro, diagnóstico e atividades. Consulte as [evidências reais](docs/aula-11-evidencias.md), a [matriz de conformidade](docs/aula-11-auditoria.md), o [contrato atual](docs/aula-11-openapi.yaml) e o [inventário](docs/aula-11-arquivos.md). Os contratos das Aulas 09 e 10 foram preservados.

A Aula 11 foi publicada em `56ce7361da8f8f384c1f51125254b7a424ec8859`, tag `aula-11-concorrencia-estoque`. Seu contrato e evidências permanecem históricos.

## Aula 12 — Autenticação HTTP Basic

O [guia](docs/aula-12-autenticacao.md) apresenta ContaAcesso separada dos papéis comerciais, BCrypt, política UTF-8, migração006 e Spring Security stateless. Consulte [evidências](docs/aula-12-evidencias.md), [matriz](docs/aula-12-auditoria.md), [questões](docs/aula-12-questoes.md), [contrato atual](docs/aula-12-openapi.yaml) e [inventário](docs/aula-12-arquivos.md). A [coleção Aula12](postman/Jogos-Aula12.postman_collection.json) gera credenciais fictícias e autentica os fluxos anteriores.

Implementação somente local, sem staging, commit, push ou tag. Use jogos_test. Cadastro público e HTTP semTLS são simplificações de laboratório, inadequadas para produção.

## Aula 15 — Estratégia de testes e cobertura

O [guia da Aula 15](docs/aula-15-testes-cobertura.md) reúne a estratégia, o inventário, o TDD e as evidências. Para executar apenas os testes de domínio da conta no Windows, use `.\mvnw.cmd "-Dtest=ContaAcessoTest" test`. Com o PostgreSQL de teste apontado para `jogos_test`, execute `.\mvnw.cmd clean verify` para rodar a suíte, gerar `target/site/jacoco/index.html` e aplicar o portão de 70% de linhas e 40% de branches. O guia inclui a reprodução da falha controlada do portão.

## Aula 16 — Ciclo de vida dos tokens

Login e refresh emitem um JWT de 30 minutos e um refresh token opaco de uso único. A família possui inatividade de 30 minutos e limite absoluto de 8 horas por padrão. Replay encerra toda a família. Logout local ou global impede novas renovações e o JWT emitido conserva sua validade até `exp`.

Consulte o [guia](docs/aula-16-ciclo-tokens.md), a [decisão arquitetural](docs/aula-16-arquitetura.md), o [contrato OpenAPI](docs/aula-16-openapi.yaml), a [coleção Postman](postman/Jogos-Aula16.postman_collection.json), as [evidências e instruções do laboratório](docs/aula-16-evidencias.md) e a [matriz acadêmica](docs/aula-16-conformidade.md). Execute a suíte e o laboratório com o perfil `test` e o PostgreSQL `jogos_test`.

## Aula 17 — Auditoria e proteção da autenticação

O login usa contenção configurável por identificador no PostgreSQL. Eventos estruturados registram login, alterações de conta, refresh e logout. A consulta `GET /api/auditoria-seguranca` exige ADMINISTRADOR e aceita paginação e filtro por tipo.

As instruções de configuração, migração e reprodução estão no [guia da Aula 17](docs/aula-17-auditoria-seguranca.md). Consulte também o [modelo de ameaças](docs/aula-17-modelo-ameacas.md) e a [coleção Postman](postman/Jogos-Aula17.postman_collection.json).

A validação após as correções da auditoria registrou 494 testes Maven, 38 testes Node, 39 requisições Newman com 76 verificações e portão JaCoCo aprovado. [Evidências](docs/aula-17-evidencias.md) · [Matriz de conformidade](docs/aula-17-conformidade.md) · [Inventário](docs/aula-17-inventario.md)
