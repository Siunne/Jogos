package br.com.emilly.jogos.application;

import static br.com.emilly.jogos.domain.MotivoRevogacaoRefreshToken.*;

import br.com.emilly.jogos.domain.ContaAcesso;
import br.com.emilly.jogos.domain.MotivoRevogacaoRefreshToken;
import br.com.emilly.jogos.domain.SessaoRefreshToken;
import br.com.emilly.jogos.dto.TokenResponse;
import br.com.emilly.jogos.exception.RefreshTokenInvalidoException;
import br.com.emilly.jogos.repository.ContaAcessoRepository;
import br.com.emilly.jogos.repository.PessoaRepository;
import br.com.emilly.jogos.repository.SessaoRefreshTokenRepository;
import br.com.emilly.jogos.security.RefreshTokenProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessaoAutenticacaoService {
  private final ContaAcessoRepository contas;
  private final PessoaRepository pessoas;
  private final SessaoRefreshTokenRepository sessoes;
  private final TokenService tokens;
  private final RefreshTokenProperties properties;
  private final Clock clock;

  public SessaoAutenticacaoService(ContaAcessoRepository contas, PessoaRepository pessoas,
      SessaoRefreshTokenRepository sessoes, TokenService tokens, RefreshTokenProperties properties,
      Clock clock) {
    this.contas = contas;
    this.pessoas = pessoas;
    this.sessoes = sessoes;
    this.tokens = tokens;
    this.properties = properties;
    this.clock = clock;
  }

  // Chamado pela transação de login com Conta e Pessoa já estabilizadas.
  TokenResponse iniciar(ContaAcesso conta) {
    Instant agora = agora();
    return emitirPar(conta, UUID.randomUUID(), agora, agora.plus(properties.absoluteExpiration()));
  }

  @Transactional(noRollbackFor = RefreshTokenInvalidoException.class)
  public TokenResponse renovar(String credencial) {
    if (!CredencialRefreshToken.valida(credencial)) throw new RefreshTokenInvalidoException();
    String hash = CredencialRefreshToken.hash(credencial);
    long contaId = sessoes.buscarContaPorHash(hash)
        .flatMap(contas::bloquearId)
        .orElseThrow(RefreshTokenInvalidoException::new);
    pessoas.estabilizarPessoaDaConta(contaId);
    var sessao = sessoes.bloquearPorHash(hash, contaId)
        .orElseThrow(RefreshTokenInvalidoException::new);
    Instant agora = sessao.limitarAoInicioDaGeracao(agora());

    if (sessao.utilizada()) rejeitarFamilia(contaId, sessao, agora, REUTILIZACAO);
    if (sessao.revogada()) throw new RefreshTokenInvalidoException();
    if (sessao.expirouAbsolutamente(agora)) rejeitarFamilia(contaId, sessao, agora, EXPIRACAO_ABSOLUTA);
    if (sessao.expirouPorInatividade(agora, properties.idleTimeout()))
      rejeitarFamilia(contaId, sessao, agora, INATIVIDADE);
    var conta = contas.findById(contaId).orElseThrow();
    if (!conta.podeAutenticar()) rejeitarFamilia(contaId, sessao, agora, CONTA_INATIVA);

    sessao.marcarUtilizada(agora);
    return emitirPar(conta, sessao.getFamiliaId(), agora, sessao.getExpiraEm());
  }

  @Transactional
  public void encerrar(String credencial) {
    if (!CredencialRefreshToken.valida(credencial)) return;
    String hash = CredencialRefreshToken.hash(credencial);
    sessoes.buscarContaPorHash(hash).flatMap(contas::bloquearId).ifPresent(contaId ->
        sessoes.bloquearPorHash(hash, contaId).ifPresent(sessao ->
            revogarFamilia(contaId, sessao.getFamiliaId(), agora(), LOGOUT)));
  }

  @Transactional
  public void encerrarTodas(Jwt jwt) {
    String sid = jwt.getClaimAsString("sid");
    Optional<Long> conta = sid == null
        ? contas.buscarIdPorLogin(jwt.getSubject())
        : sessoes.buscarContaDaFamilia(UUID.fromString(sid), jwt.getSubject());
    conta.flatMap(contas::bloquearId).ifPresent(contaId -> {
      Instant agora = agora();
      sessoes.buscarNaoRevogadasDaConta(contaId)
          .forEach(sessao -> sessao.revogar(agora, LOGOUT_GLOBAL));
    });
  }

  private void rejeitarFamilia(long contaId, SessaoRefreshToken sessao, Instant agora,
      MotivoRevogacaoRefreshToken motivo) {
    revogarFamilia(contaId, sessao.getFamiliaId(), agora, motivo);
    throw new RefreshTokenInvalidoException();
  }

  private void revogarFamilia(long contaId, UUID familiaId, Instant agora,
      MotivoRevogacaoRefreshToken motivo) {
    sessoes.buscarNaoRevogadasDaFamilia(contaId, familiaId)
        .forEach(sessao -> sessao.revogar(agora, motivo));
  }

  private TokenResponse emitirPar(ContaAcesso conta, UUID familiaId, Instant agora,
      Instant expiraEm) {
    String credencial = CredencialRefreshToken.gerar();
    sessoes.save(new SessaoRefreshToken(conta, familiaId, CredencialRefreshToken.hash(credencial),
        agora, expiraEm));
    return tokens.emitir(conta, familiaId, credencial, expiraEm);
  }

  private Instant agora() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }
}
