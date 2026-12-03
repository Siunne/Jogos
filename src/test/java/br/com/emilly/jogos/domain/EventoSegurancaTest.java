package br.com.emilly.jogos.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventoSegurancaTest {
  private static final Instant AGORA = Instant.parse("2026-10-29T12:00:00Z");

  @Test
  void preservaOsCamposHistoricosEAceitaOrigemAusenteOuLiteral() {
    assertEquals(12, TipoEventoSeguranca.values().length);
    for (var tipo : TipoEventoSeguranca.values()) {
      for (String origem : new String[]{null, "192.0.2.4", "2001:db8::1", "::ffff:192.0.2.4"}) {
        var evento = new EventoSeguranca(tipo, AGORA, 1L, 2L, "a".repeat(64), origem);
        assertEquals(tipo, evento.getTipo());
        assertEquals(AGORA, evento.getOcorridoEm());
        assertEquals(1L, evento.getAtorContaId());
        assertEquals(2L, evento.getAlvoContaId());
        assertEquals(origem, evento.getEnderecoOrigem());
      }
    }
  }

  @Test
  void rejeitaOrigemInvalidaEHashForaDoFormatoSemRepetirAEntrada() {
    for (String origem : List.of("", "a".repeat(46), "127.0.0.1\r", "127.0.0.1\n",
        "127.0.0.1\t", "127.0.0.1\u001b", "999.0.0.1", "::::", "localhost")) {
      var erro = assertThrows(IllegalArgumentException.class, () ->
          new EventoSeguranca(TipoEventoSeguranca.LOGIN_FALHA, AGORA, null, null, null, origem));
      assertEquals("Endereço de origem inválido", erro.getMessage());
    }
    for (String hash : List.of("a".repeat(63), "a".repeat(65), "G".repeat(64))) {
      assertThrows(IllegalArgumentException.class, () ->
          new EventoSeguranca(TipoEventoSeguranca.LOGIN_FALHA, AGORA, null, null, hash, null));
    }
  }
}
