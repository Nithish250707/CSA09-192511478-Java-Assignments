#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out src/*.java && java -cp out:../lib/h2-2.2.224.jar DaoDemo > output.txt 2>&1; cat output.txt
