#!/bin/bash
mkdir -p out
javac -cp mariadb-jdbc.jar -d out Main.java Test.java model/*.java view/*.java controller/*.java || exit 1
java -cp "out:mariadb-jdbc.jar" Main
