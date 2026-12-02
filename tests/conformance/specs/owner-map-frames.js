import {SourceMap} from 'node:module';
import {readFileSync} from 'node:fs';
import {expect} from './bench.js';

/** Real source-map segments for the captured native stack, without interpolating
 * a generated JSX call's extra columns into its shorter original source tag. */
export async function mappedFrames(page, stack, maps) {
  const result = [];
  for (const line of stack.split('\n')) {
    const match = line.match(/(?:\(|\s)(https?:\/\/[^\s)]+):(\d+):(\d+)\)?$/);
    if (!match) continue;
    const [, url, row, column] = match;
    expect(new URL(url).origin).toBe(new URL(page.url()).origin);
    if (!maps.has(url)) {
      const scriptResponse = await page.request.get(url);
      expect(scriptResponse.ok()).toBe(true);
      const script = await scriptResponse.text();
      const mapping = script.match(/\/\/# sourceMappingURL=([^\r\n]+)/);
      expect(mapping, 'captured script must publish a real source map').not.toBeNull();
      const response = await page.request.get(new URL(mapping[1].trim(), url).href);
      expect(response.ok()).toBe(true);
      maps.set(url, new SourceMap(await response.json()));
    }
    result.push({frame: line.trim(), generated: {url, line: Number(row), column: Number(column)},
      authored: maps.get(url).findEntry(Number(row) - 1, Number(column) - 1)});
  }
  return result;
}

/** Explicit second stage for a bundler that still publishes TeaVM's Java map.
 * Reads the emitted compiler segments and their actual generated/source snapshots;
 * no expected tag offset or fixture line is an input to this composition. */
export function compilerPosition(frame, maps, relative, source) {
  const root = new URL('../', import.meta.url);
  const java = readFileSync(new URL('target/generated-sources/jx/' + relative + '.java', root), 'utf8');
  const payload = maps.get(frame.generated.url).payload;
  const matches = payload.sources.map((name, index) => ({name, index}))
    .filter(({name}) => name.endsWith('/' + relative + '.java'));
  expect(matches).toHaveLength(1);
  expect(payload.sourcesContent[matches[0].index]).toBe(java);
  const lines = readFileSync(new URL('target/jx/main/' + relative + '.jxmap', root), 'utf8').trimEnd().split('\n');
  expect(lines.shift()).toBe(new URL('src/main/jx/' + relative + '.jx', root).href);
  expect(lines.shift()).toBe('jx-map-v1\t' + source.length);
  const javaLines = java.split('\n'), position = frame.authored;
  expect(position.originalLine).toBeGreaterThanOrEqual(0);
  expect(position.originalLine).toBeLessThan(javaLines.length);
  expect(position.originalColumn).toBeGreaterThanOrEqual(0);
  expect(position.originalColumn).toBeLessThanOrEqual(javaLines[position.originalLine].length);
  const offset = javaLines.slice(0, position.originalLine).reduce((sum, line) => sum + line.length + 1, 0)
    + position.originalColumn;
  const segments = lines.map(line => {
    const [start, length, original, linear] = line.split('\t');
    return {start: Number(start), length: Number(length), original: Number(original), linear: linear === 'true'};
  });
  const segment = segments.find(value => value.start <= offset && offset < value.start + value.length);
  expect(segment, 'TeaVM position must belong to a real compiler mapping segment').toBeDefined();
  const authoredOffset = segment.original + (segment.linear ? offset - segment.start : 0);
  expect(authoredOffset).toBeGreaterThanOrEqual(0);
  expect(authoredOffset).toBeLessThanOrEqual(source.length);
  const prefix = source.slice(0, authoredOffset);
  return {line: prefix.split('\n').length, column: authoredOffset - prefix.lastIndexOf('\n'),
    generatedJavaLine: position.originalLine + 1, segment};
}
