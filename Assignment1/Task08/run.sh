#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out *.java && {
  echo "### java FeeDemo (Complete the Code)"; java -cp out FeeDemo
  echo; echo "### java PolymorphismDemo"; java -cp out PolymorphismDemo
} > output.txt && cat output.txt
