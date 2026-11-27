#!/bin/bash
# Compiles and runs every task; each task's run.sh writes its own output.txt
cd "$(dirname "$0")"
for d in Task*/; do echo "== $d"; (cd "$d" && bash run.sh); done
