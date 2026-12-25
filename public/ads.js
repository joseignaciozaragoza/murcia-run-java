// MurciaRun: consentimiento UMP, banner, anuncios nativos y diagnóstico (solo Android nativo).
import { ADS_CONFIG } from './ads-config.js';

// Unidades de demostración públicas de Google (nunca generan ingresos ni tráfico inválido).
const TEST_BANNER_ID = 'ca-app-pub-3940256099942544/9214589741';
const TEST_NATIVE_ID = 'ca-app-pub-3940256099942544/2247696110';
const BANNER_RETRY_DELAYS = [15000, 60000, 180000];
const SESSION_TEST = 'murciarun_ads_test';
const SESSION_EEA = 'murciarun_ads_eea_device';

const ERROR_HINTS = {
  0: 'Error interno del SDK.',
  1: 'Solicitud no válida: revisa el ID del bloque de anuncios.',
  2: 'Error de red.',
  3: 'Sin anuncios disponibles (no fill). La integración responde; revisa en AdMob la aprobación de la app y el estado del bloque.',
  8: 'Falta el App ID en el manifiesto.',
  9: 'La mediación no devolvió anuncios.'
};

const session = {
  get(key) { try { return sessionStorage.getItem(key) || ''; } catch { return ''; } },
  set(key, value) { try { value ? sessionStorage.setItem(key, value) : sessionStorage.removeItem(key); } catch { /* sin almacenamiento */ } }
};

export function createAds({ getView, rerenderCurrentView }) {
  const isAndroidNative = () => window.Capacitor?.isNativePlatform?.() === true && window.Capacitor?.getPlatform?.() === 'android';
  const testMode = () => ADS_CONFIG.testMode === true || session.get(SESSION_TEST) === '1';

  const diag = {
    'Android nativo detectado': 'No',
    'Plugin AdMob': 'Sin cargar',
    'Modo de anuncios': '—',
    'Estado del consentimiento (UMP)': 'Sin consultar',
    'Formulario de consentimiento disponible': '—',
    'Opciones de privacidad': '—',
    'Se puede solicitar publicidad': '—',
    'SDK de AdMob inicializado': 'No',
    'Banner': 'Sin solicitar',
    'Anuncio nativo': 'Sin solicitar'
  };
  const events = [];

  let api = null;
  let ready = false;
  let starting = null;
  let lastAttempt = 0;
  let listenersRegistered = false;
  let overlayOpen = false;

  let banner = 'none'; // none | requested | loaded
  let bannerHidden = false;
  let bannerHeight = 0;
  let bannerRetries = 0;
  let bannerTimer = 0;
  let bannerQueue = Promise.resolve();

  let feed = null;
  let feedQueue = Promise.resolve();
  let feedTimer = 0;

  const describe = error => {
    if (!error) return 'Error desconocido';
    const code = error.code ?? '';
    const message = error.message || error.errorMessage || String(error);
    const hint = ERROR_HINTS[Number(code)];
    return `${code === '' ? '' : `[código ${code}] `}${message}${code !== '' && hint ? ` — ${hint}` : ''}`;
  };

  function set(key, value) {
    diag[key] = value;
    renderPanel();
  }
  function log(message) {
    events.push(`${new Date().toLocaleTimeString('es-ES')}  ${message}`);
    if (events.length > 80) events.shift();
    console.info(`MurciaRun Ads: ${message}`);
    renderPanel();
  }

  // ---------- Consentimiento ----------
  function applyConsent(info) {
    if (!info) return;
    set('Estado del consentimiento (UMP)', info.status || 'UNKNOWN');
    if (typeof info.isConsentFormAvailable === 'boolean') set('Formulario de consentimiento disponible', info.isConsentFormAvailable ? 'Sí' : 'No');
    set('Opciones de privacidad', info.privacyOptionsRequirementStatus || 'UNKNOWN');
    set('Se puede solicitar publicidad', info.canRequestAds ? 'Sí' : 'No');
    const button = document.getElementById('privacyOptionsButton');
    if (button) button.hidden = info.privacyOptionsRequirementStatus !== 'REQUIRED';
  }

  async function gatherConsent() {
    const options = {};
    const device = session.get(SESSION_EEA);
    if (device) {
      options.debugGeography = 1; // EEA
      options.testDeviceIdentifiers = [device];
      log('Consentimiento en modo de prueba: ubicación EEE simulada.');
    }
    let info = null;
    try {
      info = await api.AdMob.requestConsentInfo(options);
      applyConsent(info);
      log(`UMP: estado ${info.status}, formulario disponible ${info.isConsentFormAvailable}, canRequestAds ${info.canRequestAds}.`);
      if (info.status === 'NOT_REQUIRED' && !info.isConsentFormAvailable) {
        log('AVISO: UMP no exige formulario. Si estás en el EEE, revisa que el mensaje RGPD esté PUBLICADO para este App ID en AdMob > Privacidad y mensajería.');
      }
    } catch (error) {
      set('Estado del consentimiento (UMP)', `Error: ${describe(error)}`);
      log(`ERROR de UMP al consultar el consentimiento: ${describe(error)}`);
    }
    // showConsentForm solo presenta el formulario si es obligatorio. Tras un fallo de red devuelve
    // además el canRequestAds que UMP conserva de la sesión anterior.
    if (!info || info.status === 'REQUIRED') {
      try {
        const result = await api.AdMob.showConsentForm();
        info = { ...info, ...result };
        applyConsent(info);
        log(`UMP: tras el formulario, estado ${info.status}, canRequestAds ${info.canRequestAds}.`);
      } catch (error) {
        log(`ERROR de UMP al presentar el formulario: ${describe(error)}`);
      }
    }
    return info;
  }

  // ---------- Banner ----------
  const shell = () => document.querySelector('.app-shell');
  function paintBannerSpace() {
    const visible = banner === 'loaded' && !bannerHidden && bannerHeight > 0;
    shell()?.classList.toggle('admob-banner-visible', visible);
    if (visible) shell()?.style.setProperty('--admob-banner-space', `${Math.ceil(bannerHeight) + 8}px`);
    else shell()?.style.removeProperty('--admob-banner-space');
  }
  function bannerMargin() {
    // Altura de la navegación inferior. El plugin ya suma por su cuenta el margen del sistema.
    const nav = document.querySelector('.bottom-nav');
    if (!nav || getComputedStyle(nav).display === 'none') return 0;
    const probe = document.createElement('div');
    probe.style.cssText = 'position:fixed;visibility:hidden;height:var(--safe-bottom)';
    document.body.append(probe);
    const safeBottom = probe.getBoundingClientRect().height;
    probe.remove();
    return Math.max(0, Math.round(nav.getBoundingClientRect().height - safeBottom));
  }
  const BANNER_VIEWS = new Set(['home', 'events', 'calendar', 'favorites', 'submit']);
  const FEED_VIEWS = new Set(['home', 'events', 'favorites']);
  const wantsBanner = () => ready && !overlayOpen && BANNER_VIEWS.has(getView());

  function syncBanner() {
    bannerQueue = bannerQueue.then(async () => {
      if (!ready) return;
      try {
        if (wantsBanner()) {
          if (banner === 'none') {
            banner = 'requested';
            bannerHidden = false;
            set('Banner', 'Solicitado; esperando respuesta');
            log('Banner solicitado.');
            await api.AdMob.showBanner({
              adId: testMode() ? TEST_BANNER_ID : ADS_CONFIG.bannerAdUnitId,
              adSize: api.BannerAdSize.ADAPTIVE_BANNER,
              position: api.BannerAdPosition.BOTTOM_CENTER,
              margin: bannerMargin(),
              isTesting: testMode()
            });
          } else if (bannerHidden) {
            await api.AdMob.resumeBanner();
            bannerHidden = false;
          }
        } else if (banner !== 'none' && !bannerHidden) {
          await api.AdMob.hideBanner();
          bannerHidden = true;
        }
      } catch (error) {
        log(`ERROR del banner: ${describe(error)}`);
        set('Banner', `Error: ${describe(error)}`);
        banner = 'none';
      }
      paintBannerSpace();
    });
    return bannerQueue;
  }

  async function registerBannerListeners() {
    if (listenersRegistered) return;
    const E = api.BannerAdPluginEvents;
    await api.AdMob.addListener(E.Loaded, () => {
      banner = 'loaded';
      bannerRetries = 0;
      set('Banner', 'Cargado (respuesta recibida)');
      log('Banner cargado.');
      // Si la carga terminó después de salir del calendario, se oculta.
      if (!wantsBanner()) bannerHidden = false;
      void syncBanner();
    });
    await api.AdMob.addListener(E.FailedToLoad, error => {
      banner = 'none';
      bannerHidden = false;
      set('Banner', `No cargado: ${describe(error)}`);
      log(`ERROR de Google en el banner: ${describe(error)}`);
      paintBannerSpace();
      clearTimeout(bannerTimer);
      if (bannerRetries < BANNER_RETRY_DELAYS.length) bannerTimer = setTimeout(syncBanner, BANNER_RETRY_DELAYS[bannerRetries++]);
    });
    await api.AdMob.addListener(E.SizeChanged, size => {
      if (size.height > 0) bannerHeight = size.height;
      paintBannerSpace();
    });
    if (E.AdImpression) await api.AdMob.addListener(E.AdImpression, () => log('Impresión de banner registrada.'));
    listenersRegistered = true;
  }

  // ---------- Anuncios nativos ----------
  // Todas las operaciones del feed van en serie: dos create() simultáneos con el mismo
  // feedId fallan en el plugin y dejaban el listado sin anuncios.
  function queueFeed(task) {
    feedQueue = feedQueue.then(task).catch(error => {
      set('Anuncio nativo', `Error: ${describe(error)}`);
      log(`ERROR del feed nativo: ${describe(error)}`);
    });
    return feedQueue;
  }
  async function dropFeed() {
    const previous = feed;
    feed = null;
    if (previous) await previous.destroy();
  }
  async function buildFeed() {
    await dropFeed();
    const view = getView();
    if (!ready || !FEED_VIEWS.has(view)) return;
    const container = view === 'home' ? '#homeUpcoming' : view === 'favorites' ? '#favoritesGrid' : '#eventsGrid';
    const slots = [...document.querySelectorAll(`${container} [data-native-ad-slot]`)];
    if (!slots.length) {
      set('Anuncio nativo', 'Sin huecos (se muestra uno cada 4 elementos cuando hay más resultados)');
      return;
    }
    const created = await api.NativeAdFeed.create({
      feedId: `murciarun-${view}`,
      adId: testMode() ? TEST_NATIVE_ID : ADS_CONFIG.nativeAdUnitId,
      isTesting: testMode(),
      template: api.NativeAdTemplate.Medium,
      visibleArea: () => {
        const top = document.querySelector('.app-header')?.getBoundingClientRect().bottom ?? 0;
        const nav = document.querySelector('.bottom-nav')?.getBoundingClientRect();
        const bottom = nav && nav.height ? nav.top : window.innerHeight;
        return { x: 0, y: top, width: window.innerWidth, height: Math.max(0, bottom - top) };
      },
      style: { backgroundColor: '#ffffff', cornerRadius: 16, headlineColor: '#26352d', callToActionBackgroundColor: '#c8f169' }
    });
    feed = created;
    const find = key => slots.find(slot => slot.dataset.nativeAdSlot === key);
    const E = api.NativeAdPluginEvents;
    await created.addListener(E.Loaded, () => {
      set('Anuncio nativo', 'Cargado (respuesta recibida)');
      log('Anuncio nativo cargado.');
    });
    await created.addListener(E.FailedToLoad, event => {
      const slot = find(event.slotKey);
      if (slot) slot.hidden = true;
      set('Anuncio nativo', `No cargado: ${describe(event)}`);
      log(`ERROR de Google en anuncio nativo: ${describe(event)}`);
    });
    await created.addListener(E.AdImpression, () => log('Impresión nativa registrada.'));
    set('Anuncio nativo', `Preparado en ${slots.length} hueco(s); se solicita al verse en pantalla`);
    log(`Feed nativo creado con ${slots.length} hueco(s).`);
    for (const slot of slots) created.attach(slot.dataset.nativeAdSlot, slot);
    if (overlayOpen) await created.pause();
  }
  function refreshFeed() {
    if (!ready) return;
    clearTimeout(feedTimer);
    // Agrupa los repintados seguidos (por ejemplo, al teclear en el buscador).
    feedTimer = setTimeout(() => queueFeed(buildFeed), 350);
  }

  // ---------- Arranque ----------
  async function run() {
    lastAttempt = Date.now();
    try {
      if (!api) {
        set('Plugin AdMob', 'Cargando…');
        api = await import('./admob.bundle.js');
      }
      if (window.Capacitor?.isPluginAvailable?.('AdMob') !== true) throw new Error('El plugin nativo AdMob no está registrado en este APK/AAB.');
      set('Plugin AdMob', 'Cargado');
      set('Modo de anuncios', testMode() ? 'PRUEBA (unidades de Google)' : 'Producción (unidades MurciaRun)');

      const consent = await gatherConsent();
      if (!consent?.canRequestAds) {
        log('No se solicitan anuncios: UMP no lo autoriza todavía. Se reintentará al recuperar la red o al volver a la app.');
        return;
      }
      await registerBannerListeners();
      let timer;
      await Promise.race([
        api.AdMob.initialize(),
        new Promise((_, reject) => { timer = setTimeout(() => reject(new Error('AdMob.initialize() no respondió en 20 s')), 20000); })
      ]).finally(() => clearTimeout(timer));
      ready = true;
      set('SDK de AdMob inicializado', 'Sí');
      log('SDK de AdMob inicializado.');
      if (FEED_VIEWS.has(getView())) rerenderCurrentView();
      await syncBanner();
    } catch (error) {
      if (!api) set('Plugin AdMob', `Error: ${describe(error)}`);
      else if (!ready) set('SDK de AdMob inicializado', `No: ${describe(error)}`);
      log(`ERROR al iniciar la publicidad: ${describe(error)}`);
    }
  }
  function start() {
    if (!isAndroidNative()) return Promise.resolve();
    set('Android nativo detectado', 'Sí');
    if (ready) return Promise.resolve();
    starting ||= run().finally(() => { starting = null; });
    return starting;
  }
  const retryLater = () => { if (!ready && Date.now() - lastAttempt > 30000) void start(); };

  // ---------- Panel de diagnóstico ----------
  let panel = null;
  const report = () => [
    'DIAGNÓSTICO DE PUBLICIDAD MURCIARUN',
    ...Object.entries(diag).map(([key, value]) => `${key}: ${value}`),
    `App ID: ${ADS_CONFIG.appId}`,
    `WebView: ${navigator.userAgent}`,
    '',
    ...events
  ].join('\n');

  function renderPanel() {
    if (!panel?.open) return;
    panel.querySelector('pre').textContent = report();
  }
  async function reloadApp() {
    // El banner nativo sobrevive a una recarga del WebView: se retira antes.
    try { if (banner !== 'none') await api?.AdMob.removeBanner(); } catch { /* ya retirado */ }
    try { await dropFeed(); } catch { /* ya retirado */ }
    location.reload();
  }
  function openPanel() {
    if (!panel) {
      panel = document.createElement('dialog');
      panel.id = 'adsDiagnostics';
      panel.setAttribute('aria-label', 'Diagnóstico de publicidad');
      panel.innerHTML = `<div class="dialog-content">
        <h2>Diagnóstico de publicidad</h2>
        <pre style="white-space:pre-wrap;overflow-wrap:anywhere;font-size:11px;max-height:45vh;overflow:auto;background:#f5f7f3;padding:10px;border-radius:10px"></pre>
        <div style="display:flex;flex-wrap:wrap;gap:8px">
          <button type="button" class="button-quiet" data-act="retry">Reintentar</button>
          <button type="button" class="button-quiet" data-act="copy">Copiar informe</button>
          <button type="button" class="button-quiet" data-act="test"></button>
          <button type="button" class="button-quiet" data-act="reset">Restablecer consentimiento</button>
          <button type="button" class="button-quiet" data-act="eea">Simular usuario del EEE</button>
          <button type="button" class="button-dark" data-act="close">Cerrar</button>
        </div></div>`;
      panel.addEventListener('click', async event => {
        const action = event.target.closest('[data-act]')?.dataset.act;
        if (!action) return;
        if (action === 'close') panel.close();
        if (action === 'retry') { bannerRetries = 0; await start(); if (getView() === 'events') refreshFeed(); }
        if (action === 'copy') {
          try { await navigator.clipboard.writeText(report()); log('Informe copiado.'); }
          catch { log('No se pudo copiar: selecciona el texto manualmente.'); }
        }
        if (action === 'test') { session.set(SESSION_TEST, session.get(SESSION_TEST) ? '' : '1'); await reloadApp(); }
        if (action === 'reset') {
          try { await api.AdMob.resetConsentInfo(); await reloadApp(); }
          catch (error) { log(`No se pudo restablecer: ${describe(error)}`); }
        }
        if (action === 'eea') {
          const current = session.get(SESSION_EEA);
          const id = window.prompt('ID de dispositivo de prueba de UMP (aparece en Logcat al buscar "addTestDeviceHashedId"). Déjalo vacío para desactivar.', current);
          if (id === null) return;
          session.set(SESSION_EEA, id.trim());
          try { await api.AdMob.resetConsentInfo(); await reloadApp(); }
          catch (error) { log(`No se pudo restablecer: ${describe(error)}`); }
        }
      });
      document.body.append(panel);
      observeDialog(panel);
    }
    panel.querySelector('[data-act="test"]').textContent = session.get(SESSION_TEST) ? 'Volver a anuncios reales' : 'Probar con anuncios de prueba';
    panel.showModal();
    renderPanel();
  }

  // ---------- Ventanas emergentes ----------
  // Las vistas nativas se dibujan por encima del WebView: se ocultan mientras hay un diálogo abierto.
  function syncOverlay() {
    const open = Boolean(document.querySelector('dialog[open]'));
    if (open === overlayOpen) return;
    overlayOpen = open;
    void syncBanner();
    void queueFeed(async () => { if (feed) { if (overlayOpen) await feed.pause(); else feed.resume(); } });
  }
  function observeDialog(dialog) {
    new MutationObserver(syncOverlay).observe(dialog, { attributes: true, attributeFilter: ['open'] });
  }

  if (isAndroidNative()) {
    document.querySelectorAll('dialog').forEach(observeDialog);
    window.addEventListener('online', retryLater);
    document.addEventListener('visibilitychange', () => { if (!document.hidden) retryLater(); });
    const diagnosticsButton = document.getElementById('adsDiagnosticsButton');
    if (diagnosticsButton) {
      diagnosticsButton.hidden = false;
      diagnosticsButton.addEventListener('click', openPanel);
    }
    document.getElementById('privacyOptionsButton')?.addEventListener('click', async () => {
      try {
        await api.AdMob.showPrivacyOptionsForm();
        applyConsent(await api.AdMob.requestConsentInfo());
      } catch (error) {
        log(`No se pudieron abrir las opciones de privacidad: ${describe(error)}`);
      }
    });
  }

  return {
    start,
    isReady: () => ready,
    onViewChange(view) {
      if (!ready) return;
      bannerRetries = 0;
      void syncBanner();
      if (FEED_VIEWS.has(view)) refreshFeed();
      else { clearTimeout(feedTimer); void queueFeed(dropFeed); }
    },
    onEventsRendered: refreshFeed
  };
}
