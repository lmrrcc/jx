// Webpack's documented CommonJS weak resolver, with literal build-owned modules.
module.exports = Object.freeze({
  jx: require('../client/target/jx/references/server-modules.cjs'),
  reference: require.resolveWeak('./reference-actions.js')
});
