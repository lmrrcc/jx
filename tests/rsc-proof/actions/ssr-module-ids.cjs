module.exports = Object.freeze({
  jx: require('../client/target/jx/references/ssr-modules.cjs'),
  reference: require.resolveWeak('./reference-client.js')
});
