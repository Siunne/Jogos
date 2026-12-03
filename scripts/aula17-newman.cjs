const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {validate} = require('./aula09-schema-validator.cjs');

async function executar() {
  const base = new URL(process.env.AULA17_BASE_URL);
  assert.equal(base.protocol, 'http:');
  assert.equal(base.hostname, '127.0.0.1');
  assert.equal(process.env.AULA17_BANCO_TESTE_CONFIRMADO, 'jogos_test');
  const adminLogin = process.env.INITIAL_ADMIN_LOGIN;
  const adminPassword = process.env.INITIAL_ADMIN_PASSWORD;
  assert(adminLogin && adminPassword);

  const bin = process.env.PATH.split(path.delimiter).find(dir =>
    ['newman.cmd', 'newman'].some(nome => fs.existsSync(path.join(dir, nome))));
  assert(bin);
  const newman = require(path.resolve(bin, '..', 'newman'));
  const collection = require('../postman/Jogos-Aula17.postman_collection.json');

  const respostaOpenApi = await fetch(new URL('/v3/api-docs', base));
  assert(respostaOpenApi.ok);
  const doc = await respostaOpenApi.json();
  const rotas = Object.keys(doc.paths).map(rota => ({
    rota, regex: new RegExp('^' + rota.replace(/\{[^}]+}/g, '[^/]+') + '$')
  }));
  const sumario = await new Promise((resolve, reject) => {
    newman.run({collection, reporters: [], timeoutRequest: 15000, timeoutScript: 10000,
      envVar: [
        {key: 'baseUrl', value: base.origin},
        {key: 'adminLogin', value: adminLogin},
        {key: 'adminPassword', value: adminPassword}
      ]}, (erro, resultado) => erro ? reject(erro) : resolve(resultado));
  });
  const problemas = [];
  const evidencias = sumario.run.executions.map(execucao => {
    const nome = execucao.item.name;
    const metodo = execucao.request.method;
    const caminho = '/' + execucao.request.url.path.join('/');
    const rota = rotas.find(item => item.regex.test(caminho))?.rota;
    const status = execucao.response?.code;
    try {
      const contrato = doc.paths[rota]?.[metodo.toLowerCase()]?.responses[status];
      assert(contrato);
      const texto = execucao.response.stream.toString('utf8');
      if (status === 204) assert.equal(texto, '');
      else {
        const midia = execucao.response.headers.get('Content-Type').split(';')[0];
        validate(JSON.parse(texto), contrato.content[midia].schema, 'resposta', false, doc);
      }
    } catch {
      problemas.push(nome);
    }
    return {nome, metodo, rota, status};
  });
  const falhas = sumario.run.failures.map(falha => falha.source?.name || 'Infraestrutura');
  const total = {
    requisicoes: sumario.run.stats.requests.total,
    verificacoes: sumario.run.stats.assertions.total,
    falhas: falhas.length,
    falhasContrato: problemas.length,
    operacoes: new Set(evidencias.map(item => item.metodo + ' ' + item.rota)).size
  };
  fs.mkdirSync('target', {recursive: true});
  fs.writeFileSync('target/aula17-newman.json', JSON.stringify({total, evidencias, falhas, problemas}, null, 2) + '\n');
  console.log(JSON.stringify(total));
  if (falhas.length || problemas.length) process.exitCode = 1;
}

executar().catch(() => {
  console.error('Falha de infraestrutura ou configuração no laboratório da Aula 17.');
  process.exitCode = 1;
});
