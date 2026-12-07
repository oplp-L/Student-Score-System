@echo off
chcp 65001 >nul
setlocal
REM ============================================================
REM  SSMS one-click launcher (portable env inside project folder)
REM  1) build if needed  2) launch app
REM  Database is prepared at login: DbGuard auto-locates tools,
REM  starts MySQL on 3306 (or a free port if 3306 is occupied)
REM  and initializes the schema when necessary.
REM ============================================================
set "BASE=%~dp0"
set "TOOLS=%BASE%tools"
set "JDK8BIN=%TOOLS%\jdk8\bin"

echo [1/2] Building if needed ...
cd /d "%BASE%student-score-system"
if not exist "target\ssms.jar" (
  call "%TOOLS%\apache-maven-3.9.16\bin\mvn.cmd" -B -q package -DskipTests
  if errorlevel 1 (
    echo       Build failed. Check Maven output above.
    pause
    exit /b 1
  )
)

echo [2/2] Launching Student Score Management System ...
echo       First login will prepare the portable MySQL automatically.
if exist "%JDK8BIN%\javaw.exe" (
  start "" "%JDK8BIN%\javaw.exe" -Dfile.encoding=UTF-8 -jar "target\ssms.jar"
) else (
  start "" javaw -Dfile.encoding=UTF-8 -jar "target\ssms.jar"
)
echo Done! Default login: admin / admin123
timeout /t 3 /nobreak >nul
endlocal
