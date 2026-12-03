package br.com.emilly.jogos.domain;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "protecao_autenticacao")
public class ProtecaoAutenticacao {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 64)
  private String chaveLogin;

  @Column(nullable = false)
  private int falhasConsecutivas;

  private Instant janelaIniciadaEm;
  private Instant bloqueadaAte;

  protected ProtecaoAutenticacao() {}

  public ProtecaoAutenticacao(String chaveLogin) {
    this.chaveLogin = validarHash(chaveLogin);
  }

  static String validarHash(String hash) {
    if (hash == null || !hash.matches("[0-9a-f]{64}")) {
      throw new IllegalArgumentException("Identificador de correlação inválido");
    }
    return hash;
  }

  public boolean estaBloqueada(Instant agora) {
    return bloqueadaAte != null && agora.isBefore(bloqueadaAte);
  }

  public boolean registrarFalha(Instant agora, int limite, Duration janela, Duration duracao) {
    Objects.requireNonNull(agora);
    if (limite < 1 || janela == null || janela.isNegative() || janela.isZero()
        || duracao == null || duracao.isNegative() || duracao.isZero()) {
      throw new IllegalArgumentException("Política de proteção inválida");
    }
    if (estaBloqueada(agora)) return false;
    boolean novoCiclo = bloqueadaAte != null || janelaIniciadaEm == null
        || !agora.isBefore(janelaIniciadaEm.plus(janela));
    Instant inicio = novoCiclo ? agora : janelaIniciadaEm;
    Instant instanteFalha = agora.isBefore(inicio) ? inicio : agora;
    int falhas = novoCiclo ? 1 : Math.addExact(falhasConsecutivas, 1);
    Instant fim = falhas >= limite ? instanteFalha.plus(duracao) : null;
    janelaIniciadaEm = inicio;
    falhasConsecutivas = falhas;
    bloqueadaAte = fim;
    return fim != null;
  }

  public void registrarSucesso() {
    falhasConsecutivas = 0;
    janelaIniciadaEm = null;
    bloqueadaAte = null;
  }

  public int getFalhasConsecutivas() { return falhasConsecutivas; }
  public Instant getJanelaIniciadaEm() { return janelaIniciadaEm; }
  public Instant getBloqueadaAte() { return bloqueadaAte; }
}
