#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out data && javac -d out complete/PassLoader.java src/B3Experiments.java && java -cp out:../lib/h2-2.2.224.jar B3Experiments > output.txt 2>&1; cat output.txt
