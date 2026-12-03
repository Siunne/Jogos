package br.com.emilly.jogos.repository;

import br.com.emilly.jogos.domain.ProtecaoAutenticacao;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface ProtecaoAutenticacaoRepository extends JpaRepository<ProtecaoAutenticacao, Long> {
  @Modifying
  @Query(value = """
      INSERT INTO protecao_autenticacao (chave_login, falhas_consecutivas)
      VALUES (:chave, 0) ON CONFLICT (chave_login) DO NOTHING
      """, nativeQuery = true)
  void garantirContador(String chave);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from ProtecaoAutenticacao p where p.chaveLogin = :chave")
  Optional<ProtecaoAutenticacao> bloquearPorChave(String chave);
}
