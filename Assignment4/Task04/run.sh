#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out/b out/g out/n && {
  echo "### 4.1 buggy/DrawPad.java (as given)"; javac -d out/b buggy/DrawPad.java && java -cp out/b DrawPad
  echo; echo "### 4.2 getgraphics/DrawPad.java (name fixed, still drawing with getGraphics)"; javac -d out/g getgraphics/DrawPad.java ../Shot.java && (cd getgraphics && java -cp ../out/g DrawPad)
  echo; echo "### 4.3 Completed DrawPad (src/DrawPad.java) driven by DrawPadDemo"; javac -d out src/*.java ../Shot.java && java -cp out DrawPadDemo
  echo; echo "### 4.4 javac negative/WithoutOverride.java  (@Override removed, name misspelled)"; javac -d out/n negative/WithoutOverride.java && echo "compiled with NO error or warning - the bug is silent"
  echo; echo "### 4.4 javac negative/WithOverride.java  (@Override kept, name misspelled)"; javac -d out/n negative/WithOverride.java
} > output.txt 2>&1; cat output.txt
