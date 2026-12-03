package br.com.emilly.jogos.application;

import br.com.emilly.jogos.domain.EventoSeguranca;
import br.com.emilly.jogos.domain.TipoEventoSeguranca;
import br.com.emilly.jogos.dto.EventoSegurancaResponse;
import br.com.emilly.jogos.exception.AuditoriaIndisponivelException;
import br.com.emilly.jogos.repository.EventoSegurancaRepository;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.springframework.data.domain.*;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AuditoriaSegurancaService {
  private final EventoSegurancaRepository eventos;
  private final Clock clock;

  public AuditoriaSegurancaService(EventoSegurancaRepository eventos, Clock clock) {
    this.eventos = eventos;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void registrar(TipoEventoSeguranca tipo, Long ator, Long alvo, String chave) {
    String origem = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes req
        ? req.getRequest().getRemoteAddr() : null;
    try {
      eventos.save(new EventoSeguranca(tipo, clock.instant().truncatedTo(ChronoUnit.MICROS),
          ator, alvo, chave, EventoSeguranca.origemValida(origem) ? origem : null));
    } catch (DataAccessException falha) {
      throw new AuditoriaIndisponivelException();
    }
  }

  @PreAuthorize("hasRole('ADMINISTRADOR')")
  @Transactional(readOnly = true)
  public Page<EventoSegurancaResponse> consultar(TipoEventoSeguranca tipo, int page, int size) {
    if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
      throw new IllegalArgumentException("Paginação inválida");
    }
    var pagina = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "ocorridoEm", "id"));
    var encontrados = tipo == null ? eventos.findAll(pagina) : eventos.findByTipo(tipo, pagina);
    return encontrados.map(EventoSegurancaResponse::de);
  }
}
