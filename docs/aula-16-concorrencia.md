# Concorrência e transações — Aula 16

## Ordem das operações

Login e refresh adquirem ContaAcesso (`FOR UPDATE`) → Pessoa (`FOR SHARE`) → geração apresentada (`PESSIMISTIC_WRITE`, apenas no refresh). Logout local usa ContaAcesso → geração. Logout global usa ContaAcesso → gravações de sessão. A projeção inicial por hash ou SID lê apenas o ID, sem hidratar entidades. Em `READ COMMITTED` a sessão e os dados da conta são lidos após as respectivas esperas. O login chama o autenticador BCrypt sob os locks, garantindo que a senha e a identidade sejam validadas no mesmo estado que autoriza a emissão.

Alteração de perfis usa advisory lock administrativo → ContaAcesso → coleção de perfis. Status e senha da conta usam o advisory lock e o lock inerente ao UPDATE da conta. Inativação e edição de Pessoa usam o advisory lock e o lock inerente ao UPDATE da Pessoa. As leituras da proteção do último administrador não bloqueiam linhas de ContaAcesso. Login, refresh e logout não solicitam o advisory lock. Dessa forma, o escritor de Pessoa não espera por uma conta bloqueada pelo refresh que aguarda sua Pessoa. Bootstrap cria registros sob o advisory lock já existente.

Replay tem precedência sobre revogação para reconhecer a geração utilizada. Motivos anteriores permanecem. Para uma geração ainda utilizável, absoluto precede inatividade quando ambos venceram. Conta e perfis são avaliados após as regras temporais. `noRollbackFor` é limitado à rejeição deliberada anterior à marca de uso. Uma falha inesperada de emissão ou persistência desfaz marca e sucessor. Se um login confirmar depois do logout global, sua nova família permanece ativa. Se confirmar antes, passa a fazer parte do conjunto revogado.

## Resultados permitidos conforme a ordem

| Duas transações na mesma conta | Primeiro comando confirma | Resultado do segundo |
|---|---|---|
| Dois refreshes de R1 | R1 usada e R2 inserida | Detecta replay, retorna `401` e revoga R1 e R2. |
| Replay de R1 e rotação de R2 | Replay encerra família, ou rotação cria R3 antes do replay | R2 é recusada se o replay vencer. Caso contrário, R3 entra no conjunto revogado. |
| Logout local ou global e refresh | Logout encerra família, ou refresh cria sucessor antes do logout | Refresh posterior recebe `401`. Logout posterior alcança o sucessor. |
| Bloqueio da conta ou da Pessoa e refresh | Bloqueio primeiro torna a conta indisponível | Refresh posterior revoga com `CONTA_INATIVA`. Refresh anterior ao bloqueio pode emitir um par cuja próxima renovação revalida a conta. |
| Alteração de perfis e refresh | A atualização confirma primeiro, ou o refresh emite primeiro | JWT reflete a versão dos perfis do momento da emissão. |
| Bloqueio de conta e login | Bloqueio primeiro impede autenticação | Login anterior pode emitir o par. O refresh revalida o estado após bloqueio. |
| Logout global e login | Logout primeiro termina famílias existentes | Login posterior inicia família independente. Logout posterior revoga a família recém-criada. |

Contas diferentes não compartilham o lock de sessão. Consultas de revogação retornam entidades gerenciadas e os updates ocorrem por dirty checking no commit. Essa escolha preserva as transições do domínio e evita invalidar o contexto de persistência com operações em lote. O volume necessário de memória e escrita cresce com o número de gerações ainda sem revogação. O login mantém os locks durante a verificação BCrypt. A espera afeta a conta autenticada e mantém a senha validada e a emissão na mesma ordem serial.

A validação HTTP usa múltiplos workers, transações reais, barreira para a dupla renovação e `pg_blocking_pids` para verificar espera no PostgreSQL. O relógio controlado mede as fronteiras sem atraso artificial. A transação que confirma uma rejeição é concluída antes da consulta independente de evidência.

## Ordens comprovadas na validação final

Nos casos de ordem forçada, o primeiro comando executa dentro de uma transação de teste que mantém os locks até o commit. O teste faz flush, dispara o segundo comando HTTP em outra thread e identifica a espera por aquele PID com `pg_blocking_pids`. Só então confirma a primeira transação. O segundo comando responde após ler o estado confirmado. As consultas de evidência ocorrem fora dessas transações.

| Disputa | Primeiro comando confirmado | Resultado HTTP, estado e isolamento verificados |
|---|---|---|
| Refresh e replay de R1 antiga | Refresh, depois replay | `200/401`, um sucessor novo e três gerações revogadas com REUTILIZACAO. O sucessor é recusado. |
| Refresh e replay de R1 antiga | Replay, depois refresh | `401/401`, sem novo sucessor e duas gerações revogadas com REUTILIZACAO. |
| Refresh e logout local | Refresh, depois logout | `200/204`, um sucessor novo e três gerações revogadas com LOGOUT. |
| Refresh e logout local | Logout, depois refresh | `204/401`, sem novo sucessor e duas gerações revogadas com LOGOUT. |
| Refresh e logout global | Refresh, depois logout | `200/204`, um sucessor novo. Três gerações e a outra família da conta revogadas com LOGOUT_GLOBAL. |
| Refresh e logout global | Logout, depois refresh | `204/401`, sem novo sucessor. Duas gerações e a outra família da conta revogadas com LOGOUT_GLOBAL. |
| Refresh e bloqueio ou inativação de Pessoa | Refresh primeiro | `200/200`, um sucessor. A renovação seguinte recebe `401` e registra CONTA_INATIVA para a família. |
| Refresh e bloqueio ou inativação de Pessoa | Escrita administrativa primeiro | `200/401`, sem sucessor e CONTA_INATIVA persistida. |
| Refresh e promoção ou rebaixamento | Refresh primeiro | `200/200`, um sucessor com perfis anteriores. O refresh posterior emite os perfis confirmados. |
| Refresh e promoção ou rebaixamento | Perfis primeiro | `200/200`, JWT refletindo o novo perfil confirmado. |
| Login e bloqueio | Login primeiro ou bloqueio primeiro | `200/200` com nova família ou `200/401` sem nova família. No primeiro caso, a renovação após bloqueio registra CONTA_INATIVA. |
| Login e logout global | Login primeiro ou logout primeiro | `200/204` com família nova revogada ou `204/200` com família nova renovável. |
| Login e troca de senha | Login primeiro ou senha primeiro | `200/204` com nova família pela senha ainda válida ou `204/401` para a senha anterior sem nova família. A senha nova autentica. |

As seis ordens de replay e logout verificam outra conta e outra família da mesma conta. Replay e logout local preservam a outra família, enquanto logout global só alcança famílias da conta autenticada. Os casos de alteração administrativa preservam a família sentinela e verificam que a conta administrativa continua renovando. A disputa de dois refreshes da mesma geração mantém cinco repetições, um único sucessor e revogação das duas gerações.
