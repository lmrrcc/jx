import {test} from 'node:test';
import assert from 'node:assert/strict';
import {qualificationEvidence} from './qualification-evidence.js';

const a = 'a'.repeat(64), b = 'b'.repeat(64), c = 'c'.repeat(64);
const compiler = 'JX TeaVM stages: prepareMs=19 dependencyMs=411 compileMs=252 mapMs=9 commitMs=0 heapUsedBytes=300892176 heapMaxBytes=805306368';
const startup = compiler + '\n[INFO] JX fast development ready: persistent javac, TeaVM and esbuild; no Maven per source save';
const timing = (revision, version, publishMs = 3) =>
  `[INFO] JX fast timing revision=${revision} javaMs=334 teaVmMs=704 bundleMs=141 version=${version} scanMs=1 quietMs=72 publishMs=${publishMs}`;
const discarded = revision => '[INFO] Discarded superseded JX build revision ' + revision;
const log = (...lines) => [startup, ...lines].join('\n');

test('complete publications retain their compiler costs and advance one browser version each', () => {
  const result = qualificationEvidence(log(compiler, timing(a, 2), compiler, timing(b, 3)), 1);
  assert.deepEqual(result.stages.map(stage => stage.version), [2, 3]);
  assert.deepEqual(result.attempts.map(stage => stage.outcome), ['published', 'published']);
  assert.equal(result.compiler.length, 3);
  assert.equal(result.stages[0].compiler, result.compiler[1]);
  assert.equal(result.stages[0].compiler.heapMaxBytes, 805306368);
});

test('the CI interrupted-save sequence retains an extra discarded javac attempt without inventing a publication', () => {
  const result = qualificationEvidence(log(compiler, timing(a, 2), discarded(b),
    timing(b, 2, 0).replace('teaVmMs=704 bundleMs=141', 'teaVmMs=0 bundleMs=0'), compiler, timing(c, 3)), 1);
  assert.equal(result.attempts.length, 3);
  assert.deepEqual(result.stages.map(stage => stage.version), [2, 3]);
  assert.equal(result.compiler.length, 3);
  assert.equal(result.attempts[1].outcome, 'discarded');
  assert.equal(result.attempts[1].javaMs, 334);
  assert.equal(result.attempts[1].compiler, null);
});

test('supersession after TeaVM keeps the discarded compiler work in the resource evidence', () => {
  const result = qualificationEvidence(log(compiler, discarded(a), timing(a, 1, 0), compiler, timing(b, 2)), 1);
  assert.equal(result.attempts.length, 2);
  assert.deepEqual(result.stages.map(stage => stage.version), [2]);
  assert.equal(result.compiler.length, 3);
  assert.equal(result.attempts[0].compiler, result.compiler[1]);
});

test('an undiscarded failed or duplicate publication cannot disappear from the evidence', () => {
  for (const version of [1, 3]) {
    assert.throws(() => qualificationEvidence(log(compiler, timing(a, version)), 1), /advance exactly once/);
  }
  assert.throws(() => qualificationEvidence(log(timing(a, 2)), 1), /compiler receipt/);
});

test('a discarded revision cannot publish, advance the version, or borrow another revision receipt', () => {
  for (const attempt of [timing(a, 1, 1), timing(a, 2, 0), timing(b, 1, 0)]) {
    assert.throws(() => qualificationEvidence(log(discarded(a), attempt), 1), /discarded attempt/);
  }
});

test('missing, duplicate, malformed and unfinished evidence is rejected', () => {
  for (const value of [
    '', startup + '\n' + startup, log(discarded(a)), log(compiler), log(compiler, compiler),
    log(discarded(a), discarded(b)), log('JX TeaVM stages: partial'),
    log('JX fast timing revision=partial'), log('Discarded superseded JX build revision partial'),
    log(compiler, timing(a, 2).replace('javaMs=334', 'javaMs=9999999999999999999'))
  ]) assert.throws(() => qualificationEvidence(value, 1), /Invalid hot qualification evidence/);
});
