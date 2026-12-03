# Matriz de conformidade — Aula 17

A matriz avalia evidências locais e preserva o marco publicado da Aula 16. Os resultados de aprendizagem abaixo avaliam a demonstração técnica e a fundamentação escritas. A comprovação individual aparece em AC03. O material prevê 39 changeSets no Suporte OS. No Jogos, a evolução equivalente vai de 51 para 54. A autorização desta etapa cobre trabalho local, e o marco Git permanece pendente. [Material oficial](https://github.com/jeffersonarpasserini/suporteos2026/blob/main/docs/17aula/17aula.md)

| ID | Resultado ou obrigação | Estado | Evidência ou limite |
|---|---|---|---|
| RA01 | Diferenciar brute force, stuffing e spraying | ATENDIDO | Modelo de ameaças e classificação da atividade. |
| RA02 | Distinguir hashing e contenção on-line | ATENDIDO | Modelo de ameaças. |
| RA03 | Explicar limite, janela e duração | ATENDIDO | Política tipada, guia e testes com instante fixo. |
| RA04 | Reconhecer DoS por lockout | ATENDIDO | Modelo de ameaças, prazo finito e teste sem prorrogação. |
| RA05 | Igualar contrato externo das rejeições | ATENDIDO | Comparação HTTP MVC e preservação de Bearer em OpenAPI. |
| RA06 | Correlacionar sem login em texto aberto | ATENDIDO | SHA-256 e migração. Vetor independente e comparação de caixa/espaços. |
| RA07 | Controlar concorrência persistente | ATENDIDO | Upsert, lock e teste da atividade autônoma com espera observada. |
| RA08 | Distinguir log, evento, trilha e não repúdio | ATENDIDO | Guia e limites de acesso ao banco. |
| RA09 | Selecionar atributos para investigação | ATENDIDO | Evento tipado, origem observada, ator e alvo históricos. |
| RA10 | Excluir segredos de eventos e respostas administrativas | ATENDIDO | DTO fechado, relatório projetado e testes HTTP/Newman. |
| RA11 | Impedir quebra de linha e origem forjada | ATENDIDO | Validação de literal, forwarded headers desabilitados e testes. |
| RA12 | Preservar evento e ação na transação | ATENDIDO | Restrições temporárias no PostgreSQL e leituras independentes. |
| RA13 | Limitar consulta ao administrador | ATENDIDO | Filtro, proxy de serviço e matriz HTTP. |
| RA14 | Testar fronteiras sem espera real | ATENDIDO | ProtecaoAutenticacaoTest e Clock controlado no MockMvc. |
| RA15 | Justificar riscos e controles adicionais | ATENDIDO | Matriz de ameaças e proposta de retenção. |
| AC01 | Confirmar marco inicial e baseline | ATENDIDO | 450 testes e JaCoCo no marco de partida, com logs preservados. |
| AC02 | Transferir para Jogos com migração, API, diagramas, SQL e evidências | ATENDIDO | Guia, migração 008, snapshot, nove diagramas, coleção e relatório. |
| AC03 | Comprovar operação manual, participação em grupo e aprendizagem individual | NÃO VERIFICADO | O material local registra a atividade automatizada e as respostas escritas. |
| AC04 | Executar checkpoints formais e documentar desenvolvimento incremental | PARCIALMENTE ATENDIDO | Três checkpoints aprovados e com logs. O ponto A antecedeu a migração, mas sua primeira rodada isolada veio após B. A aprovação de C veio com a auditoria de D já integrada. |
| AC05 | Responder às oito perguntas do professor | ATENDIDO | Modelo de ameaças, seção Questões do §35. |
| AC06 | Publicar o marco reproduzível da Aula 17 | NÃO ATENDIDO | Revisão independente e autorização de publicação pendentes. |

Total de 21 obrigações sem dupla contagem. São 18 atendidas, uma parcialmente atendida, uma não atendida e uma não verificada.

## Referências cruzadas às 37 seções

| Seções | Evidência e IDs |
|---|---|
| 1–3 | Escopo e resultados (RA01–RA15), commit de partida e baseline (AC01). |
| 4–8 | Modelo, BCrypt, política, lockout e equivalência (RA01–RA05, RA15). |
| 9–11 | Hash, entidade, lock e upsert (RA06, RA07, RA14). |
| 12–15 | Trilha, evento, proxies e injeção (RA08–RA11). |
| 16–19 | Migração, fluxo, sequência e estados (AC02, RA05, RA07, RA12, RA14). |
| 20–23 | Eventos administrativos, consulta e testes (RA09–RA14, AC04). |
| 24–28 | Newman, SQL, riscos, diagnóstico, retenção e falha fechada (AC02, RA07, RA10, RA12, RA15). |
| 29 | A: domínio e propriedades. B: migração e locks. C: login HTTP. D: eventos e consulta. E: contrato, Postman e revisão. Ver cronologia de checkpoints em AC04. |
| 30 | Checklist abaixo e verificação final (AC02, AC04). |
| 31–33 | Transferência e atividades (AC02, AC03, RA07, RA15). |
| 34–35 | Rubrica, erros críticos e questões (AC05, tabela abaixo). |
| 36–37 | Referências oficiais e marco Git (AC06). |

Checklist do §30, por evidência existente na matriz:

- Configuração, quinta falha, fronteira e limpeza: RA03 e RA14.
- Normalização, conta inexistente e ausência de login no evento: RA05, RA06 e RA10.
- Lock, eventos de administração e ciclo de tokens: RA07, RA09 e RA12.
- Sem senha ou token e consulta por perfil, filtro e página: RA10 e RA13.
- Liquibase, coleção JSON e cobertura: AC02 e AC04.

## Rubrica do §34

| Critério | Peso | Implementação e comprovação | Limitação | Estado |
|---|---:|---|---|---|
| Modelo de ameaça | 15% | Cenários comerciais, classificação, controles e risco residual | Discussão em grupo depende de comprovação humana | ATENDIDO |
| Política temporal | 15% | Cinco falhas, janelas parametrizadas, testes de fronteira | Valores de produção dependem de dados operacionais | ATENDIDO |
| Concorrência e transação | 15% | PostgreSQL com upsert, locks e rollback observado | Mecanismos demonstrados nas disputas registradas | ATENDIDO |
| Minimização de dados | 15% | Hash, validação da origem, DTO e metadados sanitizados | SHA-256 determinístico e IP ainda exigem controle de acesso | ATENDIDO |
| Auditoria | 15% | Doze eventos e fronteiras transacionais | Garantias de retenção e backup dependem da operação | ATENDIDO |
| Autorização | 10% | Proteção HTTP e de método | Perfis existentes no Bearer seguem a política da Aula 16 | ATENDIDO |
| Testes | 10% | Checkpoints e suíte final no PostgreSQL | Resultados cobrem os cenários registrados | ATENDIDO |
| Documentação e Git | 5% | Guia, evidências, contratos e inventário local | Marco da Aula 17 ainda sem publicação | PARCIALMENTE ATENDIDO |

A revisão dos erros críticos considera segredo e resposta genérica (RA05, RA10), persistência e concorrência (RA07), exclusividade administrativa (RA13), limites de não repúdio e risco de lockout (RA04, RA08). Os testes preservam eventos dentro de cada esquema temporário durante a execução. O descarte ocorre no encerramento dos esquemas de teste. A matriz descreve conformidade demonstrada; a avaliação acadêmica cabe ao professor.

Na revalidação pós-auditoria, RA05 incluiu a falha interna de BCrypt com resposta genérica e rollback. RA12 passou a ter evidência de limpeza excepcional dos esquemas de testes de migração. RA13 inclui GET e as três identidades em HEAD, com recusa do operador no filtro. Os estados e os identificadores permanecem os mesmos. O isolamento por `search_path` conserva os privilégios existentes da role. [Evidências pós-auditoria](aula-17-evidencias.md#correções-pós-auditoria-de-03122026)
