// Reexport the native module. On web, it will be resolved to ReactNativeCallAudioModule.web.ts
// and on native platforms to ReactNativeCallAudioModule.ts
export { default } from './ReactNativeCallAudioModule';
export * from './ReactNativeCallAudio.types';
