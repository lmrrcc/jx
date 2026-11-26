import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement as h} from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {FileViewer as JavaFile} from './client/target/jx/references/ssr/counter-client.mjs';
import {FileViewer as ReferenceFile} from './reference-client.js';
import {createdFileElement,maximumFileSize} from './client/target/browser/application.js';

test('Java File construction matches native filename/MIME normalization and exact signed timestamps', () => {
  for (const empty of [false,true]) {
    const native = new File([new Uint8Array(empty?[]:[0,255,128,65])],empty?'':'\ud800report.bin',
      {type:empty?'text/\ninvalid':'TEXT/PLAIN',lastModified:empty?-9007199254740991:-123});
    const expected = renderToStaticMarkup(h(ReferenceFile,{label:'alpha',
      attachment:{blob:native,name:native.name,modified:native.lastModified}}));
    assert.equal(renderToStaticMarkup(createdFileElement(JavaFile,empty?'empty':'binary')),expected);
  }
  assert.match(renderToStaticMarkup(createdFileElement(JavaFile,'max-time')),
    /data-testid="file-modified">9007199254740991</);
});

test('Java File creation rejects invalid sizes and exactness before native numeric conversion', () => {
  assert.equal(maximumFileSize(),8*1024*1024);
  for (const mode of ['above-time','below-time','min-long'])
    assert.throws(()=>createdFileElement(JavaFile,mode),/timestamp must be an exact native safe integer/);
  for (const mode of ['large','name','type'])
    assert.throws(()=>createdFileElement(JavaFile,mode),/creation limit/);
  for (const mode of ['null-bytes','null-name','null-type'])
    assert.throws(()=>createdFileElement(JavaFile,mode),/File contents|File name|File type/);
  assert.match(renderToStaticMarkup(createdFileElement(JavaFile,'binary')),/Typed Flight file/);
});
