# Aula 17 — Auditoria e proteção da autenticação

O Jogos usa PostgreSQL para coordenar tentativas de login entre instâncias e registrar os eventos de autenticação, sessão e administração de contas. O incremento mantém as regras comerciais, o RBAC e o ciclo de tokens das aulas anteriores. [Material oficial](https://github.com/jeffersonarpasserini/suporteos2026/blob/main/docs/17aula/17aula.md)

## Configuração e reprodução

| Variável | Padrão | Efeito |
|---|---|---|
| `AUTH_MAX_FAILED_ATTEMPTS` | `5` | Falha que ativa a contenção |
| `AUTH_FAILURE_WINDOW` | `PT15M` | Janela iniciada pela primeira falha |
| `AUTH_LOCK_DURATION` | `PT15M` | Intervalo contado a partir da falha que atinge o limite |

O prefixo é `app.security.authentication-protection`. As durações devem ser positivas, com precisão de microssegundos e até 365 dias. O limite é um inteiro positivo. O início da janela é inclusivo. Uma tentativa no instante final começa um novo ciclo. A primeira falha após expirar o bloqueio abre nova janela, inclusive quando o prazo de contenção é menor que a janela anterior. O relógio compartilhado da Aula 16 continua injetável. A contenção deixa intacto o status administrativo da conta.

Use o perfil `test` com `jogos_test` e um esquema exclusivo indicado por `currentSchema` na URL JDBC. Confirme o banco e o esquema por SQL. Execute `.\mvnw.cmd clean verify` e use o JAR em loopback com as propriedades de teste e um administrador inicial fictício. Informe `AULA17_BASE_URL`, `AULA17_BANCO_TESTE_CONFIRMADO=jogos_test` e as variáveis de login e senha do administrador de teste. Execute `npm.cmd exec --offline --package=newman -- node scripts/aula17-newman.cjs`. O laboratório espera um esquema recém-migrado com o bootstrap habilitado. Encerre a instância antes de remover o esquema temporário.

O [executor PowerShell](../scripts/aula17-laboratorio.ps1) automatiza a confirmação do catálogo, a criação de um esquema, a inicialização em loopback, as capturas HTTP e SQL e a limpeza. Com JAR e Newman disponíveis, execute `.\scripts\aula17-laboratorio.ps1`. Use `-Psql` se o executável não estiver no PATH. Os relatórios projetados e o manifesto do laboratório ficam em `target`.

## Fronteiras e locks

O login obtém a chave SHA-256 UTF-8 em hexadecimal minúsculo da normalização de `ContaAcesso`, que remove espaços ASCII nas extremidades e aplica `Locale.ROOT`. Identificadores de sintaxe válida sem conta também usam o mesmo fluxo. A aplicação conserva a regra histórica de rejeitar caracteres de controle em nomes de conta. A chave serve para correlação e continua suscetível à tentativa de descoberta por dicionário. HMAC com chave rotacionável é uma extensão possível.

O upsert garante uma linha por chave. O lock pessimista da proteção é adquirido antes dos locks de Conta e Pessoa. A verificação ocorre após obter a proteção. Quando liberado, o fluxo mantém Conta, Pessoa e o contador estabilizados durante a autenticação e a criação da sessão. O tempo da falha é lido depois das possíveis esperas e do resultado do autenticador. O bloqueio ativo recusa antes de consultar credenciais ou executar BCrypt. O fluxo confirma o contador e os eventos de falha ao lançar exclusivamente `CredenciaisInvalidasException`. A consulta de usuário exclui somente `UsernameNotFoundException` da regra de rollback para permitir a persistência da falha de login anônimo. Falhas de infraestrutura escapam dessa tradução.

A ordem do login é **proteção → conta → pessoa → sessão nova → evento**. Refresh mantém **conta → pessoa → sessão → evento**. Logout mantém **conta → sessão → evento**. Alterações de conta usam **advisory administrativo → conta → evento**. As rotas que mudam Pessoa preservam os locks da Aula 16. Operações administrativas e de sessão não acessam o contador, e o login não adquire o advisory administrativo. A preparação de um evento grava apenas IDs históricos, sem locks adicionais em contas por chave estrangeira.

A migração 008 acrescenta três changeSets ao projeto temático. O total do Jogos é 54, enquanto o material contabiliza 39 no Suporte OS. A migração usa timestamps com fuso, checks do PostgreSQL e índices em `(ocorrido_em DESC, id DESC)` e `(tipo, ocorrido_em DESC, id DESC)`.

## Eventos

A origem é o endereço literal visto por `getRemoteAddr()`. `server.forward-headers-strategy=none` impede que os cabeçalhos encaminhados substituam a origem neste projeto. Atrás de proxy, o endereço registrado pode ser o do proxy. Origem ausente ou inválida resulta em campo nulo. A validação rejeita controles, CR/LF e entradas fora do formato e tamanho permitidos. Os registros administrativos não incluem a chave de correlação.

| Evento | Emissão e identidade | Repetições |
|---|---|---|
| LOGIN_SUCESSO | Sessão criada e contador limpo. Ator e alvo são a conta autenticada. | Cada login bem-sucedido cria uma família e um evento. |
| LOGIN_FALHA | Credencial rejeitada. IDs ausentes, chave do login normalizado. | Uma ocorrência para cada falha admitida. |
| LOGIN_RECUSADO_BLOQUEIO | Bloqueio ativo. IDs ausentes, chave do login normalizado. | Cada recusa é auditada, com prazo e contador preservados. |
| BLOQUEIO_TEMPORARIO_ATIVADO | Falha que atinge o limite na mesma transação do contador. IDs ausentes, chave do login. | Uma ativação por ciclo. |
| CONTA_CRIADA | Alvo é a nova conta. Ator administrativo, ou ausente no bootstrap. | Somente criação efetiva. |
| SENHA_ALTERADA | Ator e alvo são o titular. | Somente alteração efetiva. |
| PERFIS_ALTERADOS | Ator administrativo, alvo da mudança. | O mesmo conjunto não gera evento adicional. |
| STATUS_ALTERADO | Ator administrativo, alvo da mudança. | O mesmo status não gera evento adicional. |
| REFRESH_SUCESSO | Rotação aceita. Ator e alvo correspondem à conta identificada pela credencial válida. | Cada rotação aceita produz um evento. |
| REFRESH_FALHA | Rejeição. Ator ausente, alvo apenas quando identificado com segurança. | Cada recusa é auditada, inclusive replay. |
| LOGOUT | Revogação efetiva de família. Ator ausente no endpoint público, alvo da sessão apresentada. | Repetições e credenciais desconhecidas preservam o 204 e não emitem evento de revogação. |
| LOGOUT_GLOBAL | Revogação efetiva. Ator e alvo são a conta do Bearer vinculado. | Quando não há sessões ativas para revogar, não há novo evento. |

Cada evento obrigatório participa da transação da ação. Uma falha de persistência do evento reverte a ação e retorna 503. No refresh inválido, a exceção específica da Aula 16 preserva a revogação da família junto com a auditoria após 401. Nenhum evento usa senha, hash BCrypt, token, hash de refresh, chave JWT, cabeçalho, corpo da requisição ou texto livre. O filtro de privacidade já existente restringe parâmetros, exceções e linhas rejeitadas nos logs de persistência.

## Consulta

`GET /api/auditoria-seguranca?tipo=LOGIN_FALHA&page=0&size=20` exige ADMINISTRADOR tanto no filtro HTTP quanto no serviço. Retornos esperados são 200 para administrador, 401 para anônimo, 403 para operador e 400 para parâmetros inválidos. O tamanho vai de 1 a 100. A API usa a página estável do Jogos, com `conteudo`, `pagina`, `tamanho`, `totalElementos`, `totalPaginas`, `primeira` e `ultima`. A ordenação é decrescente por instante e por ID. O DTO contém ID, tipo, instante, ator, alvo e endereço observado. A API expõe somente leitura de eventos.

O login conserva o `401` MVC com a mesma mensagem e estrutura para as rejeições de credenciais. O erro do filtro Bearer permanece distinto e documentado por `anyOf` em login e refresh. O caminho de bloqueio evita BCrypt e, portanto, pode produzir diferenças de tempo.

## Segurança e retenção

O log operacional permite diagnosticar o sistema. O evento de segurança registra um fato em formato fechado. A trilha combina eventos para reconstruir as ações no tempo. Um banco gravado pela própria aplicação é sujeito a alterações de operadores privilegiados e não oferece prova criptográfica de autoria. Em produção, restrinja privilégios do banco, use TLS, sincronize relógios, monitore volume e acesso e proteja backups.

Uma política inicial a aprovar pode manter contadores inativos por sete dias e eventos por noventa dias, com exceções para investigação. Ao selecionar contadores para descarte futuro, reavalie sob lock que o bloqueio expirou e a janela está encerrada. Use lotes curtos e um corte de inatividade que considere a última janela e o último bloqueio. A rotina deve coordenar exclusão e upsert com o fluxo de login, incluindo tentativa novamente quando uma linha for removida entre upsert e lock. Se for necessário apurar a idade de contadores zerados, adicione um timestamp operacional antes de automatizar essa seleção. Retenção de eventos segue finalidade de investigação, com controle de acesso, descarte verificável e expiração coerente dos backups. IP pode ser dado pessoal e deve seguir a política institucional. O incremento entrega a proposta, sem rotina automática de descarte.

[Modelo de ameaças](aula-17-modelo-ameacas.md) · [Diagramas](aula-17-diagramas.md) · [Contrato](aula-17-openapi.yaml) · [Coleção](../postman/Jogos-Aula17.postman_collection.json)
