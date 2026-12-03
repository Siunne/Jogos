package br.com.emilly.jogos.controller;

import br.com.emilly.jogos.application.AuditoriaSegurancaService;
import br.com.emilly.jogos.domain.TipoEventoSeguranca;
import br.com.emilly.jogos.dto.EventoSegurancaResponse;
import br.com.emilly.jogos.dto.PaginaResponse;
import br.com.emilly.jogos.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/auditoria-seguranca")
@Tag(name = "Auditoria de segurança", description = "Consulta administrativa de eventos estruturados")
public class AuditoriaSegurancaController {
  private final AuditoriaSegurancaService auditoria;

  public AuditoriaSegurancaController(AuditoriaSegurancaService auditoria) {
    this.auditoria = auditoria;
  }

  @GetMapping
  @Operation(operationId = "consultarAuditoriaSeguranca", summary = "Consultar eventos de segurança",
      description = "Exige ADMINISTRADOR. Ordem fixa por ocorridoEm e id decrescentes."
          + " Página base zero, tamanho de 1 a 100. O filtro por tipo é opcional.")
  @ApiResponse(responseCode = "200", description = "Página de eventos", useReturnTypeSchema = true)
  @ApiResponse(responseCode = "400", description = "Paginação ou tipo inválido",
      content = @Content(schema = @Schema(implementation = ApiError.class)))
  public PaginaResponse<EventoSegurancaResponse> consultar(
      @Parameter(schema = @Schema(type = "integer", format = "int32", minimum = "0", defaultValue = "0"))
      @RequestParam(defaultValue = "0") int page,
      @Parameter(schema = @Schema(type = "integer", format = "int32", minimum = "1",
          maximum = "100", defaultValue = "20"))
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) TipoEventoSeguranca tipo) {
    return PaginaResponse.de(auditoria.consultar(tipo, page, size));
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ApiError> parametroInvalido() {
    return ResponseEntity.badRequest().body(new ApiError(
        java.time.LocalDateTime.now(), 400, "Bad Request", "Parâmetro de auditoria inválido",
        "/api/auditoria-seguranca", java.util.Map.of()));
  }
}
