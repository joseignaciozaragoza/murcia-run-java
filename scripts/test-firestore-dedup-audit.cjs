'use strict';
const assert=require('node:assert/strict');
const {audit,cityKey,nameKey,parseDate}=require('./firestore-dedup-audit.cjs');
assert.equal(nameKey('XLVIII Media Maratón Cieza 2026'),nameKey('Media Maraton Cieza'));
assert.equal(cityKey('Puerto de Mazarrón'),'mazarron');
assert.equal(parseDate('22/11/2026'),'2026-11-22');
assert.equal(parseDate('fecha pendiente'),'');
const report=audit([
{id:'sin-cartel',nombre:'XXXVII Media Maratón Cieza',fecha:'22/11/2026',municipio:'Cieza',modalidad:'Asfalto',fuente:'Fuente A'},
{id:'con-cartel',nombre:'Media Maraton Cieza',fecha:'2026-11-22',municipio:'Cieza',modalidad:'Asfalto',imagen:'https://example.test/cartel.jpg',fuente:'Fuente B'},
{id:'otra-fecha',nombre:'Media Maratón Cieza',fecha:'23/11/2026',municipio:'Cieza'},
{id:'otra-sede',nombre:'Media Maratón Cieza',fecha:'22/11/2026',municipio:'Lorca'},
{id:'sin-localidad-a',nombre:'Prueba sin sede',fecha:'22/11/2026',municipio:''},
{id:'sin-localidad-b',nombre:'Prueba sin sede',fecha:'22/11/2026',municipio:''},
{id:'modalidad-a',nombre:'Cross de Los Dolores',fecha:'22/11/2026',municipio:'Cartagena',modalidad:'Campo a través'},
{id:'modalidad-b',nombre:'Cross de Los Dolores',fecha:'22/11/2026',municipio:'Cartagena',modalidad:'Asfalto'},
{id:'genérico',nombre:'Encuentra tu próxima meta',fecha:'22/11/2026',municipio:'Jumilla'}
]);
assert.equal(report.sourceDocumentCount,9);
assert.equal(report.duplicateGroupCount,2);
const cieza=report.duplicateGroups.find(g=>g.event.toLowerCase().includes('cieza'));
assert.equal(cieza.suggestedKeepId,'con-cartel');
assert.equal(cieza.documentsWithPoster,1);
const cross=report.duplicateGroups.find(g=>g.event.toLowerCase().includes('cross'));
assert.equal(cross.modalityConflict,true);
assert.equal(report.safety.writesPerformed,0);
assert.equal(report.safety.deletesPerformed,0);
assert.equal(report.safety.firestoreConnected,false);
console.log('Pruebas auditoría Firestore: correctas (normalización, fechas, cartel, conflictos y modo solo lectura).');
