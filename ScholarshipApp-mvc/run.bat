@echo off
if not exist out mkdir out
javac -cp sqlite-jdbc.jar -d out Main.java Test.java model\*.java view\*.java controller\*.java
if errorlevel 1 (echo Compile failed & pause & exit /b 1)
java -cp "out;sqlite-jdbc.jar" Main
