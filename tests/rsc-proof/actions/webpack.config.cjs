const path = require('node:path');
const ReactFlightWebpackPlugin = require('react-server-dom-webpack/plugin');
const generated = require('../client/target/jx/references/config.cjs');
generated.verify();
const mode = process.env.ACTIONS_MODE || 'production';
if (!['development', 'production'].includes(mode)) throw new Error('Invalid actions runtime mode');
const client = {
  name: 'client', mode, context: __dirname, entry: './browser-entry.js',
  output: {path: path.join(__dirname, '../target/actions-site'), filename: 'application.js', publicPath: '/assets/', clean: true},
  devtool: 'source-map', optimization: {moduleIds: 'named', chunkIds: 'named'},
  plugins: [new ReactFlightWebpackPlugin({isServer: false,
    clientReferences: [...generated.clientModules.map(value => value.file), path.join(__dirname, 'reference-client.js')]})],
  performance: {hints: false}
};
const server = {
  name: 'server', mode, target: 'node', context: __dirname, entry: './serve.js',
  // Node owns the one server-conditioned React dispatcher. Flight itself stays
  // bundled so its public reference loader uses the real webpack module runtime.
  externals: {react: 'commonjs react', 'react-dom': 'commonjs react-dom'},
  resolve: {conditionNames: ['react-server', 'node', 'require', 'default']},
  output: {path: path.join(__dirname, '../target/actions-server'), filename: 'server.cjs', clean: true},
  // decodeAction loads the manifest's original export name dynamically.
  devtool: 'source-map', optimization: {concatenateModules: false, usedExports: false}, performance: {hints: false}
};
const ssr = {
  name: 'ssr', mode, target: 'node', context: __dirname, entry: './ssr-worker.js',
  resolve: {conditionNames: ['node', 'require', 'default']},
  output: {path: path.join(__dirname, '../target/actions-ssr'), filename: 'worker.cjs', clean: true},
  // Flight loads named exports through its manifest; retain that dynamic surface.
  devtool: 'source-map', optimization: {concatenateModules: false, usedExports: false}, performance: {hints: false}
};
module.exports = [client, server, ssr];
