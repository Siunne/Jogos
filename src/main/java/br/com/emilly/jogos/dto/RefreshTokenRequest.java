package br.com.emilly.jogos.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

public record RefreshTokenRequest(
    @Schema(type = "string", accessMode = Schema.AccessMode.WRITE_ONLY,
        example = "REFRESH_TOKEN_OMITIDO") JsonNode refreshToken) {
  public String valor() {
    return refreshToken != null && refreshToken.isString() ? refreshToken.asString() : null;
  }

  @Override
  public String toString() {
    return "RefreshTokenRequest[credencial omitida]";
  }
}
