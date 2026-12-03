package br.com.emilly.jogos.application;

import br.com.emilly.jogos.dto.TokenResponse;
import br.com.emilly.jogos.domain.ContaAcesso;
import br.com.emilly.jogos.domain.ProtecaoAutenticacao;
import static br.com.emilly.jogos.domain.TipoEventoSeguranca.*;
import br.com.emilly.jogos.exception.CredenciaisInvalidasException;
import br.com.emilly.jogos.repository.ContaAcessoRepository;
import br.com.emilly.jogos.repository.PessoaRepository;
import org.springframework.security.authentication.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AutenticacaoService {
  private final AuthenticationManager manager;
  private final ContaAcessoRepository contas;
  private final PessoaRepository pessoas;
  private final SessaoAutenticacaoService sessoes;
  private final ProtecaoAutenticacaoService protecao;
  private final AuditoriaSegurancaService auditoria;

  public AutenticacaoService(AuthenticationManager manager, ContaAcessoRepository contas,
      PessoaRepository pessoas, SessaoAutenticacaoService sessoes,
      ProtecaoAutenticacaoService protecao, AuditoriaSegurancaService auditoria) {
    this.manager = manager;
    this.contas = contas;
    this.pessoas = pessoas;
    this.sessoes = sessoes;
    this.protecao = protecao;
    this.auditoria = auditoria;
  }

  @Transactional(noRollbackFor = CredenciaisInvalidasException.class)
  public TokenResponse autenticar(String login, String senha) {
    final String normalizado;
    try {
      normalizado = ContaAcesso.normalizarLogin(login);
    } catch (IllegalArgumentException invalid) {
      throw new CredenciaisInvalidasException();
    }
    String chave = ProtecaoAutenticacaoService.hash(normalizado);
    var contador = protecao.bloquear(chave);
    if (contador.estaBloqueada(protecao.agora())) {
      auditoria.registrar(LOGIN_RECUSADO_BLOQUEIO, null, null, chave);
      throw new CredenciaisInvalidasException();
    }
    var contaId = contas.buscarIdPorLogin(normalizado).flatMap(contas::bloquearId);
    contaId.ifPresent(pessoas::estabilizarPessoaDaConta);
    try {
      manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(normalizado, senha));
    } catch (BadCredentialsException | AccountStatusException invalid) {
      throw registrarFalha(contador, chave);
    }
    var conta = contaId.flatMap(contas::findById).filter(ContaAcesso::podeAutenticar)
        .orElseThrow(() -> registrarFalha(contador, chave));
    TokenResponse resposta = sessoes.iniciar(conta);
    contador.registrarSucesso();
    auditoria.registrar(LOGIN_SUCESSO, conta.getId(), conta.getId(), null);
    return resposta;
  }

  private CredenciaisInvalidasException registrarFalha(ProtecaoAutenticacao contador, String chave) {
    boolean ativado = protecao.registrarFalha(contador);
    auditoria.registrar(LOGIN_FALHA, null, null, chave);
    if (ativado) auditoria.registrar(BLOQUEIO_TEMPORARIO_ATIVADO, null, null, chave);
    return new CredenciaisInvalidasException();
  }
}
