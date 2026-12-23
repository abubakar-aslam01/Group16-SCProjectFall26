@echo off
if not exist out mkdir out
javac -cp mariadb-jdbc.jar -d out Main.java Test.java model\*.java view\*.java controller\*.java
if errorlevel 1 (echo Compile failed & pause & exit /b 1)
java -cp "out;mariadb-jdbc.jar" Main
