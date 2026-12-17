#!/usr/bin/env bash
# JDK 21, Python 3, unzip. Run outside production; no GitHub Actions or Gradle required.
set -euo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MODS="$(cd "$HERE/../.." && pwd)"
WORK="${1:-$PWD/qd-manual-build}"
mkdir -p "$WORK"
cd "$WORK"
java -version
javac -version
python3 "$HERE/fetch.py"
unzip -p intermediary.jar mappings/mappings.tiny > inter.tiny
unzip -p yarn.jar mappings/mappings.tiny > yarn.tiny
unzip -p minecraft-server.jar META-INF/versions/1.21.1/server-1.21.1.jar > mc-server-inner.jar
rm -f minecraft-merged.jar mc-intermediary.jar mc-named.jar fabric-api-named.jar cobblemon-named.jar server-classes-inter.jar client-classes-inter.jar
java -cp stitch.jar:tiny-remapper.jar net.fabricmc.stitch.Main mergeJar minecraft-client.jar mc-server-inner.jar minecraft-merged.jar --removeSnowman --syntheticparams
java -Xmx3G -jar tiny-remapper.jar minecraft-merged.jar mc-intermediary.jar inter.tiny official intermediary --ignoreConflicts
java -Xmx3G -jar tiny-remapper.jar mc-intermediary.jar mc-named.jar yarn.tiny intermediary named --ignoreConflicts
java -Xmx3G -jar tiny-remapper.jar fabric-api-classes.jar fabric-api-named.jar yarn.tiny intermediary named mc-intermediary.jar --ignoreConflicts
java -Xmx3G -jar tiny-remapper.jar cobblemon-classes.jar cobblemon-named.jar yarn.tiny intermediary named mc-intermediary.jar fabric-api-classes.jar --ignoreConflicts
rm -rf classes-server classes-client
mkdir classes-server classes-client
CP="mc-named.jar:fabric-api-named.jar:fabric-loader.jar:mixin.jar:cobblemon-named.jar:kotlin-stdlib.jar:$(printf '%s:' lib-*.jar)"
find "$MODS/quantumdungeons/src/main/java" -name '*.java' > server-sources.txt
find "$MODS/quantumdungeonscliente/src/main/java" -name '*.java' > client-sources.txt
javac --release 21 -encoding UTF-8 -proc:none -classpath "$CP" -d classes-server @server-sources.txt
javac --release 21 -encoding UTF-8 -proc:none -classpath "$CP" -d classes-client @client-sources.txt
javac --release 21 -cp tiny-remapper.jar -d . "$HERE/RemapMod.java"
java -Xmx3G -cp .:tiny-remapper.jar RemapMod classes-server server-classes-inter.jar yarn.tiny mc-named.jar fabric-api-named.jar cobblemon-named.jar lib-*.jar
java -Xmx3G -cp .:tiny-remapper.jar RemapMod classes-client client-classes-inter.jar yarn.tiny mc-named.jar fabric-api-named.jar lib-*.jar
python3 "$HERE/package.py" "$MODS"
sha256sum server-standalone.jar client-standalone.jar
