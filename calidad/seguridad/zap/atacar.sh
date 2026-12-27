#!/bin/bash
# Ataca la demostración. El destino está fijo a propósito: atacar un sistema sin permiso puede ser un delito (Ley 30096).
set -euo pipefail
token() {
  curl -sf -X POST "http://panel:8080/demo/token?usuario=$1" | sed 's/.*"access_token":"\([^"]*\)".*/\1/'
}
# nora casi no se usa en las pruebas de la web: así el límite de uso por persona no las cruza.
TOKEN_NORA=$(token nora)
TOKEN_ELENA=$(token elena)
[ -n "$TOKEN_NORA" ] && [ -n "$TOKEN_ELENA" ] || { echo "La demostración no responde. Enciéndela con: docker compose up -d --wait"; exit 2; }
umask 077
sed -e "s/{{NORA}}/$TOKEN_NORA/" -e "s/{{ELENA}}/$TOKEN_ELENA/" /zap/laboratorio/plan.yaml > /tmp/plan.yaml
codigo=0
/zap/zap.sh -cmd -silent -autorun /tmp/plan.yaml | sed 's/Bearer [A-Za-z0-9._-]*/Bearer (oculto)/' | tee /tmp/ataque.log || codigo=$?
chmod -R a+rX /informes
# Si ZAP no pudo entrar con el token, solo habría atacado la puerta: no vale como prueba.
if grep -q "Difference in response code" /tmp/ataque.log; then echo "ZAP no pudo entrar a la demostración. El resultado no es válido."; exit 2; fi
exit "$codigo"
