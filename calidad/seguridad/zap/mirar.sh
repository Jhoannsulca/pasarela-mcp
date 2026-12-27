#!/bin/bash
# Revisión pasiva: navega un sitio y mira sus respuestas, sin enviar ataques.
set -euo pipefail
if [ "$OBJETIVO" != "http://panel:8080" ] && [ -z "${AUTORIZACION:-}" ]; then
  echo "Falta AUTORIZACION: escribe el código o la fecha del permiso firmado para revisar $OBJETIVO."
  echo "Plantilla: calidad/metodologia/autorizacion.md"
  exit 2
fi
echo "Destino: $OBJETIVO. Autorización: ${AUTORIZACION:-demostración propia}"
zap-baseline.py -t "$OBJETIVO" -m 1 -I -r pasiva.html -J pasiva.json
