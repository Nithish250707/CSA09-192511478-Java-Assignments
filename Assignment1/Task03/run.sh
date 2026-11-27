#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out && javac -d out *.java && {
  echo "### java ParkingFacility (Complete the Code)"; java -cp out ParkingFacility
  echo; echo "### java SlabFee"; java -cp out SlabFee
  echo; echo "### java FreeStackFacility (alternative concept benchmark)"; java -cp out FreeStackFacility
} > output.txt && cat output.txt
