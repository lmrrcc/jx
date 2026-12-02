import {test, expect} from './bench.js';

test('event-files: captured input drop and clipboard files retain identity and bytes after the live source changes', async ({page, open}) => {
  await open('event-files');
  const selection = page.getByTestId('event-file-selection');
  const result = page.getByTestId('event-file-result');
  const input = page.getByLabel('Selected files');
  const target = page.getByTestId('file-drop');
  const read = async expected => {
    await page.getByRole('button', {name: 'Read captured files', exact: true}).click();
    await expect(result).toHaveText(expected);
  };
  await page.getByRole('button', {name: 'Inspect empty file sources', exact: true}).click();
  await expect(result).toHaveText('empty=0/0;negative=true/true');
  expect(await page.getByLabel('Named files control').evaluate(node => node.form.files === node)).toBe(true);
  await page.getByRole('button', {name: 'Inspect form file sources', exact: true}).click();
  await expect(result).toHaveText('form=0/0');
  await input.setInputFiles([
    {name: 'same.bin', mimeType: 'application/octet-stream', buffer: Buffer.from([0, 128, 255])},
    {name: 'same.bin', mimeType: 'application/octet-stream', buffer: Buffer.from([7, 8])}
  ]);
  await expect(selection).toHaveText(/^input:2;same=true;previous=false;immutable=true\|same.bin:application\/octet-stream:3:\d+\|same.bin:application\/octet-stream:2:\d+$/);
  await input.evaluate(node => { node.value = ''; });
  expect(await input.evaluate(node => node.files.length)).toBe(0);
  await read('same.bin=0,128,255|same.bin=7,8');

  const prevented = await target.evaluate(node => {
    const transfer = new DataTransfer();
    const file = new File([new Uint8Array([9, 0, 255])], 'dropped.bin', {type: 'application/octet-stream', lastModified: -42});
    const read = file.arrayBuffer;
    globalThis.__eventFileReads = 0;
    Object.defineProperty(file, 'arrayBuffer', {value() { globalThis.__eventFileReads++; return read.call(this); }});
    transfer.items.add(file);
    globalThis.__eventFile = file;
    const event = new DragEvent('drop', {dataTransfer: transfer, bubbles: true, cancelable: true});
    node.dispatchEvent(event);
    transfer.items.clear();
    return {prevented: event.defaultPrevented, remaining: transfer.files.length};
  });
  expect(prevented).toEqual({prevented: true, remaining: 0});
  await expect(selection).toHaveText('drop:1;same=true;previous=false;immutable=true|dropped.bin:application/octet-stream:3:-42');
  expect(await page.evaluate(() => globalThis.__eventFileReads)).toBe(0);
  await read('dropped.bin=9,0,255');
  expect(await page.evaluate(() => globalThis.__eventFileReads)).toBe(1);

  expect(await target.evaluate(node => {
    const transfer = new DataTransfer();
    transfer.items.add(globalThis.__eventFile);
    const event = new ClipboardEvent('paste', {clipboardData: transfer, bubbles: true, cancelable: true});
    node.dispatchEvent(event);
    transfer.items.clear();
    delete globalThis.__eventFile;
    return event.defaultPrevented;
  })).toBe(true);
  await expect(selection).toHaveText('paste:1;same=true;previous=true;immutable=true|dropped.bin:application/octet-stream:3:-42');
  expect(await page.evaluate(() => globalThis.__eventFileReads)).toBe(1);
  await read('dropped.bin=9,0,255');

  await target.evaluate(node => {
    const transfer = new DataTransfer();
    for (let i = 0; i < 5; i++) transfer.items.add(new File(['x'], 'excess-' + i));
    node.dispatchEvent(new DragEvent('drop', {dataTransfer: transfer, bubbles: true, cancelable: true}));
  });
  await expect(selection).toHaveText('rejected:count');
  await read('dropped.bin=9,0,255');

  expect(await target.evaluate(node => {
    const frame = document.createElement('iframe');
    document.body.append(frame);
    try {
      const transfer = new frame.contentWindow.DataTransfer();
      transfer.items.add(new frame.contentWindow.File([new Uint8Array([42])], 'foreign.bin', {lastModified: 42}));
      const foreign = !(transfer.files instanceof FileList);
      node.dispatchEvent(new DragEvent('drop', {dataTransfer: transfer, bubbles: true, cancelable: true}));
      globalThis.__eventFileFrame = frame;
      return foreign;
    } catch (error) { frame.remove(); throw error; }
  })).toBe(true);
  await expect(selection).toHaveText('drop:1;same=true;previous=false;immutable=true|foreign.bin::1:42');
  await read('foreign.bin=42');
  await page.evaluate(() => { globalThis.__eventFileFrame.remove(); delete globalThis.__eventFileFrame; });

  for (const timestamp of [Number.MAX_SAFE_INTEGER, -Number.MAX_SAFE_INTEGER]) {
    await target.evaluate((node, modified) => {
      const transfer = new DataTransfer();
      transfer.items.add(new File([new Uint8Array([1])], 'timestamp.bin', {lastModified: modified}));
      node.dispatchEvent(new DragEvent('drop', {dataTransfer: transfer, bubbles: true, cancelable: true}));
    }, timestamp);
    await expect(selection).toHaveText('drop:1;same=true;previous=false;immutable=true|timestamp.bin::1:' + timestamp);
    await read('timestamp.bin=1');
  }

  await input.setInputFiles([{name: 'large.bin', mimeType: 'application/octet-stream', buffer: Buffer.alloc(17, 65)}]);
  await expect(selection).toContainText('input:1;same=true;previous=false;immutable=true|large.bin:application/octet-stream:17:');
  await read('rejected:read');
  await input.setInputFiles([]);
  await expect(selection).toHaveText('input:0;same=true;previous=false;immutable=false');
  await read('empty');
});
