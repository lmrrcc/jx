const path = require('node:path');
const ReactFlightWebpackPlugin = require('react-server-dom-webpack/plugin');
const references = require('./client/target/jx/references/config.cjs');
references.verify();
const counter = references.clientModules.find(entry => entry.id === 'counter-client');
if (!counter) throw new Error('Missing generated counter module');
module.exports = {
  mode: 'development',
  context: __dirname,
  entry: './browser-entry.js',
  output: {path: path.join(__dirname, 'target/site'), filename: 'application.js', publicPath: '/assets/', clean: true},
  devtool: 'source-map',
  plugins: [new ReactFlightWebpackPlugin({isServer: false,
    clientReferences: [counter.file, path.join(__dirname, 'reference-client.js')]})],
  performance: {hints: false}
};
