package br.com.emilly.jogos.application;

import static org.junit.jupiter.api.Assertions.*;

import br.com.emilly.jogos.security.RefreshTokenProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class CredencialRefreshTokenTest {
  @Test
  void geraBase64CanonicoEHashDeterministico() throws Exception {
    var amostra = new HashSet<String>();
    for (int i = 0; i < 64; i++) {
      String token = CredencialRefreshToken.gerar();
      assertTrue(amostra.add(token), "Geração repetida na amostra");
      assertTrue(CredencialRefreshToken.valida(token));
      assertEquals(43, token.length());
      assertTrue(token.matches("[A-Za-z0-9_-]+"));
      assertEquals(32, Base64.getUrlDecoder().decode(token).length);
      String esperado = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest(token.getBytes(StandardCharsets.UTF_8)));
      assertTrue(esperado.equals(CredencialRefreshToken.hash(token)), "SHA-256 divergente");
    }
    assertFalse(CredencialRefreshToken.valida(null));
    assertFalse(CredencialRefreshToken.valida("a"));
    assertFalse(CredencialRefreshToken.valida("A".repeat(42) + "B"));
  }

  @Test
  void rejeitaDuracoesAusentesNaoPositivasOuIncoerentes() {
    var idle = Duration.ofMinutes(30);
    var abs = Duration.ofHours(8);
    var cfg = new RefreshTokenProperties(idle, abs);
    assertEquals(idle, cfg.idleTimeout());
    assertEquals(abs, cfg.absoluteExpiration());
    assertThrows(IllegalArgumentException.class, () -> new RefreshTokenProperties(null, abs));
    assertThrows(IllegalArgumentException.class, () -> new RefreshTokenProperties(idle, null));
    assertThrows(IllegalArgumentException.class, () -> new RefreshTokenProperties(Duration.ZERO, abs));
    assertThrows(IllegalArgumentException.class, () -> new RefreshTokenProperties(idle.negated(), abs));
    assertThrows(IllegalArgumentException.class, () -> new RefreshTokenProperties(idle, abs.negated()));
    assertThrows(IllegalArgumentException.class, () -> new RefreshTokenProperties(idle, idle));
    assertThrows(IllegalArgumentException.class, () -> new RefreshTokenProperties(abs, idle));
    assertThrows(IllegalArgumentException.class, () -> new RefreshTokenProperties(idle.plusNanos(1), abs));
    assertThrows(IllegalArgumentException.class, () -> new RefreshTokenProperties(idle, abs.plusNanos(1)));
  }
}
