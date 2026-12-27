import test from 'node:test';
import assert from 'node:assert/strict';
import { JSDOM } from 'jsdom';
import { createAdsDiagnostics, describeError, formatError, openDiagnosticsPanel } from '../public/ads-diagnostics.js';

test('describeError y formatError extraen código y mensaje sin volcar objetos', () => {
  assert.deepEqual(describeError({ code: 3, message: 'No fill' }), { code: '3', message: 'No fill' });
  assert.equal(formatError({ code: 'UNAVAILABLE', message: 'x' }), 'código UNAVAILABLE: x');
  assert.equal(formatError(null), 'error sin detalle');
  assert.ok(describeError({ message: 'a'.repeat(1000) }).message.length <= 300);
});

test('el panel muestra el informe, se actualiza solo y se cierra', () => {
  const dom = new JSDOM('<body></body>', { url: 'https://localhost/' });
  const quiet = console.info; console.info = () => {};
  const diag = createAdsDiagnostics();
  diag.patch('consentimiento', { solicitado: true, estado: 'REQUIRED', formularioDisponible: false, puedeSolicitarAnuncios: false });
  const panel = openDiagnosticsPanel(dom.window.document, diag, { retry: () => {}, toggleTestMode: () => {}, simulateEea: () => {} });
  assert.equal(panel.getAttribute('role'), 'dialog');
  assert.match(panel.textContent, /estado: REQUIRED/);
  diag.add('banner', 'error', 'AdMob no ha podido cargar el banner: código 3: No fill');
  assert.match(panel.textContent, /No fill/);
  assert.ok([...panel.querySelectorAll('button')].some(b => b.textContent === 'Copiar informe'));
  assert.ok([...panel.querySelectorAll('button')].some(b => /Simular región EEE/.test(b.textContent)));
  [...panel.querySelectorAll('button')].find(b => b.textContent === 'Cerrar').click();
  assert.equal(dom.window.document.getElementById('adsDiagnosticPanel'), null);
  console.info = quiet;
});

test('el informe no contiene identificadores de dispositivo ni de unidades', () => {
  const quiet = console.info; console.info = () => {};
  const diag = createAdsDiagnostics();
  diag.add('ump', 'info', 'Consentimiento consultado.', { estado: 'REQUIRED' });
  const text = diag.report();
  console.info = quiet;
  assert.doesNotMatch(text, /ca-app-pub|testDevice|AIza/);
});
