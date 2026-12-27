// Puente nativo simulado de Capacitor para ejecutar el bundle REAL de AdMob en Node.
// No es un dispositivo: sirve para verificar nombres de métodos, enums, orden de llamadas y
// el tratamiento de las respuestas/errores que devuelve el plugin nativo.
const METHODS = ['initialize', 'requestConsentInfo', 'showConsentForm', 'showPrivacyOptionsForm', 'resetConsentInfo',
  'showBanner', 'hideBanner', 'resumeBanner', 'removeBanner', 'startNativeAdFeed', 'destroyNativeAdFeed',
  'loadNativeAd', 'updateNativeAdPlacements', 'removeNativeAd'];

export function installFakeNative(handlers) {
  const calls = [];
  const listeners = new Map();
  globalThis.window = globalThis;
  globalThis.androidBridge = { postMessage() {} };
  globalThis.Capacitor = {
    PluginHeaders: [{
      name: 'AdMob',
      methods: [
        ...METHODS.map(name => ({ name, rtype: 'promise' })),
        { name: 'addListener', rtype: 'callback' },
        { name: 'removeListener', rtype: 'promise' }
      ]
    }],
    Plugins: {},
    nativePromise(plugin, method, options) {
      calls.push({ method, options });
      const handler = handlers[method];
      if (!handler) return Promise.resolve({});
      return Promise.resolve().then(() => handler(options, calls));
    },
    nativeCallback(plugin, method, options, callback) {
      calls.push({ method, options });
      if (method === 'addListener') {
        const id = `cb${listeners.size + 1}`;
        listeners.set(options.eventName, callback);
        return Promise.resolve(id);
      }
      return Promise.resolve();
    },
    isPluginAvailable: name => name === 'AdMob'
  };
  return { calls, emit: (event, data) => listeners.get(event)?.(data), listeners };
}
