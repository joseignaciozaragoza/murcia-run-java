// Punto de entrada del bundle de publicidad (public/admob.bundle.js).
// Solo se descarga dentro de la app Android; la web/PWA nunca lo carga.
// Reconstruir con: npm run build:admob
export {
  AdMob,
  AdmobConsentStatus,
  AdmobConsentDebugGeography,
  BannerAdPluginEvents,
  BannerAdPosition,
  BannerAdSize,
  NativeAdFeed,
  NativeAdPluginEvents,
  NativeAdTemplate
} from '@capacitor-community/admob';
