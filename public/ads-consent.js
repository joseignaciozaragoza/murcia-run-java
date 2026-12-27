// Flujo de consentimiento UMP + inicialización de AdMob de MurciaRun.
// Sigue el orden que documenta el plugin y Google: requestConsentInfo → formulario si procede
// → solo con canRequestAds se inicializa AdMob. Cada paso queda registrado en el diagnóstico.
import { formatError } from './ads-diagnostics.js';

export function isPrivacyOptionsRequired(value) {
  // La API devuelve el nombre del enum de UMP: REQUIRED, NOT_REQUIRED o UNKNOWN.
  // "NOT_REQUIRED" contiene "required": no vale una búsqueda por subcadena.
  return String(value ?? '').trim().toUpperCase() === 'REQUIRED';
}

export function explainNoAds(info, formShown) {
  const status = String(info?.status ?? '').toUpperCase();
  if (status === 'REQUIRED' && info?.isConsentFormAvailable === false) {
    return 'UMP exige consentimiento (usuario en el EEE) pero no hay formulario disponible: falta publicar un mensaje de consentimiento (RGPD) en AdMob > Privacidad y mensajes y asociarlo a la app.';
  }
  if (status === 'REQUIRED' && formShown) {
    return 'Se mostró el formulario pero el usuario no concedió el consentimiento necesario.';
  }
  if (status === 'REQUIRED') return 'UMP exige consentimiento y todavía no se ha obtenido.';
  return `UMP no autoriza solicitudes de anuncios (estado ${status || 'sin datos'}).`;
}

export async function runConsentFlow(api, diag, options = {}) {
  const { AdMob, AdmobConsentStatus } = api;
  const request = {};
  if (options.debugGeography !== undefined) request.debugGeography = options.debugGeography;
  if (Array.isArray(options.testDeviceIdentifiers) && options.testDeviceIdentifiers.length) {
    request.testDeviceIdentifiers = options.testDeviceIdentifiers;
  }

  diag.patch('consentimiento', { solicitado: true, error: null, motivo: null });
  diag.add('ump', 'info', 'Solicitando información de consentimiento (requestConsentInfo).');
  let info;
  try {
    info = await AdMob.requestConsentInfo(request);
  } catch (error) {
    diag.patch('consentimiento', { error: formatError(error) });
    diag.add('ump', 'error', `requestConsentInfo ha fallado: ${formatError(error)}`);
    throw error;
  }
  diag.patch('consentimiento', {
    estado: String(info.status),
    formularioDisponible: info.isConsentFormAvailable,
    puedeSolicitarAnuncios: info.canRequestAds,
    opcionesPrivacidad: String(info.privacyOptionsRequirementStatus)
  });
  diag.add('ump', 'info', 'Consentimiento consultado.', {
    estado: info.status, formularioDisponible: info.isConsentFormAvailable, puedeSolicitarAnuncios: info.canRequestAds
  });

  let formShown = false;
  const pendiente = info.status !== AdmobConsentStatus.NOT_REQUIRED && info.status !== AdmobConsentStatus.OBTAINED;
  if (info.isConsentFormAvailable && pendiente) {
    diag.add('ump', 'info', 'Mostrando el formulario de consentimiento de Google.');
    try {
      const after = await AdMob.showConsentForm();
      formShown = true;
      info = { ...info, ...after };
      diag.patch('consentimiento', {
        estado: String(info.status),
        formularioMostrado: true,
        puedeSolicitarAnuncios: info.canRequestAds,
        opcionesPrivacidad: String(info.privacyOptionsRequirementStatus)
      });
      diag.add('ump', 'info', 'Formulario de consentimiento cerrado.', { estado: info.status, puedeSolicitarAnuncios: info.canRequestAds });
    } catch (error) {
      diag.patch('consentimiento', { error: formatError(error) });
      diag.add('ump', 'error', `showConsentForm ha fallado: ${formatError(error)}`);
    }
  } else if (pendiente) {
    diag.add('ump', 'warn', 'El consentimiento está pendiente pero Google no ofrece formulario.');
  }

  if (!info.canRequestAds) {
    const motivo = explainNoAds(info, formShown);
    diag.patch('consentimiento', { motivo });
    diag.add('ump', 'warn', `No se solicitarán anuncios. ${motivo}`);
    return { canRequestAds: false, info, formShown };
  }
  return { canRequestAds: true, info, formShown };
}

export async function initializeAds(api, diag) {
  diag.add('admob', 'info', 'Inicializando AdMob (initialize).');
  try {
    await api.AdMob.initialize();
  } catch (error) {
    diag.patch('admob', { error: formatError(error) });
    diag.add('admob', 'error', `AdMob.initialize ha fallado: ${formatError(error)}`);
    throw error;
  }
  diag.patch('admob', { inicializado: true, error: null });
  diag.add('admob', 'info', 'AdMob inicializado.');
}

// Reintenta con esperas crecientes; se detiene en cuanto el consentimiento responde, aunque sea "no".
export async function startAdsWithRetry(api, diag, options = {}) {
  const delays = options.delays ?? [0, 4000, 12000, 30000];
  const sleep = options.sleep ?? (ms => new Promise(resolve => setTimeout(resolve, ms)));
  let lastError = null;
  for (const wait of delays) {
    if (wait) await sleep(wait);
    diag.patch(null, { intentos: diag.state.intentos + 1 });
    try {
      const consent = await runConsentFlow(api, diag, options);
      if (!consent.canRequestAds) return { ready: false, consent };
      await initializeAds(api, diag);
      return { ready: true, consent };
    } catch (error) {
      lastError = error;
      diag.add('arranque', 'warn', `Intento ${diag.state.intentos} fallido; se reintentará si quedan intentos.`);
    }
  }
  return { ready: false, error: lastError };
}
