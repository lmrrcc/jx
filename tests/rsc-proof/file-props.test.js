import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement as h} from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {FileViewer as JavaFile} from './client/target/jx/references/ssr/counter-client.mjs';
import {FileViewer as ReferenceFile} from './reference-client.js';
import {filePropsElement} from './client/target/browser/application.js';

const file = (bytes = [0,255,128,65]) => new File([new Uint8Array(bytes)], 'report<&>.bin',
  {type:'application/octet-stream',lastModified:123});
const payload = () => ({blob:file(),name:'report<&>.bin',modified:123});
const envelope = value => ({__jxClient:'file.client.v1',__jxSchema:'file-props.v1',
  __jxDataSchema:'file-label.v1',__jxProps:'alpha',__jxSlots:[
    {name:'attachment',kind:'FILE',id:'',input:'32',output:'native-file.v1',value}
  ]});

test('native and Java File props render the same metadata without reading bytes', () => {
  for (const bytes of [[],[0,255,128,65]]) {
    const source = file(bytes);
    source.arrayBuffer = () => { throw new Error('Must not read bytes during render'); };
    const attachment = {blob:source,name:source.name,modified:source.lastModified};
    assert.equal(renderToStaticMarkup(h(JavaFile,envelope(attachment))),
      renderToStaticMarkup(h(ReferenceFile,{label:'alpha',attachment})));
    assert.equal(renderToStaticMarkup(filePropsElement(JavaFile,source,false)),
      renderToStaticMarkup(h(ReferenceFile,{label:'alpha',attachment})));
  }
  for (const modified of [-9007199254740991,9007199254740991]) {
    const attachment = {...payload(),modified};
    assert.equal(renderToStaticMarkup(h(JavaFile,envelope(attachment))),
      renderToStaticMarkup(h(ReferenceFile,{label:'alpha',attachment})));
  }
});

test('File metadata and intrinsic Blob brand are validated before the data codec and without accessors', () => {
  let reads = 0;
  for (const change of [
    value => value.__jxSlots[0].input = '33',
    value => value.__jxSlots[0].output = 'other-file.v1',
    value => value.__jxSlots[0].value = null,
    value => value.__jxSlots[0].value.blob = {size:4,type:'application/octet-stream'},
    value => value.__jxSlots[0].value.blob = new Blob([new Uint8Array(33)]),
    value => value.__jxSlots[0].value.name = 'x'.repeat(1025),
    value => value.__jxSlots[0].value.modified = Number.MAX_SAFE_INTEGER + 1,
    value => value.__jxSlots[0].value.extra = true,
    value => Object.defineProperty(value.__jxSlots[0].value,'blob',{get() { reads++; return file(); }})
  ]) {
    const props = envelope(payload());
    props.__jxProps = 'invalid label!'; change(props);
    assert.throws(() => JavaFile(props), /Native props contract differs|native file|native props envelope|native props field|native props accessors|Illegal invocation|Value of "this" must be of type Blob/i);
  }
  assert.equal(reads,0);
  assert.throws(() => JavaFile({...envelope(payload()),__jxProps:'invalid label!'}), /Invalid file label/,
    'valid native layout reaches the actual Java data decoder');
});

test('decoded envelopes cannot mutate and sender admission rejects oversized or unbound file handles', () => {
  const attachment = payload();
  renderToStaticMarkup(h(JavaFile,envelope(attachment)));
  attachment.name = 'changed';
  assert.throws(() => renderToStaticMarkup(h(JavaFile,envelope(attachment))), /Native file payload changed after decoding/);
  for (const value of [{name:'fake',size:0},new Blob([])])
    assert.throws(() => filePropsElement(JavaFile,value,false));
  assert.throws(() => renderToStaticMarkup(filePropsElement(JavaFile,file(new Array(33).fill(0)),false)), /Native file metadata or size exceeds its contract/);
  assert.throws(() => renderToStaticMarkup(filePropsElement(JavaFile,null,true)), /Native File slots require a framework native File handle/);
  assert.match(renderToStaticMarkup(filePropsElement(JavaFile,file(new Array(32).fill(0)),false)), /data-testid="file-size">32</);
  assert.match(renderToStaticMarkup(filePropsElement(JavaFile,file(),false)), /report&lt;&amp;&gt;.bin/);
});
