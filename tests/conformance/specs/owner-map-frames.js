import {SourceMap} from 'node:module';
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
