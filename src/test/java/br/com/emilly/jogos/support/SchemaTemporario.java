package br.com.emilly.jogos.support;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;

/** Controla somente o esquema criado por esta execução no catálogo de testes. */
public final class SchemaTemporario implements AutoCloseable {
  private final DataSource source;
  private final Connection conexao;
  private final String original;
  private final String nome;
  private boolean criado;

  public SchemaTemporario(DataSource source, Connection conexao, String nome) throws SQLException {
    if (!nome.matches("aula(?:10|12)_[0-9a-f]{32}") || !conexao.getAutoCommit()
        || !"jogos_test".equals(conexao.getCatalog())) {
      throw new IllegalArgumentException("Esquema temporário exige jogos_test e autocommit");
    }
    this.source = source;
    this.conexao = conexao;
    this.original = conexao.getSchema();
    this.nome = nome;
  }

  public void preparar() throws SQLException {
    try (var stmt = conexao.createStatement()) {
      stmt.execute("CREATE SCHEMA " + nome);
      criado = true;
    }
    conexao.setSchema(nome);
  }

  @Override
  public void close() throws SQLException {
    if (!criado) return;
    // A remoção usa outra conexão e ocorre inclusive se a restauração falhar.
    try (Remocao remover = this::remover) {
      try {
        if (!conexao.getAutoCommit()) {
          conexao.rollback();
          conexao.setAutoCommit(true);
        }
        conexao.setSchema(original);
      } catch (SQLException falha) {
        try {
          conexao.abort(Runnable::run);
        } catch (SQLException descarte) {
          falha.addSuppressed(descarte);
        }
        throw falha;
      }
    }
  }

  private void remover() throws SQLException {
    try (var limpeza = source.getConnection(); var stmt = limpeza.createStatement()) {
      if (!"jogos_test".equals(limpeza.getCatalog()) || !limpeza.getAutoCommit()) {
        throw new SQLException("Conexão de limpeza incompatível com o esquema de teste");
      }
      stmt.execute("DROP SCHEMA " + nome + " CASCADE");
      criado = false;
    }
  }

  @FunctionalInterface
  private interface Remocao extends AutoCloseable {
    @Override
    void close() throws SQLException;
  }
}
