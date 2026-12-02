#!/usr/bin/env bash
# Extract Minecraft / Fabric sources into .dev-sources/ so that coding agents can
# search them from a terminal (rg, grep, find) instead of an IDE GUI.
#
# Usage:
#   tools/sources.sh                  # Minecraft + Fabric Loader
#   tools/sources.sh --with-fabric-api  # also every Fabric API module
#   tools/sources.sh --force          # re-extract even if the output exists
#
# The result is intentionally git-ignored: decompiled Minecraft code must never
# be committed to this repository.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="$ROOT/.dev-sources"
WITH_FABRIC_API=0
FORCE=0

for arg in "$@"; do
	case "$arg" in
		--with-fabric-api) WITH_FABRIC_API=1 ;;
		--force) FORCE=1 ;;
		-h|--help) sed -n '2,12p' "$0"; exit 0 ;;
		*) echo "unknown argument: $arg" >&2; exit 2 ;;
	esac
done

# Versions are read from gradle.properties so the script can never drift from the build.
prop() { grep -E "^$1=" "$ROOT/gradle.properties" | head -1 | cut -d= -f2-; }
MC_VERSION="$(prop minecraft_version)"
LOADER_VERSION="$(prop loader_version)"
FABRIC_API_VERSION="$(prop fabric_api_version)"
FABRIC_MAVEN="https://maven.fabricmc.net"

say() { printf '  %s\n' "$*"; }

locate_mc_sources() {
	local jar
	jar="$(find "$ROOT/.gradle/loom-cache/minecraftMaven" -name "minecraft-common-*-sources.jar" 2>/dev/null | head -1)"
	if [ -z "$jar" ]; then
		echo "Minecraft sources not found. Run './gradlew genSources' first." >&2
		exit 1
	fi
	printf '%s\n' "$jar"
}

extract() { # <jar> <target-dir>
	mkdir -p "$2"
	unzip -q -o "$1" -d "$2"
}

echo "==> Extracting Minecraft $MC_VERSION sources"
COMMON_JAR="$(locate_mc_sources)"
CLIENT_JAR="$(find "$ROOT/.gradle/loom-cache/minecraftMaven" -name "minecraft-clientOnly-*-sources.jar" 2>/dev/null | head -1)"

if [ "$FORCE" = "1" ] || [ ! -d "$OUT/minecraft/common" ]; then
	extract "$COMMON_JAR" "$OUT/minecraft/common"
	say "common: $(find "$OUT/minecraft/common" -name '*.java' | wc -l | tr -d ' ') files"
else
	say "common: already extracted (use --force to redo)"
fi

if [ -n "$CLIENT_JAR" ] && { [ "$FORCE" = "1" ] || [ ! -d "$OUT/minecraft/client" ]; }; then
	extract "$CLIENT_JAR" "$OUT/minecraft/client"
	say "client: $(find "$OUT/minecraft/client" -name '*.java' | wc -l | tr -d ' ') files"
fi

fetch_sources() { # <maven-path-without-extension> <target-dir>
	local url="$FABRIC_MAVEN/$1-sources.jar"
	local tmp="$OUT/.download.tmp.jar"
	if curl -fsSL -m 120 -o "$tmp" "$url"; then
		extract "$tmp" "$2"
		rm -f "$tmp"
	else
		rm -f "$tmp"
		echo "  ! could not download $url" >&2
	fi
}

echo "==> Extracting Fabric Loader $LOADER_VERSION sources"
if [ "$FORCE" = "1" ] || [ ! -d "$OUT/deps/fabric-loader" ]; then
	fetch_sources "net/fabricmc/fabric-loader/$LOADER_VERSION/fabric-loader-$LOADER_VERSION" "$OUT/deps/fabric-loader"
fi

if [ "$WITH_FABRIC_API" = "1" ]; then
	echo "==> Extracting Fabric API $FABRIC_API_VERSION module sources"
	POM="$OUT/.fabric-api.pom"
	curl -fsSL -m 120 -o "$POM" "$FABRIC_MAVEN/net/fabricmc/fabric-api/fabric-api/$FABRIC_API_VERSION/fabric-api-$FABRIC_API_VERSION.pom"
	# <artifactId>fabric-xxx</artifactId><version>y</version> pairs, one per module
	python - "$POM" > "$OUT/.fabric-api-modules.txt" <<'PY'
import re, sys
pom = open(sys.argv[1], encoding="utf-8").read()
for art, ver in re.findall(r"<artifactId>([^<]+)</artifactId>\s*<version>([^<]+)</version>", pom):
    print(f"{art}\t{ver}")
PY
	while IFS=$'\t' read -r artifact version; do
		artifact="${artifact%$'\r'}"
		version="${version%$'\r'}"
		[ -n "$artifact" ] || continue
		dir="$OUT/deps/fabric-api/$artifact"
		[ "$FORCE" = "1" ] || [ ! -d "$dir" ] || continue
		fetch_sources "net/fabricmc/fabric-api/$artifact/$version/$artifact-$version" "$dir"
	done < "$OUT/.fabric-api-modules.txt"
	rm -f "$POM" "$OUT/.fabric-api-modules.txt"
	say "fabric-api modules: $(find "$OUT/deps/fabric-api" -name '*.java' 2>/dev/null | wc -l | tr -d ' ') files"
fi

echo
echo "Sources ready in $OUT"
say "search classes:  rg -n \"class GameTestHelper\" $OUT/minecraft"
say "search methods:  rg -n \"void onInitializeClient\" $OUT/deps"
