package br.com.emilly.jogos.repository;

import br.com.emilly.jogos.domain.EventoSeguranca;
import br.com.emilly.jogos.domain.TipoEventoSeguranca;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoSegurancaRepository extends JpaRepository<EventoSeguranca, Long> {
  Page<EventoSeguranca> findByTipo(TipoEventoSeguranca tipo, Pageable pagina);
}
