import {test} from 'node:test';
import assert from 'node:assert/strict';
import {InteractionReport, PROJECTS, loadInteractionData} from './interaction-report.js';

const witness = (id, scenario) => ({id, first: 'jsx:key', second: 'react:useState', scenario,
  modes: ['client', 'hydrate', 'lazy'], behavior: 'Key replacement resets only the replaced owner'});
const reportFor = ({witnesses}) => new InteractionReport({witnesses, pairs: [{
  pair: 'jsx:key|react:useState', applicability: 'applicable', rationale: 'Keyed state identity',
  contract: 'Key replacement resets the owner', counterexample: 'Old owner state retained',
  witnesses: witnesses.map(witness => witness.id).join(','), 'required-modes': 'client,hydrate,lazy'
}]});
const result = (report, id, scenario, project, status = 'passed') => report.onTestEnd({
  title: scenario + ': owner identity', annotations: [], parent: {project: () => ({name: project})}
}, {status, retry: 0, annotations: [{type: 'interaction', description: id}],
  steps: [{category: 'test.step', title: 'interaction: ' + id, steps: [{category: 'expect', title: 'expect.toEqual', steps: []}]}]});
const pass = (report, id, scenario) => PROJECTS.filter(project => !project.endsWith('-static'))
  .forEach(project => result(report, id, scenario, project));

test('a pair needs every required witness, not just the first passing scenario', () => {
  const report = reportFor({witnesses: [witness('retained-owner', 'retain'), witness('reset-owner', 'reset')]});
  pass(report, 'retained-owner', 'retain');
  assert.equal(report.counts().qualified, 0);
  assert.equal(report.counts().missing, 6328);
  pass(report, 'reset-owner', 'reset');
  assert.equal(report.counts().qualified, 1);
});

test('a later failed scenario invalidates a pair even when another witness passes', () => {
  const report = reportFor({witnesses: [witness('retained-owner', 'retain'), witness('reset-owner', 'reset')]});
  pass(report, 'retained-owner', 'retain');
  pass(report, 'reset-owner', 'reset');
  result(report, 'reset-owner', 'reset', 'jx', 'failed');
  assert.equal(report.counts().qualified, 0);
  assert.equal(report.counts().failed, 1);
  assert.ok(report.errors().length);
});

test('the baseline denominator stays fixed when evidence covers a small subset', () => {
  const report = reportFor({witnesses: [witness('retained-owner', 'retain')]});
  pass(report, 'retained-owner', 'retain');
  assert.equal(report.candidatePairs, 6328);
  assert.equal(report.counts().missing, 6327);
});

test('duplicate attempts cannot overwrite a failure with a passing retry', () => {
  const report = reportFor({witnesses: [witness('retained-owner', 'retain')]});
  result(report, 'retained-owner', 'retain', 'jx', 'failed');
  pass(report, 'retained-owner', 'retain');
  assert.equal(report.counts().qualified, 0);
  assert.match(report.errors().join('\n'), /Duplicate/);
});

test('a skipped required mode and an inherited marker never earn credit', () => {
  const report = reportFor({witnesses: [witness('retained-owner', 'retain')]});
  pass(report, 'retained-owner', 'retain');
  result(report, 'retained-owner', 'retain', 'jx-hydrate', 'skipped');
  assert.equal(report.counts().qualified, 0);
  const missing = reportFor({witnesses: [witness('retained-owner', 'retain')]});
  missing.onTestEnd({title: 'retain: identity', annotations: [{type: 'interaction', description: 'retained-owner'}],
    parent: {project: () => ({name: 'jx'})}}, {status: 'passed'});
  assert.ok(missing.errors().length);
});

test('the checked-in baseline enumerates all fixed pairs and all existing obligations', () => {
  const data = loadInteractionData();
  assert.equal(data.pairs.length, 6328);
  assert.equal(new Set(data.pairs.map(pair => pair.pair)).size, 6328);
  const report = new InteractionReport(data);
  const excluded = data.pairs.filter(pair => pair.applicability === 'not-applicable').length;
  assert.deepEqual(report.counts(), {
    qualified: 0, missing: 6328 - excluded, failed: 0, 'not-applicable': excluded
  });
  assert.ok(report.witnesses.size >= 157);
});

test('not applicable stays in the denominator and earns no credit', () => {
  const report = new InteractionReport({witnesses: [], pairs: [{pair: 'react:useState|react:version',
    applicability: 'not-applicable', rationale: 'Immutable release metadata has no state queue semantics',
    witnesses: '-', 'required-modes': '-'}]});
  assert.deepEqual(report.counts(), {qualified: 0, missing: 6327, failed: 0, 'not-applicable': 1});
});

test('declaring fewer witness modes cannot weaken the pair contract', () => {
  const report = reportFor({witnesses: [{...witness('retained-owner', 'retain'), modes: ['client']}]});
  result(report, 'retained-owner', 'retain', 'reference');
  result(report, 'retained-owner', 'retain', 'jx');
  assert.equal(report.counts().qualified, 0);
});

test('an unknown marker invalidates the case rather than leaving its valid marker qualified', () => {
  const report = reportFor({witnesses: [witness('retained-owner', 'retain')]});
  for (const project of PROJECTS.filter(project => !project.endsWith('-static'))) {
    report.onTestEnd({title: 'retain: identity', parent: {project: () => ({name: project})}}, {
      status: 'passed', annotations: [{type: 'interaction', description: 'retained-owner'},
        {type: 'interaction', description: 'made-up'}]
    });
  }
  assert.equal(report.counts().qualified, 0);
  assert.equal(report.counts().failed, 1);
});

test('a marker without an executed assertion step earns no credit', () => {
  const report = reportFor({witnesses: [witness('retained-owner', 'retain')]});
  for (const project of PROJECTS.filter(project => !project.endsWith('-static'))) {
    report.onTestEnd({title: 'retain: identity', parent: {project: () => ({name: project})}}, {
      status: 'passed', annotations: [{type: 'interaction', description: 'retained-owner'}], steps: []
    });
  }
  assert.equal(report.counts().qualified, 0);
  assert.ok(report.errors().length);
});

for (const child of [
  {category: 'expect', title: 'failed expectation', error: {message: 'mismatch'}, steps: []},
  {category: 'test.step', title: 'skipped required phase', annotations: [{type: 'skip'}], steps: []}
]) test('an incomplete assertion block cannot borrow a successful sibling: ' + child.title, () => {
  const report = reportFor({witnesses: [witness('retained-owner', 'retain')]});
  report.onTestEnd({title: 'retain: identity', parent: {project: () => ({name: 'jx'})}}, {
    status: 'passed', annotations: [{type: 'interaction', description: 'retained-owner'}],
    steps: [{category: 'test.step', title: 'interaction: retained-owner', steps: [
      {category: 'expect', title: 'successful expectation', steps: []}, child
    ]}]
  });
  assert.equal(report.counts().failed, 1);
});

test('a completed bounded polling assertion is evidence despite unsuccessful internal samples', () => {
  const report = reportFor({witnesses: [witness('retained-owner', 'retain')]});
  for (const project of PROJECTS.filter(project => !project.endsWith('-static'))) {
    report.onTestEnd({title: 'retain: identity', parent: {project: () => ({name: project})}}, {
      status: 'passed', annotations: [{type: 'interaction', description: 'retained-owner'}],
      steps: [{category: 'test.step', title: 'interaction: retained-owner', steps: [
        {category: 'expect', title: 'Expect "poll toBe"', steps: [
          {category: 'expect', title: 'first sample', error: {message: 'not ready'}, steps: []},
          {category: 'expect', title: 'committed sample', steps: []}
        ]}
      ]}]
    });
  }
  assert.equal(report.counts().qualified, 1);
});
