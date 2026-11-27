#!/bin/bash
cd "$(dirname "$0")" && CP=../lib/h2-2.2.224.jar && rm -rf out && for v in v0 v1 v2 v2b; do mkdir -p out/$v && javac -d out/$v $v/Hostel.java HostelIO.java; done && {
  echo "### v0: Connection field NOT transient -> write"; java -cp out/v0:$CP HostelIO write
  echo; echo "### v1: password and Connection transient -> write, then read with v1"; java -cp out/v1:$CP HostelIO write; java -cp out/v1:$CP HostelIO read
  echo; echo "### v2: phone field ADDED, serialVersionUID unchanged (1L) -> read the OLD v1 file"; java -cp out/v2:$CP HostelIO read
  echo; echo "### v2b: phone added AND Resident serialVersionUID changed to 2L -> read the OLD v1 file"; java -cp out/v2b:$CP HostelIO read
  echo; echo "### serialVersionUID the JVM would COMPUTE for Resident if none were declared (ObjectStreamClass.lookup on copies without the declared field)"
  mkdir -p out/nouid1 out/nouid2
  sed '/static class Resident/,/}$/ s/private static final long serialVersionUID = 1L;//' v1/Hostel.java > out/nouid1/Hostel.java
  sed '/static class Resident/,/}$/ s/private static final long serialVersionUID = 1L;//' v2/Hostel.java > out/nouid2/Hostel.java
  javac -d out/nouid1 out/nouid1/Hostel.java UidPrinter.java && javac -d out/nouid2 out/nouid2/Hostel.java UidPrinter.java
  printf "  without phone: "; java -cp out/nouid1 UidPrinter
  printf "  with phone   : "; java -cp out/nouid2 UidPrinter
  echo; echo "### Alternative: Java serialization vs CSV"; java -cp out/v2:$CP HostelIO compare
} > output.txt 2>&1; cat output.txt
