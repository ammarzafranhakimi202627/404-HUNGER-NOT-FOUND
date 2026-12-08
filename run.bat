@echo off
if not exist bin mkdir bin
javac -d bin src\*.java
if %errorlevel% neq 0 (
    echo Compilation failed. Please check Java errors above.
    pause
    exit /b %errorlevel%
)
java -cp bin src.Main
pause