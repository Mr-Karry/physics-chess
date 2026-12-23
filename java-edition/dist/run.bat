@echo off
rem Physics Chess - Java desktop edition launcher
rem Uses the bundled trimmed runtime first; falls back to javaw (Java 17+) on PATH.
if exist "%~dp0runtime\bin\javaw.exe" (
  start "" "%~dp0runtime\bin\javaw.exe" -jar "%~dp0physics-chess-java.jar" %*
) else (
  start "" javaw -jar "%~dp0physics-chess-java.jar" %*
)
