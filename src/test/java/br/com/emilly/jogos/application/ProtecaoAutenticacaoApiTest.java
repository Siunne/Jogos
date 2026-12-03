package br.com.emilly.jogos.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.emilly.jogos.domain.ContaAcesso;
import br.com.emilly.jogos.domain.PerfilAcesso;
import br.com.emilly.jogos.repository.ContaAcessoRepository;
import br.com.emilly.jogos.support.DocumentosTeste;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
class ProtecaoAutenticacaoApiTest {
  private static final String LOGIN = "/api/autenticacao/login";
  private static final String AUDITORIA = "/api/auditoria-seguranca";
  private static final String SENHA = "Senha-sintetica-Aula17!";
  private static final String INCORRETA = "Incorreta-sintetica!";
  private static final String NOVA = "Nova-sintetica-Aula17!";
  private final ObjectMapper json = new ObjectMapper();

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired TransactionTemplate tx;
  @Autowired jakarta.persistence.EntityManager entityManager;
  @Autowired PessoaService pessoas;
  @Autowired ContaAcessoRepository contas;
  @Autowired AuditoriaSegurancaService auditoria;
  @Autowired Relogio relogio;
  @MockitoSpyBean PasswordEncoder encoder;

  @TestConfiguration
  static class Tempo {
    @Bean @Primary Relogio relogioProtecaoTeste() { return new Relogio(); }
  }

  static class Relogio extends Clock {
    final AtomicReference<Instant> valor = new AtomicReference<>(
        Clock.systemUTC().instant().truncatedTo(ChronoUnit.MICROS));
    @Override public Instant instant() { return valor.get(); }
    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
  }

  @BeforeEach
  void preparar() {
    assertEquals("jogos_test", jdbc.queryForObject("select current_database()", String.class));
    relogio.valor.set(Clock.systemUTC().instant().truncatedTo(ChronoUnit.MICROS));
  }

  @Test
  void cincoFalhasPersistemEImpedemBCryptSessaoEProrrogacaoAteInstanteExato() throws Exception {
    var conta = conta(false);
    String chave = chave(conta.getLogin());
    var comum = erro(tentar(conta.getLogin(), INCORRETA), 401);
    for (int i = 1; i < 5; i++)
      assertEquals(comum, erro(tentar(" " + conta.getLogin().toUpperCase(Locale.ROOT) + " ", INCORRETA), 401));
    var fim = jdbc.queryForObject("select bloqueada_ate from protecao_autenticacao where chave_login=?",
        java.sql.Timestamp.class, chave).toInstant();
    clearInvocations(encoder);
    relogio.valor.set(fim.minus(1, ChronoUnit.MICROS));
    assertEquals(comum, erro(tentar(conta.getLogin(), SENHA), 401));
    verify(encoder, never()).matches(anyString(), anyString());
    assertEquals(5, falhas(chave));
    assertEquals(0, jdbc.queryForObject("select count(*) from sessao_refresh_token where conta_acesso_id=?",
        Integer.class, conta.getId()));
    assertEquals(fim, jdbc.queryForObject("select bloqueada_ate from protecao_autenticacao where chave_login=?",
        java.sql.Timestamp.class, chave).toInstant());
    assertEquals(5, eventos(chave, "LOGIN_FALHA"));
    assertEquals(1, eventos(chave, "BLOQUEIO_TEMPORARIO_ATIVADO"));
    assertEquals(1, eventos(chave, "LOGIN_RECUSADO_BLOQUEIO"));
    relogio.valor.set(fim);
    assertEquals(200, tentar(conta.getLogin(), SENHA).getResponse().getStatus());
    assertEquals(0, falhas(chave));
  }

  @Test
  void hashPersistidoComCustoInvalidoReverteSemContabilizarSenhaErrada() throws Exception {
    String login = UUID.randomUUID().toString();
    var pessoa = pessoas.cadastrar("Pessoa verificador Aula 17", login + "@example.invalid",
        DocumentosTeste.cpf());
    String sintetico = encoder.encode(SENHA);
    String custoInvalido = sintetico.substring(0, 12) + "03" + sintetico.substring(14);
    Long id = jdbc.queryForObject("""
        insert into conta_acesso (pessoa_id, login, senha_hash, status)
        values (?, ?, ?, 'ATIVA') returning id
        """, Long.class, pessoa.getId(), login, custoInvalido);
    var controle = conta(false);
    assertEquals(erro(tentar(controle.getLogin(), INCORRETA), 401), erro(tentar(login, SENHA), 401));
    assertEquals(1, falhas(chave(controle.getLogin())));
    assertEquals(1, eventos(chave(controle.getLogin()), "LOGIN_FALHA"));
    assertEquals(0, jdbc.queryForObject("select count(*) from protecao_autenticacao where chave_login=?",
        Integer.class, chave(login)));
    assertEquals(0, eventos(chave(login), "LOGIN_FALHA"));
    assertEquals(0, jdbc.queryForObject(
        "select count(*) from evento_seguranca where identificador_hash=? or alvo_conta_id=?",
        Integer.class, chave(login), id));
    assertEquals(0, jdbc.queryForObject("select count(*) from sessao_refresh_token where conta_acesso_id=?",
        Integer.class, id));
  }

  @Test
  void headUsaFiltroAdministrativoAntesDoController() throws Exception {
    String operador = token(conta(false));
    String admin = token(conta(true));
    var anonimo = mvc.perform(head(AUDITORIA)).andExpect(status().isUnauthorized()).andReturn();
    var recusado = mvc.perform(head(AUDITORIA).header("Authorization", "Bearer " + operador))
        .andExpect(status().isForbidden()).andReturn();
    var permitido = mvc.perform(head(AUDITORIA).header("Authorization", "Bearer " + admin))
        .andExpect(status().isOk()).andReturn();
    assertNull(anonimo.getHandler());
    assertNotNull(permitido.getHandler());
    assertNull(recusado.getHandler(), "HEAD OPERADOR deve ser bloqueado no filtro HTTP");
  }

  @Test
  void hashUsaSha256HexadecimalEmUtf8() {
    assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
        chave(ContaAcesso.normalizarLogin("  ABC  ")));
  }

  @Test
  void falhaObrigatoriaDaAuditoriaReverteSessaoEContador() throws Exception {
    var conta = conta(false);
    erro(tentar(conta.getLogin(), INCORRETA), 401);
    long id = conta.getId();
    jdbc.execute("alter table evento_seguranca add constraint teste_a17_login "
        + "check (tipo <> 'LOGIN_SUCESSO' or alvo_conta_id <> " + id + ") not valid");
    try {
      assertEquals(503, tentar(conta.getLogin(), SENHA).getResponse().getStatus());
      assertEquals(1, falhas(chave(conta.getLogin())));
      assertEquals(0, jdbc.queryForObject(
          "select count(*) from sessao_refresh_token where conta_acesso_id=?", Integer.class, id));
      assertEquals(0, jdbc.queryForObject("select count(*) from evento_seguranca "
          + "where alvo_conta_id=? and tipo='LOGIN_SUCESSO'", Integer.class, id));
    } finally {
      jdbc.execute("alter table evento_seguranca drop constraint teste_a17_login");
    }
  }

  @Test
  void respostasEquivalentesEOrigemDaConexao() throws Exception {
    var ativa = conta(false);
    var bloqueada = conta(false);
    var inativa = conta(false);
    jdbc.update("update conta_acesso set status='BLOQUEADA' where id=?", bloqueada.getId());
    jdbc.update("update pessoa set status='INATIVO' where id=?", inativa.getPessoa().getId());
    String desconhecida = UUID.randomUUID().toString();
    var comum = erro(tentar(ativa.getLogin(), INCORRETA), 401);
    assertEquals(comum, erro(tentar(bloqueada.getLogin(), SENHA), 401));
    assertEquals(comum, erro(tentar(inativa.getLogin(), SENHA), 401));
    assertEquals(comum, erro(tentar(desconhecida, INCORRETA), 401));
    assertEquals(1, falhas(chave(ativa.getLogin())));
    assertEquals("2001:db8::a", jdbc.queryForObject(
        "select endereco_origem from evento_seguranca where identificador_hash=?",
        String.class, chave(desconhecida)));
    relogio.valor.set(relogio.instant().plus(Duration.ofMinutes(15)));
    assertEquals(comum, erro(tentar(desconhecida, INCORRETA), 401));
    assertEquals(1, falhas(chave(desconhecida)));
    assertEquals(200, tentar(ativa.getLogin(), SENHA).getResponse().getStatus());
    assertEquals(0, falhas(chave(ativa.getLogin())));
  }

  @Test
  void consultaFiltradaUsaJwtRealERestringeService() throws Exception {
    var admin = conta(true);
    var operador = conta(false);
    String tokenAdmin = token(admin);
    String tokenOperador = token(operador);
    Instant agora = relogio.instant();
    relogio.valor.set(Instant.parse("2099-10-29T12:00:00Z"));
    String desconhecida = UUID.randomUUID().toString();
    erro(tentar(desconhecida, INCORRETA), 401);
    erro(tentar(desconhecida, INCORRETA), 401);
    relogio.valor.set(agora);
    mvc.perform(get(AUDITORIA)).andExpect(status().isUnauthorized());
    mvc.perform(get(AUDITORIA).header("Authorization", "Bearer " + tokenOperador))
        .andExpect(status().isForbidden());
    assertThrows(org.springframework.security.authentication.AuthenticationCredentialsNotFoundException.class,
        () -> auditoria.consultar(null, 0, 20));
    long anterior = Long.MAX_VALUE;
    for (int page = 0; page < 2; page++) {
      var resposta = mvc.perform(get(AUDITORIA).header("Authorization", "Bearer " + tokenAdmin)
          .param("tipo", "LOGIN_FALHA").param("size", "1").param("page", Integer.toString(page)))
          .andExpect(status().isOk()).andReturn().getResponse();
      JsonNode evento = json.readTree(resposta.getContentAsByteArray()).path("conteudo").get(0);
      assertEquals("LOGIN_FALHA", evento.path("tipo").asText());
      assertTrue(evento.path("id").asLong() < anterior);
      anterior = evento.path("id").asLong();
      assertFalse(evento.has("identificadorHash"));
      assertFalse(evento.toString().contains(desconhecida));
      assertFalse(evento.toString().contains(INCORRETA));
      assertFalse(evento.toString().contains(tokenAdmin));
    }
    for (String[] param : List.of(new String[]{"page", "-1"}, new String[]{"size", "101"},
        new String[]{"tipo", "INVALIDO"})) {
      mvc.perform(get(AUDITORIA).header("Authorization", "Bearer " + tokenAdmin)
          .param(param[0], param[1])).andExpect(status().isBadRequest());
    }
    mvc.perform(get(AUDITORIA).header("Authorization", "Bearer " + tokenAdmin).param("page", "99999"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.conteudo").isEmpty());
    mvc.perform(post(AUDITORIA).header("Authorization", "Bearer " + tokenAdmin))
        .andExpect(status().isMethodNotAllowed());
  }

  @RepeatedTest(5)
  void duasFalhasAposTresPersistemComUmaAtivacao() throws Exception {
    String login = UUID.randomUUID().toString();
    for (int i = 0; i < 3; i++) erro(tentar(login, INCORRETA), 401);
    disputar(login, INCORRETA, 401, INCORRETA, 401);
    assertEquals(5, falhas(chave(login)));
    assertEquals(5, eventos(chave(login), "LOGIN_FALHA"));
    assertEquals(1, eventos(chave(login), "BLOQUEIO_TEMPORARIO_ATIVADO"));
  }

  @Test
  @org.springframework.security.test.context.support.WithMockUser(roles = "OPERADOR")
  void proxyDoServicoRecusaOperadorMesmoForaDaCamadaHttp() {
    assertThrows(org.springframework.security.access.AccessDeniedException.class,
        () -> auditoria.consultar(null, 0, 20));
  }

  @Test
  @org.springframework.security.test.context.support.WithMockUser(roles = "ADMINISTRADOR")
  void proxyDoServicoPermiteAdministradorForaDaCamadaHttp() {
    assertEquals(20, auditoria.consultar(null, 0, 20).getSize());
  }

  @Test
  void primeiraInsercaoConcorrenteMantemUmaLinhaEDuasFalhas() throws Exception {
    String login = UUID.randomUUID().toString();
    disputar(login, INCORRETA, 401, INCORRETA, 401);
    assertEquals(2, falhas(chave(login)));
    assertEquals(2, eventos(chave(login), "LOGIN_FALHA"));
    assertEquals(1, jdbc.queryForObject("select count(*) from protecao_autenticacao where chave_login=?",
        Integer.class, chave(login)));
  }

  @Test
  void variasTentativasAtivamUmaVezEContinuamIsoladasPorLogin() throws Exception {
    String login = UUID.randomUUID().toString();
    String isolado = UUID.randomUUID().toString();
    int total = 8;
    var barreira = new CyclicBarrier(total + 1);
    try (var executor = Executors.newFixedThreadPool(total + 1)) {
      var tarefas = new ArrayList<Future<Integer>>();
      for (int i = 0; i <= total; i++) {
        String alvo = i == total ? isolado : login;
        tarefas.add(executor.submit(() -> {
          barreira.await(10, TimeUnit.SECONDS);
          return tentar(alvo, INCORRETA).getResponse().getStatus();
        }));
      }
      for (var tarefa : tarefas) assertEquals(401, tarefa.get(20, TimeUnit.SECONDS));
    }
    assertEquals(5, falhas(chave(login)));
    assertEquals(5, eventos(chave(login), "LOGIN_FALHA"));
    assertEquals(1, eventos(chave(login), "BLOQUEIO_TEMPORARIO_ATIVADO"));
    assertEquals(3, eventos(chave(login), "LOGIN_RECUSADO_BLOQUEIO"));
    assertEquals(1, falhas(chave(isolado)));
  }

  @ParameterizedTest
  @CsvSource({"4,true,1,0,1", "4,false,5,1,0", "3,true,1,0,1", "3,false,0,0,1"})
  void sucessoDisputaComFalhaEmAmbasAsOrdens(int iniciais, boolean sucessoPrimeiro,
      int falhasFinais, int ativacoes, int sessoes) throws Exception {
    var conta = conta(false);
    for (int i = 0; i < iniciais; i++) erro(tentar(conta.getLogin(), INCORRETA), 401);
    if (sucessoPrimeiro) disputar(conta.getLogin(), SENHA, 200, INCORRETA, 401);
    else disputar(conta.getLogin(), INCORRETA, 401, SENHA, sessoes == 0 ? 401 : 200);
    assertEquals(falhasFinais, falhas(chave(conta.getLogin())));
    assertEquals(ativacoes, eventos(chave(conta.getLogin()), "BLOQUEIO_TEMPORARIO_ATIVADO"));
    assertEquals(sessoes, jdbc.queryForObject(
        "select count(*) from sessao_refresh_token where conta_acesso_id=?", Integer.class, conta.getId()));
  }

  @ParameterizedTest
  @CsvSource({"senha,true", "senha,false", "conta,true", "conta,false",
      "pessoa,true", "pessoa,false", "logout,true", "logout,false"})
  void loginDisputaComMudancaEmAmbasAsOrdens(String operacao, boolean loginPrimeiro) throws Exception {
    var conta = conta(false);
    String bearer = "Bearer " + token(conta);
    String admin = "Bearer " + token(conta(true));
    long id = conta.getId();
    Callable<Integer> alterar = switch (operacao) {
      case "senha" -> () -> executar(put("/api/contas-acesso/me/senha").header("Authorization", bearer),
          Map.of("senhaAtual", SENHA, "novaSenha", NOVA));
      case "conta" -> () -> executar(put("/api/contas-acesso/" + id + "/status")
          .header("Authorization", admin), Map.of("status", "BLOQUEADA"));
      case "pessoa" -> () -> executar(put("/api/pessoas/" + conta.getPessoa().getId() + "/status")
          .header("Authorization", admin), Map.of("status", "INATIVO"));
      case "logout" -> () -> mvc.perform(post("/api/autenticacao/logout-todos")
          .header("Authorization", bearer)).andReturn().getResponse().getStatus();
      default -> throw new AssertionError();
    };
    boolean logout = operacao.equals("logout");
    int statusMudanca = logout || operacao.equals("senha") ? 204 : 200;
    Callable<Integer> login = () -> tentar(conta.getLogin(), SENHA).getResponse().getStatus();
    if (loginPrimeiro) disputar(login, 200, alterar, statusMudanca);
    else disputar(alterar, statusMudanca, login, logout ? 200 : 401);
    assertEquals(loginPrimeiro || logout ? 2 : 1, jdbc.queryForObject(
        "select count(*) from sessao_refresh_token where conta_acesso_id=?", Integer.class, id));
    if (logout) {
      assertEquals(loginPrimeiro ? 0 : 1, jdbc.queryForObject("""
          select count(*) from sessao_refresh_token where conta_acesso_id=? and revogada_em is null
          """, Integer.class, id));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"CONTA_CRIADA", "SENHA_ALTERADA", "PERFIS_ALTERADOS", "STATUS_ALTERADO",
      "REFRESH_SUCESSO", "REFRESH_FALHA", "LOGOUT", "LOGOUT_GLOBAL"})
  void falhaDeAuditoriaReverteOperacaoSensivel(String tipo) throws Exception {
    var conta = conta(false);
    var admin = conta(true);
    JsonNode tokens = json.readTree(tentar(conta.getLogin(), SENHA).getResponse().getContentAsByteArray());
    String bearer = "Bearer " + tokens.path("accessToken").asText();
    String adminBearer = "Bearer " + token(admin);
    String refresh = tokens.path("refreshToken").asText();
    long id = conta.getId();
    String novoLogin = UUID.randomUUID().toString();
    var pessoa = pessoas.cadastrar("Pessoa rollback auditoria", novoLogin + "@example.invalid", DocumentosTeste.cpf());
    if (tipo.equals("REFRESH_FALHA")) {
      assertEquals(200, executar(post("/api/autenticacao/refresh"), Map.of("refreshToken", refresh)));
    }
    int sessoes = tipo.equals("REFRESH_FALHA") ? 2 : 1;
    jdbc.execute("alter table evento_seguranca add constraint teste_a17_evento check (tipo <> '"
        + tipo + "') not valid");
    try {
      int status = switch (tipo) {
        case "CONTA_CRIADA" -> executar(post("/api/contas-acesso").header("Authorization", adminBearer),
            Map.of("pessoaId", pessoa.getId(), "login", novoLogin, "senha", NOVA));
        case "SENHA_ALTERADA" -> executar(put("/api/contas-acesso/me/senha").header("Authorization", bearer),
            Map.of("senhaAtual", SENHA, "novaSenha", NOVA));
        case "PERFIS_ALTERADOS" -> executar(put("/api/contas-acesso/" + id + "/perfis")
            .header("Authorization", adminBearer), Map.of("perfis", List.of("OPERADOR", "ADMINISTRADOR")));
        case "STATUS_ALTERADO" -> executar(put("/api/contas-acesso/" + id + "/status")
            .header("Authorization", adminBearer), Map.of("status", "BLOQUEADA"));
        case "REFRESH_SUCESSO", "REFRESH_FALHA" ->
            executar(post("/api/autenticacao/refresh"), Map.of("refreshToken", refresh));
        case "LOGOUT" -> executar(post("/api/autenticacao/logout"), Map.of("refreshToken", refresh));
        case "LOGOUT_GLOBAL" -> mvc.perform(post("/api/autenticacao/logout-todos")
            .header("Authorization", bearer)).andReturn().getResponse().getStatus();
        default -> throw new AssertionError();
      };
      assertEquals(503, status);
      assertEquals(0, jdbc.queryForObject("select count(*) from conta_acesso where login=?",
          Integer.class, novoLogin));
      assertEquals("ATIVA", jdbc.queryForObject("select status from conta_acesso where id=?", String.class, id));
      assertEquals(List.of("OPERADOR"), jdbc.queryForList(
          "select perfil from conta_acesso_perfil where conta_acesso_id=?", String.class, id));
      assertEquals(sessoes, jdbc.queryForObject("""
          select count(*) from sessao_refresh_token where conta_acesso_id=? and revogada_em is null
          """, Integer.class, id));
      assertEquals(sessoes - 1, jdbc.queryForObject("""
          select count(*) from sessao_refresh_token where conta_acesso_id=? and utilizada_em is not null
          """, Integer.class, id));
      assertEquals(0, jdbc.queryForObject(
          "select count(*) from evento_seguranca where tipo=? and alvo_conta_id=?", Integer.class, tipo, id));
    } finally {
      jdbc.execute("alter table evento_seguranca drop constraint teste_a17_evento");
    }
    if (tipo.equals("REFRESH_FALHA")) {
      assertEquals(401, executar(post("/api/autenticacao/refresh"), Map.of("refreshToken", refresh)));
      assertEquals(2, jdbc.queryForObject("""
          select count(*) from sessao_refresh_token where conta_acesso_id=? and motivo_revogacao='REUTILIZACAO'
          """, Integer.class, id));
      assertEquals(1, jdbc.queryForObject("""
          select count(*) from evento_seguranca where tipo='REFRESH_FALHA' and alvo_conta_id=?
          """, Integer.class, id));
    }
    if (tipo.equals("SENHA_ALTERADA")) {
      assertEquals(200, tentar(conta.getLogin(), SENHA).getResponse().getStatus());
    }
  }

  private int executar(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
      Map<String, ?> corpo) throws Exception {
    return mvc.perform(req.contentType("application/json").content(json.writeValueAsBytes(corpo)))
        .andReturn().getResponse().getStatus();
  }

  private void disputar(String login, String senhaA, int statusA, String senhaB, int statusB)
      throws Exception {
    disputar(() -> tentar(login, senhaA).getResponse().getStatus(), statusA,
        () -> tentar(login, senhaB).getResponse().getStatus(), statusB);
  }

  private void disputar(Callable<Integer> acaoA, int statusA, Callable<Integer> acaoB, int statusB)
      throws Exception {
    var lider = new CompletableFuture<Integer>();
    var liberar = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var primeira = executor.submit(() -> tx.execute(status -> {
        try {
          int pid = jdbc.queryForObject("select pg_backend_pid()", Integer.class);
          int resposta = acaoA.call();
          entityManager.flush();
          lider.complete(pid);
          if (!liberar.await(20, TimeUnit.SECONDS)) throw new IllegalStateException("Prazo da disputa expirado");
          return resposta;
        } catch (Exception e) {
          lider.completeExceptionally(e);
          throw new IllegalStateException(e);
        }
      }));
      Future<Integer> segunda;
      try {
        int pid = lider.get(15, TimeUnit.SECONDS);
        segunda = executor.submit(acaoB);
        aguardarBloqueio(pid);
      } finally {
        liberar.countDown();
      }
      assertEquals(statusA, primeira.get(15, TimeUnit.SECONDS));
      assertEquals(statusB, segunda.get(15, TimeUnit.SECONDS));
    }
  }

  private void aguardarBloqueio(int pid) throws InterruptedException {
    long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
    do {
      if (Boolean.TRUE.equals(jdbc.queryForObject("""
          select exists(select 1 from pg_stat_activity
            where datname=current_database() and ? = any(pg_blocking_pids(pid)))
          """, Boolean.class, pid))) return;
      TimeUnit.MILLISECONDS.sleep(10);
    } while (System.nanoTime() < limite);
    fail("Nenhuma espera observada no PostgreSQL");
  }

  private String token(ContaAcesso conta) throws Exception {
    var resposta = tentar(conta.getLogin(), SENHA).getResponse();
    assertEquals(200, resposta.getStatus());
    return json.readTree(resposta.getContentAsByteArray()).path("accessToken").asText();
  }

  private ContaAcesso conta(boolean admin) {
    return tx.execute(status -> {
      String login = UUID.randomUUID().toString();
      var pessoa = pessoas.cadastrar("Pessoa Aula 17", login + "@example.com", DocumentosTeste.cpf());
      var conta = new ContaAcesso(pessoa, login, encoder.encode(SENHA));
      if (admin) conta.concederPerfil(PerfilAcesso.ADMINISTRADOR);
      return contas.saveAndFlush(conta);
    });
  }

  private MvcResult tentar(String login, String senha) throws Exception {
    return mvc.perform(post(LOGIN).contentType("application/json")
        .content(json.writeValueAsBytes(Map.of("login", login, "senha", senha)))
        .header("X-Forwarded-For", "192.0.2.13").header("X-Real-IP", "192.0.2.14")
        .header("Forwarded", "for=192.0.2.15")
        .with(req -> { req.setRemoteAddr("2001:db8::a"); return req; })).andReturn();
  }

  private JsonNode erro(MvcResult resultado, int status) throws Exception {
    var resposta = resultado.getResponse();
    assertEquals(status, resposta.getStatus());
    assertNull(resposta.getHeader("Retry-After"));
    assertNull(resposta.getHeader("WWW-Authenticate"));
    var corpo = (ObjectNode) json.readTree(resposta.getContentAsByteArray());
    assertEquals("Login ou senha inválidos", corpo.path("message").asText());
    assertNotNull(corpo.remove("timestamp"));
    return corpo;
  }

  private String chave(String login) { return ProtecaoAutenticacaoService.hash(login); }

  private int falhas(String chave) {
    return jdbc.queryForObject("select falhas_consecutivas from protecao_autenticacao where chave_login=?",
        Integer.class, chave);
  }

  private int eventos(String chave, String tipo) {
    return jdbc.queryForObject("select count(*) from evento_seguranca where identificador_hash=? and tipo=?",
        Integer.class, chave, tipo);
  }
}
