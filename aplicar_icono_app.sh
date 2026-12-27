#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="${1:-.}"
RES_DIR="$ROOT_DIR/app/src/main/res"
MIPMAP_ANYDPI="$RES_DIR/mipmap-anydpi-v26"
DRAWABLE_DIR="$RES_DIR/drawable"
MANIFEST="$ROOT_DIR/app/src/main/AndroidManifest.xml"

mkdir -p "$MIPMAP_ANYDPI" "$DRAWABLE_DIR"

# 1. Fondo adaptativo (oscuro minimalista, combina con #1C273A)
cat <<'EOT' > "$DRAWABLE_DIR/ic_launcher_background.xml"
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#1C273A"
        android:pathData="M0,0h108v108h-108z" />
</vector>
EOT

# 2. Foreground lineal minimalista (campana de alerta + punto de aviso)
cat <<'EOT' > "$DRAWABLE_DIR/ic_launcher_foreground.xml"
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Campana -->
    <path
        android:fillColor="#00000000"
        android:pathData="M54,28C43.5,28 36,35.8 36,46.5V59.5L30.5,66.5C29.4,67.9 30.4,70 32.2,70H75.8C77.6,70 78.6,67.9 77.5,66.5L72,59.5V46.5C72,35.8 64.5,28 54,28Z"
        android:strokeColor="#FFFFFF"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:strokeWidth="4.2" />
    <!-- Badajo -->
    <path
        android:fillColor="#00000000"
        android:pathData="M48.5,75.5C49.6,78.4 51.6,80 54,80C56.4,80 58.4,78.4 59.5,75.5"
        android:strokeColor="#FFFFFF"
        android:strokeLineCap="round"
        android:strokeWidth="4.2" />
    <!-- Indicador de pago en vivo -->
    <circle
        android:fillColor="#10B981"
        android:cx="71"
        android:cy="35"
        android:r="6.5" />
</vector>
EOT

# 3. Adaptive icons (Android 8+)
cat <<'EOT' > "$MIPMAP_ANYDPI/ic_launcher.xml"
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
EOT

cp "$MIPMAP_ANYDPI/ic_launcher.xml" "$MIPMAP_ANYDPI/ic_launcher_round.xml"

# 4. Vincular en AndroidManifest.xml si aún no están
python3 - <<'PY'
from pathlib import Path
import re

p = Path("app/src/main/AndroidManifest.xml")
xml = p.read_text(encoding="utf-8")

app_open_match = re.search(r"<application\b[^>]*>", xml)
if app_open_match:
    tag = app_open_match.group(0)
    if "android:icon=" not in tag:
        tag = tag.replace("<application", '<application\n        android:icon="@mipmap/ic_launcher"', 1)
    if "android:roundIcon=" not in tag:
        tag = tag.replace(
            'android:icon="@mipmap/ic_launcher"',
            'android:icon="@mipmap/ic_launcher"\n        android:roundIcon="@mipmap/ic_launcher_round"',
            1,
        )
    xml = xml[:app_open_match.start()] + tag + xml[app_open_match.end():]
    p.write_text(xml, encoding="utf-8")
    print("AndroidManifest.xml actualizado con ic_launcher.")
PY

echo "Ícono adaptativo generado en: $MIPMAP_ANYDPI"
