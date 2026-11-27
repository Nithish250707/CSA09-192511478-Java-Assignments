#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && {
  echo "### javac original/FeeWindow.java  (the junior developer's code, expected to FAIL)"
  javac -d out/original original/FeeWindow.java 2>&1
  echo; echo "### javac original2/FeeWindow.java  (same code + URL/USER/PWD constants, to expose the next layer of errors)"
  javac -d out/original2 original2/FeeWindow.java 2>&1
  echo; echo "### repaired design: java FeeDemo"
  javac -d out -cp ../lib/h2-2.2.224.jar src/*.java ../Shot.java && java -cp out:../lib/h2-2.2.224.jar FeeDemo
} > output.txt 2>&1; cat output.txt
