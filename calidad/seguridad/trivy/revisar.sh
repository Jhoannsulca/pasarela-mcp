#!/bin/sh
# Revisa el repositorio y las imágenes ya construidas de la demostración.
# Falla si queda una falla alta o crítica, con corrección disponible, que no esté en aceptadas.yaml.
cd /src || exit 2
aceptadas=calidad/seguridad/trivy/aceptadas.yaml
fallas=0

revisar() { # nombre, tipo, destino, opciones
  nombre=$1; tipo=$2; destino=$3; shift 3
  echo; echo "== $nombre"
  trivy "$tipo" --quiet --format json --output "/informes/dependencias-$nombre.json" --ignorefile "$aceptadas" --show-suppressed "$@" "$destino" || { echo "No se pudo revisar $nombre"; fallas=1; return; }
  trivy convert --quiet --format table --severity HIGH,CRITICAL "/informes/dependencias-$nombre.json"
  trivy "$tipo" --quiet --format json --output /dev/null --ignorefile "$aceptadas" --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 "$@" "$destino" || fallas=1
}

# Las librerías de Java se revisan dentro de las imágenes, tal como se ejecutan. Por eso se omiten los pom.xml.
revisar repositorio fs . --scanners vuln,secret,misconfig --skip-files '**/pom.xml' \
  --skip-dirs '**/node_modules' --skip-dirs '**/target' --skip-dirs '**/dist' --skip-dirs calidad/informes
for servicio in pasarela asistente mock-intranet panel; do
  revisar "$servicio" image "pasarela-mcp-$servicio" --scanners vuln
done
echo
[ "$fallas" = 0 ] && echo "Sin fallas altas o críticas pendientes." || echo "Hay fallas por corregir. Ver calidad/README.md, sección Qué hacer si algo falla."
exit "$fallas"
