#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="${1:-.}"
PKG_DIR="$ROOT_DIR/app/src/main/java/com/alertaspos/app"

# 1. Nombre visible en Android
cat <<'EOT' > "$ROOT_DIR/app/src/main/res/values/strings.xml"
<resources>
    <string name="app_name">Payme</string>
</resources>
EOT

# 2. Nombre del proyecto en Gradle
if [ -f "$ROOT_DIR/settings.gradle.kts" ]; then
  python3 - <<'PY'
from pathlib import Path
p = Path("settings.gradle.kts")
txt = p.read_text(encoding="utf-8")
txt = txt.replace('rootProject.name = "AlertasPOS"', 'rootProject.name = "Payme"')
p.write_text(txt, encoding="utf-8")
PY
fi

# 3. Textos visibles en UI y notificaciones (manteniendo package y IDs de canal para no romper)
python3 - <<'PY'
from pathlib import Path

replacements = [
    ("app/src/main/java/com/alertaspos/app/ui/AlertasScreen.kt", [
        ('Text("Alertas POS"', 'Text("Payme"'),
    ]),
    ("app/src/main/java/com/alertaspos/app/notifications/RealtimeForegroundService.kt", [
        ('"Alertas POS activo"', '"Payme activo"'),
        ('"Conexión en vivo POS"', '"Conexión en vivo Payme"'),
    ]),
    ("app/src/main/java/com/alertaspos/app/notifications/NotificacionPagoService.kt", [
        ('"Alertas de Pagos POS"', '"Alertas de Pagos Payme"'),
    ]),
    ("app/src/main/java/com/alertaspos/app/ui/BatteryGuideDialog.kt", [
        ("Batería de Alertas POS", "Batería de Payme"),
    ]),
]

for rel, pairs in replacements:
    path = Path(rel)
    if path.exists():
        txt = path.read_text(encoding="utf-8")
        for old, new in pairs:
            txt = txt.replace(old, new)
        path.write_text(txt, encoding="utf-8")
print("Textos actualizados a Payme.")
PY
