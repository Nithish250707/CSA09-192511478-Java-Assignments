#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out/c out/v1 out/v2 && {
  echo "### Complete the Code: complete/Converter.java (lambda style), driven by ConverterDriver"
  javac -d out/c complete/Converter.java src/ConverterDriver.java ../Shot.java && java -cp out/c ConverterDriver complete
  echo; echo "### 5.1 four styles, original requirement (v1)"
  javac -d out/v1 v1/*.java src/ConverterDriver.java ../Shot.java && java -cp out/v1 ConverterDriver v1 ConverterA ConverterB ConverterC ConverterD
  echo; echo "### 5.2 changed requirement: Enter also converts + result in a dialog (v2)"
  javac -d out/v2 v2/*.java src/ConverterDriver.java ../Shot.java && java -cp out/v2 ConverterDriver v2 ConverterA ConverterB ConverterC ConverterD ConverterE
  echo; echo "### 5.2 change effort: lines changed v1 -> v2 (diff, '<' removed + '>' added)"
  for x in A B C D; do printf "  Converter%s: %s lines changed\n" $x "$(diff v1/Converter$x.java v2/Converter$x.java | grep -c '^[<>]')"; done
} > output.txt 2>&1; cat output.txt
