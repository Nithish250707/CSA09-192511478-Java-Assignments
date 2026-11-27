#!/bin/bash
# data/ (generated logs and pass files, up to 50 MB) is created at run time and not committed.
cd "$(dirname "$0")" && mkdir -p out/c out && {
  echo "### complete/PassStore.java (Complete the Code)"; javac -d out/c complete/PassStore.java && java -cp out/c PassStore
  echo; javac -d out src/*.java && java -cp out B1Demo
} > output.txt 2>&1; cat output.txt
