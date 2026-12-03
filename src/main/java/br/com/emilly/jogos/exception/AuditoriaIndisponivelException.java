package br.com.emilly.jogos.exception;

public class AuditoriaIndisponivelException extends RuntimeException {
  public AuditoriaIndisponivelException() {
    super("Auditoria de segurança indisponível");
  }
}
