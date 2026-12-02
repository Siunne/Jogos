const assert = require('node:assert/strict');
const fs = require('node:fs');
const {test} = require('node:test');
const {validate} = require('./aula09-schema-validator.cjs');
const colecao = require('../postman/Jogos-Aula16.postman_collection.json');

const doc = JSON.parse(fs.readFileSync('target/aula16-openapi.json'));
const {total, evidencias} = JSON.parse(fs.readFileSync('target/aula16-newman.json'));
const autenticacao = '/api/autenticacao/';

test('exemplos publicados satisfazem os respectivos schemas e o 401 aceita as duas origens', () => {
  for (const [rota, path] of Object.entries(doc.paths)) {
    for (const [metodo, operacao] of Object.entries(path)) {
      if (!operacao.operationId) continue;
      const validarMidias = (content, entrada) => {
        for (const midia of Object.values(content || {})) {
          for (const [nome, exemplo] of Object.entries(midia.examples || {})) {
            if (Object.hasOwn(exemplo, 'value'))
              validate(exemplo.value, midia.schema, metodo + ' ' + rota + ' ' + nome, entrada, doc);
          }
          if (Object.hasOwn(midia, 'example'))
            validate(midia.example, midia.schema, metodo + ' ' + rota, entrada, doc);
        }
      };
      validarMidias(operacao.requestBody?.content, true);
      for (const resposta of Object.values(operacao.responses)) validarMidias(resposta.content, false);
    }
  }
  for (const nome of ['login', 'refresh']) {
    const midia = doc.paths[autenticacao + nome].post.responses[401].content['application/json'];
    assert.deepEqual(midia.schema.anyOf.map(o => o.$ref),
      ['#/components/schemas/ApiError', '#/components/schemas/ErroAutenticacao']);
    assert.throws(() => validate(midia.examples.BearerInvalido.value,
      midia.schema.anyOf[0], nome, false, doc), /obrigatório ausente/);
    assert.throws(() => validate({status: 401}, midia.schema, nome, false, doc), /nenhuma alternativa/);
  }
});

test('contrato atual preserva o Bearer e oferece os três comandos de sessão', () => {
  const operacoes = Object.values(doc.paths).flatMap(p => Object.values(p).filter(o => o.operationId));
  assert.equal(operacoes.length, 47);
  assert.equal(Object.keys(doc.paths).length, 33);
  assert.equal(Object.keys(doc.components.schemas).length, 40);
  assert.equal(doc.tags.length, 10);
  for (const nome of ['login', 'refresh', 'logout']) {
    assert.deepEqual(doc.paths[autenticacao + nome].post.security, []);
  }
  const global = doc.paths[autenticacao + 'logout-todos'].post;
  assert.deepEqual(global.security, [{bearerAuth: []}]);
  assert(!global.requestBody);
  for (const nome of ['refresh', 'logout']) {
    assert.deepEqual(Object.keys(doc.paths[autenticacao + nome].post.responses).sort(),
      [nome === 'refresh' ? '200' : '204', '400', '401']);
  }
  assert(!doc.paths[autenticacao + 'logout'].post.responses[204].content);
  assert.deepEqual(Object.keys(doc.components.schemas.TokenResponse.properties).sort(),
    ['accessToken', 'expiresAt', 'expiresIn', 'refreshToken', 'refreshTokenExpiresAt', 'tokenType']);
});

test('laboratório real demonstra as rotações e o encerramento de famílias', () => {
  assert.equal(total.falhas, 0);
  assert.equal(total.falhasContrato, 0);
  assert.equal(total.operacoes, 47);
  const novas = evidencias.filter(e => e.nome.startsWith('16-'));
  assert.deepEqual(novas.map(e => e.status),
    [200, 201, 201, 200, 200, 403, 200, 200, 401, 401, 200, 204, 204, 401,
      200, 200, 200, 204, 401, 401, 200, 200, 200, 401, 200, 400, 401, 204]);
  for (const i of [6, 7]) {
    assert.equal(novas[i].familiaId, novas[3].familiaId);
    assert.equal(novas[i].limiteAbsoluto, novas[3].limiteAbsoluto);
  }
  assert.notEqual(novas[15].familiaId, novas[16].familiaId);
  assert.equal(novas[0].familiaId, novas[20].familiaId);
});

test('coleção e projeção do relatório limitam a persistência de credenciais', () => {
  assert(colecao.variable.filter(v => /token|password|senha/i.test(v.key)).every(v => !v.value));
  const fonte = JSON.stringify(colecao);
  assert.doesNotMatch(fonte, /pm\.collectionVariables\.set\(['"](?:authPassword|adminToken|operatorToken|adminPromovido)/);
  assert.doesNotMatch(fonte, /console\.(?:log|warn|error)/);
  const campos = ['nome', 'metodo', 'rota', 'status', 'familiaId', 'limiteAbsoluto'];
  for (const e of evidencias) assert(Object.keys(e).every(c => campos.includes(c)));
  assert.doesNotMatch(JSON.stringify(evidencias), /eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+|\b[a-f0-9]{64}\b/);
});

test('laboratório temporal preserva o absoluto nas rotações e registra ambos os motivos', () => {
  const tempo = JSON.parse(fs.readFileSync('target/aula16-tempo-newman.json'));
  assert.equal(tempo.total.falhas, 0);
  assert.equal(tempo.total.falhasContrato, 0);
  assert.deepEqual(tempo.evidencias.map(e => e.status), [200, 401, 200, 200, 200, 200, 401]);
  const [idle, , absoluto, ...resto] = tempo.evidencias;
  for (const e of resto.slice(0, 3)) {
    assert.equal(e.familiaId, absoluto.familiaId);
    assert.equal(e.limiteAbsoluto, absoluto.limiteAbsoluto);
  }
  const csv = fs.readFileSync('target/aula16-tempo-familias.csv', 'utf8').trim().split(/\r?\n/);
  const familias = new Map(csv.slice(1).map(linha => {
    const [id, quantidade, , , , motivo] = linha.split(',');
    return [id, {quantidade: Number(quantidade), motivo}];
  }));
  assert.deepEqual(familias.get(idle.familiaId), {quantidade: 1, motivo: 'INATIVIDADE'});
  assert.deepEqual(familias.get(absoluto.familiaId), {quantidade: 4, motivo: 'EXPIRACAO_ABSOLUTA'});
});
