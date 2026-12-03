package br.com.emilly.jogos.dto;

import br.com.emilly.jogos.domain.EventoSeguranca;
import br.com.emilly.jogos.domain.TipoEventoSeguranca;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record EventoSegurancaResponse(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Long id,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TipoEventoSeguranca tipo,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant ocorridoEm,
    @Schema(types = {"integer", "null"}, format = "int64", requiredMode = Schema.RequiredMode.REQUIRED)
    Long atorContaId,
    @Schema(types = {"integer", "null"}, format = "int64", requiredMode = Schema.RequiredMode.REQUIRED)
    Long alvoContaId,
    @Schema(types = {"string", "null"}, maxLength = 45, requiredMode = Schema.RequiredMode.REQUIRED)
    String enderecoOrigem) {
  public static EventoSegurancaResponse de(EventoSeguranca evento) {
    return new EventoSegurancaResponse(evento.getId(), evento.getTipo(), evento.getOcorridoEm(),
        evento.getAtorContaId(), evento.getAlvoContaId(), evento.getEnderecoOrigem());
  }
}
