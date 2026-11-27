#!/bin/bash
cd "$(dirname "$0")" && rm -rf out && mkdir -p out && javac -d out -cp ../lib/h2-2.2.224.jar $(find src -name "*.java") && java -cp out:../lib/h2-2.2.224.jar reg.app.RegistrationDemo > output.txt 2>&1; cat output.txt
