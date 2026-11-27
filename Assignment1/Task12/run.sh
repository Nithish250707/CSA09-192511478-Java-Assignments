#!/bin/bash
cd "$(dirname "$0")" && rm -rf out && mkdir -p out && javac -d out $(find src -name "*.java") && {
  echo "### java -cp out parking.app.ChangeTests   (new requirements)"; java -cp out parking.app.ChangeTests
  echo; echo "### java -cp out parking.app.ParkingTests  (Task 11 regression suite, unchanged)"; java -cp out parking.app.ParkingTests | tail -1
  echo; echo "### diff of Task11/src vs Task12/src"; diff -rq ../Task11/src src | sed 's#\.\./Task11/##'
} > output.txt; cat output.txt