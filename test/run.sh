#!/bin/sh
# Unit tests for the parts of QuietTV that don't need Android: the themes, the widgets' words and numbers,
# and the phone app's list of looks. Plain Java, no libraries: needs only Java 17+.
#   sh test/run.sh
set -e
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -nowarn -encoding UTF-8 -d "$out" \
  app/src/com/quiettv/home/Theme.java app/src/com/quiettv/home/WidgetText.java \
  setup-app/src/com/quiettv/setup/Guide.java \
  test/com/quiettv/home/*.java
java -cp "$out" com.quiettv.home.Tests
