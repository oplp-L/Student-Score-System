@echo off
REM ============================================================
REM  Start the portable MySQL instance (manual / advanced use).
REM  basedir and datadir are derived from this script location,
REM  so the project works from any folder (ASCII path required).
REM  If port 3306 is busy, the app's DbGuard will auto-pick
REM  another port; this script always uses 3306.
REM ============================================================
setlocal
set "TOOLS=%~dp0"
set "MYSQLD=%TOOLS%mysql-8.0.44-winx64\bin\mysqld.exe"
set "BASEDIR=%TOOLS%mysql-8.0.44-winx64"
set "DATADIR=%TOOLS%mysql-data"
set "LOGFILE=%TOOLS%mysql-run.log"

if not exist "%MYSQLD%" (
  echo [ERROR] mysqld.exe not found: %MYSQLD%
  echo Please make sure the project is fully extracted.
  pause
  exit /b 1
)
if not exist "%DATADIR%" (
  echo [ERROR] data directory not found: %DATADIR%
  echo Please make sure the project is fully extracted.
  pause
  exit /b 1
)

echo Starting portable MySQL on port 3306 ...
echo Log: %LOGFILE%
"%MYSQLD%" --defaults-file="%TOOLS%my.ini" --basedir="%BASEDIR%" --datadir="%DATADIR%" --port=3306 --console > "%LOGFILE%" 2>&1
