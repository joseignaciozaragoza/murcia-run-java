'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');

// --safe-* envuelve las variables de Capacitor con env() como alternativa; se expande para comprobarlo.
const html = fs.readFileSync('public/index.html', 'utf8')
  .replace(/(?<!--safe-(?:top|right|bottom|left): )var\(--safe-(top|right|bottom|left)\)/g, 'env(safe-area-inset-$1, 0px)');
const styles = (html.match(/<style>([\s\S]*?)<\/style>/i) || [])[1] || '';

function rulesFor(selector) {
  const escaped = selector.replace(/\./g, '\\.');
  return [...styles.matchAll(new RegExp(escaped + '\\s*\\{([^}]*)\\}', 'g'))].map(match => match[1]);
}

assert.match(html, /name="viewport"[^>]*viewport-fit=cover/, 'La página debe permitir el cálculo de áreas seguras');
assert.match(html, /\.app-header\s*\{[^}]*padding-top:\s*env\(safe-area-inset-top/, 'La cabecera debe respetar el área segura superior del teléfono');

const headerRules = rulesFor('.app-header');
assert(headerRules.some(rule => /padding-top:\s*env\(safe-area-inset-top/.test(rule)
  && /padding-left:\s*env\(safe-area-inset-left/.test(rule)
  && /padding-right:\s*env\(safe-area-inset-right/.test(rule)),
'La cabecera debe respetar las zonas seguras superior y laterales');
const mainRules = rulesFor('main');
assert(mainRules.some(rule => /padding-left:\s*env\(safe-area-inset-left/.test(rule)
  && /padding-right:\s*env\(safe-area-inset-right/.test(rule)),
'El contenido principal debe respetar las zonas seguras laterales');
const bottomNavRules = rulesFor('.bottom-nav');
assert(bottomNavRules.some(rule => /safe-area-inset-bottom/.test(rule)
  && /safe-area-inset-left/.test(rule) && /safe-area-inset-right/.test(rule)),
'La navegación inferior debe respetar las zonas seguras inferior y laterales');
assert(rulesFor('.app-shell').some(rule => /min-height:\s*100dvh/.test(rule)),
'La aplicación debe usar la altura dinámica de pantalla en móviles modernos');

const manifest = JSON.parse(fs.readFileSync('public/manifest.webmanifest', 'utf8'));
assert.equal(manifest.display, 'standalone', 'La PWA debe abrirse en modo independiente');
assert.equal(manifest.theme_color, '#102d2b', 'El manifiesto debe definir el color de la barra del sistema');
assert.match(html, /name="theme-color"\s+content="#102d2b"/, 'El documento y el manifiesto deben compartir el color de sistema');
assert.match(html, /name="theme-color"\s+content="#[0-9a-fA-F]{6}"/, 'Debe declarar un color de sistema para la barra superior');
assert.match(html, /\.bottom-nav\s*\{[^}]*env\(safe-area-inset-bottom/, 'La navegación inferior debe respetar el área segura inferior');
assert.match(html, /\.app-shell\s*\{[^}]*padding-bottom:\s*calc\([^}]*safe-area-inset-bottom/, 'El contenido debe dejar espacio para la navegación del sistema');

function extractFunction(name) {
  const start = html.indexOf('function ' + name + '(');
  if (start < 0) throw new Error('No se encuentra la función ' + name);
  const open = html.indexOf('{', start);
  let depth = 0;
  for (let i = open; i < html.length; i++) {
    if (html[i] === '{') depth++;
    else if (html[i] === '}') {
      depth--;
      if (depth === 0) return html.slice(start, i + 1);
    }
  }
  throw new Error('Función sin cierre: ' + name);
}

const names = ['safeHttpUrl', 'safePosterUrl', 'posterFromFirestoreData', 'normalizeSource', 'isKnownOutsideRegionEvent', 'isIgnoredEventName', 'classifyDiscipline', 'firestoreCategory', 'eventNameKey', 'eventCityKey', 'eventUrlKey', 'deduplicateLoadedEvents'];
const source = names.map(extractFunction).join('\n') +
  '\nmodule.exports = { deduplicateLoadedEvents, eventNameKey, eventUrlKey, safePosterUrl, posterFromFirestoreData, isKnownOutsideRegionEvent, isIgnoredEventName, firestoreCategory };';
const sandbox = { module: { exports: {} }, URL };
vm.runInNewContext(source, sandbox, { filename: 'murciarun-dedup-functions.cjs' });
const { deduplicateLoadedEvents, eventNameKey, safePosterUrl, posterFromFirestoreData, isKnownOutsideRegionEvent, isIgnoredEventName, firestoreCategory } = sandbox.module.exports;

function event(overrides = {}) {
  return {
    id: 'evt-1',
    name: 'Carrera Popular de Águilas',
    date: '2026-12-06',
    city: 'Águilas',
    url: 'https://example.test/evento',
    poster: '',
    description: 'Carrera popular',
    time: '',
    sourceName: 'Fuente A',
    activities: [],
    ...overrides
  };
}

assert.match(html, /referrerpolicy="no-referrer"/, 'Las imágenes deben evitar bloqueos de hotlink por cabeceras Referer');
{
  const validPoster = 'https://www.alcanzatumeta.es/uploads/Cartel/carrera-real.jpg';
  const genericLogo = 'https://www.alcanzatumeta.es/images/marcas/asuspuestos.png';
  assert.equal(posterFromFirestoreData({ imagen: genericLogo, cartel: validPoster }), validPoster,
    'Un logotipo en imagen no debe ocultar un cartel válido guardado en cartel');
  assert.equal(posterFromFirestoreData({ imagen: '', poster: validPoster }), validPoster,
    'Debe recuperar el siguiente campo que contenga un cartel válido');
  assert.equal(posterFromFirestoreData({ imagen: genericLogo, cartel: 'https://ejemplo.es/logo.png' }), '',
    'No debe presentar logotipos como carteles');
}

{
  assert.equal(isIgnoredEventName('Encuentra tu próxima meta'), true,
    'El encabezado comercial de Alcanza Tu Meta no debe mostrarse como competición');
  assert.equal(isIgnoredEventName('40 Subida al Castillo de Lorca 2026'), false,
    'Los eventos reales deben seguir visibles');
  assert.equal(isKnownOutsideRegionEvent('XIII Carrera de Navidad Vera 2026'), true,
    'La carrera de Vera no pertenece a la Región de Murcia');
  assert.equal(isKnownOutsideRegionEvent('Carrera y Marcha de Navidad San Miguel de Salinas 2026'), true,
    'La prueba de San Miguel de Salinas no pertenece a la Región de Murcia');
  assert.equal(isKnownOutsideRegionEvent('12ª San Silvestre Pilareña 2026'), true,
    'La San Silvestre Pilareña se celebra en Pilar de la Horadada, fuera de Murcia');
  assert.equal(isKnownOutsideRegionEvent('Carrera Popular de Navidad Subida al Castillo de Águilas 2026'), false,
    'Una carrera de Águilas sí debe mantenerse');
}


{
  assert.equal(firestoreCategory({
    nombre: 'XXXVII Media Maratón Ciudad de Cieza y XVII 11.3K Solidarios 2026',
    modalidad: 'Triatlón'
  }), 'running', 'El título de una media maratón debe corregir la modalidad antigua incorrecta');
  assert.equal(firestoreCategory({
    nombre: 'Carrera Popular de Navidad Subida al Castillo de Águilas 2026',
    modalidad: 'Triatlón'
  }), 'running', 'Una carrera popular no debe aparecer en Triatlón');
  assert.equal(firestoreCategory({
    nombre: 'Gran Premio de Campo a Través Villa de Dolores',
    modalidad: 'Triatlón'
  }), 'cross', 'Campo a través debe conservar su disciplina propia');
  assert.equal(firestoreCategory({
    nombre: 'XXXIII Duatlón Carnavales de Águilas 2027',
    modalidad: 'Asfalto'
  }), 'duathlon', 'Un duatlón explícito debe clasificarse como duatlón');
  assert.equal(firestoreCategory({
    nombre: 'Triatlón Sprint de Águilas 2027',
    modalidad: 'Asfalto'
  }), 'triathlon', 'Un triatlón explícito debe clasificarse como triatlón');
}

{
  const result = deduplicateLoadedEvents([
    event({ id: 'sin-cartel', poster: '' }),
    event({ id: 'con-cartel', poster: 'https://example.test/cartel.jpg', description: 'Descripción completa', time: '10:00', sourceName: 'Fuente oficial', activities: ['senderismo'] })
  ]);
  assert.equal(result.length, 1, 'Las fichas equivalentes deben unirse');
  assert.equal(result[0].poster, 'https://example.test/cartel.jpg', 'Debe conservar el cartel disponible');
  assert.equal(result[0].description, 'Descripción completa', 'Debe conservar la descripción más completa');
  assert.equal(result[0].time, '10:00', 'Debe conservar la hora');
  assert.equal(result[0].sourceName, 'Fuente oficial', 'Debe conservar el origen más descriptivo');
  assert.deepEqual(Array.from(result[0].activities), ['senderismo'], 'Debe combinar actividades');
}

{
  const result = deduplicateLoadedEvents([
    event({ id: 'primera', poster: 'https://example.test/cartel.jpg' }),
    event({ id: 'segunda', poster: '' })
  ]);
  assert.equal(result.length, 1);
  assert.equal(result[0].poster, 'https://example.test/cartel.jpg', 'El cartel debe conservarse aunque la ficha que lo contiene aparezca primero');
}

{
  const result = deduplicateLoadedEvents([
    event({ id: 'fecha-a', url: 'https://example.test/evento-a' }),
    event({ id: 'fecha-b', date: '2026-12-07', url: 'https://example.test/evento-b' }),
    event({ id: 'municipio-c', city: 'Lorca', url: 'https://example.test/evento-c' })
  ]);
  assert.equal(result.length, 3, 'No se deben unir eventos de fechas o municipios diferentes');
}

{
  const result = deduplicateLoadedEvents([
    event({ id: 'ordinal-a', name: 'XLVIII Carrera de Águilas 2026' }),
    event({ id: 'ordinal-b', name: 'Carrera de Águilas' })
  ]);
  assert.equal(result.length, 1, 'Las variantes equivalentes del nombre deben agruparse');
}


{
  const result = deduplicateLoadedEvents([
    event({ id: 'sede-incorrecta', city: 'Blanca', updatedAt: '2026-12-10T09:58:00.000Z' }),
    event({ id: 'sede-verificada', city: 'Cieza', updatedAt: '2026-12-10T18:38:00.000Z' })
  ]);
  assert.equal(result.length, 1, 'El mismo enlace oficial no debe generar dos eventos por tener localidades diferentes');
  assert.equal(result[0].city, 'Cieza', 'Debe conservar la localidad de la ficha actualizada más recientemente');
}

{
  const vieja = event({ id: 'fecha-erronea', date: '2026-12-21', updatedAt: '2026-12-10T09:58:00.000Z' });
  const nueva = event({ id: 'fecha-corregida', date: '2026-12-31', updatedAt: '2026-12-13T09:00:00.000Z' });
  for (const orden of [[vieja, nueva], [nueva, vieja]]) {
    const result = deduplicateLoadedEvents(orden);
    assert.equal(result.length, 1, 'La misma ficha con una fecha antigua errónea no debe aparecer duplicada');
    assert.equal(result[0].date, '2026-12-31', 'Debe prevalecer la fecha de la lectura más reciente');
  }
}

{
  const result = deduplicateLoadedEvents([
    event({ id: 'sin-sede-a', city: '' }),
    event({ id: 'sin-sede-b', city: '' })
  ]);
  assert.equal(result.length, 2, 'Dos eventos sin sede confirmada no deben fusionarse');
}

{
  assert.equal(eventNameKey('X Caminata Solidaria Contra el Cáncer Cieza 2026'),
    eventNameKey('Caminata Solidaria Contra el Cáncer Cieza'),
    'El ordinal de edición de una caminata no debe crear un segundo evento');
}

{
  assert.equal(safePosterUrl('https://www.alcanzatumeta.es/images/marcas/asuspuestos.png'), '',
    'Un logotipo corporativo no debe mostrarse como cartel');
  assert.equal(safePosterUrl('https://www.alcanzatumeta.es/carteles/cieza-2026.jpg'),
    'https://www.alcanzatumeta.es/carteles/cieza-2026.jpg',
    'Un cartel real debe conservarse');
}

console.log('Pruebas frontend: 5 bloques correctos (carteles, metadatos, fecha/municipio, nombres y sede pendiente).');
