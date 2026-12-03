# Matriz de conformidade — Aula 16

Os 45 identificadores do relatório independente foram preservados. O encerramento de 03/12/2026 reúne a validação técnica de 02/12/2026, a confirmação do marco no GitHub e a verificação local da renderização e da paginação. [Material oficial](https://github.com/jeffersonarpasserini/suporteos2026/blob/main/docs/16aula/16aula.md) · [Evidências](aula-16-evidencias.md) · [Ordens verificadas](aula-16-concorrencia.md) · [Marco publicado](aula-16-inventario.md#marco-publicado)

| Estado | Auditoria | Antes da publicação | Encerramento |
|---|---:|---:|---:|
| ATENDIDO | 38 | 39 | 42 |
| PARCIALMENTE ATENDIDO | 3 | 2 | 1 |
| NÃO ATENDIDO | 1 | 1 | 0 |
| NÃO VERIFICADO | 3 | 3 | 2 |
| Total | 45 | 45 | 45 |

| ID | Requisito | Estado na auditoria | Estado no encerramento | Evidência | Limitação |
|---|---|---|---|---|---|
| RA01 | Distinguir access e refresh | ATENDIDO | ATENDIDO | Guia e ADR | — |
| RA02 | Explicar o estado no servidor | ATENDIDO | ATENDIDO | Serviço, repositório e ADR | — |
| RA03 | Distinguir os limites da sessão | ATENDIDO | ATENDIDO | Configuração, testes de tempo e Newman temporal | — |
| RA04 | Justificar a rotação | ATENDIDO | ATENDIDO | ADR e teste de replay | — |
| RA05 | Explicar a família | ATENDIDO | ATENDIDO | sid, entidade e linha do tempo | — |
| RA06 | Armazenar somente hash | ATENDIDO | ATENDIDO | DDL e teste de persistência por hash | — |
| RA07 | Gerar com SecureRandom | ATENDIDO | ATENDIDO | 32 bytes e teste de formato | — |
| RA08 | Modelar o ciclo no domínio e banco | ATENDIDO | ATENDIDO | Entidade, enum e tabela | — |
| RA09 | Versionar o esquema | ATENDIDO | ATENDIDO | Migração 007 | — |
| RA10 | Impedir dois usos concorrentes | ATENDIDO | ATENDIDO | Cinco disputas com um sucessor por disputa | — |
| RA11 | Confirmar revogação após 401 | ATENDIDO | ATENDIDO | Leitura independente após resposta | — |
| RA12 | Distinguir os dois logouts | ATENDIDO | ATENDIDO | Testes de isolamento nas duas ordens | — |
| RA13 | Reconhecer a validade residual | ATENDIDO | ATENDIDO | ADR, testes HTTP e Newman | — |
| RA14 | Testar tempo sem relógio real | ATENDIDO | ATENDIDO | Clock controlado | — |
| RA15 | Testar o ciclo HTTP | ATENDIDO | ATENDIDO | JUnit, Newman e sonda | — |
| CL01 | Liquibase aplicado | ATENDIDO | ATENDIDO | 51 no Jogos, com 49 na base | — |
| CL02 | Login retorna o par | ATENDIDO | ATENDIDO | 200 com par e no-store | — |
| CL03 | Banco exclui o refresh original | ATENDIDO | ATENDIDO | Hash único de 64 caracteres | — |
| CL04 | Refresh produz um par diferente | ATENDIDO | ATENDIDO | Sucessor e jti novo | — |
| CL05 | Geração anterior tem uso único | ATENDIDO | ATENDIDO | Testes sequenciais e concorrentes | — |
| CL06 | Replay revoga família | ATENDIDO | ATENDIDO | 401 e consulta SQL | — |
| CL07 | Inatividade e absoluto | ATENDIDO | ATENDIDO | Fronteiras e laboratório temporal | — |
| CL08 | Conta inativa não renova | ATENDIDO | ATENDIDO | Conta e Pessoa com motivo persistido | — |
| CL09 | Logout local encerra a família | ATENDIDO | ATENDIDO | 204 e isolamento de outra família | — |
| CL10 | Logout global encerra as famílias da conta | ATENDIDO | ATENDIDO | 204 e isolamento de outra conta | — |
| CL11 | JWT emitido continua até exp | ATENDIDO | ATENDIDO | HTTP com JWT assinado | — |
| CL12 | OpenAPI contém os comandos novos | ATENDIDO | ATENDIDO | 47 operações no documento servido | — |
| CL13 | Coleções Postman são JSON válido | ATENDIDO | ATENDIDO | Ambas as coleções executadas | — |
| CL14 | Cobertura acima do portão | ATENDIDO | ATENDIDO | JaCoCo check no clean verify | — |
| AC01 | Pré-requisitos, marco inicial e tema Jogos | ATENDIDO | ATENDIDO | main, tag Aula 15, Java 21 e PostgreSQL | — |
| AC02 | Configuração tipada e banco validado | ATENDIDO | ATENDIDO | Propriedades, testes e ddl-auto=validate | — |
| AC03 | Fidelidade HTTP do contrato | PARCIALMENTE ATENDIDO | ATENDIDO | anyOf e quatro corpos HTTP testados, exemplos e três representações do OpenAPI | Escopo dos quatro endpoints auditados. |
| AC04 | Rastreabilidade integral dos checkpoints A–E | PARCIALMENTE ATENDIDO | PARCIALMENTE ATENDIDO | Log de domínio, evidências finais e registros documentais | Faltam logs históricos independentes de parte dos checkpoints A, C e D. |
| AC05 | Atividade orientada, parte técnica | ATENDIDO | ATENDIDO | Linha do tempo, HTTP e SQL | — |
| AC06 | Atividade autônoma | ATENDIDO | ATENDIDO | Bloqueio e CONTA_INATIVA | — |
| AC07 | Extensão concorrente do material | ATENDIDO | ATENDIDO | Uso único preservado e ordens forçadas | — |
| AC08 | Participação em dupla e operação manual no Postman | NÃO VERIFICADO | NÃO VERIFICADO | Newman comprova execução automatizada da coleção | Sem evidência humana. |
| AC09 | Discussão em sala e aprendizagem individual | NÃO VERIFICADO | NÃO VERIFICADO | Respostas escritas no guia | Sem evidência humana. |
| AC10 | Decisão arquitetural | ATENDIDO | ATENDIDO | Seis decisões registradas na ADR | — |
| AC11 | Diagramas e coerência com o código | ATENDIDO | ATENDIDO | Revisão da estrutura e das sequências | — |
| AC12 | Seis perguntas, diagnóstico e referências | ATENDIDO | ATENDIDO | Guia da Aula 16 | — |
| AC13 | Sete critérios ponderados integralmente satisfeitos | PARCIALMENTE ATENDIDO | ATENDIDO | Os sete critérios da rubrica abaixo estão atendidos após a confirmação do marco Git. | — |
| AC14 | Commit, tag e publicação do marco | NÃO ATENDIDO | ATENDIDO | [Commit c1675ba](https://github.com/Siunne/Jogos/commit/c1675ba8f0124b6cee8568f294a310d3d8eb93f1) e [tag anotada](https://github.com/Siunne/Jogos/tree/aula-16-refresh-token) confirmados no GitHub e localmente. | — |
| AC15 | Renderização Mermaid e paginação impressa | NÃO VERIFICADO | ATENDIDO | Sete diagramas renderizados e inspecionados. ADR exportada em uma página A4. | Verificação local no Chrome com Mermaid 12.4.1 e PDF em Arial 11 pt, margens de 20 mm. |
| AC16 | Checklist de integridade e reprodução final | ATENDIDO | ATENDIDO | Maven, Newman, Node, hashes e Git | — |

## Critérios ponderados (§28)

| Critério | Peso | Estado | Evidência |
|---|---:|---|---|
| Fundamentação conceitual | 20% | ATENDIDO | Guia e ADR distinguem credenciais, estado, limites e validade residual. |
| Modelo e migração | 15% | ATENDIDO | PostgreSQL, 49 → 51, rollback e validação Hibernate. |
| Segurança do segredo | 15% | ATENDIDO | Geração aleatória, persistência por hash, no-store e relatórios reduzidos a metadados. |
| Rotação e reutilização | 20% | ATENDIDO | Uso único, replay e isolamento por família e conta. |
| Transação e concorrência | 10% | ATENDIDO | Ordens forçadas, espera observada, commit após 401 e rollback sob falha. |
| Testes | 15% | ATENDIDO | Maven, Newman, Node, fronteiras temporais e JaCoCo. |
| Documentação e Git | 5% | ATENDIDO | Decisão arquitetural, contrato e evidências registrados. Commit e tag anotada confirmados no GitHub. [Inventário](aula-16-inventario.md#marco-publicado) |

Antes da publicação, a confirmação pendente do marco Git mantinha o AC13 e o critério Documentação e Git parcialmente atendidos e o AC14 não atendido. O AC15 permaneceu não verificado até a conferência local no encerramento. Os arquivos-fonte dos diagramas e da decisão arquitetural foram usados diretamente na verificação.
