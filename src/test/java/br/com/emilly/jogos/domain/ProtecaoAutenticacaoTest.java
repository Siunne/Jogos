package br.com.emilly.jogos.domain;

import static org.junit.jupiter.api.Assertions.*;

import br.com.emilly.jogos.security.ProtecaoAutenticacaoProperties;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class ProtecaoAutenticacaoTest {
  private static final Instant INICIO = Instant.parse("2026-10-29T12:00:00Z");
  private static final Duration JANELA = Duration.ofMinutes(15);
  private static final Duration BLOQUEIO = Duration.ofMinutes(5);
  private final ProtecaoAutenticacao protecao = new ProtecaoAutenticacao("a".repeat(64));

  @Test
  void quintaFalhaBloqueiaSemProrrogarEReiniciaMesmoDentroDaJanela() {
    assertEquals(0, protecao.getFalhasConsecutivas());
    assertNull(protecao.getJanelaIniciadaEm());
    for (int falhas = 1; falhas < 5; falhas++) {
      assertFalse(protecao.registrarFalha(INICIO, 5, JANELA, BLOQUEIO));
      assertEquals(falhas, protecao.getFalhasConsecutivas());
    }
    assertTrue(protecao.registrarFalha(INICIO, 5, JANELA, BLOQUEIO));
    Instant fim = INICIO.plus(BLOQUEIO);
    Instant anterior = fim.minus(1, ChronoUnit.MICROS);
    assertTrue(protecao.estaBloqueada(anterior));
    assertFalse(protecao.registrarFalha(anterior, 5, JANELA, BLOQUEIO));
    assertEquals(fim, protecao.getBloqueadaAte());
    assertEquals(5, protecao.getFalhasConsecutivas());
    assertFalse(protecao.estaBloqueada(fim));
    assertFalse(protecao.registrarFalha(fim, 5, JANELA, BLOQUEIO));
    assertEquals(1, protecao.getFalhasConsecutivas());
    assertEquals(fim, protecao.getJanelaIniciadaEm());
    assertNull(protecao.getBloqueadaAte());
  }

  @Test
  void janelaTemFimExclusivoESucessoLimpaEstado() {
    Instant fim = INICIO.plus(JANELA);
    protecao.registrarFalha(INICIO, 3, JANELA, BLOQUEIO);
    protecao.registrarFalha(fim.minus(1, ChronoUnit.MICROS), 3, JANELA, BLOQUEIO);
    assertEquals(2, protecao.getFalhasConsecutivas());
    assertFalse(protecao.registrarFalha(fim, 3, JANELA, BLOQUEIO));
    assertEquals(1, protecao.getFalhasConsecutivas());
    assertEquals(fim, protecao.getJanelaIniciadaEm());
    protecao.registrarSucesso();
    assertEquals(0, protecao.getFalhasConsecutivas());
    assertNull(protecao.getJanelaIniciadaEm());
    assertNull(protecao.getBloqueadaAte());
  }

  @Test
  void limiteUmEInvariantes() {
    assertTrue(protecao.registrarFalha(INICIO, 1, JANELA, BLOQUEIO));
    assertThrows(IllegalArgumentException.class, () -> new ProtecaoAutenticacao("A".repeat(64)));
    assertThrows(IllegalArgumentException.class, () -> new ProtecaoAutenticacaoProperties(0, JANELA, BLOQUEIO));
    assertThrows(IllegalArgumentException.class, () -> new ProtecaoAutenticacaoProperties(1, null, BLOQUEIO));
    assertThrows(IllegalArgumentException.class, () -> new ProtecaoAutenticacaoProperties(1, JANELA, Duration.ZERO));
    assertThrows(IllegalArgumentException.class,
        () -> new ProtecaoAutenticacaoProperties(1, Duration.ofSeconds(Long.MAX_VALUE), BLOQUEIO));
    assertThrows(IllegalArgumentException.class,
        () -> new ProtecaoAutenticacaoProperties(1, JANELA, Duration.ofNanos(1)));
  }
}
