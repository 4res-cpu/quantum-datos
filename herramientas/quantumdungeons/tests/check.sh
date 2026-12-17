#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
java tests/ParseSources.java src/main/java ../quantumdungeonscliente/src/main/java
javac --release 21 -d "$tmp" tests/AlphaSmoke.java src/main/java/net/quantum/dungeons/boss/Geometria.java src/main/java/net/quantum/dungeons/instance/Dificultad.java src/main/java/net/quantum/dungeons/gear/Rareza.java
java -cp "$tmp" AlphaSmoke

javac --release 21 -encoding UTF-8 -cp "$tmp" -d "$tmp" tests/CombatFxSmoke.java src/main/java/net/quantum/dungeons/boss/CombatFrame.java ../quantumdungeonscliente/src/main/java/net/quantum/dungeons/cliente/CombatFxWire.java
java -cp "$tmp" CombatFxSmoke
javac --release 21 -encoding UTF-8 -cp "$tmp" -d "$tmp" tests/GengarSmoke.java src/main/java/net/quantum/dungeons/instance/GengarClasico.java src/main/java/net/quantum/dungeons/instance/FloorDef.java src/main/java/net/quantum/dungeons/boss/BossDef.java
java -cp "$tmp" GengarSmoke
javac --release 21 -encoding UTF-8 -d "$tmp" tests/RpgSmoke.java src/main/java/net/quantum/dungeons/gear/Reglas.java src/main/java/net/quantum/dungeons/gear/Rareza.java
java -cp "$tmp" RpgSmoke
python3 tests/armaduras_check.py
python3 tests/talismanes_check.py
