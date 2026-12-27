import test from 'node:test';
import assert from 'node:assert/strict';
import { installFakeNative } from './fake-bridge.mjs';

const REQUIRED_FORM = { status: 'REQUIRED', isConsentFormAvailable: true, canRequestAds: false, privacyOptionsRequirementStatus: 'REQUIRED' };

async function load(handlers) {
  const native = installFakeNative(handlers);
  // Importación dinámica con parámetro para obtener una instancia nueva del bundle en cada prueba.
  const api = await import(`../public/admob.bundle.js?t=${Math.random()}`);
  const { createAdsDiagnostics } = await import('../public/ads-diagnostics.js');
  const consent = await import('../public/ads-consent.js');
  return { native, api, diag: createAdsDiagnostics(), consent };
}
const quiet = () => { const o = { info: console.info, warn: console.warn, error: console.error }; console.info = console.warn = console.error = () => {}; return () => Object.assign(console, o); };

test('el bundle real exporta todo lo que usa index.html', async () => {
  const { api } = await load({});
  for (const name of ['AdMob', 'AdmobConsentStatus', 'AdmobConsentDebugGeography', 'BannerAdSize', 'BannerAdPosition',
    'BannerAdPluginEvents', 'NativeAdFeed', 'NativeAdTemplate', 'NativeAdPluginEvents']) {
    assert.ok(api[name], `falta ${name}`);
  }
  assert.equal(api.AdmobConsentStatus.REQUIRED, 'REQUIRED');
  assert.equal(api.BannerAdSize.ADAPTIVE_BANNER, 'ADAPTIVE_BANNER');
  assert.equal(api.BannerAdPosition.BOTTOM_CENTER, 'BOTTOM_CENTER');
  assert.equal(api.BannerAdPluginEvents.FailedToLoad, 'bannerAdFailedToLoad');
  assert.ok(api.NativeAdTemplate.Medium !== undefined);
  assert.equal(api.NativeAdPluginEvents.FailedToLoad, 'nativeAdFailedToLoad');
});

test('UMP: usuario del EEE con formulario → se muestra, se consiente y se inicializa AdMob en orden', async () => {
  const order = [];
  const { api, diag, consent, native } = await load({
    requestConsentInfo: () => { order.push('requestConsentInfo'); return { ...REQUIRED_FORM }; },
    showConsentForm: () => { order.push('showConsentForm'); return { status: 'OBTAINED', canRequestAds: true, privacyOptionsRequirementStatus: 'REQUIRED' }; },
    initialize: () => { order.push('initialize'); return {}; }
  });
  const restore = quiet();
  const result = await consent.startAdsWithRetry(api, diag, { sleep: async () => {} });
  restore();
  assert.equal(result.ready, true);
  assert.deepEqual(order, ['requestConsentInfo', 'showConsentForm', 'initialize']);
  assert.equal(diag.state.consentimiento.formularioMostrado, true);
  assert.equal(diag.state.consentimiento.puedeSolicitarAnuncios, true);
  assert.equal(diag.state.admob.inicializado, true);
  assert.ok(native.calls.every(c => c.method !== 'showBanner'));
});

test('UMP: EEE sin mensaje publicado en AdMob → no hay anuncios y el motivo queda explicado', async () => {
  const { api, diag, consent, native } = await load({
    requestConsentInfo: () => ({ status: 'REQUIRED', isConsentFormAvailable: false, canRequestAds: false, privacyOptionsRequirementStatus: 'UNKNOWN' })
  });
  const restore = quiet();
  const result = await consent.startAdsWithRetry(api, diag, { sleep: async () => {} });
  restore();
  assert.equal(result.ready, false);
  assert.match(diag.state.consentimiento.motivo, /publicar un mensaje de consentimiento/);
  assert.equal(diag.state.consentimiento.formularioDisponible, false);
  assert.ok(!native.calls.some(c => c.method === 'initialize'), 'no debe inicializar AdMob sin canRequestAds');
  assert.ok(!native.calls.some(c => c.method === 'showConsentForm'));
});

test('UMP: fuera del EEE (no requerido) → inicializa sin formulario', async () => {
  const { api, diag, consent, native } = await load({
    requestConsentInfo: () => ({ status: 'NOT_REQUIRED', isConsentFormAvailable: false, canRequestAds: true, privacyOptionsRequirementStatus: 'NOT_REQUIRED' })
  });
  const restore = quiet();
  const result = await consent.startAdsWithRetry(api, diag, { sleep: async () => {} });
  restore();
  assert.equal(result.ready, true);
  assert.ok(!native.calls.some(c => c.method === 'showConsentForm'));
  assert.equal(consent.isPrivacyOptionsRequired(result.consent.info.privacyOptionsRequirementStatus), false);
});

test('opciones de privacidad: NOT_REQUIRED no cuenta como REQUIRED (fallo del código anterior)', async () => {
  const { consent } = await load({});
  assert.equal(String('NOT_REQUIRED').toLowerCase().includes('required'), true, 'comportamiento antiguo: subcadena');
  assert.equal(consent.isPrivacyOptionsRequired('NOT_REQUIRED'), false);
  assert.equal(consent.isPrivacyOptionsRequired('UNKNOWN'), false);
  assert.equal(consent.isPrivacyOptionsRequired('REQUIRED'), true);
});

test('arranque: reintenta si requestConsentInfo falla (p. ej. actividad aún nula) y acaba inicializando', async () => {
  let intentos = 0;
  const { api, diag, consent } = await load({
    requestConsentInfo: () => {
      intentos++;
      if (intentos < 3) throw new Error('Trying to request consent info but the Activity is null');
      return { status: 'NOT_REQUIRED', isConsentFormAvailable: false, canRequestAds: true, privacyOptionsRequirementStatus: 'NOT_REQUIRED' };
    }
  });
  const esperas = [];
  const restore = quiet();
  const result = await consent.startAdsWithRetry(api, diag, { sleep: async ms => { esperas.push(ms); } });
  restore();
  assert.equal(result.ready, true);
  assert.equal(intentos, 3);
  assert.deepEqual(esperas, [4000, 12000]);
  assert.equal(diag.state.intentos, 3);
});

test('arranque: si initialize falla el error exacto queda registrado', async () => {
  const { api, diag, consent } = await load({
    requestConsentInfo: () => ({ status: 'NOT_REQUIRED', isConsentFormAvailable: false, canRequestAds: true, privacyOptionsRequirementStatus: 'NOT_REQUIRED' }),
    initialize: () => { const e = new Error('AdMob initialized, but the banner parent view never appeared'); e.code = 'UNAVAILABLE'; throw e; }
  });
  const restore = quiet();
  const result = await consent.startAdsWithRetry(api, diag, { sleep: async () => {}, delays: [0] });
  restore();
  assert.equal(result.ready, false);
  assert.match(diag.state.admob.error, /banner parent view never appeared/);
});

test('el banner y el feed nativo usan los métodos y eventos reales del plugin', async () => {
  const { api, native } = await load({});
  await api.AdMob.addListener(api.BannerAdPluginEvents.FailedToLoad, () => {});
  native.emit('bannerAdFailedToLoad', { code: 3, message: 'No fill' });
  await api.AdMob.showBanner({ adId: 'ca-app-pub-8165768684421783/6151269822', adSize: api.BannerAdSize.ADAPTIVE_BANNER, position: api.BannerAdPosition.BOTTOM_CENTER, margin: 70, isTesting: false });
  const call = native.calls.find(c => c.method === 'showBanner');
  assert.equal(call.options.adId, 'ca-app-pub-8165768684421783/6151269822');
  assert.equal(call.options.isTesting, false);
  assert.equal(call.options.adSize, 'ADAPTIVE_BANNER');
});
