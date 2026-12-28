#!/bin/bash
# Runs the screens on a computer. Needs fonts-roboto-unhinted and libandroid-json-java. Pictures land in out/shots.
set -e
cd "$(dirname "$0")/.."
mkdir -p out/test
javac -nowarn -d out/test -cp /usr/share/java/com.android.json.jar $(find test -name '*.java') src/io/github/frutiferos/clock/{Data,Ui,ClockView,RingView}.java
java -Djava.awt.headless=true -cp out/test:/usr/share/java/com.android.json.jar io.github.frutiferos.clock.Check
