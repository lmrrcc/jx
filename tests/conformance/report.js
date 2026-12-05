// Framework test fixture: prints one row per case with the reference and JX result,
// and compares the table with the recorded docs/evidence/conformance-results.tsv.
// Set BENCH_UPDATE=1 to record a deliberate change. The mutation runner sets
// BENCH_NO_COMPARE=1 because it runs the JX side only.
// The full npm command sets BENCH_REQUIRE_COMPLETE=1; focused Playwright runs do not.
import {appendFileSync, mkdirSync, readFileSync, writeFileSync} from 'node:fs';
import {fileURLToPath} from 'node:url';
import {InteractionReport, PROJECTS, QUALIFICATION_TARGET} from './interaction-report.js';

const RECORD = fileURLToPath(new URL('../../docs/evidence/conformance-results.tsv', import.meta.url));
const INTERACTIONS = fileURLToPath(new URL('../../docs/evidence/interaction-results.tsv', import.meta.url));

export default class ConformanceReport {
  constructor(options = {}) {
    this.rows = new Map(); this.interactions = new InteractionReport(options.interactionData); this.failures = [];
  }

  onBegin(config, suite) {
    // Native lifecycle receipts let the Java mutation supervisor distinguish a
    // growing suite from a stuck process. Console output is never a heartbeat.
    this.progress = process.env.BENCH_MUTATION_PROGRESS;
    if (this.progress) {
      const tests = suite.allTests();
      const lines = [`suite\t${config.workers}\t${tests.length}`,
        ...tests.map(test => `test\t${test.parent.project().name}\t${test.title.split(':')[0]}\t${test.timeout}`), 'ready'];
      writeFileSync(this.progress, lines.join('\n') + '\n', {flag: 'wx'});
    }
  }

  onError(error) { this.failures.push(error.message || String(error)); }

  onTestEnd(test, result) {
    const id = test.title.split(':')[0];
    if (this.progress) appendFileSync(this.progress,
      `result\t${test.parent.project().name}\t${id}\t${result.status}\t${result.retry}\n`);
    const row = this.rows.get(id) || {title: test.title.slice(id.length + 2)};
    const unsupported = (result.annotations || []).some(annotation => annotation.type === 'unsupported');
    row[test.parent.project().name] = result.status === 'skipped' ? 'n/a'
      : result.status !== 'passed' ? 'FAIL' : unsupported ? 'unsupported' : 'pass';
    this.rows.set(id, row);
    this.interactions.onTestEnd(test, result);
  }

  onEnd(result) {
    let status = 'failed';
    try {
      const outcome = this.finish(result);
      status = outcome?.status || 'passed';
      return outcome;
    } finally {
      // merge-reports does not propagate a custom onEnd verdict to its CLI exit
      // code. The Java aggregator requires this fresh run-bound verdict as well.
      if (process.env.BENCH_VERDICT) writeFileSync(process.env.BENCH_VERDICT,
        'format\tjx-conformance-verdict-v1\nrun\t' + process.env.BENCH_RUN
        + '\nbuild\t' + process.env.BENCH_BUILD + '\nstatus\t' + status + '\n', {flag: 'wx'});
    }
  }

  finish(result) {
    const rows = [...this.rows.entries()].sort((a, b) => a[0].localeCompare(b[0]));
    const width = Math.max(...rows.map(([id]) => id.length), 4);
    const count = name => rows.filter(([, row]) => row[name] === 'pass').length
      + '/' + rows.filter(([, row]) => row[name] !== undefined && row[name] !== 'n/a').length;
    const line = (id, row) => [id, ...PROJECTS.map(name => row[name] || '-')].join('\t');
    console.log('\nConformance bench: ' + rows.length + ' cases');
    console.log('case'.padEnd(width) + '  reference  jx           behavior');
    for (const [id, row] of rows) {
      console.log(id.padEnd(width) + '  ' + (row.reference || '-').padEnd(9) + '  ' + (row.jx || '-').padEnd(11) + '  ' + row.title);
    }
    console.log('reference: ' + count('reference') + ' pass; jx: ' + count('jx') + ' pass, '
      + rows.filter(([, row]) => row.jx === 'unsupported').length + ' unsupported');
    console.log('hydrate mode: reference ' + count('reference-hydrate') + ' pass; jx ' + count('jx-hydrate') + ' pass');
    console.log('static mode: reference ' + count('reference-static') + ' pass; jx ' + count('jx-static') + ' pass');
    console.log('lazy mode: reference ' + count('reference-lazy') + ' pass; jx ' + count('jx-lazy') + ' pass');
    console.log(this.interactions.summary());

    const table = ['case', ...PROJECTS].join('\t') + '\n' + rows.map(([id, row]) => line(id, row)).join('\n') + '\n';
    const interactionErrors = [...this.failures, ...this.interactions.errors()];
    if (process.env.BENCH_EXPECTED_RESULTS) {
      const expected = new Map(readFileSync(process.env.BENCH_EXPECTED_RESULTS, 'utf8').trimEnd().split('\n')
        .map(line => { const [project, id, status] = line.split('\t'); return [project + '\t' + id, status]; }));
      for (const [id, row] of rows) for (const project of PROJECTS) {
        const status = row[project];
        if (status === undefined) continue;
        const recorded = expected.get(project + '\t' + id);
        if (recorded !== (status === 'n/a' ? 'skipped' : status === 'pass' || status === 'unsupported' ? 'passed' : 'failed')) {
          interactionErrors.push('Blob outcome disagrees with shard receipt: ' + project + ' ' + id);
        }
        expected.delete(project + '\t' + id);
      }
      if (expected.size) interactionErrors.push('Merged blobs omitted ' + expected.size + ' shard outcomes');
    }
    if (result && result.status !== 'passed') interactionErrors.push('Playwright run ended with status ' + result.status);
    if (interactionErrors.length) {
      interactionErrors.forEach(error => console.log(error));
      return {status: 'failed'};
    }
    // Mutation runs skip golden-file comparison, but never selected assertion checks
    // or an explicitly requested complete run.
    const skipComparison = process.env.BENCH_NO_COMPARE === '1';
    const requireComplete = process.env.BENCH_UPDATE === '1' || process.env.BENCH_REQUIRE_COMPLETE === '1'
      || process.env.BENCH_REQUIRE_98 === '1';
    if (skipComparison && !requireComplete) return;
    let recorded = '';
    try { recorded = readFileSync(RECORD, 'utf8'); } catch { /* reported below */ }
    const before = new Map(recorded.split('\n').slice(1).filter(Boolean).map(line => [line.split('\t')[0], line]));
    const missingCases = [...before.keys()].filter(id => !this.rows.has(id));
    if (!rows.length || rows.length < before.size || missingCases.length || !this.interactions.complete()
        || rows.some(([, row]) => PROJECTS.some(name => row[name] === undefined))) {
      if (requireComplete) {
        console.log('Incomplete run: every recorded case must run in every project. Recorded results were not changed.');
        if (missingCases.length) console.log('Missing recorded cases: ' + missingCases.join(', '));
        return {status: 'failed'};
      }
      console.log('Partial run: recorded results were not compared.');
      return;
    }
    // Machine-readable residual list comes from this execution, never a manually edited status column.
    const output = new URL('./target/qualification/', import.meta.url);
    mkdirSync(output, {recursive: true});
    writeFileSync(new URL('pairs.tsv', output), this.interactions.pairTable());
    writeFileSync(new URL('summary.json', output), JSON.stringify({total: 6328, target: QUALIFICATION_TARGET,
      commit: process.env.BENCH_COMMIT, source: process.env.BENCH_SOURCE, inventory: process.env.BENCH_INVENTORY,
      tools: process.env.BENCH_TOOLS, run: process.env.BENCH_RUN, build: process.env.BENCH_BUILD,
      ...this.interactions.counts()}, null, 2) + '\n');
    if (process.env.BENCH_REQUIRE_98 === '1' && (this.interactions.counts().qualified < QUALIFICATION_TARGET
        || [...this.interactions.pairs.values()].some(pair => pair.applicability === 'unassessed'))) {
      console.log('R-27 qualification failed: at least ' + QUALIFICATION_TARGET + ' of 6328 pairs must qualify.');
      return {status: 'failed'};
    }
    if (skipComparison) return;
    if (process.env.BENCH_UPDATE === '1') {
      writeFileSync(RECORD, table);
      writeFileSync(INTERACTIONS, this.interactions.table());
      console.log('Recorded case and interaction results in docs/evidence/.');
      return;
    }
    const changes = [];
    for (const [id, row] of rows) {
      const now = line(id, row);
      if (before.get(id) !== now) changes.push((before.get(id) || id + '\t(new)').replaceAll('\t', ' ') + '  ->  ' + now.replaceAll('\t', ' '));
    }
    let recordedInteractions = '';
    try { recordedInteractions = readFileSync(INTERACTIONS, 'utf8'); } catch { /* comparison fails below */ }
    if (recordedInteractions !== this.interactions.table()) {
      changes.push('docs/evidence/interaction-results.tsv differs from the executed interaction assertions');
    }
    if (changes.length) {
      console.log('\nResults differ from docs/evidence/conformance-results.tsv:');
      changes.forEach(change => console.log('  ' + change));
      console.log('If the change is intended, rerun with BENCH_UPDATE=1 and review the file.');
      return {status: 'failed'};
    }
    console.log('Results match docs/evidence/conformance-results.tsv and interaction-results.tsv.');
  }
}
