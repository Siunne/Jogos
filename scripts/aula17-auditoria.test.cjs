const fs = require('node:fs');
const assert = require('node:assert/strict');
const test = require('node:test');
const {validate} = require('./aula09-schema-validator.cjs');
const colecao = require('../postman/Jogos-Aula17.postman_collection.json');
const contrato = require('../target/aula17-openapi.json');
const relatorio = require('../target/aula17-newman.json');
const auditoria = contrato.paths['/api/auditoria-seguranca'];

test('consulta exclusiva de administrador tem respostas e paginação documentadas', () => {
  assert.deepEqual(Object.keys(auditoria), ['get']);
  const get = auditoria.get;
  assert.match(get.description, /ADMINISTRADOR/);
  assert.deepEqual(get.security, [{bearerAuth: []}]);
  assert.deepEqual(Object.keys(get.responses).sort(), ['200', '400', '401', '403']);
  const parametros = Object.fromEntries(get.parameters.map(p => [p.name, p.schema]));
  assert.equal(parametros.page.default, 0);
  assert.equal(parametros.size.default, 20);
  assert.equal(parametros.size.maximum, 100);
  assert.equal(parametros.tipo.enum.length, 12);
});

test('exemplos de auditoria e formas anônimas seguem o schema', () => {
  for (const resposta of Object.values(auditoria.get.responses)) {
    const midia = resposta.content['application/json'];
    for (const {value} of Object.values(midia.examples)) {
      validate(value, midia.schema, 'exemplo', false, contrato);
    }
  }
  const schema = contrato.components.schemas.EventoSegurancaResponse;
  assert.deepEqual(Object.keys(schema.properties).sort(),
    ['alvoContaId', 'atorContaId', 'enderecoOrigem', 'id', 'ocorridoEm', 'tipo']);
  validate({id: 1, tipo: 'LOGIN_FALHA', ocorridoEm: '2026-10-29T18:00:00Z',
    atorContaId: null, alvoContaId: null, enderecoOrigem: null}, schema, 'evento anônimo', false, contrato);
});

test('relatório corresponde à coleção e expõe exclusivamente metadados', () => {
  assert.equal(relatorio.total.requisicoes, colecao.item.length);
  assert.equal(relatorio.total.falhas, 0);
  assert.equal(relatorio.total.falhasContrato, 0);
  assert.equal(relatorio.evidencias.length, colecao.item.length);
  for (const [i, linha] of relatorio.evidencias.entries()) {
    assert.deepEqual(Object.keys(linha).sort(), ['metodo', 'nome', 'rota', 'status']);
    assert.equal(linha.nome, colecao.item[i].name);
    assert(contrato.paths[linha.rota][linha.metodo.toLowerCase()].responses[linha.status]);
  }
  const texto = fs.readFileSync('target/aula17-newman.json', 'utf8');
  assert.doesNotMatch(texto, /identificadorHash|Authorization|accessToken|refreshToken|Ficticia-(Teste|Nova)/i);
});
