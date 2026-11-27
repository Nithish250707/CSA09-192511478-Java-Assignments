#!/bin/bash
# data/ (generated pass files up to ~60 MB and the database) is created at run time and not committed.
cd "$(dirname "$0")" && mkdir -p out data && javac -d out src/Migration.java ../TaskB1/src/BusPass.java ../TaskB1/src/BusPassFileStore.java && java -Xmx2g -cp out:../lib/h2-2.2.224.jar Migration > output.txt 2>&1; cat output.txt
