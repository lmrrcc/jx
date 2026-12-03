// Playwright lifecycle adapter only. Java owns orchestration, provenance and aggregation.
import {mkdirSync, writeFileSync} from 'node:fs';
import {dirname} from 'node:path';

export const testKey = test => test.parent.project().name + '\t' + test.title.split(':')[0];

export default class ShardReport {
  constructor() { this.selected = new Set(); this.results = new Map(); this.errors = []; }
  onBegin(config, suite) {
    for (const test of suite.allTests()) {
      const key = testKey(test);
      if (this.selected.has(key)) this.errors.push('Duplicate selected test ' + key);
      this.selected.add(key);
    }
  }
  onError(error) { this.errors.push(error.message || String(error)); }
  onTestEnd(test, result) {
    const key = testKey(test);
    if (!this.selected.has(key) || this.results.has(key) || result.retry) this.errors.push('Unexpected/duplicate result ' + key);
    this.results.set(key, result.status);
  }
  onEnd(result) {
    const file = process.env.BENCH_RECEIPT;
    if (!file) throw new Error('BENCH_RECEIPT must name the run-owned receipt');
    mkdirSync(dirname(file), {recursive: true});
    if (process.env.BENCH_DISCOVER_ONLY === '1') {
      writeFileSync(file, [...this.selected].sort().map(key => 'selected\t' + key).join('\n') + '\n', {flag: 'wx'});
      if (this.errors.length) return {status: 'failed'};
      return;
    }
    if (!this.selected.size || this.results.size !== this.selected.size) this.errors.push('Incomplete shard');
    const status = this.errors.length ? 'failed' : result.status;
    const fields = ['BUILD', 'RUN', 'COMMIT', 'INVENTORY', 'SOURCE', 'TOOLS', 'SHARD'];
    const lines = ['format\tjx-conformance-shard-v1'];
    for (const field of fields) {
      const value = process.env['BENCH_' + field];
      if (!value || /[\t\r\n]/.test(value)) throw new Error('Missing/invalid BENCH_' + field);
      lines.push(field.toLowerCase() + '\t' + value);
    }
    lines.push('status\t' + status);
    for (const key of [...this.selected].sort()) lines.push('selected\t' + key);
    for (const [key, value] of [...this.results].sort(([a], [b]) => a.localeCompare(b))) lines.push('result\t' + key + '\t' + value);
    for (const error of this.errors) lines.push('error\t' + error.replaceAll(/[\t\r\n]/g, ' '));
    writeFileSync(file, lines.join('\n') + '\n', {flag: 'wx'});
    if (status !== 'passed') return {status: 'failed'};
  }
}
