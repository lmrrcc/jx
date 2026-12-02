import {readFileSync} from 'node:fs';
import {test, expect, sideOf} from './bench.js';
import {mappedFrames} from './owner-map-frames.js';

const root = new URL('../', import.meta.url);

/** Compose the real compiler segment selected by the TeaVM Java location. */
function originalJx(javaPosition, source) {
  const relative = 'jx/conformance/cases/NativeFactorySites';
  const java = readFileSync(new URL('target/generated-sources/jx/' + relative + '.java', root), 'utf8');
  const lines = readFileSync(new URL('target/jx/main/' + relative + '.jxmap', root), 'utf8').trimEnd().split('\n');
  expect(lines.shift()).toBe(new URL('src/main/jx/' + relative + '.jx', root).href);
  expect(lines.shift()).toBe('jx-map-v1\t' + source.length);
  const javaLines = java.split('\n');
  expect(javaPosition.originalLine).toBeLessThan(javaLines.length);
  const offset = javaLines.slice(0, javaPosition.originalLine).reduce((sum, line) => sum + line.length + 1, 0)
    + javaPosition.originalColumn;
  const segments = lines.map(line => {
    const [start, length, original, linear] = line.split('\t');
    return {start: Number(start), length: Number(length), original: Number(original), linear: linear === 'true'};
  });
  const segment = segments.find(value => value.start <= offset && offset < value.start + value.length);
  expect(segment, 'TeaVM position must belong to a real compiler mapping segment').toBeDefined();
  const authoredOffset = segment.original + (segment.linear ? offset - segment.start : 0);
  const prefix = source.slice(0, authoredOffset);
  return {line: prefix.split('\n').length, column: authoredOffset - prefix.lastIndexOf('\n'),
    generatedJavaLine: javaPosition.originalLine + 1, segment};
}

test('native-factory-sites: real static creation factories retain distinct mapped positions through forwarding', async ({page, open}, info) => {
  await open('native-factory-sites');
  const javaSide = sideOf(info) === 'jx';
  const source = readFileSync(new URL(javaSide
    ? 'src/main/jx/jx/conformance/cases/NativeFactorySites.jx'
    : 'reference/cases/native-factory-sites.jsx', root), 'utf8');
  const maps = new Map(), evidence = [];
  for (const id of ['factory-first', 'factory-second', 'factory-retained']) {
    const output = page.getByTestId(id);
    await expect(output).toHaveText('present');
    const stack = await output.getAttribute('title');
    expect(stack).toContain('NativeFactoryOwner');
    expect(stack).not.toContain('FactoryForwarder');
    const expectedLine = source.slice(0, source.indexOf('// ' + id)).split('\n').length;
    expect(source.indexOf('// ' + id)).toBeGreaterThanOrEqual(0);
    const frames = await mappedFrames(page, stack, maps);
    const candidates = frames.filter(({authored}) => javaSide
      ? authored.originalSource?.endsWith('/NativeFactorySites.java') || authored.originalSource?.endsWith('/NativeFactorySites.jx')
      : authored.originalSource?.endsWith('/native-factory-sites.jsx'));
    const positions = candidates.map(({authored}) => {
      if (!javaSide) return {line: authored.originalLine + 1, column: authored.originalColumn + 1};
      if (authored.originalSource.endsWith('.java')) return originalJx(authored, source);
      const java = readFileSync(new URL('target/generated-sources/jx/jx/conformance/cases/NativeFactorySites.java', root), 'utf8');
      const declaration = java.indexOf('// ' + id);
      expect(declaration).toBeGreaterThanOrEqual(0);
      return {line: authored.originalLine + 1, column: authored.originalColumn + 1,
        generatedJavaLine: java.slice(0, declaration).split('\n').length};
    });
    evidence.push({id, expectedLine, stack, frames, positions});
  }
  await info.attach('native-factory-sites.json', {body: JSON.stringify(evidence, null, 2), contentType: 'application/json'});
  for (const {id, expectedLine, positions, frames} of evidence) {
    expect.soft(positions.some(position => position.line === expectedLine),
      id + ' must retain its own factory source line: ' + JSON.stringify({expectedLine, positions, frames}, null, 2)).toBe(true);
    if (javaSide) expect.soft(positions.some(position => position.line === expectedLine
      && position.generatedJavaLine !== expectedLine),
    id + ' must compose a genuinely shifted Java position through the compiler map').toBe(true);
  }
  // The experiment claims distinct factory lines. Automatic tag emission and
  // precise tag-column metadata are deliberately not inferred from this proof.
});
