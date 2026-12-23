#!/bin/bash
mkdir -p out
javac -cp sqlite-jdbc.jar -d out Main.java Test.java model/*.java view/*.java controller/*.java || exit 1
java -cp "out:sqlite-jdbc.jar" Main
