import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.murciarun.myapp',
  appName: 'MurciaRun',
  webDir: 'public',
  plugins: {
    // Iconos oscuros en las barras del sistema: la aplicación tiene fondo claro.
    SystemBars: { insetsHandling: 'css', style: 'LIGHT' }
  }
};

export default config;
