import { registerWebModule, NativeModule } from 'expo';

class ReactNativeCallAudioModule extends NativeModule<{}> {}

export default registerWebModule(ReactNativeCallAudioModule, 'ReactNativeCallAudioModule');
