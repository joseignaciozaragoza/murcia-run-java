#!/usr/bin/env python3
"""Aplica la configuración propia de MurciaRun a la plataforma Android generada por Capacitor.

Uso: configure-android.py <carpeta android> <versionName> <versionCode>
Es idempotente. No toca la firma.
"""
import re
import sys
from pathlib import Path

APP_ID = "ca-app-pub-8165768684421783~6395754357"
AD_ID = "com.google.android.gms.permission.AD_ID"
ADS_META = "com.google.android.gms.ads.APPLICATION_ID"

android, version_name, version_code = Path(sys.argv[1]), sys.argv[2], int(sys.argv[3])
main = android / "app/src/main"


def edit(path, change):
    path.write_text(change(path.read_text(encoding="utf-8")), encoding="utf-8")


def require(text, marker, where):
    if marker not in text:
        raise SystemExit(f"No se encuentra {marker!r} en {where}")


def manifest(text):
    require(text, "</application>", "AndroidManifest.xml")
    text = re.sub(r"^[ \t]*\\n[ \t]*\n", "", text, flags=re.M)  # resto literal de versiones anteriores
    text = re.sub(rf'[ \t]*<meta-data[^>]*{re.escape(ADS_META)}[^>]*/>\n?', "", text)
    text = text.replace("</application>", f'    <meta-data android:name="{ADS_META}" android:value="{APP_ID}" />\n    </application>', 1)
    if AD_ID not in text:
        text = text.replace("<application", f'<uses-permission android:name="{AD_ID}" />\n    <application', 1)
    return text


def strings(text):
    return re.sub(r'<string name="(app_name|title_activity_main)">[^<]*</string>', r'<string name="\1">MurciaRun</string>', text)


def styles(text):
    require(text, 'name="AppTheme.NoActionBar"', "styles.xml")
    text = text.replace('parent="Theme.AppCompat.DayNight.NoActionBar"', 'parent="Theme.AppCompat.Light.NoActionBar"')
    if "android:windowBackground" not in text:
        text = re.sub(
            r'(<style name="AppTheme\.NoActionBar"[^>]*>)',
            r'\1\n        <item name="android:windowBackground">#F5F7F3</item>', text)
    return text


def gradle(text):
    require(text, "    buildTypes {\n", "app/build.gradle")
    text, names = re.subn(r"versionName ['\"][^'\"]+['\"]", f"versionName '{version_name}'", text)
    text, codes = re.subn(r"versionCode \d+", f"versionCode {version_code}", text)
    if names != 1 or codes != 1:
        raise SystemExit("No se pudo fijar la versión en app/build.gradle")
    if 'applicationIdSuffix ".debug"' not in text:
        text = text.replace("    buildTypes {\n", '    buildTypes {\n        debug { applicationIdSuffix ".debug" }\n', 1)
    return text


edit(main / "AndroidManifest.xml", manifest)
edit(main / "res/values/strings.xml", strings)
edit(main / "res/values/styles.xml", styles)
edit(android / "app/build.gradle", gradle)

# Sin modo inmersivo: SystemBars de Capacitor 8 gestiona los márgenes del sistema.
(main / "java/com/murciarun/myapp/MainActivity.java").write_text(
    "package com.murciarun.myapp;\n\nimport com.getcapacitor.BridgeActivity;\n\npublic class MainActivity extends BridgeActivity {}\n",
    encoding="utf-8")
print(f"Android configurado: MurciaRun {version_name} ({version_code})")
