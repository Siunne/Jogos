# Ameaças e discussão — Aula 17

| Ameaça | Cenário no Jogos | Controle implementado | Evidência técnica | Risco residual |
|---|---|---|---|---|
| Brute force on-line | Muitas senhas contra a conta de um operador de estoque | Contador por login e bloqueio antes de BCrypt | Cinco falhas e recusa da senha correta no fluxo HTTP | Login conhecido pode ser alvo de lockout deliberado |
| Brute force off-line | Banco de contas copiado para testar senhas fora do Jogos | BCrypt herdado das aulas anteriores | Testes de senha e persistência de ContaAcesso | Senhas fracas continuam adivinháveis. O contador on-line fica fora desse caminho |
| Credential stuffing | Pares vazados de outro serviço usados no acesso administrativo | Contenção por login e eventos de sucesso e falha | Fluxos HTTP de credenciais válidas e rejeitadas | A primeira senha correta pode funcionar. MFA é complementar |
| Password spraying | Uma senha comum testada contra vários operadores | Eventos estruturados para investigação por janela | Filtro de LOGIN_FALHA e consulta SQL por origem | Poucas tentativas por conta podem escapar. Limites agregados são complementares |
| Enumeração | Comparar a resposta para login existente, inexistente, inativo ou bloqueado | Resposta de credenciais uniforme | Comparação estrutural e de cabeçalhos na integração | Tempo, recuperação e outras superfícies podem revelar padrões |
| Log injection | Tentar forjar origem ou inserir uma quebra de linha | Origem da conexão, validação de literal, hash e enum | Testes de CR/LF e cabeçalhos encaminhados | Logs e coletores externos exigem controles próprios |
| Storage exhaustion | Enviar muitos nomes inexistentes e encher tabelas | Identificadores e endereços limitados, sem texto livre | Constraints, consultas por tipo e paginação | Cardinalidade e volume permanecem sem limite global. Proposta de retenção e limitação de borda |
| DoS por lockout | Bloquear operador durante atendimento ou fechamento | Prazo finito e recusa sem prorrogação | Teste no microssegundo anterior e no instante exato | Ciclos repetidos podem manter a indisponibilidade |
| Ataque distribuído | Muitas origens atacando a mesma conta comercial | Contador compartilhado no PostgreSQL por login | Latches, transações HTTP independentes e verificação do contador | Distribuição simultânea por muitas contas exige controle complementar |

O controle preventivo limita o uso da credencial no servidor. A auditoria é detectiva e permite investigar padrões depois das tentativas. BCrypt aumenta o custo do ataque off-line, enquanto o contador controla frequência on-line. Os valores de cinco falhas em quinze minutos e quinze minutos de contenção dão margem para erros de digitação e limitam tentativas repetidas contra uma conta comercial. A disponibilidade de operadores e administradores exige monitorar ativações antes de endurecer os valores em produção.

## Questões do §35

1. **Limite de tentativas.** Cinco é um ponto inicial para o laboratório. Em produção, frequência de erros legítimos, recuperação e impacto sobre o estoque orientam ajustes.
2. **Chave da proteção.** O login foi escolhido para compartilhar a contenção entre origens. Limites agregados por origem ou dispositivo seriam complementares e exigiriam avaliação de falsos positivos.
3. **Redes compartilhadas.** Vários operadores podem compartilhar NAT ou proxy. Use IP como sinal, com limiares de capacidade e contexto, evitando bloqueio permanente de uma rede inteira.
4. **Várias instâncias.** Todas observam a mesma linha e o mesmo lock no PostgreSQL. A proteção continua coerente e o banco passa a precisar de capacidade para essa carga.
5. **Acesso aos endereços.** Administradores autorizados consultam pela API. Operações de suporte devem ter finalidade explícita e limitar exportação e circulação de IP.
6. **Retenção.** Use prazo aprovado por finalidade, extensão controlada em investigação e descarte coerente de cópias e backups. As tabelas têm ciclos de retenção distintos.
7. **Auditoria indisponível.** Reverta operações sensíveis, preserve a coerência transacional e sinalize indisponibilidade. Uma solução assíncrona exigiria decidir como garantir durabilidade.
8. **Spraying com minimização.** Agregue contagens de falhas e de chaves distintas em janela curta por origem ou rede, com acesso restrito. Evite guardar credenciais, ampliar retenção ou expor chaves de correlação em relatórios administrativos.

Na atividade orientada, repetir muitas senhas para um login é brute force, testar pares vazados é stuffing, e tentar uma senha comum em muitas contas é spraying. A coleção automatiza o roteiro de contenção com conta descartável. Participação em grupo, discussão em sala e operação manual dependem de evidência humana. [Seções 32 e 35 do material oficial](https://github.com/jeffersonarpasserini/suporteos2026/blob/main/docs/17aula/17aula.md#32-atividade-orientada)
