package br.com.emilly.jogos.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

  @ExceptionHandler(AuditoriaIndisponivelException.class)
  public ResponseEntity<ApiError> tratarAuditoriaIndisponivel(HttpServletRequest request,
      AuditoriaIndisponivelException ex) {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(criarErro(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), request.getRequestURI(), Map.of()));
  }

  @ExceptionHandler(RefreshTokenInvalidoException.class)
  public ResponseEntity<ApiError> tratarRefreshToken(HttpServletRequest request,
      RefreshTokenInvalidoException ex) {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(criarErro(HttpStatus.UNAUTHORIZED, ex.getMessage(), request.getRequestURI(), Map.of()));
  }

  @ExceptionHandler({CredenciaisInvalidasException.class, FalhaVerificacaoSenhaException.class})
  public ResponseEntity<ApiError> tratarCredenciais(HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(
            criarErro(
                HttpStatus.UNAUTHORIZED,
                "Login ou senha inválidos",
                request.getRequestURI(),
                Map.of()));
  }

  @ExceptionHandler({
    org.springframework.dao.PessimisticLockingFailureException.class,
    jakarta.persistence.PessimisticLockException.class,
    jakarta.persistence.LockTimeoutException.class
  })
  public ResponseEntity<ApiError> tratarConcorrencia(
      RuntimeException ex, HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(
            criarErro(
                HttpStatus.CONFLICT,
                "Conflito concorrente; operação não concluída",
                request.getRequestURI(),
                Map.of()));
  }

  @ExceptionHandler({
    RecursoEmUsoException.class,
    org.springframework.dao.DataIntegrityViolationException.class
  })
  public ResponseEntity<ApiError> tratarConflito(RuntimeException ex, HttpServletRequest request) {
    String mensagem =
        ex instanceof RecursoEmUsoException
            ? ex.getMessage()
            : "Operação em conflito com a integridade dos dados";
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(criarErro(HttpStatus.CONFLICT, mensagem, request.getRequestURI(), Map.of()));
  }

  @ExceptionHandler({
    IllegalArgumentException.class,
    IllegalStateException.class,
    org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class
  })
  public ResponseEntity<ApiError> tratarRegra(RuntimeException ex, HttpServletRequest request) {
    return ResponseEntity.badRequest()
        .body(
            criarErro(HttpStatus.BAD_REQUEST, ex.getMessage(), request.getRequestURI(), Map.of()));
  }

  @ExceptionHandler(RecursoNaoEncontradoException.class)
  public ResponseEntity<ApiError> tratarNaoEncontrado(
      RecursoNaoEncontradoException ex, HttpServletRequest request) {

    ApiError erro =
        criarErro(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI(), Map.of());

    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(erro);
  }

  @ExceptionHandler(RecursoDuplicadoException.class)
  public ResponseEntity<ApiError> tratarDuplicidade(
      RecursoDuplicadoException ex, HttpServletRequest request) {

    ApiError erro =
        criarErro(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI(), Map.of());

    return ResponseEntity.status(HttpStatus.CONFLICT).body(erro);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> tratarValidacao(
      MethodArgumentNotValidException ex, HttpServletRequest request) {

    Map<String, String> fields = new LinkedHashMap<>();

    ex.getBindingResult()
        .getFieldErrors()
        .forEach(erro -> fields.put(erro.getField(), erro.getDefaultMessage()));

    ApiError erro =
        criarErro(HttpStatus.BAD_REQUEST, "Dados inválidos", request.getRequestURI(), fields);

    return ResponseEntity.badRequest().body(erro);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiError> tratarJsonMalformado(
      HttpMessageNotReadableException ex, HttpServletRequest request) {

    ApiError erro =
        criarErro(
            HttpStatus.BAD_REQUEST,
            "JSON inválido ou malformado",
            request.getRequestURI(),
            Map.of());

    return ResponseEntity.badRequest().body(erro);
  }

  private ApiError criarErro(
      HttpStatus status, String message, String path, Map<String, String> fields) {

    return new ApiError(
        LocalDateTime.now(), status.value(), status.getReasonPhrase(), message, path, fields);
  }
}
