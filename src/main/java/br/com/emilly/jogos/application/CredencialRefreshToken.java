package br.com.emilly.jogos.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

final class CredencialRefreshToken {
  private static final SecureRandom RANDOM = new SecureRandom();
  private static final Pattern FORMATO = Pattern.compile("[A-Za-z0-9_-]{42}[AEIMQUYcgkosw048]");

  private CredencialRefreshToken() {}

  static String gerar() {
    byte[] segredo = new byte[32];
    RANDOM.nextBytes(segredo);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(segredo);
  }

  static boolean valida(String valor) {
    return valor != null && valor.length() == 43 && FORMATO.matcher(valor).matches();
  }

  static String hash(String valor) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256")
          .digest(valor.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 indisponível", e);
    }
  }
}
