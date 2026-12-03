package br.com.emilly.jogos.security;

import br.com.emilly.jogos.domain.ContaAcesso;
import br.com.emilly.jogos.exception.FalhaVerificacaoSenhaException;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Collection;
import java.util.List;
import br.com.emilly.jogos.domain.PerfilAcesso;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.context.annotation.*;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties({RefreshTokenProperties.class, ProtecaoAutenticacaoProperties.class})
public class SecurityConfig {
  @Bean
  org.springframework.security.authentication.AuthenticationManager authenticationManager(
      org.springframework.security.config.annotation.authentication.configuration
              .AuthenticationConfiguration
          configuration)
      throws Exception {
    return configuration.getAuthenticationManager();
  }

  @Bean
  JwtAuthenticationConverter jwtAuthenticationConverter() {
    var converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(jwt -> {
      if (!(jwt.getClaims().get("perfis") instanceof Collection<?> perfis)) return List.of();
      return perfis.stream()
          .filter(role -> PerfilAcesso.OPERADOR.name().equals(role)
              || PerfilAcesso.ADMINISTRADOR.name().equals(role))
          .distinct()
          .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
          .toList();
    });
    return converter;
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    var delegate = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    return new PasswordEncoder() {
      @Override
      public String encode(CharSequence raw) {
        br.com.emilly.jogos.domain.PoliticaSenha.validar(raw == null ? null : raw.toString());
        return delegate.encode(raw);
      }

      @Override
      public boolean matches(CharSequence raw, String encoded) {
        // A proteção de 72 bytes vale também na autenticação, evitando truncamento/erro do BCrypt.
        if (!br.com.emilly.jogos.domain.PoliticaSenha.valida(raw == null ? null : raw.toString()))
          return false;
          if (!ContaAcesso.hashSenhaValido(encoded)) throw new FalhaVerificacaoSenhaException();
        try {
          return delegate.matches(raw, encoded);
        } catch (IllegalArgumentException hashInvalido) {
            // O erro pode conter detalhes do valor persistido.
            throw new FalhaVerificacaoSenhaException();
        }
      }

      @Override
      public boolean upgradeEncoding(String encoded) {
        return delegate.upgradeEncoding(encoded);
      }
    };
  }

  @Bean
  public AuthenticationEntryPoint credenciaisInvalidas() {
    return (request, response, failure) -> {
      response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
      response.setHeader("WWW-Authenticate", "Bearer realm=\"Jogos\"");
      response.setContentType("application/json");
      response.setCharacterEncoding("UTF-8");
      // Resposta genérica, sem serializar falha, credencial, header ou path fornecido pelo cliente.
      response
          .getWriter()
          .write(
              "{\"status\":401,\"message\":\"Autenticação necessária ou credenciais inválidas\"}");
    };
  }

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http, AuthenticationEntryPoint credenciaisInvalidas,
      JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
    return http.csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .requestCache(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .authorizeHttpRequests(
            a ->
                a.requestMatchers(
                        HttpMethod.GET,
                        "/api/health",
                        "/v3/api-docs",
                        "/v3/api-docs.yaml",
                        "/v3/api-docs/**",
                        "/swagger-ui.html",
                        "/swagger-ui/**")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.POST,
                        "/api/autenticacao/login",
                        "/api/autenticacao/refresh",
                        "/api/autenticacao/logout")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/autenticacao/logout-todos")
                    .hasAnyRole("OPERADOR", "ADMINISTRADOR")
                    .requestMatchers(HttpMethod.GET, "/api/auditoria-seguranca").hasRole("ADMINISTRADOR")
                    .requestMatchers(HttpMethod.HEAD, "/api/auditoria-seguranca")
                    .hasRole("ADMINISTRADOR")
                    .requestMatchers(HttpMethod.POST, "/api/contas-acesso").hasRole("ADMINISTRADOR")
                    .requestMatchers(HttpMethod.PUT, "/api/contas-acesso/*/perfis",
                        "/api/contas-acesso/*/status", "/api/pessoas/*/status").hasRole("ADMINISTRADOR")
                    .requestMatchers(HttpMethod.DELETE, "/api/**").hasRole("ADMINISTRADOR")
                    .requestMatchers("/api/**").hasAnyRole("OPERADOR", "ADMINISTRADOR")
                    .anyRequest().denyAll())
        .exceptionHandling(e -> e.authenticationEntryPoint(credenciaisInvalidas)
            .accessDeniedHandler((request, response, failure) -> {
              response.setStatus(HttpServletResponse.SC_FORBIDDEN);
              response.setContentType("application/json");
              response.setCharacterEncoding("UTF-8");
              response.getWriter().write("{\"status\":403,\"message\":\"Acesso negado\"}");
            }))
        .httpBasic(AbstractHttpConfigurer::disable)
        .oauth2ResourceServer(
            o ->
                o.jwt(j -> j.jwtAuthenticationConverter(jwtAuthenticationConverter))
                    .authenticationEntryPoint(credenciaisInvalidas))
        .build();
  }
}
