package br.com.emilly.jogos.domain;

import jakarta.persistence.*;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "evento_seguranca")
public class EventoSeguranca {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private TipoEventoSeguranca tipo;

  @Column(nullable = false)
  private Instant ocorridoEm;

  private Long atorContaId;
  private Long alvoContaId;

  @Column(length = 64)
  private String identificadorHash;

  @Column(length = 45)
  private String enderecoOrigem;

  protected EventoSeguranca() {}

  public EventoSeguranca(TipoEventoSeguranca tipo, Instant ocorridoEm, Long atorContaId,
      Long alvoContaId, String identificadorHash, String enderecoOrigem) {
    this.tipo = Objects.requireNonNull(tipo);
    this.ocorridoEm = Objects.requireNonNull(ocorridoEm);
    this.atorContaId = atorContaId;
    this.alvoContaId = alvoContaId;
    this.identificadorHash = identificadorHash == null ? null
        : ProtecaoAutenticacao.validarHash(identificadorHash);
    if (enderecoOrigem != null && !origemValida(enderecoOrigem)) {
      throw new IllegalArgumentException("Endereço de origem inválido");
    }
    this.enderecoOrigem = enderecoOrigem;
  }

  public static boolean origemValida(String valor) {
    if (valor == null || !valor.matches("[0-9a-fA-F:.]{1,45}")) return false;
    if (valor.indexOf(':') >= 0) {
      // A presença de ':' e a lista fechada de caracteres limitam a resolução a um literal.
      try {
        InetAddress.getByName(valor);
        return true;
      } catch (UnknownHostException invalido) {
        return false;
      }
    }
    return valor.matches("(?:25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])"
        + "(?:\\.(?:25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])){3}");
  }

  public Long getId() { return id; }
  public TipoEventoSeguranca getTipo() { return tipo; }
  public Instant getOcorridoEm() { return ocorridoEm; }
  public Long getAtorContaId() { return atorContaId; }
  public Long getAlvoContaId() { return alvoContaId; }
  public String getEnderecoOrigem() { return enderecoOrigem; }
}
