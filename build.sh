#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

export MSYS2_ARG_CONV_EXCL='*'

rm -rf build/classes
mkdir -p build/classes

find src -name "*.java" > build/sources.txt
javac -encoding UTF-8 --release 17 -cp lib/spigot-api.jar -d build/classes @build/sources.txt

cp src/plugin.yml src/config.yml build/classes/

jar cf build/CraftCases-1.0.0.jar -C build/classes .

ls -la build/CraftCases-1.0.0.jar
