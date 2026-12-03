package br.com.emilly.jogos.controller;

import br.com.emilly.jogos.application.AutenticacaoService;
import br.com.emilly.jogos.application.SessaoAutenticacaoService;
import br.com.emilly.jogos.dto.*;
import br.com.emilly.jogos.exception.ApiError;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import io.swagger.v3.oas.annotations.responses.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/autenticacao")
@Tag(
    name = "Autenticação",
    description = "Emissão de JWT e ciclo de vida da sessão renovável")
public class AutenticacaoController {
  private final AutenticacaoService service;
  private final SessaoAutenticacaoService sessoes;

  public AutenticacaoController(AutenticacaoService service, SessaoAutenticacaoService sessoes) {
    this.service = service;
    this.sessoes = sessoes;
  }

  @PostMapping("/login")
  @Operation(
      operationId = "autenticar",
      summary = "Autenticar e emitir o par de tokens",
      description =
          "Público. Cria uma família após validar senha BCrypt e disponibilidade da conta e Pessoa."
              + " O JWT HS256 vale 1800 segundos e inclui sid. Use HTTPS fora do laboratório."
              + " Tentativas de login estão sujeitas a uma política temporária por identificador."
              + " Evite enviar Bearer neste endpoint.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Token emitido", useReturnTypeSchema = true),
    @ApiResponse(
        responseCode = "400",
        description = "JSON inválido ou campos ausentes",
        content = @Content(schema = @Schema(implementation = ApiError.class))),
    @ApiResponse(
        responseCode = "401",
        description = "Login ou senha inválidos, conta bloqueada ou Pessoa inativa. Bearer rejeitado pelo filtro também retorna 401.",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
    return respostaComTokens(service.autenticar(request.login(), request.senha()));
  }

  @PostMapping("/refresh")
  @Operation(operationId = "renovarTokens", summary = "Renovar o par de tokens",
      description = "Público. Envie o refresh token no corpo e omita o Bearer."
          + " Cada geração pode ser usada uma vez. Replay revoga a família."
          + " Substitua ambos os tokens juntos. O limite absoluto permanece.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Par renovado", useReturnTypeSchema = true),
    @ApiResponse(responseCode = "400", description = "Representação JSON inválida",
        content = @Content(schema = @Schema(implementation = ApiError.class))),
    @ApiResponse(responseCode = "401",
        description = "Refresh token inválido ou expirado. Bearer rejeitado pelo filtro também retorna 401.",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  public ResponseEntity<TokenResponse> refresh(@RequestBody(required = false) RefreshTokenRequest request) {
    return respostaComTokens(sessoes.renovar(request == null ? null : request.valor()));
  }

  @PostMapping("/logout")
  @Operation(operationId = "encerrarSessao", summary = "Encerrar a família apresentada",
      description = "Público. Omita o Bearer. Retorna 204 também para credencial ausente,"
          + " malformada, desconhecida ou já revogada. O JWT emitido conserva sua validade.")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Solicitação idempotente concluída"),
    @ApiResponse(responseCode = "400", description = "Representação JSON inválida",
        content = @Content(schema = @Schema(implementation = ApiError.class))),
    @ApiResponse(responseCode = "401", description = "Bearer apresentado e rejeitado pelo filtro",
        content = @Content(schema = @Schema(ref = "#/components/schemas/ErroAutenticacao")))
  })
  public ResponseEntity<Void> logout(@RequestBody(required = false) RefreshTokenRequest request) {
    sessoes.encerrar(request == null ? null : request.valor());
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/logout-todos")
  @Operation(operationId = "encerrarTodasSessoes", summary = "Encerrar as sessões da própria conta",
      description = "OPERADOR e ADMINISTRADOR podem revogar as próprias famílias."
          + " O JWT emitido permanece válido até expirar.")
  @ApiResponse(responseCode = "204", description = "Sessões encerradas")
  public ResponseEntity<Void> logoutTodos(@AuthenticationPrincipal Jwt jwt) {
    sessoes.encerrarTodas(jwt);
    return ResponseEntity.noContent().build();
  }

  private ResponseEntity<TokenResponse> respostaComTokens(TokenResponse tokens) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens);
  }
}
