#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out src/*.java ../Shot.java && java -cp out LayoutDemo > output.txt 2>&1; cat output.txt
