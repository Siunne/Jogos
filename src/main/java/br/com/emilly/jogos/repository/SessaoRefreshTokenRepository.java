package br.com.emilly.jogos.repository;

import br.com.emilly.jogos.domain.SessaoRefreshToken;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface SessaoRefreshTokenRepository extends JpaRepository<SessaoRefreshToken, Long> {
  @Query("select s.conta.id from SessaoRefreshToken s where s.tokenHash = :hash")
  Optional<Long> buscarContaPorHash(String hash);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from SessaoRefreshToken s where s.tokenHash = :hash and s.conta.id = :contaId")
  Optional<SessaoRefreshToken> bloquearPorHash(String hash, long contaId);

  @Query("""
      select s from SessaoRefreshToken s
      where s.conta.id = :contaId and s.familiaId = :familia and s.revogadaEm is null
      """)
  List<SessaoRefreshToken> buscarNaoRevogadasDaFamilia(long contaId, UUID familia);

  @Query("select s from SessaoRefreshToken s where s.conta.id = :contaId and s.revogadaEm is null")
  List<SessaoRefreshToken> buscarNaoRevogadasDaConta(long contaId);

  @Query("""
      select distinct s.conta.id from SessaoRefreshToken s
      where s.familiaId = :familia and s.conta.login = :login
      """)
  Optional<Long> buscarContaDaFamilia(UUID familia, String login);
}
