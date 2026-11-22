'use strict';
const assert = require('node:assert/strict');
const { buildPlan } = require('./firestore-dedup-plan.cjs');

const plan = buildPlan({
  sourceDocumentCount: 6,
  duplicateGroups: [
    {
      key: 'evento-a', event: 'Evento A', date: '2026-12-01', municipality: 'Murcia',
      members: [
        { id: 'a1', hasPoster: false, poster: '', completeness: 5, modality: 'Asfalto' },
        { id: 'a2', hasPoster: true, poster: 'https://img.test/a.jpg', completeness: 4, modality: 'Asfalto' }
      ]
    },
    {
      key: 'evento-b', event: 'Evento B', date: '2026-12-02', municipality: 'Cieza',
      modalityConflict: true,
      members: [
        { id: 'b1', hasPoster: true, poster: 'https://img.test/b1.jpg', completeness: 7, modality: 'Trail' },
        { id: 'b2', hasPoster: true, poster: 'https://img.test/b2.jpg', completeness: 6, modality: 'Asfalto' }
      ]
    }
  ]
});
assert.equal(plan.duplicateGroupCount, 2);
assert.equal(plan.groups[0].proposedKeepId, 'a2');
assert.equal(plan.groups[0].manualReview, false);
assert.deepEqual(plan.groups[0].candidateOtherIds, ['a1']);
assert.equal(plan.groups[1].manualReview, true);
assert.ok(plan.groups[1].reviewReasons.includes('MODALIDAD_CONTRADICTORIA'));
assert.ok(plan.groups[1].reviewReasons.includes('VARIOS_CARTeles_DISTINTOS'));
assert.equal(plan.safety.firestoreConnected, false);
assert.equal(plan.safety.writesPerformed, 0);
assert.equal(plan.safety.deletesPerformed, 0);
assert.equal(plan.safety.automaticConsolidation, false);
console.log('OK: propuesta de consolidación y salvaguardas de solo lectura.');
