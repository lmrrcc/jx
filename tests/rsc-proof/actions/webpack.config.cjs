const path = require('node:path');
const ReactFlightWebpackPlugin = require('react-server-dom-webpack/plugin');
const client = {
  name: 'client', mode: 'production', context: __dirname, entry: './browser-entry.js',
  output: {path: path.join(__dirname, '../target/actions-site'), filename: 'application.js', publicPath: '/assets/', clean: true},
  devtool: 'source-map', optimization: {moduleIds: 'named', chunkIds: 'named'},
  plugins: [new ReactFlightWebpackPlugin({isServer: false,
    clientReferences: [path.join(__dirname, 'jx-client.js'), path.join(__dirname, 'reference-client.js')]})],
  performance: {hints: false}
};
const server = {
  name: 'server', mode: 'production', target: 'node', context: __dirname, entry: './serve.js',
  // Node owns the one server-conditioned React dispatcher. Flight itself stays
  // bundled so its public reference loader uses the real webpack module runtime.
  externals: {react: 'commonjs react', 'react-dom': 'commonjs react-dom'},
  resolve: {conditionNames: ['react-server', 'node', 'require', 'default']},
  output: {path: path.join(__dirname, '../target/actions-server'), filename: 'server.cjs', clean: true},
  devtool: 'source-map', performance: {hints: false}
};
module.exports = [client, server];
