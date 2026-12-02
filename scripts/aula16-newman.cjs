const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {validate} = require('./aula09-schema-validator.cjs');

const dir = process.env.PATH.split(path.delimiter)
  .find(entry => fs.existsSync(path.join(entry, 'newman.cmd')) || fs.existsSync(path.join(entry, 'newman')));
assert(dir, 'Execute via npm exec --offline --package=newman -- node scripts/aula16-newman.cjs');
const newman = require(path.resolve(dir, '..', 'newman'));
const base = new URL(process.env.AULA16_BASE_URL || 'http://127.0.0.1:18080');
assert(['127.0.0.1', 'localhost'].includes(base.hostname));
assert.equal(process.env.AULA16_BANCO_TESTE_CONFIRMADO, 'jogos_test');
const adminLogin = process.env.INITIAL_ADMIN_LOGIN;
const adminPassword = process.env.INITIAL_ADMIN_PASSWORD;
assert(adminLogin && adminPassword, 'Administrador de teste obrigatório');
const temporal = process.argv.includes('--tempo');
const collection = temporal ? 'postman/Jogos-Aula16-Tempo.postman_collection.json'
  : 'postman/Jogos-Aula16.postman_collection.json';
const relatorio = temporal ? 'target/aula16-tempo-newman.json' : 'target/aula16-newman.json';
const contrato = temporal ? 'target/aula16-tempo-openapi.json' : 'target/aula16-openapi.json';

main().catch(() => {
  process.stderr.write('Falha na infraestrutura da Aula 16\n');
  process.exitCode = 1;
});

async function main() {
  const response = await fetch(new URL('/v3/api-docs', base));
  assert(response.ok, 'OpenAPI indisponível');
  const doc = await response.json();
  fs.mkdirSync('target', {recursive: true});
  fs.writeFileSync(contrato, JSON.stringify(doc, null, 2) + '\n');
  const rotas = Object.keys(doc.paths).map(template => ({
    template, pattern: new RegExp('^' + template.replace(/\{[^}]+}/g, '[^/]+') + '$')
  }));
  const result = await new Promise((resolve, reject) => {
    newman.run({
      collection,
      timeoutScript: 30000,
      envVar: [
        {key: 'baseUrl', value: base.origin},
        {key: 'adminLogin', value: adminLogin},
        {key: 'adminPassword', value: adminPassword}
      ],
      reporters: []
    }, (error, summary) => error ? reject(error) : resolve(summary));
  });
  const evidencias = [];
  const problemas = [];
  for (const execucao of result.run.executions) {
    const nome = execucao.item.name;
    const metodo = execucao.request.method;
    const caminho = '/' + execucao.request.url.path.join('/');
    const template = rotas.find(r => r.pattern.test(caminho))?.template;
    const status = execucao.response?.code;
    const linha = {nome, metodo, rota: template, status};
    evidencias.push(linha);
    try {
      const contrato = doc.paths[template]?.[metodo.toLowerCase()]?.responses[status];
      assert(contrato, 'Resposta sem contrato');
      const texto = execucao.response.stream.toString('utf8');
      if (status === 204) assert.equal(texto, '');
      else {
        const tipo = execucao.response.headers.get('Content-Type').split(';')[0];
        const corpo = tipo === 'application/json' ? JSON.parse(texto) : texto;
        validate(corpo, contrato.content[tipo].schema, 'resposta', false, doc);
        if (nome.startsWith('16-') && status === 200 && template.startsWith('/api/autenticacao/')) {
          const payload = JSON.parse(Buffer.from(corpo.accessToken.split('.')[1], 'base64url'));
          assert(typeof payload.sid === 'string' && /^[a-f0-9-]{36}$/.test(payload.sid));
          linha.familiaId = payload.sid;
          linha.limiteAbsoluto = corpo.refreshTokenExpiresAt;
        }
      }
    } catch {
      problemas.push(nome);
    }
  }
  // Projeção explícita: somente nomes estáticos, métodos, rotas, status e metadados não secretos.
  // Erros do sandbox podem incluir valores de entrada e ficam apenas na memória do processo.
  const falhas = result.run.failures.map(f => f.source?.name || 'Infraestrutura');
  const total = {
    requisicoes: result.run.stats.requests.total,
    verificacoes: result.run.stats.assertions.total,
    falhas: falhas.length,
    falhasContrato: problemas.length,
    operacoes: new Set(evidencias.map(e => e.metodo + ' ' + e.rota)).size
  };
  fs.writeFileSync(relatorio, JSON.stringify({total, evidencias}, null, 2) + '\n');
  console.log(JSON.stringify(total));
  if (falhas.length || problemas.length) {
    console.error(JSON.stringify({itensComFalha: falhas, itensForaDoContrato: problemas}));
    process.exitCode = 1;
  }
}
