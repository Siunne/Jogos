# Evidências e relatório técnico — Aula 17

## A–D · Escopo, baseline, fontes e ameaças

O incremento adiciona contenção persistente de login e auditoria estruturada ao último marco da Aula 16. A branch de partida é `main`, com HEAD e `origin/main` em `c1675ba8f0124b6cee8568f294a310d3d8eb93f1`. O objeto da tag anotada é `cc5cd72c61ffcd964768d77a5bac03b59636df7a`. O staging estava vazio e os três documentos da Aula 16 já estavam modificados. Os hashes foram capturados antes das alterações da Aula 17.

O baseline Windows `.\mvnw.cmd clean verify` executou 450 testes, com zero falhas, erros e ignorados. O JaCoCo executou o portão com sucesso. O PostgreSQL confirmou `jogos_test` antes da criação do esquema e o esquema foi removido após a execução. Antes do clean, os relatórios anteriores foram copiados para o diretório temporário de evidências. Os 35 testes Node e os Newman padrão (140/358) e temporal (7/14) correspondem ao marco histórico da Aula 16.

Na suíte inicial da Aula 17, um teste de persistência leu os 51 changeSets do esquema `public` de `jogos_test`. Dois testes históricos de migração devolviam conexões ao pool com esse esquema fixo. Ambos passaram a restaurar o esquema que receberam. O baseline foi reconfirmado em uma exportação de `HEAD`, com o esquema do pool explicitamente configurado, e aprovou novamente 450 testes e o JaCoCo. A rodada final da Aula 17 aplicou a mesma configuração de isolamento.

Foram analisadas as 37 seções do material e os 15 resultados de aprendizagem. O Jogos tem 51 changeSets na Aula 16 e 54 na Aula 17. A demonstração didática separa permissão de registro de falha. O Jogos mantém a decisão e o registro sob a mesma aquisição pessimista, preservando a confirmação dos eventos antes de HTTP 401. A paginação usa os nomes do contrato do Jogos, em português. As instruções de publicação da seção 37 ficaram para a revisão. [Material oficial](https://github.com/jeffersonarpasserini/suporteos2026/blob/main/docs/17aula/17aula.md) · [Matriz de ameaças](aula-17-modelo-ameacas.md)

## E–N · Implementação, fronteiras e autorização

O guia descreve a política tipada, a normalização SHA-256, as duas entidades e a migração, o fluxo de login, os doze eventos, as fronteiras transacionais, a ordem de locks e a minimização. A consulta administrativa usa o filtro HTTP e a autorização de método. A regra de 70% em linhas e 40% em branches foi preservada. O cenário de validade residual ainda pertence à Aula 16. [Guia técnico](aula-17-auditoria-seguranca.md) · [Diagramas](aula-17-diagramas.md)

## O–T · OpenAPI, laboratório e testes

A API servida contém 48 operações, 34 caminhos, 42 schemas e 11 tags funcionais. O snapshot da Aula 17 inclui o novo endpoint e os schemas, preserva o `anyOf` da Aula 16 e documenta 503 para falha obrigatória de auditoria nas ações que gravam eventos. A matriz HTTP mais recente percorre as 48 operações com três identidades, totalizando 144 combinações.

O Newman da Aula 17 exercita autenticação, alterações administrativas, sessão, consulta protegida, cinco falhas e a sexta tentativa com a senha correta. O laboratório separa a conta descartável do administrador e do operador utilizados nos demais fluxos. O experimento de cinco falhas prevê cinco eventos LOGIN_FALHA, um evento BLOQUEIO_TEMPORARIO_ATIVADO e uma recusa subsequente. A medição do instante exato está no teste HTTP com relógio fixo. [Coleção](../postman/Jogos-Aula17.postman_collection.json) · [Executor](../scripts/aula17-laboratorio.ps1)

| Evidência SQL sanitizada do laboratório | Resultado |
|---|---|
| Conta descartável | Uma linha com cinco falhas, janela inicial e término de bloqueio persistidos |
| Login inexistente | Uma linha com uma falha e prazo de bloqueio ausente |
| Ativação e recusa | Uma ocorrência de cada tipo |
| Falhas | Seis no total, incluindo a conta inexistente |
| Auditoria | Doze tipos observados e 23 eventos. A criação inicial teve ator ausente |
| Origem | Loopback na conexão do laboratório local |

Os testes de integração consultam o banco após as requisições, com transações independentes. O teste obrigatório prepara três falhas e observa a espera da segunda transação por `pg_blocking_pids`. O resultado é cinco falhas com uma ativação, repetido cinco vezes. Os cinco métodos concorrentes novos somam 15 cenários distintos e 19 invocações, incluindo inserção inicial, várias tentativas, isolamento e as duas ordens de sucesso contra quinta falha, falha abaixo do limite, troca de senha, bloqueio administrativo, inativação de Pessoa e logout global. A ordem é forçada mantendo a transação líder aberta até observar a espera.

As restrições temporárias em PostgreSQL provocam falha na auditoria de login, criação, senha, perfis, status, refresh aceito, replay, logout local e global. O teste de falha de emissão JWT verifica que nenhuma auditoria falsa de sucesso apareceu. O replay com a restrição removida confirma revogação e evento após 401. O teste de migração verifica catálogo, 51 → 54 → 51, checks, índices, ausência de dependência referencial de contas e preservação dos dados anteriores. A inicialização usa `ddl-auto=validate`.

## W · Checkpoints e desenvolvimento incremental

| Ponto | Comando ou evidência | Resultado registrado |
|---|---|---|
| A | Propriedades, entidade e teste temporal | Arquivos de domínio preparados antes da migração. A evidência executável isolada veio no checkpoint 2, após a integração do esquema. |
| B / checkpoint 1 | `.\mvnw.cmd test "-Dtest=PersistenciaJpaTest"` | Rodada inicial: 5 testes, uma falha porque a consulta histórica contava 008 como migração antiga. A correção delimitou os prefixos antigos. Rodada seguinte: 5 aprovados. |
| Checkpoint 2 | `.\mvnw.cmd test "-Dtest=ProtecaoAutenticacaoTest"` | 3 aprovados na execução isolada. |
| C e D / checkpoint 3 | `.\mvnw.cmd test "-Dtest=ProtecaoAutenticacaoTest,ProtecaoAutenticacaoApiTest"` | Rodada aprovada: 35 testes, sem falhas, erros ou ignorados. O cenário formal foi validado após a integração de auditoria. |
| E | Contrato servido, laboratório e revisão | Contrato JSON/YAML, coleção própria, diagramas renderizados e inspecionados e documentação temática. |

Falhas intermediárias foram preservadas nos logs temporários. O primeiro comando combinado sofreu divisão do argumento PowerShell. Uma rodada HTTP revelou rollback indevido para login inexistente, corrigido na exceção específica do carregamento de usuário. Os testes de consulta foram ajustados para ordenar com timestamps controlados e restaurar o relógio antes de validar JWT. O teste de disputa com Pessoa precisou executar o flush da transação líder para observar o lock que antecede o commit. O primeiro Newman passou todas as asserções, mas rejeitou seis corpos de auditoria porque os campos opcionais apareciam como nulos e o schema ainda não os aceitava. O contrato passou a declarar explicitamente esses nulos.

A sequência temporal demonstrada na coleção é automatizada. As respostas públicas têm 401 e mensagem equivalente para a conta inexistente e a descartável bloqueada. O documento de ameaças classifica os três cenários, discute controles contra spraying e risco de DoS e responde às oito perguntas do §35. Operação manual, participação em grupo e aprendizagem individual aguardam comprovação. [Atividade e questões](aula-17-modelo-ameacas.md)

## U–V · Cobertura e regressões

| Verificação final em 03/12/2026 | Resultado |
|---|---|
| Maven `.\mvnw.cmd clean verify` | **489 aprovados**, zero falhas, erros e ignorados. BUILD SUCCESS. Inclui 34 invocações em ProtecaoAutenticacaoApiTest, três em ProtecaoAutenticacaoTest e duas em EventoSegurancaTest. |
| JaCoCo 0.8.16 | `prepare-agent`, `report` e `check` executados. Portões de 70% de linhas e 40% de branches aprovados. |
| Newman, JAR do build final | **39 requisições, 76 verificações, 10 operações**, zero falhas de execução e de contrato. |
| Node | **38 aprovados**, zero falhas ou ignorados. Três novos testes usam o contrato e o relatório da Aula 17. As verificações das coleções históricas leram os artefatos preservados. |
| Migração | 54 changeSets no banco vazio e no upgrade. Rollback para 51 com dados anteriores preservados. |
| OpenAPI | JSON servido, YAML servido e snapshot equivalentes nos campos contratuais. |
| Diagramas | Nove blocos renderizados no Chrome com Mermaid 12.4.1. Os SVGs foram inspecionados visualmente. |

| Métrica | Aula 16 | Aula 17 |
|---|---:|---:|
| Linhas | 1707/1759 (97,04%) | 1883/1938 (97,16%) |
| Branches | 668/752 (88,83%) | 765/866 (88,34%) |
| Instruções | 7991/8274 (96,58%) | 8968/9277 (96,67%) |
| Métodos | 486/503 (96,62%) | 527/546 (96,52%) |
| Classes | 114/115 (99,13%) | 123/124 (99,19%) |

| Classe | Linhas | Branches |
|---|---:|---:|
| ProtecaoAutenticacao | 29/30 | 31/40 |
| ProtecaoAutenticacaoProperties | 10/10 | 11/12 |
| ProtecaoAutenticacaoService | 13/15 | — |
| EventoSeguranca | 25/25 | 12/12 |
| AuditoriaSegurancaService | 17/17 | 12/14 |
| AutenticacaoService | 31/33 | 4/4 |
| SessaoAutenticacaoService | 61/62 | 19/22 |
| ContaAcessoService | 65/65 | 23/34 |
| AuditoriaSegurancaController | 7/7 | — |
| SecurityConfig | 55/55 | 6/6 |

As classes e cenários das aulas anteriores continuam na suíte Maven. Os ajustes existentes cobrem a expansão do contrato e da autorização, a migração, o isolamento de conexões e os efeitos de auditoria na falha de emissão. O contrato histórico e as coleções anteriores permanecem preservados. A validação da fronteira temporal desta aula usou Clock no PostgreSQL e MockMvc, dispensando um Newman com configuração de tempo reduzido.

## X–Z · Conformidade, integridade e parecer

O modelo, a rubrica ponderada, a transferência temática e as atividades estão registrados nos documentos da aula. O laboratório final confirmou o esquema, executou os fluxos, salvou os resultados sanitizados, encerrou o JAR e removeu exclusivamente o esquema que criou. [Matriz de conformidade](aula-17-conformidade.md) · [Inventário e hashes iniciais](aula-17-inventario.md)

A implementação local tem evidências para a auditoria independente. A avaliação humana, a publicação e a revisão geral permanecem pendentes. Os snapshots anteriores, os changeSets 001–007 e os três documentos preexistentes da Aula 16 foram preservados. O manifesto final dos candidatos foi gerado fora da árvore do Git.

## Correções pós-auditoria de 03/12/2026

Os resultados acima são da implementação original. A auditoria independente executou 160 testes dirigidos e repetiu o Newman com 39 requisições e 76 verificações. No início das correções, os 52 candidatos conferiam com o manifesto anterior e os três documentos da Aula 16 conferiam com seus hashes iniciais.

| Achado | Evidência anterior | Correção e evidência dirigida |
|---|---|---|
| A17-01 · erro no verificador de senha | A constraint de 006 verifica a forma do hash, mas admite dois dígitos de custo fora de 04–31. Uma conta sintética criada diretamente no esquema de teste com custo 03 recebeu 401 e deixou uma linha na proteção. O código efetivo do Spring Security lança `IllegalArgumentException` para custo ou salt inválidos e para identificadores de encoder desconhecidos. BCrypt também pode devolver `false` para um formato incompatível. | A validação BCrypt do domínio passou a ser compartilhada com o verificador. Erro de formato/custo ou a exceção esperada do delegate gera `FalhaVerificacaoSenhaException`. A transação aborta e o handler usa o mesmo 401 MVC das credenciais rejeitadas. O teste com PostgreSQL confirmou ausência de contador, evento e sessão no erro, enquanto a senha efetivamente incorreta confirmou contador e LOGIN_FALHA. Nenhuma credencial preexistente foi alterada. |
| A17-02 · HEAD no filtro administrativo | No JAR anterior em loopback, GET e HEAD retornaram 401, 403 e 200 para anônimo, operador e administrador. Com JWT real, MockMvc confirmou que a recusa HEAD do operador já havia selecionado o controller. | O filtro agora exige ADMINISTRADOR também para HEAD. O teste comprova que o operador recebe 403 antes de selecionar o handler, que o administrador consegue consultar e que o anônimo recebe 401. São três combinações adicionais de HEAD, além das 144 combinações das operações documentadas com três identidades. OpenAPI continua com 48 operações, 34 caminhos, 42 schemas e 11 tags. |
| A17-03 · preparação e limpeza de esquemas | Os testes de migração criavam o esquema e chamavam `setSchema` antes do `try/finally`. Os testes restauravam o esquema diante de erros no corpo, mas não cobriam falha depois da criação e durante a seleção. | O recurso de teste registra propriedade somente após `CREATE SCHEMA` bem-sucedido. O fechamento reverte a transação pendente, restaura o esquema e remove o esquema criado por uma conexão de limpeza. Se a restauração falhar, tenta abortar a conexão. O try-with-resources preserva a exceção primária. Testes cobrem falha simulada após a troca real de esquema, falha SQL real com transação aberta e tentativa real de criação duplicada. |

A rodada posterior dirigida aprovou 120 testes, sem falhas, erros ou ignorados. As execuções anteriores ficaram preservadas em logs temporários separados. `search_path` restringe resolução de nomes sem qualificação. A role ainda possui `USAGE` em `public`; uma barreira para acesso qualificado depende de privilégios, cuja revisão é de infraestrutura. Os testes adotaram esquema dedicado no pool. Nenhum privilégio, role ou objeto de `public` foi alterado.

Permanecem sem ensaio duas JVMs independentes e medição quantitativa dos canais laterais de tempo. A resposta 401 é uniforme no contrato verificado. Execução manual no Postman, atividade em grupo e aprendizagem individual continuam dependentes de comprovação humana.

### Rodada completa dos arquivos corrigidos

| Verificação | Resultado pós-auditoria |
|---|---|
| Maven `.\mvnw.cmd clean verify` | **494 aprovados**, zero falhas, erros ou ignorados. BUILD SUCCESS. |
| JaCoCo | `prepare-agent`, `report` e `check` concluídos. Portões de 70% de linhas e 40% de branches aprovados. |
| Newman com o JAR final | **39 requisições, 76 verificações e 10 operações**, zero falhas de execução e de contrato. |
| Node após os artefatos finais | **38 aprovados**, zero falhas ou ignorados. |
| Banco e OpenAPI | **54 changeSets**, 48 operações, 34 caminhos, 42 schemas, 11 tags. JSON, YAML e snapshot equivalentes nos campos contratuais. |

| Contador JaCoCo | Cobertos / total | Cobertura |
|---|---:|---:|
| Linhas | 1888/1943 | 97,17% |
| Branches | 769/870 | 88,39% |
| Instruções | 8997/9308 | 96,66% |
| Métodos | 529/548 | 96,53% |
| Classes | 124/125 | 99,20% |

A consulta final ao catálogo confirmou a ausência dos esquemas identificados nas execuções pós-auditoria. Quatro esquemas com nomes de laboratórios históricos das Aulas 10 e 12 permaneceram no catálogo. A execução atual não estabeleceu vínculo com esses quatro esquemas, que foram preservados.
