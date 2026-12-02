import {test, expect, log} from './bench.js';

test('form-files: native file submissions retain typed order and bounded immutable binary data through pending actions', async ({page, open}) => {
  await open('form-files');
  const files = page.getByLabel('Attachments');
  const submit = page.getByRole('button', {name: 'Read files', exact: true});
  const release = page.getByRole('button', {name: 'Release files', exact: true});
  const result = page.getByTestId('files-result');
  const first = {name: 'first.bin', mimeType: 'application/octet-stream', buffer: Buffer.from([0, 128, 255])};
  const second = {name: 'second.txt', mimeType: 'text/plain', buffer: Buffer.from([65, 66])};
  await files.setInputFiles([first, second]);
  // File timestamps may predate 1970; preserve the native signed millisecond value.
  await files.evaluate(input => {
    const selected = new DataTransfer();
    selected.items.add(new File([input.files[0]], input.files[0].name,
      {type: input.files[0].type, lastModified: -123}));
    selected.items.add(input.files[1]);
    input.files = selected.files;
  });
  const modified = await files.evaluate(input => input.files[0].lastModified);
  expect(modified).toBe(-123);
  // Observe actual native reads. Failure/malformed result branches below are narrow browser-I/O
  // fault injections; React, FormData, File selection, actions and ordinary reads remain real.
  await page.evaluate(() => {
    const original = File.prototype.arrayBuffer;
    globalThis.__fileReads = [];
    File.prototype.arrayBuffer = function() {
      globalThis.__fileReads.push(this.name);
      if (this.name === 'failed.bin') return Promise.reject(new Error('fixture file read failed'));
      if (this.name === 'overlong.bin') return Promise.resolve(new ArrayBuffer(4));
      if (this.name === 'null.bin') return Promise.resolve(null);
      if (this.name === 'object.bin') return Promise.resolve({byteLength: 3});
      if (this.name === 'detached.bin') {
        const buffer = new ArrayBuffer(3);
        structuredClone(buffer, {transfer: [buffer]});
        return Promise.resolve(buffer);
      }
      return original.call(this);
    };
  });
  const snapshot = 'marker=text:before|item=file:first.bin:application/octet-stream:3'
    + '|item=file:second.txt:text/plain:2|item=text:after|item=text:tail|blank=text:|empty=file::application/octet-stream:0';
  await submit.click();
  await expect(page.getByTestId('files-pending')).toHaveText('pending');
  await expect(page.getByTestId('files-status')).toHaveText(snapshot);
  await expect(page.getByTestId('files-shared')).toHaveText('true');
  expect(await log(page)).toEqual(['file snapshot ' + snapshot, 'file queries null:after,tail:true:false:true',
    'file identity true', 'file modified ' + modified, 'file blank true:1']);
  expect(await page.evaluate(() => __fileReads)).toEqual([]);
  // The input's next selection must not mutate the File retained by the pending submission.
  await files.setInputFiles({name: 'replacement.txt', mimeType: 'text/plain', buffer: Buffer.from('changed')});
  await page.getByLabel('Note', {exact: true}).fill('changed');
  await expect(page.getByTestId('files-status')).toHaveText(snapshot);
  await release.click();
  await expect(result).toHaveText('0,128,255;fresh=true;again=0,128,255;second=65,66;empty=0;limited=true;invalid=true,true');
  await expect(page.getByTestId('files-status')).toHaveText('idle');
  await expect(page.getByTestId('files-pending')).toHaveText('idle');
  expect(await page.evaluate(() => __fileReads)).toEqual(['first.bin', 'first.bin', 'second.txt', '']);
  expect(await files.evaluate(input => input.files.length)).toBe(0);

  // Metadata for files beyond the JX read ceiling remains usable; reject before native I/O.
  const oversized = {name: 'large.bin', mimeType: 'application/octet-stream', buffer: Buffer.alloc(8 * 1024 * 1024 + 1)};
  await files.setInputFiles([oversized, second]);
  await submit.click();
  await expect(page.getByTestId('files-status')).toContainText('item=file:large.bin:application/octet-stream:8388609');
  await release.click();
  await expect(result).toHaveText('rejected:limit:size=8388609');
  expect(await page.evaluate(() => __fileReads)).toEqual(['first.bin', 'first.bin', 'second.txt', '']);

  for (const [name, expected] of [['failed.bin', 'rejected:read'], ['overlong.bin', 'rejected:limit:size=3'],
    ['null.bin', 'rejected:read'], ['object.bin', 'rejected:read'], ['detached.bin', 'rejected:read']]) {
    await files.setInputFiles([{...first, name}, second]);
    await submit.click();
    await expect(page.getByTestId('files-pending')).toHaveText('pending');
    await release.click();
    await expect(page.getByTestId('files-pending')).toHaveText('idle', {timeout: 3000});
    // Several failures have the same message: wait for this action's commit before
    // reading its result, so the previous submission cannot be a false witness.
    await expect(result).toHaveText(expected, {timeout: 3000});
  }
  expect(await page.evaluate(() => __fileReads)).toEqual(['first.bin', 'first.bin', 'second.txt', '',
    'failed.bin', 'overlong.bin', 'null.bin', 'object.bin', 'detached.bin']);
  // A failed read must leave the action queue usable for a later independent submission.
  await files.setInputFiles([first, second]);
  await submit.click();
  await expect(page.getByTestId('files-pending')).toHaveText('pending');
  await release.click();
  await expect(result).toHaveText('0,128,255;fresh=true;again=0,128,255;second=65,66;empty=0;limited=true;invalid=true,true');
});
