import {readFileSync} from 'node:fs';
import {test, expect, sideOf} from './bench.js';
import {mappedFrames} from './owner-map-frames.js';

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
