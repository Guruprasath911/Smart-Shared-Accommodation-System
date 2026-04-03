@echo off
setlocal

REM Find Maven in JetBrains IntelliJ
set MAVEN_CMD=

REM Check if mvn is in PATH
where mvn >nul 2>&1
if %ERRORLEVEL% EQU 0 (
    set MAVEN_CMD=mvn
    goto :run
)

REM Check JetBrains IntelliJ bundled Maven
for /d %%i in ("C:\Program Files\JetBrains\IntelliJ*") do (
    if exist "%%i\plugins\maven\lib\maven3\bin\mvn.cmd" (
        set MAVEN_CMD="%%i\plugins\maven\lib\maven3\bin\mvn.cmd"
        goto :run
    )
)

echo Maven not found! Please install Maven or set MAVEN_HOME.
pause
exit /b 1

:run
echo Using Maven: %MAVEN_CMD%
echo.
echo Building project...
%MAVEN_CMD% clean package -DskipTests
if %ERRORLEVEL% NEQ 0 (
    echo.
    echo BUILD FAILED!
    pause
    exit /b 1
)
echo.
echo Build successful! Starting server...
echo Application: http://localhost:8080/SharedExpenseManager
echo Press Ctrl+C to stop
echo.
%MAVEN_CMD% jetty:run
