package br.com.emilly.jogos.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.security.authentication-protection")
public record ProtecaoAutenticacaoProperties(
    int maxFailedAttempts, Duration failureWindow, Duration lockDuration) {

  private static final Duration DURACAO_MAXIMA = Duration.ofDays(365);

  public ProtecaoAutenticacaoProperties {
    if (maxFailedAttempts < 1) throw new IllegalArgumentException("Limite de falhas deve ser positivo");
    validarDuracao(failureWindow);
    validarDuracao(lockDuration);
  }

  private static void validarDuracao(Duration duracao) {
    if (duracao == null || duracao.isNegative() || duracao.isZero()
        || duracao.compareTo(DURACAO_MAXIMA) > 0 || duracao.getNano() % 1000 != 0) {
      throw new IllegalArgumentException(
          "A duração deve ser positiva, de até 365 dias e com precisão de microssegundos");
    }
  }
}
