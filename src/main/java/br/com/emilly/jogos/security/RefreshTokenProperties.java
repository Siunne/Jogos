package br.com.emilly.jogos.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.security.refresh-token")
public record RefreshTokenProperties(Duration idleTimeout, Duration absoluteExpiration) {
  public RefreshTokenProperties {
    if (idleTimeout == null || idleTimeout.isZero() || idleTimeout.isNegative())
      throw new IllegalArgumentException("Idle timeout deve ser positivo");
    if (absoluteExpiration == null || absoluteExpiration.compareTo(idleTimeout) <= 0)
      throw new IllegalArgumentException("Expiração absoluta deve ser maior que o idle timeout");
    if (idleTimeout.getNano() % 1000 != 0 || absoluteExpiration.getNano() % 1000 != 0)
      throw new IllegalArgumentException("Durações de sessão devem respeitar a precisão de microssegundos");
  }
}
