import {readFileSync} from 'node:fs';
import {test, expect, sideOf, modeOf} from './bench.js';
import {mappedFrames, compilerPosition} from './owner-map-frames.js';

test('functional-owner-call-sites: distinct and forwarded functional creators retain exact authored positions', async ({page, open}, info) => {
  await open('functional-owner-call-sites');
  const sourcePath = sideOf(info) === 'reference'
    ? '../reference/cases/functional-owner-call-sites.jsx'
    : '../src/main/jx/jx/conformance/cases/FunctionalOwnerCallSites.jx';
  const source = readFileSync(new URL(sourcePath, import.meta.url), 'utf8');
  const sourceName = sourcePath.split('/').at(-1);
  const maps = new Map(), evidence = [];
  for (const id of ['site-first', 'site-second', 'site-retained', 'site-inline-a', 'site-inline-b']) {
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
    const frames = await mappedFrames(page, stack, maps);
    // The lazy harness currently publishes a Java map. Keep its real second stage
    // explicit; it does not attest a composed map in that bundler's output.
    const positions = frames.map(frame => {
      if (sideOf(info) === 'jx' && modeOf(info) === 'lazy'
          && frame.authored.originalSource?.endsWith('/FunctionalOwnerCallSites.java')) {
        return {file: sourceName, ...compilerPosition(frame, maps,
          'jx/conformance/cases/FunctionalOwnerCallSites', source)};
      }
      return {file: frame.authored.originalSource, line: frame.authored.originalLine + 1,
        column: frame.authored.originalColumn + 1};
    });
    evidence.push({id, expected, stack, frames, positions});
  }
  await info.attach('functional-owner-call-sites.json', {
    body: JSON.stringify(evidence, null, 2), contentType: 'application/json'
  });
  for (const {id, expected, frames, positions} of evidence) {
    expect.soft(positions.some(position => (position.file === expected.file || position.file?.endsWith('/' + expected.file))
      && position.line === expected.line && position.column === expected.column),
    id + ' must map to its own authored tag: ' + JSON.stringify({expected, frames, positions}, null, 2)).toBe(true);
  }
  if (sideOf(info) === 'jx' && modeOf(info) !== 'lazy') {
    const published = [...maps.values()].map(value => value.payload)
      .find(value => value.sources.some(name => name.endsWith('/' + sourceName)));
    expect(published, 'served map must contain the authored source').toBeDefined();
    const index = published.sources.findIndex(name => name.endsWith('/' + sourceName));
    expect(published.sources[index]).toMatch(/^jx-src\//);
    expect(published.sourcesContent[index]).toBe(source);
  }
});
