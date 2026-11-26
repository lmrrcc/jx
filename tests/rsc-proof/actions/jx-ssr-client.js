// Separate TeaVM generation for the normal-React SSR worker. No browser entry imports this file.
import {main} from '../client/target/postback-ssr/application.js';
main([]);
export const runtime = globalThis.__jxPostbackSsr;
