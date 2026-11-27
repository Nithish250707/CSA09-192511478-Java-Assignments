#!/bin/bash
cd "$(dirname "$0")" && rm -rf out && mkdir -p out && javac -d out $(find src -name "*.java") && {
  echo "### java -cp out parking.app.EncapsulationDemo"; java -cp out parking.app.EncapsulationDemo
  echo; echo "### javac -cp out negative/BadAccess.java   (expected to FAIL)"; javac -cp out -d out negative/BadAccess.java 2>&1
} > output.txt; cat output.txt
