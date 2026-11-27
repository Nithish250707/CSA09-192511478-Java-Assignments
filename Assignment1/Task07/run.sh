#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out *.java && java -cp out OverrideDemo > output.txt && cat output.txt
