@echo off
rem Physics Chess - Java desktop edition (JavaFX 21 + Glavo m3fx)
rem Uses the bundled runtime (JavaFX / m3fx modules linked in), falls back to javaw on PATH + lib\.
setlocal
set "DIR=%~dp0"
if exist "%DIR%runtime\bin\javaw.exe" (
  start "" "%DIR%runtime\bin\javaw.exe" --add-modules javafx.controls,org.glavo.m3fx,org.glavo.monetfx -cp "%DIR%physics-chess-java.jar" dev.whale.physicschess.Main %*
) else (
  start "" javaw --module-path "%DIR%lib" --add-modules javafx.controls,javafx.graphics,org.glavo.m3fx,org.glavo.monetfx -cp "%DIR%physics-chess-java.jar" dev.whale.physicschess.Main %*
)
endlocal
