// Separate TeaVM generation for the normal-React SSR worker. No browser entry imports this file.
import {main} from '../client/target/postback-ssr/application.js';
main([]);
export const PostbackApp = globalThis.__jxPostbackSsr.PostbackApp;
export const pipe = globalThis.__jxPostbackSsr.pipe;
export const web = globalThis.__jxPostbackSsr.web;
