#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out FixedLengthDemo.java && java -cp out FixedLengthDemo > output.txt 2>&1; cat output.txt
