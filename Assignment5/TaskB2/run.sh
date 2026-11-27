#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out LoginCheck.java DamagedFileTest.java ../TaskB1/src/BusPass.java ../TaskB1/src/BusPassFileStore.java && {
  echo "### java LoginCheck  (local test database from test_users.sql)"; java -cp out:../lib/h2-2.2.224.jar LoginCheck
  echo; echo "### java DamagedFileTest  (damaged_passes.csv with the B1 store)"; java -cp out DamagedFileTest
} > output.txt 2>&1; cat output.txt
