import {main} from '../server/target/actions/application.js';
import {verifiedContext} from './context.js';
main([]);
const api = globalThis.__jxServerActions;
const created = api.create(verifiedContext);
export const describe = created.describe;
const {describe: metadataHelper, ...handlers} = created;
export const runtime = Object.freeze({...handlers, render: api.render, renderNative: api.renderNative});
