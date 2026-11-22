#!/usr/bin/env node
'use strict';
const fs = require('node:fs');
const path = require('node:path');

// Genera una propuesta de consolidación. Nunca conecta con Firestore ni escribe en él.
function buildPlan(report) {
  if (!report || !Array.isArray(report.duplicateGroups)) {
    throw new Error('Informe no válido: falta duplicateGroups[]');
  }
  const groups = report.duplicateGroups.map((group) => {
    const members = Array.isArray(group.members) ? group.members : [];
    const posterUrls = [...new Set(members.map(x => String(x.poster || '').trim()).filter(Boolean))];
    const modalities = [...new Set(members.map(x => String(x.modality || '').trim()).filter(Boolean))];
    const sorted = [...members].sort((a,b) =>
      Number(Boolean(b.hasPoster || b.poster)) - Number(Boolean(a.hasPoster || a.poster)) ||
      Number(b.completeness || 0) - Number(a.completeness || 0) ||
      String(a.id).localeCompare(String(b.id), 'es'));
    const keep = sorted[0] || null;
    const reviewReasons = [];
    if (group.modalityConflict || modalities.length > 1) reviewReasons.push('MODALIDAD_CONTRADICTORIA');
    if (posterUrls.length > 1) reviewReasons.push('VARIOS_CARTeles_DISTINTOS');
    if (!keep) reviewReasons.push('SIN_DOCUMENTOS');
    if (members.some(x => !x.id)) reviewReasons.push('DOCUMENTO_SIN_ID');
    const manualReview = reviewReasons.length > 0;
    return {
      key: group.key,
      event: group.event,
      date: group.date,
      municipality: group.municipality,
      documentCount: members.length,
      proposedKeepId: keep ? keep.id : null,
      proposedKeepReason: keep
        ? (keep.hasPoster || keep.poster ? 'Prioridad a ficha con cartel; después completitud e ID.' : 'Mayor completitud; no hay cartel en la ficha elegida.')
        : 'No hay ficha candidata.',
      posterUrls,
      modalities,
      reviewReasons,
      manualReview,
      candidateOtherIds: keep ? members.filter(x => x.id !== keep.id).map(x => x.id) : [],
      action: manualReview ? 'REVIEW_REQUIRED' : 'PROPOSAL_ONLY_NOT_APPLIED'
    };
  });
  return {
    generatedAt: new Date().toISOString(),
    mode: 'DRY_RUN_READ_ONLY',
    sourceDocumentCount: report.sourceDocumentCount ?? null,
    duplicateGroupCount: groups.length,
    groupsRequiringManualReview: groups.filter(g => g.manualReview).length,
    groupsWithProposalOnly: groups.filter(g => !g.manualReview).length,
    groups,
    safety: {
      firestoreConnected: false,
      writesPerformed: 0,
      deletesPerformed: 0,
      automaticConsolidation: false,
      note: 'Los IDs propuestos no autorizan fusiones ni borrados. Antes de actuar se necesita export completo, backup verificado y aprobación explícita.'
    }
  };
}
function main() {
  const args = process.argv.slice(2);
  const inputIndex = args.indexOf('--input');
  const outIndex = args.indexOf('--out');
  if (inputIndex < 0 || !args[inputIndex + 1]) {
    console.error('Uso: node scripts/firestore-dedup-plan.cjs --input informe-duplicados.json [--out plan-consolidacion.json]');
    process.exitCode = 2;
    return;
  }
  const input = path.resolve(args[inputIndex + 1]);
  const output = outIndex >= 0 && args[outIndex + 1] ? path.resolve(args[outIndex + 1]) : '';
  const plan = buildPlan(JSON.parse(fs.readFileSync(input, 'utf8')));
  const json = JSON.stringify(plan, null, 2) + '\n';
  if (output) {
    fs.writeFileSync(output, json, { flag: 'wx' });
    console.log('Plan creado: ' + output);
  } else process.stdout.write(json);
  console.log('Plan de solo lectura: ' + plan.duplicateGroupCount + ' grupos; ' + plan.groupsRequiringManualReview + ' requieren revisión manual.');
  console.log('Firestore no se ha conectado ni modificado.');
}
if (require.main === module) main();
module.exports = { buildPlan };
