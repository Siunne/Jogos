package br.com.emilly.jogos.application;

import br.com.emilly.jogos.domain.ProtecaoAutenticacao;
import br.com.emilly.jogos.repository.ProtecaoAutenticacaoRepository;
import br.com.emilly.jogos.security.ProtecaoAutenticacaoProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

@Service
class ProtecaoAutenticacaoService {
  private final ProtecaoAutenticacaoRepository repository;
  private final ProtecaoAutenticacaoProperties properties;
  private final Clock clock;

  ProtecaoAutenticacaoService(ProtecaoAutenticacaoRepository repository,
      ProtecaoAutenticacaoProperties properties, Clock clock) {
    this.repository = repository;
    this.properties = properties;
    this.clock = clock;
  }

  static String hash(String loginNormalizado) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256")
          .digest(loginNormalizado.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 indisponível", e);
    }
  }

  ProtecaoAutenticacao bloquear(String chave) {
    repository.garantirContador(chave);
    return repository.bloquearPorChave(chave).orElseThrow();
  }

  Instant agora() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  boolean registrarFalha(ProtecaoAutenticacao protecao) {
    return protecao.registrarFalha(agora(), properties.maxFailedAttempts(),
        properties.failureWindow(), properties.lockDuration());
  }
}
