#!/bin/bash
cd "$(dirname "$0")" && rm -rf out && mkdir -p out && javac -d out $(find src -name "*.java") && {
  echo "### java -cp out parking.app.ParkingTests"; java -cp out parking.app.ParkingTests
  echo; echo "### java -cp out parking.app.TicketLookupBench"; java -cp out parking.app.TicketLookupBench
} > output.txt; cat output.txt
