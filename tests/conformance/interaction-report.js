// Framework evidence: declarations are obligations; only completed differential assertions earn credit.
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';

export const PROJECTS = ['reference', 'jx', 'reference-hydrate', 'jx-hydrate',
  'reference-static', 'jx-static', 'reference-lazy', 'jx-lazy'];
export const BASELINE_PAIRS = 6328;
export const QUALIFICATION_TARGET = 6202;
export const modeOf = project => project.includes('-') ? project.split('-')[1] : 'client';
export const pairId = (first, second) => [first, second].sort().join('|');
const MODES = ['client', 'hydrate', 'static', 'lazy'];

// Playwright's public result.steps survives blob serialization/merging. An annotation
// alone is not evidence: its named interaction step must contain a completed expect.
function assertionEvidence(steps) {
  const evidence = new Map();
  const completed = step => !step.error && !(step.annotations || []).some(item => item.type === 'skip')
    // An expect is atomic. expect.poll retains unsuccessful internal samples even
    // when its bounded final assertion succeeds; those are not failed test steps.
    && (step.category === 'expect' || (step.steps || []).every(completed));
  const hasAssertion = step => step.category === 'expect' || (step.steps || []).some(hasAssertion);
  const visit = step => {
    if (step.category === 'test.step' && step.title.startsWith('interaction: ')) {
      for (const id of step.title.slice('interaction: '.length).split(', ')) {
        evidence.set(id, (evidence.get(id) ?? true) && completed(step) && hasAssertion(step));
      }
    }
    for (const child of step.steps || []) visit(child);
  };
  for (const step of steps || []) visit(step);
  return evidence;
}

function table(file, header) {
  const lines = readFileSync(new URL(file, import.meta.url), 'utf8').trimEnd().split('\n');
  if (lines.shift() !== header.join('\t')) throw new Error(file + ' has an invalid header');
  return lines.map(line => {
    const cells = line.split('\t');
    if (cells.length !== header.length || cells.some(cell => !cell.trim())) throw new Error('Invalid row in ' + file);
    return Object.fromEntries(header.map((key, index) => [key, cells[index]]));
  });
}

export function loadInteractionData() {
  const featureText = readFileSync(new URL('./baseline-features.tsv', import.meta.url), 'utf8');
  const expected = readFileSync(new URL('./baseline-features.sha256', import.meta.url), 'utf8').trim();
  if (createHash('sha256').update(featureText).digest('hex') !== expected) throw new Error('Frozen baseline changed');
  const features = table('./baseline-features.tsv', ['feature', 'family']).map(row => row.feature);
  if (features.length !== 113 || new Set(features).size !== 113) throw new Error('Expected 113 fixed baseline features');
  const pairs = table('./pair-inventory.tsv', ['pair', 'feature-a', 'feature-b', 'family', 'applicability',
    'rationale', 'contract', 'counterexample', 'witnesses', 'required-modes', 'mode-exclusions']);
  const ids = new Set();
  for (const pair of pairs) {
    if (!features.includes(pair['feature-a']) || !features.includes(pair['feature-b'])
        || pair['feature-a'] >= pair['feature-b'] || pair.pair !== pairId(pair['feature-a'], pair['feature-b'])
        || ids.has(pair.pair)) throw new Error('Invalid/duplicate baseline pair ' + pair.pair);
    ids.add(pair.pair);
  }
  if (ids.size !== BASELINE_PAIRS) throw new Error('Expected all 6328 fixed baseline pairs');
  const witnesses = table('./interactions.tsv', ['id', 'feature-a', 'feature-b', 'case', 'modes', 'behavior'])
    .map(row => ({id: row.id, first: row['feature-a'], second: row['feature-b'], scenario: row.case,
      modes: row.modes.split(','), behavior: row.behavior}));
  return {pairs, witnesses};
}

export class InteractionReport {
  constructor(data = loadInteractionData()) {
    this.witnesses = new Map();
    this.pairs = new Map();
    this.failures = [];
    this.attempts = new Set();
    this.candidatePairs = BASELINE_PAIRS;
    for (const witness of data.witnesses) {
      const {id, first, second, scenario, modes, behavior} = witness;
      if (!id || first >= second || !scenario || !behavior || !modes.length
          || modes.some(mode => !MODES.includes(mode)) || new Set(modes).size !== modes.length
          || this.witnesses.has(id)) throw new Error('Invalid or duplicate interaction: ' + id);
      const applies = new Set(modes);
      this.witnesses.set(id, {...witness, applies, results: Object.fromEntries(
        PROJECTS.filter(project => !applies.has(modeOf(project))).map(project => [project, 'n/a']))});
    }
    for (const pair of data.pairs) {
      if (this.pairs.has(pair.pair) || !['applicable', 'not-applicable', 'unassessed'].includes(pair.applicability)) {
        throw new Error('Invalid pair assessment ' + pair.pair);
      }
      const ids = pair.witnesses === '-' ? [] : pair.witnesses.split(',');
      const required = pair['required-modes'] === '-' ? [] : pair['required-modes'].split(',');
      if (new Set(ids).size !== ids.length || new Set(required).size !== required.length
          || required.some(mode => !MODES.includes(mode))) throw new Error('Invalid pair obligations ' + pair.pair);
      if (pair.applicability === 'applicable' && (!required.length || pair.contract === '-' || pair.counterexample === '-')) {
        throw new Error('Missing observable contract for ' + pair.pair);
      }
      if (pair.applicability === 'not-applicable' && (ids.length || required.length || pair.rationale === '-')) {
        throw new Error('Inapplicable pair has evidence or lacks an individual reason: ' + pair.pair);
      }
      for (const id of ids) {
        const witness = this.witnesses.get(id);
        if (!witness || pairId(witness.first, witness.second) !== pair.pair
            || (pair.applicability === 'applicable' && [...witness.applies].some(mode => !required.includes(mode)))) {
          throw new Error('Witness outside pair contract: ' + id);
        }
      }
      this.pairs.set(pair.pair, {...pair, ids, required});
    }
    for (const witness of this.witnesses.values()) {
      if (!this.pairs.get(pairId(witness.first, witness.second))?.ids.includes(witness.id)) {
        throw new Error('Inventory omits registered witness ' + witness.id);
      }
    }
  }

  onTestEnd(test, result) {
    const priorFailures = this.failures.length;
    const scenario = test.title.split(':')[0];
    const project = test.parent.project().name;
    // Never fall back to accumulated test annotations: retries may retain earlier markers.
    const annotations = result.annotations || [];
    const emitted = annotations.filter(item => item.type === 'interaction').map(item => item.description);
    const markers = new Set(emitted);
    const assertions = assertionEvidence(result.steps);
    const attempt = scenario + '\t' + project;
    const duplicate = this.attempts.has(attempt);
    this.attempts.add(attempt);
    if (duplicate) this.failures.push('Duplicate result/attempt for ' + scenario + ' [' + project + ']');
    if (emitted.length !== markers.size) this.failures.push('Duplicate interaction marker in ' + attempt);
    for (const id of markers) {
      const witness = this.witnesses.get(id);
      if (!witness || witness.scenario !== scenario || !PROJECTS.includes(project)
          || !witness.applies.has(modeOf(project))) {
        this.failures.push('Invalid interaction marker ' + id + ' in ' + scenario + ' [' + project + ']');
      }
      if (assertions.get(id) !== true) this.failures.push('Interaction marker has no successful assertion step: ' + id + ' [' + project + ']');
    }
    const passed = this.failures.length === priorFailures && !duplicate && !result.retry && result.status === 'passed'
      && !annotations.some(item => item.type === 'unsupported');
    for (const witness of this.witnesses.values()) {
      if (witness.scenario !== scenario || !PROJECTS.includes(project) || !witness.applies.has(modeOf(project))) continue;
      witness.results[project] = passed && markers.has(witness.id) && assertions.get(witness.id) === true ? 'pass' : 'FAIL';
    }
  }

  errors() {
    const errors = [...this.failures];
    for (const witness of this.witnesses.values()) for (const project of PROJECTS) {
      if (witness.results[project] === 'FAIL') errors.push('Interaction ' + witness.id + ' did not pass in '
        + witness.scenario + ' [' + project + ']');
    }
    return errors;
  }

  complete() {
    return [...this.witnesses.values()].every(witness => PROJECTS.every(project => witness.results[project] !== undefined));
  }

  status(pair) {
    if (pair.applicability === 'not-applicable') return 'not-applicable';
    const witnesses = pair.ids.map(id => this.witnesses.get(id));
    if (witnesses.some(witness => Object.values(witness.results).includes('FAIL'))) return 'failed';
    if (pair.applicability !== 'applicable' || !witnesses.length
        || pair.required.some(mode => !witnesses.some(witness => witness.applies.has(mode)))
        || witnesses.some(witness => PROJECTS.some(project => witness.results[project] === undefined))) return 'missing';
    return 'qualified';
  }

  counts() {
    const counts = {qualified: 0, missing: BASELINE_PAIRS - this.pairs.size, failed: 0, 'not-applicable': 0};
    for (const pair of this.pairs.values()) counts[this.status(pair)]++;
    return counts;
  }

  table() {
    return ['interaction', ...PROJECTS].join('\t') + '\n'
      + [...this.witnesses.values()].sort((a, b) => a.id.localeCompare(b.id))
        .map(witness => [witness.id, ...PROJECTS.map(project => witness.results[project] || '-')].join('\t')).join('\n')
      + (this.witnesses.size ? '\n' : '');
  }

  pairTable() {
    return 'pair\tstatus\twitnesses\n' + [...this.pairs.values()].map(pair =>
      [pair.pair, this.status(pair), pair.witnesses].join('\t')).join('\n') + '\n';
  }

  summary() {
    const counts = this.counts();
    return 'Interaction evidence: ' + counts.qualified + '/' + BASELINE_PAIRS + ' qualified; '
      + counts.missing + ' missing; ' + counts.failed + ' failed; ' + counts['not-applicable']
      + ' not applicable (remain in denominator). 98% target: ' + QUALIFICATION_TARGET + '; '
      + (counts.qualified >= QUALIFICATION_TARGET ? 'REACHED' : 'NOT REACHED') + '.';
  }
}
