import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { installFakeNative } from './fake-bridge.mjs';

// Comprueba que CADA símbolo del bundle que usa index.html existe de verdad en el bundle.
test('index.html solo usa símbolos que existen en admob.bundle.js', async () => {
  installFakeNative({});
  const api = await import(`../public/admob.bundle.js?c=${Math.random()}`);
  const html = fs.readFileSync(new URL('../public/index.html', import.meta.url), 'utf8');
  const used = new Set([...html.matchAll(/admobApi\.([A-Za-z]+)(?:\.([A-Za-z_]+))?/g)].map(m => [m[1], m[2]]));
  assert.ok(used.size > 5);
  for (const [top, member] of used) {
    assert.ok(top in api, `admobApi.${top} no existe en el bundle`);
    if (top === 'AdMob') {
      // AdMob es un proxy de Capacitor: se valida contra los métodos nativos reales de Android.
      const java = fs.readFileSync(new URL('../node_modules/@capacitor-community/admob/android/src/main/java/com/getcapacitor/community/admob/AdMob.java', import.meta.url), 'utf8');
      assert.ok(member === 'addListener' || new RegExp(`public void ${member}\\(`).test(java), `AdMob.${member} no está implementado en Android`);
      continue;
    }
    if (member && typeof api[top] === 'object') assert.ok(member in api[top], `admobApi.${top}.${member} no existe`);
    if (member && typeof api[top] === 'function' && top !== 'NativeAdFeed') assert.ok(member in api[top], `admobApi.${top}.${member} no existe`);
  }
});

test('IDs oficiales de AdMob conservados y ningún ID de prueba en producción', () => {
  const html = fs.readFileSync(new URL('../public/index.html', import.meta.url), 'utf8');
  assert.match(html, /appId: 'ca-app-pub-8165768684421783~6395754357'/);
  assert.match(html, /bannerAdUnitId: 'ca-app-pub-8165768684421783\/6151269822'/);
  assert.match(html, /nativeAdUnitId: 'ca-app-pub-8165768684421783\/2452707129'/);
  assert.match(html, /useTestAds: false/);
  assert.match(html, /isTesting: adsTestMode\(\)/);
  assert.equal(fs.readFileSync(new URL('../public/app-ads.txt', import.meta.url), 'utf8').trim(), 'google.com, pub-8165768684421783, DIRECT, f08c47fec0942fa0');
  // El proyecto Android se genera en CI (cap add android): el ID de app lo escribe el workflow.
  const strings = new URL('../android/app/src/main/res/values/strings.xml', import.meta.url);
  const workflow = fs.readFileSync(new URL('../.github/workflows/android-build.yml', import.meta.url), 'utf8');
  const origin = fs.existsSync(strings) ? fs.readFileSync(strings, 'utf8') : workflow;
  assert.match(origin, /ca-app-pub-8165768684421783~6395754357/);
});
