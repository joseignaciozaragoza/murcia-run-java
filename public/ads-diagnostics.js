// Diagnóstico de publicidad (AdMob + UMP) de MurciaRun.
// No registra datos personales: solo estados, códigos y mensajes de error del SDK.
const MAX_LOG = 250;

export function describeError(error) {
  if (error === null || error === undefined) return { code: '', message: '' };
  if (typeof error === 'string') return { code: '', message: error.slice(0, 300) };
  const code = error.code ?? error.errorCode ?? error.name ?? '';
  const message = error.message ?? error.errorMessage ?? error.localizedMessage ?? String(error);
  return { code: String(code).slice(0, 80), message: String(message).slice(0, 300) };
}

export function formatError(error) {
  const { code, message } = describeError(error);
  return [code && `código ${code}`, message].filter(Boolean).join(': ') || 'error sin detalle';
}

export function createAdsDiagnostics({ now = () => new Date() } = {}) {
  const state = {
    iniciado: now().toISOString(),
    plataforma: 'sin determinar',
    nativa: null,
    pluginAdMobDisponible: null,
    modoPrueba: false,
    bundle: 'pendiente',
    intentos: 0,
    consentimiento: {
      solicitado: false,
      estado: null,
      formularioDisponible: null,
      formularioMostrado: false,
      puedeSolicitarAnuncios: null,
      opcionesPrivacidad: null,
      motivo: null,
      error: null
    },
    admob: { inicializado: false, error: null },
    banner: { solicitado: false, cargado: false, alto: null, error: null },
    nativo: { feedCreado: false, solicitados: 0, cargados: 0, fallidos: 0, impresiones: 0, error: null }
  };
  const log = [];
  const listeners = new Set();

  function emit() { listeners.forEach(listener => { try { listener(); } catch { /* el diagnóstico nunca debe romper la app */ } }); }

  function add(paso, nivel, mensaje, datos) {
    const entrada = { hora: now().toISOString().slice(11, 23), paso, nivel, mensaje: String(mensaje) };
    if (datos !== undefined) entrada.datos = datos;
    log.push(entrada);
    if (log.length > MAX_LOG) log.shift();
    const consola = nivel === 'error' ? console.error : nivel === 'warn' ? console.warn : console.info;
    consola(`MurciaRun [${paso}] ${mensaje}`, datos ?? '');
    emit();
  }

  function patch(seccion, valores) {
    if (seccion === null) Object.assign(state, valores);
    else Object.assign(state[seccion], valores);
    emit();
  }

  function onChange(listener) { listeners.add(listener); return () => listeners.delete(listener); }

  function report() {
    const si = valor => valor === null || valor === undefined ? 'sin datos' : valor ? 'sí' : 'no';
    const c = state.consentimiento;
    const lines = [
      'INFORME DE PUBLICIDAD · MurciaRun',
      `Generado: ${now().toISOString()}`,
      '',
      `Plataforma: ${state.plataforma} · App nativa: ${si(state.nativa)} · Plugin AdMob disponible: ${si(state.pluginAdMobDisponible)}`,
      `Anuncios de prueba de Google: ${si(state.modoPrueba)} · Bundle de AdMob: ${state.bundle} · Intentos de arranque: ${state.intentos}`,
      '',
      `UMP · solicitado: ${si(c.solicitado)} · estado: ${c.estado ?? 'sin datos'} · formulario disponible: ${si(c.formularioDisponible)} · formulario mostrado: ${si(c.formularioMostrado)}`,
      `UMP · puede solicitar anuncios: ${si(c.puedeSolicitarAnuncios)} · opciones de privacidad: ${c.opcionesPrivacidad ?? 'sin datos'}`,
      `UMP · motivo: ${c.motivo ?? '-'} · error: ${c.error ?? '-'}`,
      `AdMob · inicializado: ${si(state.admob.inicializado)} · error: ${state.admob.error ?? '-'}`,
      `Banner · solicitado: ${si(state.banner.solicitado)} · cargado: ${si(state.banner.cargado)} · alto: ${state.banner.alto ?? '-'} · error: ${state.banner.error ?? '-'}`,
      `Nativo · feed creado: ${si(state.nativo.feedCreado)} · solicitados: ${state.nativo.solicitados} · cargados: ${state.nativo.cargados} · fallidos: ${state.nativo.fallidos} · impresiones: ${state.nativo.impresiones} · error: ${state.nativo.error ?? '-'}`,
      '',
      'REGISTRO'
    ];
    for (const e of log) lines.push(`${e.hora} [${e.paso}] ${e.nivel.toUpperCase()} ${e.mensaje}${e.datos !== undefined ? ' ' + JSON.stringify(e.datos) : ''}`);
    return lines.join('\n');
  }

  return { state, log, add, patch, onChange, report };
}

const PANEL_ID = 'adsDiagnosticPanel';

export function openDiagnosticsPanel(doc, diag, actions = {}) {
  closeDiagnosticsPanel(doc);
  const root = doc.createElement('section');
  root.id = PANEL_ID;
  root.setAttribute('role', 'dialog');
  root.setAttribute('aria-modal', 'true');
  root.setAttribute('aria-label', 'Diagnóstico de publicidad');
  root.style.cssText = 'position:fixed;inset:0;z-index:2147483000;background:#fff;color:#1c2b22;overflow:auto;padding:calc(16px + env(safe-area-inset-top,0px)) 16px calc(24px + env(safe-area-inset-bottom,0px));font:14px/1.45 system-ui,sans-serif';

  const title = doc.createElement('h2');
  title.textContent = 'Diagnóstico de publicidad';
  title.style.cssText = 'margin:0 0 4px;font-size:20px';
  const hint = doc.createElement('p');
  hint.textContent = 'Muestra el estado real de UMP y AdMob. No incluye datos personales.';
  hint.style.cssText = 'margin:0 0 12px;color:#55645a';

  const buttons = doc.createElement('div');
  buttons.style.cssText = 'display:flex;flex-wrap:wrap;gap:8px;margin:0 0 12px';
  const makeButton = (label, handler) => {
    const b = doc.createElement('button');
    b.type = 'button';
    b.textContent = label;
    b.style.cssText = 'padding:10px 14px;border-radius:12px;border:1px solid #1c2b22;background:#fff;color:#1c2b22;font:inherit';
    b.addEventListener('click', handler);
    buttons.appendChild(b);
    return b;
  };

  const status = doc.createElement('p');
  status.setAttribute('role', 'status');
  status.style.cssText = 'margin:0 0 8px;font-weight:600';
  const pre = doc.createElement('pre');
  pre.style.cssText = 'white-space:pre-wrap;word-break:break-word;margin:0;padding:12px;background:#f3f6f2;border-radius:12px;font:12px/1.5 ui-monospace,monospace';

  const render = () => { pre.textContent = diag.report(); };
  const unsubscribe = diag.onChange(render);
  render();

  makeButton('Copiar informe', async () => {
    try { await doc.defaultView.navigator.clipboard.writeText(diag.report()); status.textContent = 'Informe copiado.'; }
    catch { status.textContent = 'No se pudo copiar; selecciona el texto manualmente.'; }
  });
  if (actions.retry) makeButton('Reintentar anuncios', () => { status.textContent = 'Reintentando…'; void actions.retry(); });
  if (actions.toggleTestMode) {
    const testButton = makeButton('', () => { actions.toggleTestMode(); });
    testButton.textContent = diag.state.modoPrueba ? 'Desactivar anuncios de prueba (reinicia)' : 'Activar anuncios de prueba de Google (reinicia)';
  }
  let box = null;
  if (actions.simulateEea) {
    box = doc.createElement('div');
    box.style.cssText = 'display:flex;flex-wrap:wrap;gap:8px;align-items:center;margin:0 0 12px;padding:10px;border:1px dashed #8a9a8f;border-radius:12px';
    const label = doc.createElement('label');
    label.textContent = 'Forzar el formulario de consentimiento (solo dispositivos de prueba). ID de dispositivo de prueba que muestra el registro de Android (logcat):';
    label.style.cssText = 'flex:1 1 100%;font-size:12px;color:#55645a';
    const input = doc.createElement('input');
    input.type = 'text';
    input.autocomplete = 'off';
    input.placeholder = 'ID de dispositivo (opcional en emuladores)';
    input.style.cssText = 'flex:1 1 200px;padding:10px;border-radius:10px;border:1px solid #8a9a8f;font:inherit';
    const go = doc.createElement('button');
    go.type = 'button';
    go.textContent = 'Simular región EEE (reinicia)';
    go.style.cssText = 'padding:10px 14px;border-radius:12px;border:1px solid #1c2b22;background:#fff;color:#1c2b22;font:inherit';
    go.addEventListener('click', () => actions.simulateEea(input.value));
    box.append(label, input, go);
  }
  makeButton('Cerrar', () => { unsubscribe(); root.remove(); });

  root.append(title, hint, buttons);
  if (box) root.append(box);
  root.append(status, pre);
  doc.body.appendChild(root);
  return root;
}

export function closeDiagnosticsPanel(doc) {
  doc.getElementById(PANEL_ID)?.remove();
}
