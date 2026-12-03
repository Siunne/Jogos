package br.com.emilly.jogos.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.emilly.jogos.domain.ContaAcesso;
import br.com.emilly.jogos.domain.PerfilAcesso;
import br.com.emilly.jogos.repository.ContaAcessoRepository;
import br.com.emilly.jogos.support.DocumentosTeste;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = "app.security.refresh-token.absolute-expiration=PT1H")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
class CicloTokenApiTest {
  private static final String API = "/api/autenticacao/";
  private static final String ERRO = "Refresh token inválido ou expirado";
  private static final Instant INICIO = Instant.parse("2026-10-29T12:00:00.123456Z");
  private static final String DESCONHECIDO = "A".repeat(43);
  private final ObjectMapper json = new ObjectMapper();
  private final List<Long> pessoasCriadas = new ArrayList<>();

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired TransactionTemplate tx;
  @Autowired jakarta.persistence.EntityManager entityManager;
  @Autowired ContaAcessoRepository contas;
  @Autowired PessoaService pessoas;
  @Autowired PasswordEncoder senhas;
  @Autowired JwtDecoder decoder;
  @Autowired Relogio clock;
  @MockitoSpyBean JwtEncoder encoder;

  @TestConfiguration
  static class Tempo {
    @Bean @Primary
    Relogio relogioSessaoTeste() {
      return new Relogio();
    }
  }

  static final class Relogio extends Clock {
    final AtomicReference<Instant> valor = new AtomicReference<>(INICIO);

    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
    @Override public Instant instant() { return valor.get(); }
  }

  record Conta(long id, long pessoa, String login, String senha) {
    @Override public String toString() { return "Conta de teste " + id; }
  }

  record Par(String access, String refresh, Instant absoluto, Jwt jwt) {
    String sid() { return jwt.getClaimAsString("sid"); }
    @Override public String toString() { return "Par[sid=" + sid() + "]"; }
  }

  @BeforeEach
  void preparar() {
    assertEquals("jogos_test", jdbc.queryForObject("select current_database()", String.class));
    clock.valor.set(INICIO);
  }

  @AfterEach
  void limpar() {
    tx.executeWithoutResult(state -> {
      for (long pessoa : pessoasCriadas) {
        jdbc.update("delete from conta_acesso where pessoa_id = ?", pessoa);
        jdbc.update("delete from pessoa where id = ?", pessoa);
      }
    });
  }

  @Test
  void loginPersisteSomenteHashEEmiteNovaFamiliaCadaVez() throws Exception {
    var conta = conta(false);
    mvc.perform(loginRequest(conta.login(), "Incorreta-" + UUID.randomUUID()))
        .andExpect(status().isUnauthorized());
    assertEquals(0, quantidade(conta));
    var primeiro = login(conta);
    var segundo = login(conta);
    assertNotEquals(primeiro.sid(), segundo.sid());
    assertEquals(2, quantidade(conta));
    assertEquals(conta.login(), primeiro.jwt().getSubject());
    assertEquals(INICIO.plusSeconds(3600), primeiro.absoluto());
    var hash = jdbc.queryForObject(
        "select token_hash from sessao_refresh_token where familia_id = ?::uuid",
        String.class, primeiro.sid());
    assertTrue(CredencialRefreshToken.hash(primeiro.refresh()).equals(hash), "Hash divergente");
    assertFalse(primeiro.refresh().equals(hash), "Credencial original persistida");
  }

  @Test
  void replayAntigoRevogaTresGeracoesMasPreservaOutraFamiliaENovoLogin() throws Exception {
    var conta = conta(false);
    var r1 = login(conta);
    var outra = login(conta);
    clock.valor.set(INICIO.plusSeconds(60));
    var r2 = refresh(r1);
    var r3 = refresh(r2);
    assertEquals(r1.sid(), r3.sid());
    assertEquals(r1.absoluto(), r3.absoluto());
    assertNotEquals(r1.jwt().getId(), r2.jwt().getId());
    assertNotEquals(r2.jwt().getId(), r3.jwt().getId());
    assertFalse(r1.refresh().equals(r2.refresh()));
    assertFalse(r2.refresh().equals(r3.refresh()));
    assertEquals(2, linhas(r1, "utilizada_em is not null"));
    rejeitar(r1.refresh());
    assertEquals(3, motivo(r1, "REUTILIZACAO"));
    rejeitar(r3.refresh());
    rejeitar(r1.refresh());
    assertEquals(3, motivo(r1, "REUTILIZACAO"));
    refresh(outra);
    refresh(login(conta));
  }

  @Test
  void inatividadeNaFronteiraDeMicrossegundosEReinicio() throws Exception {
    var conta = conta(false);
    var r1 = login(conta);
    var inativa = login(conta);
    clock.valor.set(INICIO.plusSeconds(1800).minus(1, ChronoUnit.MICROS));
    var r2 = refresh(r1);
    clock.valor.set(INICIO.plusSeconds(1800));
    rejeitar(inativa.refresh());
    assertEquals(1, motivo(inativa, "INATIVIDADE"));
    refresh(r2);
    clock.valor.set(INICIO.plusSeconds(1800).plus(1, ChronoUnit.MICROS));
    rejeitar(inativa.refresh());
    assertEquals(1, motivo(inativa, "INATIVIDADE"));
  }

  @Test
  void absolutoTemPrecedenciaEPreservaDuracaoDoJwt() throws Exception {
    var conta = conta(false);
    var r1 = login(conta);
    var inativa = login(conta);
    clock.valor.set(INICIO.plusSeconds(1500));
    var r2 = refresh(r1);
    clock.valor.set(INICIO.plusSeconds(3000));
    var r3 = refresh(r2);
    clock.valor.set(r1.absoluto().minus(1, ChronoUnit.MICROS));
    var r4 = refresh(r3);
    assertEquals(r1.absoluto(), r4.absoluto());
    assertEquals(Duration.ofMinutes(30),
        Duration.between(r4.jwt().getIssuedAt(), r4.jwt().getExpiresAt()));
    assertTrue(r4.jwt().getExpiresAt().isAfter(r4.absoluto()));
    clock.valor.set(r4.absoluto());
    rejeitar(r4.refresh());
    rejeitar(inativa.refresh());
    assertEquals(4, motivo(r1, "EXPIRACAO_ABSOLUTA"));
    assertEquals(1, motivo(inativa, "EXPIRACAO_ABSOLUTA"));
    clock.valor.set(r4.absoluto().plus(1, ChronoUnit.MICROS));
    rejeitar(r4.refresh());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void bloqueioDeContaOuPessoaImpedeRefreshEConfirmaRevogacao(boolean pessoa) throws Exception {
    var admin = login(conta(true));
    var alvo = conta(false);
    var anterior = login(alvo);
    mudar(alvo, admin, pessoa ? "pessoa" : "bloqueio");
    rejeitar(anterior.refresh());
    assertEquals(1, motivo(anterior, "CONTA_INATIVA"));
    rejeitar(anterior.refresh());
    mvc.perform(bearer(get("/api/contas-acesso/me"), anterior.access())).andExpect(status().isOk());
    mvc.perform(loginRequest(alvo.login(), alvo.senha())).andExpect(status().isUnauthorized());
    mudar(alvo, admin, pessoa ? "ativar-pessoa" : "ativar-conta");
    rejeitar(anterior.refresh());
    refresh(login(alvo));
  }

  @Test
  void promoveERebaixaUsandoPerfisAtuaisDoServidor() throws Exception {
    var admin = login(conta(true));
    var alvo = conta(false);
    var inicial = login(alvo);
    assertEquals(List.of("OPERADOR"), inicial.jwt().getClaimAsStringList("perfis"));
    mudar(alvo, admin, "promocao");
    var promovido = refresh(inicial);
    assertEquals(List.of("ADMINISTRADOR", "OPERADOR"), promovido.jwt().getClaimAsStringList("perfis"));
    mudar(alvo, admin, "rebaixamento");
    var rebaixado = refresh(promovido);
    assertEquals(List.of("OPERADOR"), rebaixado.jwt().getClaimAsStringList("perfis"));
    assertEquals(List.of("ADMINISTRADOR", "OPERADOR"), promovido.jwt().getClaimAsStringList("perfis"));
  }

  @Test
  void logoutLocalEhIdempotenteEIsolaFamilia() throws Exception {
    var conta = conta(false);
    var inicial = login(conta);
    var atual = refresh(inicial);
    var outra = login(conta);
    logout(inicial.refresh());
    logout(inicial.refresh());
    logout(DESCONHECIDO);
    rejeitar(atual.refresh());
    rejeitar(inicial.refresh());
    assertEquals(2, motivo(inicial, "LOGOUT"));
    refresh(outra);
    mvc.perform(bearer(get("/api/contas-acesso/me"), atual.access())).andExpect(status().isOk());
    mvc.perform(bearer(get("/api/contas-acesso/me"), atual.refresh())).andExpect(status().isUnauthorized());
  }

  @Test
  void logoutGlobalExigeJwtEIsolaContas() throws Exception {
    var conta = conta(false);
    var primeiro = login(conta);
    var segundo = login(conta);
    var terceiro = login(conta(false));
    mvc.perform(post(API + "logout-todos")).andExpect(status().isUnauthorized());
    mvc.perform(bearer(post(API + "logout-todos"), DESCONHECIDO)).andExpect(status().isUnauthorized());
    global(primeiro);
    global(primeiro);
    rejeitar(primeiro.refresh());
    rejeitar(segundo.refresh());
    assertEquals(1, motivo(primeiro, "LOGOUT_GLOBAL"));
    assertEquals(1, motivo(segundo, "LOGOUT_GLOBAL"));
    refresh(terceiro);
    mvc.perform(bearer(get("/api/contas-acesso/me"), primeiro.access())).andExpect(status().isOk());
    clock.valor.set(primeiro.jwt().getExpiresAt());
    mvc.perform(bearer(post(API + "logout-todos"), primeiro.access())).andExpect(status().isUnauthorized());
  }

  @Test
  void preservaJwtLegadoEValidaSidQuandoPresente() throws Exception {
    var conta = conta(false);
    var novo = login(conta);
    String legado = jwtLegado(conta, Map.of());
    mvc.perform(bearer(get("/api/contas-acesso/me"), legado)).andExpect(status().isOk());
    for (Object sid : List.of(3, List.of("invalido"), "x", "1-1-1-1-1")) {
      mvc.perform(bearer(get("/api/contas-acesso/me"), jwtLegado(conta, Map.of("sid", sid))))
          .andExpect(status().isUnauthorized());
    }
    mvc.perform(bearer(post(API + "logout-todos"), legado)).andExpect(status().isNoContent());
    assertEquals(1, motivo(novo, "LOGOUT_GLOBAL"));
  }

  @Test
  void separaJsonInvalidoDaCredencialInvalidaERejeitaBearerRuim() throws Exception {
    rejeitar(DESCONHECIDO);
    for (String corpo : List.of("{}", "{\"refreshToken\":42}", "{\"refreshToken\":\"curto\"}", "null")) {
      mvc.perform(post(API + "refresh").contentType("application/json").content(corpo))
          .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value(ERRO));
      mvc.perform(post(API + "logout").contentType("application/json").content(corpo))
          .andExpect(status().isNoContent());
    }
    for (String operacao : List.of("refresh", "logout")) {
      mvc.perform(post(API + operacao).contentType("application/json").content("{"))
          .andExpect(status().isBadRequest());
      mvc.perform(bearer(credencial(operacao, DESCONHECIDO), DESCONHECIDO))
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.message").value("Autenticação necessária ou credenciais inválidas"));
    }
    mvc.perform(post(API + "refresh")).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value(ERRO));
    mvc.perform(post(API + "logout")).andExpect(status().isNoContent());
  }

  @Test
  void falhaDeEmissaoDesfazLoginERotacao() throws Exception {
    var conta = conta(false);
    var r1 = login(conta);
    doThrow(new JwtEncodingException("Falha de teste")).when(encoder).encode(any());
    assertThrows(jakarta.servlet.ServletException.class, () -> mvc.perform(loginRequest(conta.login(), conta.senha())));
    assertThrows(jakarta.servlet.ServletException.class, () -> mvc.perform(credencial("refresh", r1.refresh())));
    assertEquals(1, quantidade(conta));
    assertEquals(0, linhas(r1, "utilizada_em is not null"));
    assertEquals(0, linhas(r1, "revogada_em is not null"));
    assertEquals(1, jdbc.queryForObject("""
        select count(*) from evento_seguranca
        where alvo_conta_id=? and tipo='LOGIN_SUCESSO'
        """, Integer.class, conta.id()));
    assertEquals(0, jdbc.queryForObject("""
        select count(*) from evento_seguranca
        where alvo_conta_id=? and tipo in ('REFRESH_SUCESSO','REFRESH_FALHA')
        """, Integer.class, conta.id()));
  }

  @Test
  void medeInatividadeDepoisDaEsperaPeloLock() throws Exception {
    var conta = conta(false);
    var r1 = login(conta);
    try (var executor = Executors.newSingleThreadExecutor()) {
      var tarefa = tx.execute(state -> {
        int pid = jdbc.queryForObject("select pg_backend_pid()", Integer.class);
        contas.bloquearId(conta.id()).orElseThrow();
        var aguardando = executor.submit(() -> renovar(r1));
        aguardarBloqueio(pid);
        clock.valor.set(INICIO.plusSeconds(1800));
        return aguardando;
      });
      assertEquals(401, tarefa.get(10, TimeUnit.SECONDS).getResponse().getStatus());
      assertEquals(1, motivo(r1, "INATIVIDADE"));
    }
  }

  @Test
  void loginValidaSenhaConfirmadaDepoisDoLockERefreshExistenteContinua() throws Exception {
    var conta = conta(false);
    var anterior = login(conta);
    String nova = "Nova-" + UUID.randomUUID();
    try (var executor = Executors.newSingleThreadExecutor()) {
      var tarefa = tx.execute(state -> {
        int pid = jdbc.queryForObject("select pg_backend_pid()", Integer.class);
        try {
          var corpo = json.writeValueAsString(Map.of("senhaAtual", conta.senha(), "novaSenha", nova));
          mvc.perform(bearer(put("/api/contas-acesso/me/senha"), anterior.access())
              .contentType("application/json").content(corpo)).andExpect(status().isNoContent());
          entityManager.flush();
          var aguardando = executor.submit(() ->
              mvc.perform(loginRequest(conta.login(), conta.senha())).andReturn());
          aguardarBloqueio(pid);
          return aguardando;
        } catch (Exception e) {
          throw new AssertionError("Falha ao coordenar troca de senha", e);
        }
      });
      assertEquals(401, tarefa.get(10, TimeUnit.SECONDS).getResponse().getStatus());
    }
    assertEquals(1, quantidade(conta));
    mvc.perform(loginRequest(conta.login(), nova)).andExpect(status().isOk());
    refresh(anterior);
  }

  @RepeatedTest(5)
  void doisRefreshesSimultaneosCriamUmSucessorERevogamFamilia() throws Exception {
    var conta = conta(false);
    var r1 = login(conta);
    List<MvcResult> respostas = emDisputa(conta, () -> renovar(r1), () -> renovar(r1));
    var codigos = respostas.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
    assertEquals(List.of(200, 401), codigos);
    var aceita = respostas.stream().filter(r -> r.getResponse().getStatus() == 200).findFirst().orElseThrow();
    var sucessor = par(aceita);
    assertEquals(2, quantidade(conta));
    assertEquals(2, motivo(r1, "REUTILIZACAO"));
    rejeitar(sucessor.refresh());
  }

  @ParameterizedTest(name = "{0}, refresh primeiro: {1}")
  @CsvSource({"replay,true", "replay,false", "logout,true", "logout,false", "global,true", "global,false"})
  void encerramentoERotacaoSerializamNasDuasOrdens(String operacao, boolean refreshPrimeiro) throws Exception {
    var conta = conta(false);
    var outraConta = conta(false);
    var independente = login(outraConta);
    var outraFamilia = login(conta);
    var antiga = login(conta);
    var atual = refresh(antiga);
    Callable<MvcResult> rotacao = () -> renovar(atual);
    Callable<MvcResult> encerramento = () -> switch (operacao) {
      case "replay" -> renovar(antiga);
      case "logout" -> mvc.perform(credencial("logout", antiga.refresh())).andReturn();
      default -> mvc.perform(bearer(post(API + "logout-todos"), antiga.access())).andReturn();
    };
    var respostas = refreshPrimeiro ? emOrdem(rotacao, encerramento) : emOrdem(encerramento, rotacao);
    var renovacao = respostas.get(refreshPrimeiro ? 0 : 1);
    var fim = respostas.get(refreshPrimeiro ? 1 : 0);
    assertEquals(refreshPrimeiro ? 200 : 401, renovacao.getResponse().getStatus());
    assertEquals(operacao.equals("replay") ? 401 : 204, fim.getResponse().getStatus());
    String motivo = switch (operacao) {
      case "replay" -> "REUTILIZACAO";
      case "logout" -> "LOGOUT";
      default -> "LOGOUT_GLOBAL";
    };
    int geracoes = refreshPrimeiro ? 3 : 2;
    assertEquals(geracoes, linhas(antiga, "true"));
    assertEquals(geracoes, motivo(antiga, motivo));
    assertEquals(geracoes + 1, quantidade(conta));
    if (refreshPrimeiro) rejeitar(par(renovacao).refresh());
    assertEquals(operacao.equals("global") ? 1 : 0, motivo(outraFamilia, "LOGOUT_GLOBAL"));
    if (operacao.equals("global")) rejeitar(outraFamilia.refresh());
    else refresh(outraFamilia);
    assertEquals(0, linhas(independente, "revogada_em is not null or utilizada_em is not null"));
    refresh(independente);
  }

  @ParameterizedTest(name = "refresh antes de {0}")
  @ValueSource(strings = {"bloqueio", "pessoa", "promocao", "rebaixamento"})
  void refreshPrimeiroEmiteComEstadoAnteriorAAlteracao(String operacao) throws Exception {
    var alvo = conta(operacao.equals("rebaixamento"));
    var admin = login(conta(true));
    var inicial = login(alvo);
    var outraFamilia = login(alvo);
    var respostas = emOrdem(() -> renovar(inicial), () -> mudar(alvo, admin, operacao));
    assertEquals(200, respostas.getFirst().getResponse().getStatus());
    assertEquals(200, respostas.getLast().getResponse().getStatus());
    var sucessor = par(respostas.getFirst());
    assertEquals(inicial.jwt().getClaimAsStringList("perfis"), sucessor.jwt().getClaimAsStringList("perfis"));
    assertEquals(2, linhas(inicial, "true"));
    assertEquals(1, linhas(inicial, "utilizada_em is not null"));
    assertEquals(0, linhas(inicial, "revogada_em is not null"));
    assertEquals(3, quantidade(alvo));
    if (operacao.equals("bloqueio") || operacao.equals("pessoa")) {
      rejeitar(sucessor.refresh());
      assertEquals(2, motivo(inicial, "CONTA_INATIVA"));
      assertEquals(2, linhas(inicial, "true"));
    } else {
      var posterior = refresh(sucessor);
      assertEquals(operacao.equals("promocao"), posterior.jwt().getClaimAsStringList("perfis")
          .contains("ADMINISTRADOR"));
      assertEquals(3, linhas(inicial, "true"));
      assertEquals(0, linhas(inicial, "revogada_em is not null"));
    }
    assertEquals(0, linhas(outraFamilia, "revogada_em is not null or utilizada_em is not null"));
    refresh(admin);
  }

  @ParameterizedTest(name = "login antes de {0}")
  @ValueSource(strings = {"bloqueio", "senha"})
  void loginPrimeiroEmiteAntesDaAlteracao(String operacao) throws Exception {
    var alvo = conta(false);
    var admin = login(conta(true));
    var anterior = login(alvo);
    String nova = "Nova-" + UUID.randomUUID();
    var respostas = emOrdem(() -> mvc.perform(loginRequest(alvo.login(), alvo.senha())).andReturn(),
        () -> operacao.equals("bloqueio") ? mudar(alvo, admin, "bloqueio")
            : mvc.perform(bearer(put("/api/contas-acesso/me/senha"), anterior.access())
                .contentType("application/json").content(json.writeValueAsString(
                    Map.of("senhaAtual", alvo.senha(), "novaSenha", nova)))).andReturn());
    assertEquals(200, respostas.getFirst().getResponse().getStatus());
    assertEquals(operacao.equals("bloqueio") ? 200 : 204, respostas.getLast().getResponse().getStatus());
    var novaFamilia = par(respostas.getFirst());
    assertNotEquals(anterior.sid(), novaFamilia.sid());
    assertEquals(2, quantidade(alvo));
    assertEquals(0, linhas(novaFamilia, "revogada_em is not null or utilizada_em is not null"));
    mvc.perform(loginRequest(alvo.login(), alvo.senha())).andExpect(status().isUnauthorized());
    if (operacao.equals("bloqueio")) {
      rejeitar(novaFamilia.refresh());
      assertEquals(1, motivo(novaFamilia, "CONTA_INATIVA"));
      assertEquals(2, quantidade(alvo));
    } else {
      mvc.perform(loginRequest(alvo.login(), nova)).andExpect(status().isOk());
      refresh(novaFamilia);
      assertEquals(2, linhas(novaFamilia, "true"));
    }
    assertEquals(0, linhas(anterior, "revogada_em is not null or utilizada_em is not null"));
    refresh(admin);
  }

  private List<MvcResult> emOrdem(Callable<MvcResult> primeira, Callable<MvcResult> segunda) throws Exception {
    try (var executor = Executors.newSingleThreadExecutor()) {
      var resposta = tx.execute(state -> {
        int pid = jdbc.queryForObject("select pg_backend_pid()", Integer.class);
        try {
          var inicial = primeira.call();
          entityManager.flush();
          var aguardando = executor.submit(segunda);
          aguardarBloqueio(pid);
          return Map.entry(inicial, aguardando);
        } catch (Exception e) {
          throw new AssertionError("Falha ao coordenar as duas transações", e);
        }
      });
      return List.of(resposta.getKey(), resposta.getValue().get(10, TimeUnit.SECONDS));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"pessoa", "bloqueio", "promocao", "rebaixamento", "login-bloqueio", "login-global",
      "global-login"})
  void aguardaTransacaoELeEstadoConfirmado(String caso) throws Exception {
    var alvo = conta(caso.equals("rebaixamento"));
    var admin = login(conta(true));
    var r1 = login(alvo);
    try (var executor = Executors.newSingleThreadExecutor()) {
      var resultado = tx.execute(state -> {
        int pid = jdbc.queryForObject("select pg_backend_pid()", Integer.class);
        try {
          switch (caso) {
            case "login-global" -> global(r1);
            case "global-login" -> login(alvo);
            case "login-bloqueio" -> mudar(alvo, admin, "bloqueio");
            default -> mudar(alvo, admin, caso);
          }
          entityManager.flush();
          var tarefa = executor.submit(() -> switch (caso) {
            case "global-login" -> mvc.perform(bearer(post(API + "logout-todos"), r1.access())).andReturn();
            case "login-global", "login-bloqueio" -> mvc.perform(loginRequest(alvo.login(), alvo.senha())).andReturn();
            default -> renovar(r1);
          });
          aguardarBloqueio(pid);
          return tarefa;
        } catch (Exception e) {
          throw new AssertionError("Falha ao coordenar transações", e);
        }
      }).get(10, TimeUnit.SECONDS);
      switch (caso) {
        case "global-login" -> {
          assertEquals(204, resultado.getResponse().getStatus());
          assertEquals(2, jdbc.queryForObject(
              "select count(*) from sessao_refresh_token where conta_acesso_id=? and motivo_revogacao='LOGOUT_GLOBAL'",
              Integer.class, alvo.id()));
        }
        case "login-global" -> {
          assertEquals(200, resultado.getResponse().getStatus());
          assertEquals(1, motivo(r1, "LOGOUT_GLOBAL"));
          refresh(par(resultado));
        }
        case "promocao", "rebaixamento" -> {
          assertEquals(200, resultado.getResponse().getStatus());
          assertEquals(caso.equals("promocao"), par(resultado).jwt().getClaimAsStringList("perfis")
              .contains("ADMINISTRADOR"));
        }
        default -> {
          assertEquals(401, resultado.getResponse().getStatus());
          assertEquals(1, quantidade(alvo));
          if (!caso.equals("login-bloqueio")) assertEquals(1, motivo(r1, "CONTA_INATIVA"));
        }
      }
    }
  }

  private List<MvcResult> emDisputa(Conta conta, Callable<MvcResult> a, Callable<MvcResult> b)
      throws Exception {
    try (var executor = Executors.newFixedThreadPool(2)) {
      var tarefas = tx.execute(state -> {
        int pid = jdbc.queryForObject("select pg_backend_pid()", Integer.class);
        contas.bloquearId(conta.id()).orElseThrow();
        var iniciadas = new CountDownLatch(2);
        var primeira = executor.submit(() -> { iniciadas.countDown(); return a.call(); });
        var segunda = executor.submit(() -> { iniciadas.countDown(); return b.call(); });
        try {
          assertTrue(iniciadas.await(5, TimeUnit.SECONDS), "Workers não iniciados");
          aguardarBloqueio(pid);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new AssertionError(e);
        }
        return List.of(primeira, segunda);
      });
      return List.of(tarefas.getFirst().get(10, TimeUnit.SECONDS),
          tarefas.getLast().get(10, TimeUnit.SECONDS));
    }
  }

  private void aguardarBloqueio(int pid) {
    long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    do {
      // Fora do snapshot de estatísticas da transação, pg_blocking_pids lê o gerenciador de locks.
      boolean aguardando = jdbc.queryForObject("""
          select exists (select 1 from pg_stat_activity
            where datname=current_database() and ? = any(pg_blocking_pids(pid)))
          """, Boolean.class, pid);
      if (aguardando) return;
      java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
    } while (System.nanoTime() < limite);
    fail("PostgreSQL não observou espera pelo lock da transação");
  }

  private Conta conta(boolean admin) {
    var pessoa = pessoas.cadastrar("Pessoa fictícia Aula 16", UUID.randomUUID() + "@example.invalid",
        DocumentosTeste.cpf());
    pessoasCriadas.add(pessoa.getId());
    String login = "a16-" + UUID.randomUUID();
    String senha = "Teste-" + UUID.randomUUID();
    var conta = new ContaAcesso(pessoa, login, senhas.encode(senha));
    if (admin) conta.concederPerfil(PerfilAcesso.ADMINISTRADOR);
    return new Conta(contas.saveAndFlush(conta).getId(), pessoa.getId(), login, senha);
  }

  private MockHttpServletRequestBuilder loginRequest(String login, String senha) throws Exception {
    return post(API + "login").contentType("application/json")
        .content(json.writeValueAsString(Map.of("login", login, "senha", senha)));
  }

  private MockHttpServletRequestBuilder credencial(String operacao, String credencial) throws Exception {
    return post(API + operacao).contentType("application/json")
        .content(json.writeValueAsString(Map.of("refreshToken", credencial)));
  }

  private MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder req, String token) {
    return req.header("Authorization", "Bearer " + token);
  }

  private Par login(Conta conta) throws Exception {
    return par(mvc.perform(loginRequest(conta.login(), conta.senha())).andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store")).andReturn());
  }

  private MvcResult renovar(Par anterior) throws Exception {
    return mvc.perform(credencial("refresh", anterior.refresh())).andReturn();
  }

  private Par refresh(Par anterior) throws Exception {
    return par(mvc.perform(credencial("refresh", anterior.refresh())).andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store")).andReturn());
  }

  private Par par(MvcResult resposta) throws Exception {
    var corpo = json.readTree(resposta.getResponse().getContentAsByteArray());
    assertEquals(6, corpo.size());
    assertEquals("Bearer", corpo.path("tokenType").asText());
    assertEquals(1800, corpo.path("expiresIn").asInt());
    String access = corpo.path("accessToken").asText();
    String refresh = corpo.path("refreshToken").asText();
    assertTrue(CredencialRefreshToken.valida(refresh), "Formato da credencial de teste inválido");
    var jwt = decoder.decode(access);
    assertEquals(jwt.getExpiresAt(), Instant.parse(corpo.path("expiresAt").asText()));
    return new Par(access, refresh, Instant.parse(corpo.path("refreshTokenExpiresAt").asText()), jwt);
  }

  private void rejeitar(String token) throws Exception {
    mvc.perform(credencial("refresh", token)).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value(ERRO))
        .andExpect(result -> assertFalse(result.getResponse().getContentAsString().contains(token)));
  }

  private void logout(String token) throws Exception {
    mvc.perform(credencial("logout", token)).andExpect(status().isNoContent());
  }

  private void global(Par par) throws Exception {
    mvc.perform(bearer(post(API + "logout-todos"), par.access())).andExpect(status().isNoContent());
  }

  private MvcResult mudar(Conta alvo, Par admin, String operacao) throws Exception {
    var req = switch (operacao) {
      case "pessoa" -> put("/api/pessoas/{id}/status", alvo.pessoa()).content("{\"status\":\"INATIVO\"}");
      case "bloqueio" -> put("/api/contas-acesso/{id}/status", alvo.id()).content("{\"status\":\"BLOQUEADA\"}");
      case "ativar-pessoa" -> put("/api/pessoas/{id}/status", alvo.pessoa()).content("{\"status\":\"ATIVO\"}");
      case "ativar-conta" -> put("/api/contas-acesso/{id}/status", alvo.id()).content("{\"status\":\"ATIVA\"}");
      case "promocao" -> put("/api/contas-acesso/{id}/perfis", alvo.id())
          .content("{\"perfis\":[\"ADMINISTRADOR\",\"OPERADOR\"]}");
      case "rebaixamento" -> put("/api/contas-acesso/{id}/perfis", alvo.id())
          .content("{\"perfis\":[\"OPERADOR\"]}");
      default -> throw new AssertionError("Operação de teste desconhecida");
    };
    return mvc.perform(bearer(req.contentType("application/json"), admin.access()))
        .andExpect(status().isOk()).andReturn();
  }

  private int quantidade(Conta conta) {
    return jdbc.queryForObject("select count(*) from sessao_refresh_token where conta_acesso_id=?",
        Integer.class, conta.id());
  }

  private int motivo(Par par, String motivo) {
    return jdbc.queryForObject("""
        select count(*) from sessao_refresh_token
        where familia_id=?::uuid and revogada_em is not null and motivo_revogacao=?
        """, Integer.class, par.sid(), motivo);
  }

  private int linhas(Par par, String predicado) {
    return jdbc.queryForObject("select count(*) from sessao_refresh_token where familia_id=?::uuid and ("
        + predicado + ")", Integer.class, par.sid());
  }

  private String jwtLegado(Conta conta, Map<String, Object> extras) {
    var agora = clock.instant().truncatedTo(ChronoUnit.SECONDS);
    return encoder.encode(JwtEncoderParameters.from(JwtClaimsSet.builder()
        .issuer("https://jogos.local").subject(conta.login()).issuedAt(agora)
        .expiresAt(agora.plusSeconds(1800)).id(UUID.randomUUID().toString())
        .claim("perfis", List.of("OPERADOR")).claims(claims -> claims.putAll(extras)).build()))
        .getTokenValue();
  }
}
