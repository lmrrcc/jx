import {test} from 'node:test';
import assert from 'node:assert/strict';
import {mkdtempSync, readFileSync, rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import ShardReport from './shard-report.js';

const first = {title: 'first: combined behavior', parent: {project: () => ({name: 'jx'})}};
const second = {title: 'second: combined behavior', parent: {project: () => ({name: 'reference'})}};
const flags = ['BENCH_RECEIPT', 'BENCH_DISCOVER_ONLY', ...['BUILD', 'RUN', 'COMMIT', 'INVENTORY', 'SOURCE', 'TOOLS', 'SHARD'].map(name => 'BENCH_' + name)];

for (const scenario of [
  {name: 'complete shard writes its selected tests, outcomes and provenance'},
  {name: 'missing outcome fails', missing: true, failed: true},
  {name: 'duplicate outcome fails', duplicate: true, failed: true},
  {name: 'retry cannot hide the first attempt', retry: 1, failed: true},
  {name: 'cancelled shard fails', status: 'interrupted', failed: true},
  {name: 'infrastructure error fails even after passing tests', error: true, failed: true},
  {name: 'duplicate selected test fails', repeated: true, failed: true},
  {name: 'discovery records the selected suite without claiming execution', discovery: true}
]) test(scenario.name, t => {
  const directory = mkdtempSync(join(tmpdir(), 'jx-shard-reporter-'));
  const previous = Object.fromEntries(flags.map(key => [key, process.env[key]]));
  t.after(() => {
    for (const key of flags) {
      if (previous[key] === undefined) delete process.env[key];
      else process.env[key] = previous[key];
    }
    rmSync(directory, {recursive: true, force: true});
  });
  for (const flag of flags) process.env[flag] = 'fixture';
  process.env.BENCH_RECEIPT = join(directory, 'receipt.tsv');
  process.env.BENCH_SHARD = '1/8';
  process.env.BENCH_DISCOVER_ONLY = scenario.discovery ? '1' : '0';
  const report = new ShardReport();
  report.onBegin({}, {allTests: () => scenario.repeated ? [first, second, first] : [first, second]});
  if (!scenario.discovery) {
    report.onTestEnd(first, {status: 'passed', retry: scenario.retry || 0});
    if (scenario.duplicate) report.onTestEnd(first, {status: 'passed', retry: 0});
    if (!scenario.missing) report.onTestEnd(second, {status: 'passed', retry: 0});
    if (scenario.error) report.onError({message: 'Worker died after its last marker'});
  }
  const result = report.onEnd({status: scenario.status || 'passed'});
  assert.equal(result?.status, scenario.failed ? 'failed' : undefined);
  const receipt = readFileSync(process.env.BENCH_RECEIPT, 'utf8');
  assert.match(receipt, /selected\tjx\tfirst\n/);
  if (scenario.discovery) assert.doesNotMatch(receipt, /result\t|status\tpassed/);
  else if (scenario.failed) assert.doesNotMatch(receipt, /status\tpassed\n/);
  else {
    assert.match(receipt, /shard\t1\/8\n/);
    assert.match(receipt, /result\tjx\tfirst\tpassed\n/);
    assert.throws(() => report.onEnd({status: 'passed'}), /EEXIST/);
  }
});
