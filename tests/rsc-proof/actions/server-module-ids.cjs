// Webpack's documented CommonJS weak resolver, with literal build-owned modules.
module.exports = Object.freeze({
  jx: require.resolveWeak('./jx-actions.js'),
  reference: require.resolveWeak('./reference-actions.js')
});
