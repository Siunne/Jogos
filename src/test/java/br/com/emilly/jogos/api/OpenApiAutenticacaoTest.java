package br.com.emilly.jogos.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.*;
import io.swagger.v3.core.util.Yaml;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiAutenticacaoTest {
  @Autowired MockMvc mvc;

  JsonNode doc() throws Exception {
    return new ObjectMapper()
        .readTree(
            mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
  }

  @Test
  void padroesServidosProibemNulSemProibirUnicodeValido() throws Exception {
    var d = doc();
    for (var entry :
        Map.of(
                "ContaAcessoRequest",
                List.of("senha"),
                "AlteracaoSenhaRequest",
                List.of("senhaAtual", "novaSenha"))
            .entrySet()) {
      for (String campo : entry.getValue()) {
        var schema = d.at("/components/schemas/" + entry.getKey() + "/properties/" + campo);
        var pattern = java.util.regex.Pattern.compile(schema.path("pattern").asText());
        assertTrue(schema.path("description").asText().contains("U+0000"));
        for (String s :
            List.of("\0".repeat(12), "\0".repeat(13), "\0".repeat(20), "texto-validado\0fim"))
          assertFalse(pattern.matcher(s).find());
        for (String s :
            List.of(
                "á".repeat(12),
                "😀".repeat(12),
                "\u00a0".repeat(12),
                "Frase\u001b de teste válida")) assertTrue(pattern.matcher(s).find());
      }
    }
  }

  @Test
  void somenteOperacoesPublicasNaoExigemBearer() throws Exception {
    var d = doc();
    assertEquals("http", d.at("/components/securitySchemes/bearerAuth/type").asText());
    assertEquals("bearer", d.at("/components/securitySchemes/bearerAuth/scheme").asText());
    int[] total = {0};
    d.path("paths")
        .fields()
        .forEachRemaining(
            p ->
                p.getValue()
                    .fields()
                    .forEachRemaining(
                        o -> {
                          if (!o.getValue().has("operationId")) return;
                          total[0]++;
                          boolean publica =
                              o.getKey().equals("get") && p.getKey().equals("/api/health")
                                  || o.getKey().equals("post")
                                      && Set.of("/api/autenticacao/login", "/api/autenticacao/refresh",
                                          "/api/autenticacao/logout").contains(p.getKey());
                          if (publica) assertTrue(o.getValue().path("security").isEmpty());
                          else {
                            assertTrue(o.getValue().path("security").get(0).has("bearerAuth"));
                            assertEquals(
                                "#/components/schemas/ErroAutenticacao",
                                o.getValue()
                                    .at("/responses/401/content/application~1json/schema/$ref")
                                    .asText());
                          }
                        }));
    assertEquals(48, total[0]);
  }

  @Test
  void contratosNaoAdmitemPerfilStatusOuHashNaEntrada() throws Exception {
    var d = doc();
    var p = d.at("/components/schemas/ContaAcessoRequest/properties");
    assertEquals(3, p.size());
    for (String k : List.of("pessoaId", "login", "senha")) assertTrue(p.has(k));
    assertTrue(p.path("senha").path("writeOnly").asBoolean());
    assertEquals("password", p.path("senha").path("format").asText());
    var r = d.at("/components/schemas/ContaAcessoResponse/properties");
    for (String k : List.of("senha", "senhaHash", "senha_hash")) assertFalse(r.has(k));
    assertTrue(
        d.at("/paths/~1api~1contas-acesso~1me~1senha/put/responses/204/content").isMissingNode());
  }

  @Test
  void jsonYamlServidosEEntregaSaoEquivalentes() throws Exception {
    var d = doc();
    var y =
        Yaml.mapper()
            .readTree(
                mvc.perform(get("/v3/api-docs.yaml"))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsByteArray());
    var e = Yaml.mapper().readTree(Files.readAllBytes(Path.of("docs/aula-17-openapi.yaml")));
    for (String k : List.of("info", "paths", "components", "tags", "security")) {
      assertEquals(d.path(k), y.path(k));
      assertEquals(d.path(k), e.path(k));
    }
    assertEquals(34, d.path("paths").size());
    assertEquals(42, d.at("/components/schemas").size());
    assertEquals(11, d.path("tags").size());
  }

  @ParameterizedTest
  @ValueSource(strings = {"login", "refresh"})
  void documentaOsDoisCorposReaisDe401ESeusExemplos(String operacao) throws Exception {
    var documento = doc();
    String rota = "/api/autenticacao/" + operacao;
    var midia = documento.path("paths").path(rota).at("/post/responses/401/content/application~1json");
    var alternativas = midia.at("/schema/anyOf");
    assertEquals(2, alternativas.size());
    assertEquals("#/components/schemas/ApiError", alternativas.get(0).path("$ref").asText());
    assertEquals("#/components/schemas/ErroAutenticacao", alternativas.get(1).path("$ref").asText());
    var mvcSchema = documento.at(alternativas.get(0).path("$ref").asText().substring(1));
    var filtroSchema = documento.at(alternativas.get(1).path("$ref").asText().substring(1));
    String entrada = operacao.equals("login")
        ? """
          {"login":"contrato.inexistente","senha":"Senha ficticia de teste"}
          """
        : """
          {"refreshToken":"credencial-invalida"}
          """;
    var mapper = new ObjectMapper();
    var mvcBody = mapper.readTree(mvc.perform(post(rota).contentType("application/json").content(entrada))
        .andExpect(status().isUnauthorized()).andExpect(header().doesNotExist("WWW-Authenticate"))
        .andReturn().getResponse().getContentAsByteArray());
    var filtroBody = mapper.readTree(mvc.perform(post(rota).contentType("application/json").content(entrada)
        .header("Authorization", "Bearer credencial-invalida"))
        .andExpect(status().isUnauthorized()).andExpect(header().exists("WWW-Authenticate"))
        .andReturn().getResponse().getContentAsByteArray());

    assertEquals(6, mvcBody.size());
    assertEquals(2, filtroBody.size());
    assertTrue(correspondeAoErro(mvcBody, mvcSchema));
    assertTrue(correspondeAoErro(filtroBody, filtroSchema));
    assertFalse(correspondeAoErro(filtroBody, mvcSchema), "O contrato antigo rejeita o corpo do filtro");
    assertTrue(correspondeAoErro(midia.at("/examples/Erro401/value"), mvcSchema));
    assertTrue(correspondeAoErro(midia.at("/examples/BearerInvalido/value"), filtroSchema));
  }

  private boolean correspondeAoErro(JsonNode corpo, JsonNode schema) {
    if (!corpo.isObject() || !schema.path("required").isArray()) return false;
    for (var campo : schema.path("required")) {
      String nome = campo.asText();
      var valor = corpo.path(nome);
      boolean compativel = switch (schema.path("properties").path(nome).path("type").asText()) {
        case "string" -> valor.isTextual();
        case "integer" -> valor.isIntegralNumber();
        case "object" -> valor.isObject() && valor.valueStream().allMatch(JsonNode::isTextual);
        default -> false;
      };
      if (!compativel) return false;
    }
    return corpo.path("status").asInt() == 401;
  }
}
