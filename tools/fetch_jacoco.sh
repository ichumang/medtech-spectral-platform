#!/bin/sh
# Fetch JaCoCo (coverage tool, test-only) from its official GitHub release and
# check the pinned SHA-256 before use. Nothing from it ships in the product.
set -eu 
VER=0.8.12
SHA=35cf2a2b8937659ecbc8d0d3902dfa7f55b7ed2250e82424036a3e1d12462cd7
DIR=build/tools/jacoco
[ -f "$DIR/lib/jacococli.jar" ] && exit 0
mkdir -p "$DIR"
ZIP="$DIR/jacoco-$VER.zip"
if [ -f "/tmp/jacoco-$VER.zip" ]; then cp "/tmp/jacoco-$VER.zip" "$ZIP"; else
  curl -sSL -o "$ZIP" "https://github.com/jacoco/jacoco/releases/download/v$VER/jacoco-$VER.zip"; fi
echo "$SHA  $ZIP" | sha256sum -c - >/dev/null
(cd "$DIR" && unzip -q -o "jacoco-$VER.zip" 'lib/*')
