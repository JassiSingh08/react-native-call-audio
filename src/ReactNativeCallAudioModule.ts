import { NativeModule, requireNativeModule } from 'expo';

declare class ReactNativeCallAudioModule extends NativeModule<{}> {}

export default requireNativeModule<ReactNativeCallAudioModule>('ReactNativeCallAudio');
