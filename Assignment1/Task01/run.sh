#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out *.java && java -cp out ObjectsVsParallelArrays > output.txt && cat output.txt
