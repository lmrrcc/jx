import {readFileSync} from 'node:fs';
import {SourceMap} from 'node:module';
import {test, expect, sideOf} from './bench.js';

// Decode the map actually served with each captured frame. No reconstructed
// Java stack, private React field, source-name substitution or stack patch.
async function mappedFrames(page, stack, maps) {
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
      // Use the original mapping segment, not findOrigin's interpolation within
      // an emitted JSX call whose generated text is longer than its source tag.
      authored: maps.get(url).findEntry(Number(row) - 1, Number(column) - 1)});
  }
  return result;
}

test('functional-owner-call-sites: distinct and forwarded functional creators retain exact authored positions', async ({page, open}, info) => {
  await open('functional-owner-call-sites');
  const sourcePath = sideOf(info) === 'reference'
    ? '../reference/cases/functional-owner-call-sites.jsx'
    : '../src/main/jx/jx/conformance/cases/FunctionalOwnerCallSites.jx';
  const source = readFileSync(new URL(sourcePath, import.meta.url), 'utf8');
  const sourceName = sourcePath.split('/').at(-1);
  const maps = new Map(), evidence = [];
  for (const id of ['site-first', 'site-second', 'site-retained']) {
    const output = page.getByTestId(id);
    await expect(output).toHaveText('present');
    const stack = await output.getAttribute('title');
    expect(stack).toContain('FunctionalOwnerCallSites');
    expect(stack).not.toContain('CallSiteForwarder');
    const tag = '<DiagnosticOwner id="' + id + '" />';
    const offset = source.indexOf(tag);
    expect(offset).toBeGreaterThanOrEqual(0);
    const prefix = source.slice(0, offset);
    const expected = {file: sourceName, line: prefix.split('\n').length,
      column: offset - prefix.lastIndexOf('\n')};
    evidence.push({id, expected, stack, frames: await mappedFrames(page, stack, maps)});
  }
  await info.attach('functional-owner-call-sites.json', {
    body: JSON.stringify(evidence, null, 2), contentType: 'application/json'
  });
  for (const {id, expected, frames} of evidence) {
    expect.soft(frames.some(({authored}) => authored.originalSource?.endsWith('/' + expected.file)
      && authored.originalLine + 1 === expected.line && authored.originalColumn + 1 === expected.column),
    id + ' must map to its own authored tag: ' + JSON.stringify({expected, frames}, null, 2)).toBe(true);
  }
});
