#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out ReadCallCounter.java && java -cp out ReadCallCounter > output.txt 2>&1; cat output.txt
