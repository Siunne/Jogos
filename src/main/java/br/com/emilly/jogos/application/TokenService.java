package br.com.emilly.jogos.application;

import br.com.emilly.jogos.domain.ContaAcesso;
import br.com.emilly.jogos.dto.TokenResponse;
import br.com.emilly.jogos.security.JwtProperties;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
public class TokenService {
  private final JwtEncoder encoder;
  private final JwtProperties properties;
  private final Clock clock;

  public TokenService(JwtEncoder encoder, JwtProperties properties, Clock clock) {
    this.encoder = encoder;
    this.properties = properties;
    this.clock = clock;
  }

  public TokenResponse emitir(ContaAcesso conta, UUID familiaId, String refreshToken,
      Instant refreshTokenExpiresAt) {
    Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
    Instant expires = now.plus(properties.expiration());
    var roles =
        conta.getPerfis().stream()
            .map(Enum::name)
            .sorted()
            .toList();
    var claims =
        JwtClaimsSet.builder()
            .issuer(properties.issuer())
            .subject(conta.getLogin())
            .issuedAt(now)
            .expiresAt(expires)
            .id(UUID.randomUUID().toString())
            .claim("perfis", roles)
            .claim("sid", familiaId.toString())
            .build();
    return new TokenResponse(
        encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue(),
        "Bearer",
        properties.expiration().toSeconds(),
        expires,
        refreshToken,
        refreshTokenExpiresAt);
  }
}
