package br.com.emilly.jogos.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SessaoRefreshTokenTest {
  private static final Instant CRIACAO = Instant.parse("2026-10-29T12:00:00Z");
  private static final Duration IDLE = Duration.ofMinutes(30);
  private static final Instant ABSOLUTO = CRIACAO.plus(Duration.ofHours(8));
  private static final String HASH = "a".repeat(64);
  private final ContaAcesso conta = new ContaAcesso(
      new Pessoa("Pessoa Teste", "sessao@example.invalid", "11144477735"), "sessao.teste",
      "{bcrypt}$2a$10$" + "a".repeat(53));
  private final UUID familia = UUID.randomUUID();

  @Test
  void geracoesPreservamFamiliaELimiteAbsoluto() {
    var primeira = nova(CRIACAO);
    assertFalse(primeira.utilizada());
    assertFalse(primeira.revogada());
    assertEquals(familia, primeira.getFamiliaId());
    assertFalse(primeira.toString().contains(HASH));
    var agora = CRIACAO.plusSeconds(60);
    primeira.marcarUtilizada(agora);
    assertTrue(primeira.utilizada());
    assertThrows(IllegalStateException.class, () -> primeira.marcarUtilizada(agora));
    var segunda = nova(agora);
    assertEquals(primeira.getExpiraEm(), segunda.getExpiraEm());
    assertFalse(segunda.expirouPorInatividade(CRIACAO.plus(IDLE), IDLE));
  }

  @Test
  void verificaFronteirasInclusivas() {
    var sessao = nova(CRIACAO);
    var limite = CRIACAO.plus(IDLE);
    assertFalse(sessao.expirouPorInatividade(limite.minus(1, ChronoUnit.MICROS), IDLE));
    assertTrue(sessao.expirouPorInatividade(limite, IDLE));
    assertTrue(sessao.expirouPorInatividade(limite.plus(1, ChronoUnit.MICROS), IDLE));
    assertFalse(sessao.expirouAbsolutamente(ABSOLUTO.minus(1, ChronoUnit.MICROS)));
    assertTrue(sessao.expirouAbsolutamente(ABSOLUTO));
    assertTrue(sessao.expirouAbsolutamente(ABSOLUTO.plus(1, ChronoUnit.MICROS)));
    assertThrows(IllegalStateException.class, () -> sessao.marcarUtilizada(CRIACAO.minusSeconds(1)));
    assertThrows(IllegalStateException.class, () -> sessao.marcarUtilizada(ABSOLUTO));
    assertThrows(IllegalArgumentException.class, () -> nova(ABSOLUTO));
    assertThrows(IllegalArgumentException.class, () -> nova(ABSOLUTO.plusSeconds(1)));
    assertThrows(IllegalArgumentException.class, () ->
        new SessaoRefreshToken(conta, familia, HASH, CRIACAO, null));
  }

  @ParameterizedTest
  @EnumSource(MotivoRevogacaoRefreshToken.class)
  void revogaUmaVez(MotivoRevogacaoRefreshToken motivo) {
    var sessao = nova(CRIACAO);
    sessao.revogar(CRIACAO, motivo);
    assertTrue(sessao.revogada());
    sessao.revogar(CRIACAO.minusSeconds(1), MotivoRevogacaoRefreshToken.REUTILIZACAO);
    assertThrows(IllegalStateException.class, () -> sessao.marcarUtilizada(CRIACAO));
  }

  @Test
  void protegeCronologiaDaRevogacao() {
    var sessao = nova(CRIACAO);
    assertEquals(CRIACAO, sessao.limitarAoInicioDaGeracao(CRIACAO.minusSeconds(1)));
    assertEquals(CRIACAO.plusSeconds(1), sessao.limitarAoInicioDaGeracao(CRIACAO.plusSeconds(1)));
    sessao.marcarUtilizada(CRIACAO.plusSeconds(2));
    assertThrows(NullPointerException.class, () -> sessao.revogar(CRIACAO.plusSeconds(2), null));
    assertFalse(sessao.revogada());
    sessao.revogar(CRIACAO.plusSeconds(1), MotivoRevogacaoRefreshToken.LOGOUT);
    assertTrue(sessao.revogada());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"xyz"})
  void rejeitaHashInvalido(String hash) {
    var erro = assertThrows(IllegalArgumentException.class, () ->
        new SessaoRefreshToken(conta, familia, hash, CRIACAO, ABSOLUTO));
    assertEquals("Formato do hash de sessão inválido", erro.getMessage());
  }

  private SessaoRefreshToken nova(Instant instante) {
    return new SessaoRefreshToken(conta, familia, HASH, instante, ABSOLUTO);
  }
}
