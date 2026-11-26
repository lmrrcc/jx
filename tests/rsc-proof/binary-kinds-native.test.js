import {test} from 'node:test';
import assert from 'node:assert/strict';
import {PassThrough,Readable} from 'node:stream';
import {renderToPipeableStream} from 'react-server-dom-webpack/server.node';
import {createFromReadableStream} from 'react-server-dom-webpack/client.node';

test('native Flight retains each declared binary kind, exact bit patterns and repeated object aliases',async()=>{
  const values={
    int8:new Int8Array([-128,0,127]),clamped:new Uint8ClampedArray([0,128,255]),
    int16:new Int16Array([-32768,0,32767]),uint16:new Uint16Array([0,32768,65535]),
    int32:new Int32Array([-2147483648,0,2147483647]),uint32:new Uint32Array([0,2147483648,4294967295]),
    float32:new Float32Array([-0,NaN,Infinity,-Infinity,Math.fround(1/3)]),
    float64:new Float64Array([-0,NaN,Infinity,-Infinity,1/3]),
    bigint64:new BigInt64Array([-(1n<<63n),0n,(1n<<63n)-1n]),
    biguint64:new BigUint64Array([0n,1n<<63n,(1n<<64n)-1n]),
    data:new DataView(new Uint8Array([99,9,8,7,6,99]).buffer,1,4)
  };
  const source={values,aliases:{...values}};
  const output=new PassThrough(),errors=[];
  const renderer=renderToPipeableStream(source,{}, {onError:error=>{errors.push(error.message);return 'BINARY_KINDS';}});
  const root=createFromReadableStream(Readable.toWeb(output),{
    serverConsumerManifest:{moduleMap:{},serverModuleMap:null,moduleLoading:null}});
  renderer.pipe(output);
  try {
    const result=await root;
    for(const [name,original] of Object.entries(values)){
      const value=result.values[name];
      assert.equal(Object.getPrototypeOf(value),Object.getPrototypeOf(original),name+' native kind');
      assert.equal(value,result.aliases[name],name+' repeated native alias');
      assert.deepEqual(new Uint8Array(value.buffer,value.byteOffset,value.byteLength),
        new Uint8Array(original.buffer,original.byteOffset,original.byteLength),name+' exact bytes');
      if(!(original instanceof DataView)){
        assert.equal(value.length,original.length);
        for(let index=0;index<original.length;index++)assert.ok(Object.is(value[index],original[index]),name+' element '+index);
      }
    }
    assert.deepEqual([...new Uint8Array(result.values.data.buffer,result.values.data.byteOffset,result.values.data.byteLength)],[9,8,7,6]);
    assert.deepEqual(errors,[]);
  } finally {renderer.abort();output.destroy();}
});
