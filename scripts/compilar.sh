#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

compilar() {
    local modulo="$1" dependencias="${2:-}" fonte
    local fontes=()
    while IFS= read -r -d '' fonte; do fontes+=("$fonte"); done < <(find "$modulo/src/main/java" -name '*.java' -print0)
    mkdir -p "$modulo/target/classes"
    local flags=()
    if [[ -n "$dependencias" ]]; then flags=(-cp "$dependencias"); fi
    javac --release 17 -encoding UTF-8 "${flags[@]}" -d "$modulo/target/classes" "${fontes[@]}"
}

contratos=contratos/target/classes
banco=banco/target/classes
pedidos=pedidos/target/classes
broker=broker/target/classes
consumidores=consumidores/target/classes
simulador=simulador/target/classes
compilar contratos
compilar banco "$contratos"
compilar pedidos "$contratos:$banco"
compilar broker "$contratos"
compilar consumidores "$contratos:$banco:$broker"
compilar simulador "$contratos:$banco:$pedidos:$broker:$consumidores"
compilar app "$contratos:$banco:$broker:$simulador"
jar --create --file app/target/app-1.0.0.jar --main-class lab.app.Servidor \
    -C "$contratos" lab -C "$banco" lab -C "$pedidos" lab -C "$broker" lab \
    -C "$consumidores" lab -C "$simulador" lab -C app/target/classes lab -C app/src/main/resources web
printf '%s\n' 'Gerado: app/target/app-1.0.0.jar'
