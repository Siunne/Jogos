package br.com.emilly.jogos.domain;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(name = "sessao_refresh_token")
public class SessaoRefreshToken {
  private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "conta_acesso_id", nullable = false)
  private ContaAcesso conta;

  @Column(nullable = false)
  private UUID familiaId;

  @Column(nullable = false, length = 64)
  private String tokenHash;

  @Column(nullable = false)
  private Instant criadaEm;

  @Column(nullable = false)
  private Instant ultimaAtividadeEm;

  @Column(nullable = false)
  private Instant expiraEm;

  private Instant utilizadaEm;
  private Instant revogadaEm;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private MotivoRevogacaoRefreshToken motivoRevogacao;

  protected SessaoRefreshToken() {}

  public SessaoRefreshToken(ContaAcesso conta, UUID familiaId, String tokenHash,
      Instant agora, Instant expiraEm) {
    this.conta = Objects.requireNonNull(conta);
    this.familiaId = Objects.requireNonNull(familiaId);
    if (tokenHash == null || !HASH.matcher(tokenHash).matches())
      throw new IllegalArgumentException("Formato do hash de sessão inválido");
    this.tokenHash = tokenHash;
    this.criadaEm = Objects.requireNonNull(agora);
    this.ultimaAtividadeEm = agora;
    if (expiraEm == null || !expiraEm.isAfter(agora))
      throw new IllegalArgumentException("A sessão deve expirar após a criação");
    this.expiraEm = expiraEm;
  }

  public UUID getFamiliaId() {
    return familiaId;
  }

  public Instant getExpiraEm() {
    return expiraEm;
  }

  public boolean utilizada() {
    return utilizadaEm != null;
  }

  public boolean revogada() {
    return revogadaEm != null;
  }

  public boolean expirouPorInatividade(Instant agora, Duration limite) {
    return !agora.isBefore(ultimaAtividadeEm.plus(limite));
  }

  public boolean expirouAbsolutamente(Instant agora) {
    return !agora.isBefore(expiraEm);
  }

  public Instant limitarAoInicioDaGeracao(Instant agora) {
    return agora.isBefore(criadaEm) ? criadaEm : agora;
  }

  public void marcarUtilizada(Instant agora) {
    if (utilizada() || revogada() || agora.isBefore(criadaEm) || expirouAbsolutamente(agora))
      throw new IllegalStateException("Geração indisponível para rotação");
    utilizadaEm = agora;
  }

  public void revogar(Instant agora, MotivoRevogacaoRefreshToken motivo) {
    if (revogada()) return;
    Instant ultimaTransicao = utilizada() ? utilizadaEm : criadaEm;
    motivoRevogacao = Objects.requireNonNull(motivo);
    revogadaEm = agora.isBefore(ultimaTransicao) ? ultimaTransicao : agora;
  }
}
