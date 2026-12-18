#!/bin/bash
# Comprobaciones que tienen que pasar antes de un PR.
# Se ejecuta desde el hook Stop en sesiones en la nube y en la CI de cada PR (Ubuntu).
# El instalador de Windows no va aquí: lo comprueba build-exe.yml.
set -u
cd "$(dirname "$0")/.." || exit 1

fallos=()

# Datos reales que nunca deben estar en el repo
reales=$(git ls-files | grep -E '\.(mv\.db|pdf)$|^facturas_generadas/|(^|/)\.env' || true)
if [ -n "$reales" ]; then
  echo "Hay archivos con datos reales en el repo:"
  echo "$reales"
  fallos+=("datos reales versionados")
fi

# Compilar y pasar los tests (sin pantalla)
if ! (cd facturas-swing && mvn -B -q -Djava.awt.headless=true test); then
  fallos+=("mvn test")
fi

if [ ${#fallos[@]} -gt 0 ]; then
  echo
  echo "Falló:"
  printf -- '- %s\n' "${fallos[@]}"
  exit 1
fi
echo "Todas las comprobaciones pasan."
