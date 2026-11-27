#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out -cp ../lib/h2-2.2.224.jar src/*.java ../Shot.java && java -cp out:../lib/h2-2.2.224.jar DeskDemo > output.txt 2>&1; cat output.txt
