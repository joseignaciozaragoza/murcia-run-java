#!/usr/bin/env node
'use strict';
const fs = require('node:fs');
const path = require('node:path');

// Auditoría Firestore SOLO LECTURA: no conecta, actualiza ni elimina documentos.
function normalizeText(value) {
  return String(value ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '')
    .toLowerCase().replace(/[^\p{L}\p{N}]+/gu, ' ').replace(/\s+/g, ' ').trim();
}
function nameKey(value) {
  let name = normalizeText(value).replace(/\b20\d{2}\b/g, ' ').trim();
  name = name.replace(/^(?:[ivxlcdm]{1,8}|\d{1,3})\s+(?=(?:carrera|cross|subida|media|maraton|trail|milla|san|ruta|vuelta|desafio|marcha)\b)/, '');
  return name.replace(/\s+/g, ' ').trim();
}
function cityKey(value) {
  const city = normalizeText(value);
  if (!city || city === 'region de murcia' || city === 'lugar por confirmar') return '';
  const aliases = [
    [/^(puerto de mazarron|puerto mazarron|el alamillo)$/, 'mazarron'],
    [/^(calabardina|los arejos|cuesta de gos|cope)$/, 'aguilas'],
    [/^(cabo de palos|la manga|el algar|pozo estrecho)$/, 'cartagena'],
    [/^santiago de la ribera$/, 'san javier']
  ];
  for (const [pattern, canonical] of aliases) if (pattern.test(city)) return canonical;
  return city;
}
function parseDate(value) {
  if (value == null || value === '') return '';
  if (typeof value === 'object') {
    if (typeof value.seconds === 'number') return parseDate(new Date(value.seconds * 1000).toISOString());
  }
  const s = String(value).trim();
  let m = s.match(/^(\d{4})-(\d{2})-(\d{2})(?:[T\s].*)?$/);
  if (m) return m[1] + '-' + m[2] + '-' + m[3];
  m = s.match(/^(\d{1,2})[\/.-](\d{1,2})[\/.-](\d{4})$/);
  if (m) {
    const day = Number(m[1]), month = Number(m[2]), year = Number(m[3]);
    const d = new Date(Date.UTC(year, month - 1, day));
    if (d.getUTCFullYear() === year && d.getUTCMonth() === month - 1 && d.getUTCDate() === day) {
      return String(year) + '-' + String(month).padStart(2,'0') + '-' + String(day).padStart(2,'0');
    }
  }
  return '';
}
function posterOf(doc) {
  for (const key of ['imagen', 'poster', 'cartel', 'image']) {
    const value = doc[key];
    if (typeof value === 'string' && /^https?:\/\//i.test(value.trim())) return value.trim();
  }
  return '';
}
function completeness(doc) {
  return ['nombre','fecha','municipio','modalidad','fuente','url_inscripcion','url','lugar']
    .reduce((n,key) => n + (String(doc[key] ?? '').trim() ? 1 : 0), 0);
}
function getDocs(payload) {
  if (Array.isArray(payload)) return payload;
  if (payload && Array.isArray(payload.documents)) return payload.documents;
  if (payload && Array.isArray(payload.carreras)) return payload.carreras;
  throw new Error('Formato JSON no reconocido: se esperaba un array o {documents:[...]} / {carreras:[...]}');
}
function audit(payload) {
  const docs = getDocs(payload).map((raw,index) => {
    const doc = raw && raw.fields ? { ...raw.fields, id: raw.id || raw.name || raw.fields.id } : { ...raw };
    const name = doc.nombre ?? doc.name ?? doc.titulo ?? '';
    const date = parseDate(doc.fecha ?? doc.date);
    const municipality = doc.municipio ?? doc.ciudad ?? doc.city ?? doc.lugar ?? '';
    const city = cityKey(municipality);
    const keyName = nameKey(name);
    const id = String(doc.id ?? doc.documentId ?? ('sin-id-' + (index + 1)));
    return {
      id, name: String(name), date, municipality: String(municipality), cityKey: city,
      modality: String(doc.modalidad ?? doc.modality ?? ''), source: String(doc.fuente ?? doc.source ?? ''),
      poster: posterOf(doc), url: String(doc.url_inscripcion ?? doc.url ?? ''),
      completeness: completeness(doc),
      genericTitle: /^(encuentra tu proxima meta|proxima meta|inicio|calendario|eventos)$/.test(normalizeText(name)),
      key: keyName && date && city ? keyName + '|' + date + '|' + city : ''
    };
  });
  const groups = new Map();
  for (const doc of docs) {
    if (!doc.key) continue;
    if (!groups.has(doc.key)) groups.set(doc.key, []);
    groups.get(doc.key).push(doc);
  }
  const duplicateGroups = [];
  for (const [key,members] of groups) {
    if (members.length < 2) continue;
    const sorted = [...members].sort((a,b) =>
      Number(Boolean(b.poster)) - Number(Boolean(a.poster)) ||
      b.completeness - a.completeness || a.id.localeCompare(b.id,'es'));
    const modalities = [...new Set(members.map(x => normalizeText(x.modality)).filter(Boolean))];
    duplicateGroups.push({
      key, event: sorted[0].name, date: sorted[0].date, municipality: sorted[0].municipality,
      documents: members.length, documentsWithPoster: members.filter(x => x.poster).length,
      modalityConflict: modalities.length > 1,
      modalities: [...new Set(members.map(x => x.modality).filter(Boolean))],
      suggestedKeepId: sorted[0].id,
      suggestedKeepReason: sorted[0].poster ? 'Tiene cartel y es la ficha más completa disponible.' : 'No hay cartel en el grupo; es la ficha con más datos.',
      reviewRequired: modalities.length > 1,
      members: members.map(x => ({
        id:x.id,name:x.name,date:x.date,municipality:x.municipality,modality:x.modality,
        source:x.source,hasPoster:Boolean(x.poster),poster:x.poster,url:x.url,completeness:x.completeness
      }))
    });
  }
  duplicateGroups.sort((a,b) => a.date.localeCompare(b.date) || a.municipality.localeCompare(b.municipality,'es') || a.event.localeCompare(b.event,'es'));
  return {
    generatedAt:new Date().toISOString(), mode:'DRY_RUN_READ_ONLY', sourceDocumentCount:docs.length,
    duplicateGroupCount:duplicateGroups.length,
    documentsInDuplicateGroups:duplicateGroups.reduce((n,g) => n + g.documents,0),
    groupsWithModalityConflict:duplicateGroups.filter(g => g.modalityConflict).length,
    documentsWithPoster:docs.filter(d => d.poster).length,
    documentsWithoutPoster:docs.filter(d => !d.poster).length,
    recordsWithoutComparableKey:docs.filter(d => !d.key).map(d => ({
      id:d.id,name:d.name,date:d.date || 'FECHA_NO_RECONOCIDA',
      municipality:d.municipality || 'LOCALIDAD_NO_CONFIRMADA',genericTitle:d.genericTitle
    })),
    duplicateGroups,
    safety:{firestoreConnected:false,writesPerformed:0,deletesPerformed:0,
      note:'Este informe no modifica Firestore. suggestedKeepId es una recomendación para revisión, no una orden de borrado.'}
  };
}
function main() {
  const args=process.argv.slice(2), i=args.indexOf('--input');
  if (i<0 || !args[i+1]) {
    console.error('Uso: node scripts/firestore-dedup-audit.cjs --input carreras.json [--out informe-duplicados.json]');
    process.exitCode=2; return;
  }
  const input=path.resolve(args[i+1]), oi=args.indexOf('--out');
  const output=oi>=0 && args[oi+1] ? path.resolve(args[oi+1]) : '';
  const report=audit(JSON.parse(fs.readFileSync(input,'utf8')));
  const json=JSON.stringify(report,null,2)+'\n';
  if (output) { fs.writeFileSync(output,json,{flag:'wx'}); console.log('Informe creado: '+output); }
  else process.stdout.write(json);
  console.log('Auditoría de solo lectura: '+report.sourceDocumentCount+' documentos, '+report.duplicateGroupCount+' grupos duplicados, '+report.groupsWithModalityConflict+' con modalidad contradictoria.');
  console.log('Firestore no se ha conectado ni modificado.');
}
if (require.main===module) main();
module.exports={audit,cityKey,nameKey,parseDate};
