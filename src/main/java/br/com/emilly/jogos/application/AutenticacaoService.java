package br.com.emilly.jogos.application;

import br.com.emilly.jogos.dto.TokenResponse;
import br.com.emilly.jogos.domain.ContaAcesso;
import br.com.emilly.jogos.exception.CredenciaisInvalidasException;
import br.com.emilly.jogos.repository.ContaAcessoRepository;
import br.com.emilly.jogos.repository.PessoaRepository;
import org.springframework.security.authentication.*;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AutenticacaoService {
  private final AuthenticationManager manager;
  private final ContaAcessoRepository contas;
  private final PessoaRepository pessoas;
  private final SessaoAutenticacaoService sessoes;

  public AutenticacaoService(AuthenticationManager manager, ContaAcessoRepository contas,
      PessoaRepository pessoas, SessaoAutenticacaoService sessoes) {
    this.manager = manager;
    this.contas = contas;
    this.pessoas = pessoas;
    this.sessoes = sessoes;
  }

  @Transactional
  public TokenResponse autenticar(String login, String senha) {
    final String normalizado;
    try {
      normalizado = ContaAcesso.normalizarLogin(login);
    } catch (IllegalArgumentException invalid) {
      throw new CredenciaisInvalidasException();
    }
    var contaId = contas.buscarIdPorLogin(normalizado).flatMap(contas::bloquearId);
    contaId.ifPresent(pessoas::estabilizarPessoaDaConta);
    try {
      manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(normalizado, senha));
    } catch (AuthenticationException invalid) {
      throw new CredenciaisInvalidasException();
    }
    var conta = contaId.flatMap(contas::findById).filter(ContaAcesso::podeAutenticar)
        .orElseThrow(CredenciaisInvalidasException::new);
    return sessoes.iniciar(conta);
  }
}
