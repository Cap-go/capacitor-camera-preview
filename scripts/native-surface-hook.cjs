#!/usr/bin/env node
// Adds Native Surface to the app build when capacitor.config sets plugins.CameraPreview.nativeSurface to true.
require('@capgo/capacitor-native-surface/scripts/capacitor-hook.cjs').runCli({
  pluginRoot: require('node:path').resolve(__dirname, '..'),
  pluginName: 'CameraPreview',
  configKey: 'CameraPreview',
});
