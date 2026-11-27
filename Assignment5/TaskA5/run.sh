#!/bin/bash
cd "$(dirname "$0")" && mkdir -p out data && javac -d out WalletTransaction.java && java -cp out:../lib/h2-2.2.224.jar WalletTransaction > output.txt 2>&1; cat output.txt
