@echo off
rem Entry point of the project. Everything is in the launcher, so that this script and mtg do the same.
setlocal
set "MTG_JAVA=java"
if defined JAVA_HOME set "MTG_JAVA=%JAVA_HOME%\bin\java"
"%MTG_JAVA%" -XX:TieredStopAtLevel=1 --source 25 "%~dp0.mvn\launcher\Launcher.java" "%~dp0." %*
exit /b %ERRORLEVEL%
