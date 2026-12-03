package br.com.emilly.jogos;

import static org.junit.jupiter.api.Assertions.*;

import br.com.emilly.jogos.support.DocumentosTeste;
import br.com.emilly.jogos.support.SchemaTemporario;
import java.sql.*;
import java.util.*;
import javax.sql.DataSource;
import liquibase.*;
import liquibase.database.core.PostgresDatabase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class MigracaoContaAcessoTest {
  @Autowired DataSource source;
  @Autowired PasswordEncoder encoder;

  Liquibase lb(Connection c, String schema, String file) throws Exception {
    var db = new PostgresDatabase();
    db.setConnection(new JdbcConnection(c));
    db.setDefaultSchemaName(schema);
    db.setLiquibaseSchemaName(schema);
    return new Liquibase(file, new ClassLoaderResourceAccessor(), db);
  }

  long scalar(Statement s, String sql) throws Exception {
    try (var r = s.executeQuery(sql)) {
      assertTrue(r.next());
      return r.getLong(1);
    }
  }

  void falha(Statement s, String sql, String state, String constraint) {
    var e = assertThrows(org.postgresql.util.PSQLException.class, () -> s.execute(sql));
    assertEquals(state, e.getSQLState());
    assertEquals(constraint, e.getServerErrorMessage().getConstraint());
  }

  long pessoa(Connection c) throws Exception {
    try (var p =
        c.prepareStatement(
            "INSERT INTO pessoa(nome,email,cpf,data_cadastro,status)"
                + " VALUES('Fictícia',?,?,current_date,'ATIVO') RETURNING id")) {
      p.setString(1, UUID.randomUUID() + "@example.invalid");
      p.setString(2, DocumentosTeste.cpf());
      try (var r = p.executeQuery()) {
        r.next();
        return r.getLong(1);
      }
    }
  }

  void verificar(boolean incremental) throws Exception {
    String schema = "aula12_" + UUID.randomUUID().toString().replace("-", "");
    try (var c = source.getConnection();
        var s = c.createStatement()) {
      try (var temporario = new SchemaTemporario(source, c, schema)) {
        temporario.preparar();
        var liquibase = lb(c, schema, "db/changelog/db.changelog-master.yaml");
        if (incremental) {
          lb(c, schema, "db/changelog/db.changelog-ate-005.yaml")
              .update(new Contexts(), new LabelExpression());
          assertEquals(42, scalar(s, "SELECT count(*) FROM databasechangelog"));
          liquibase.update(7, new Contexts(), new LabelExpression());
          assertEquals(49, scalar(s, "SELECT count(*) FROM databasechangelog"));
          liquibase.update(2, new Contexts(), new LabelExpression());
          assertEquals(51, scalar(s, "SELECT count(*) FROM databasechangelog"));
        }
        long anterior = incremental ? pessoa(c) : 0;
        liquibase.update(new Contexts(), new LabelExpression());
        c.setAutoCommit(true);
        assertEquals(49, scalar(s, "SELECT count(*) FROM databasechangelog WHERE id ~ '^00[1-6]-'"));
        assertEquals(54, scalar(s, "SELECT count(*) FROM databasechangelog"));
        assertEquals(7, scalar(s, "SELECT count(*) FROM databasechangelog WHERE id LIKE '006-%'"));
        if (incremental) assertEquals(1, scalar(s, "SELECT count(*) FROM pessoa WHERE id=" + anterior));
        long p1 = pessoa(c), p2 = pessoa(c);
        String h = encoder.encode("Ficticia-" + UUID.randomUUID());
        s.execute(
            "INSERT INTO conta_acesso(pessoa_id,login,senha_hash,status) VALUES("
                + p1
                + ",' Operador ', '"
                + h
                + "','ATIVA')");
        long id = scalar(s, "SELECT id FROM conta_acesso WHERE pessoa_id=" + p1);
        falha(
            s,
            "INSERT INTO conta_acesso(pessoa_id,login,senha_hash,status) VALUES("
                + p2
                + ",'operador','"
                + h
                + "','ATIVA')",
            "23505",
            "uk_conta_acesso_login_lower");
        falha(
            s,
            "INSERT INTO conta_acesso(pessoa_id,login,senha_hash,status) VALUES("
                + p1
                + ",'outro','"
                + h
                + "','ATIVA')",
            "23505",
            "uk_conta_acesso_pessoa");
        falha(
            s,
            "INSERT INTO conta_acesso(pessoa_id,login,senha_hash,status)"
                + " VALUES(9223372036854775807,'orfao','"
                + h
                + "','ATIVA')",
            "23503",
            "fk_conta_acesso_pessoa");
        falha(
            s,
            "UPDATE conta_acesso SET status='INVALIDA' WHERE id=" + id,
            "23514",
            "ck_conta_acesso_status");
        falha(
            s,
            "UPDATE conta_acesso SET login='a b' WHERE id=" + id,
            "23514",
            "ck_conta_acesso_login");
        falha(
            s,
            "UPDATE conta_acesso SET senha_hash='nao-hash' WHERE id=" + id,
            "23514",
            "ck_conta_acesso_hash");
        s.execute("INSERT INTO conta_acesso_perfil VALUES(" + id + ",'OPERADOR')");
        falha(
            s,
            "INSERT INTO conta_acesso_perfil VALUES(" + id + ",'OPERADOR')",
            "23505",
            "pk_conta_acesso_perfil");
        falha(
            s,
            "INSERT INTO conta_acesso_perfil VALUES(" + id + ",'GERENTE')",
            "23514",
            "ck_conta_acesso_perfil");
        falha(
            s,
            "INSERT INTO conta_acesso_perfil VALUES(9223372036854775807,'OPERADOR')",
            "23503",
            "fk_conta_acesso_perfil");
        falha(s, "DELETE FROM pessoa WHERE id=" + p1, "23503", "fk_conta_acesso_pessoa");
        verificarSessao(s, schema, id);
        verificarAuditoria(s, schema, id);
        s.execute("DELETE FROM conta_acesso WHERE id=" + id);
        assertEquals(0, scalar(s, "SELECT count(*) FROM conta_acesso_perfil"));
        assertEquals(0, scalar(s, "SELECT count(*) FROM sessao_refresh_token"));
        assertEquals(1, scalar(s, "SELECT count(*) FROM evento_seguranca WHERE alvo_conta_id=" + id));
        liquibase.rollback(3, new Contexts(), new LabelExpression());
        assertEquals(51, scalar(s, "SELECT count(*) FROM databasechangelog"));
        assertEquals(0, scalar(s, "SELECT count(*) FROM information_schema.tables WHERE table_schema='"
            + schema + "' AND table_name IN ('protecao_autenticacao','evento_seguranca')"));
        liquibase.rollback(2, new Contexts(), new LabelExpression());
        assertEquals(49, scalar(s, "SELECT count(*) FROM databasechangelog"));
        liquibase.rollback(7, new Contexts(), new LabelExpression());
        assertEquals(42, scalar(s, "SELECT count(*) FROM databasechangelog"));
        assertEquals(incremental ? 3 : 2, scalar(s, "SELECT count(*) FROM pessoa"));
        assertEquals(
            0,
            scalar(
                s,
                "SELECT count(*) FROM information_schema.tables WHERE table_schema='"
                    + schema
                    + "' AND table_name IN ('conta_acesso','conta_acesso_perfil')"));
      }
    }
  }

  private void verificarAuditoria(Statement s, String schema, long id) throws Exception {
    assertEquals(2, scalar(s, "SELECT count(*) FROM pg_indexes WHERE schemaname='" + schema
        + "' AND indexname IN ('ix_evento_seguranca_cronologia','ix_evento_seguranca_tipo_cronologia')"));
    s.execute("INSERT INTO protecao_autenticacao(chave_login) VALUES(repeat('c',64))");
    assertEquals("23505", assertThrows(SQLException.class, () ->
        s.execute("INSERT INTO protecao_autenticacao(chave_login) VALUES(repeat('c',64))")).getSQLState());
    assertEquals("23514", assertThrows(SQLException.class, () ->
        s.execute("UPDATE protecao_autenticacao SET falhas_consecutivas=-1")).getSQLState());
    assertEquals("23514", assertThrows(SQLException.class, () ->
        s.execute("INSERT INTO protecao_autenticacao(chave_login) VALUES(repeat('G',64))")).getSQLState());
    assertEquals("23514", assertThrows(SQLException.class, () ->
        s.execute("INSERT INTO evento_seguranca(tipo,ocorrido_em) VALUES('DESCONHECIDO',now())")).getSQLState());
    s.execute("INSERT INTO evento_seguranca(tipo,ocorrido_em,alvo_conta_id) VALUES('CONTA_CRIADA',now()," + id + ")");
  }

  private void verificarSessao(Statement s, String schema, long id) throws Exception {
    assertEquals(2, scalar(s, "SELECT count(*) FROM pg_indexes WHERE schemaname='" + schema
        + "' AND indexname IN ('ix_sessao_refresh_token_familia','ix_sessao_refresh_token_conta')"));
    String inserir = """
        INSERT INTO sessao_refresh_token(conta_acesso_id, familia_id, token_hash, criada_em,
          ultima_atividade_em, expira_em)
        VALUES (%d, gen_random_uuid(), %s, now(), now(), %s)
        """;
    String valido = inserir.formatted(id, "repeat('a',64)", "now() + interval '8 hours'");
    s.execute(valido);
    falha(s, valido, "23505", "uk_sessao_refresh_token_hash");
    falha(s, inserir.formatted(Long.MAX_VALUE, "repeat('b',64)", "now() + interval '8 hours'"),
        "23503", "fk_sessao_refresh_token_conta");
    falha(s, inserir.formatted(id, "'curto'", "now() + interval '8 hours'"),
        "23514", "ck_sessao_refresh_token_hash");
    falha(s, inserir.formatted(id, "repeat('b',64)", "now()"),
        "23514", "ck_sessao_refresh_token_expiracao");
    falha(s, "UPDATE sessao_refresh_token SET revogada_em=now(), motivo_revogacao='INVALIDO'",
        "23514", "ck_sessao_refresh_token_motivo");
    falha(s, "UPDATE sessao_refresh_token SET revogada_em=now()",
        "23514", "ck_sessao_refresh_token_motivo");
  }

  @Test
  void criacaoLimpaRestricoesERollback() throws Exception {
    verificar(false);
  }

  @Test
  void aplicacaoIncrementalPreservaMigraçõesERollback() throws Exception {
    verificar(true);
  }
}
