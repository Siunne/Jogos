package br.com.emilly.jogos.exception;

public class FalhaVerificacaoSenhaException extends RuntimeException {
  public FalhaVerificacaoSenhaException() {
    super("Falha interna na verificação de senha");
  }
}
