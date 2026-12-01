@echo off
where gradle >nul 2>&1
if %ERRORLEVEL% equ 0 (
  gradle %*
) else (
  echo Gradle not found. Install Gradle 8.5+ or open in Android Studio.
  exit /b 1
)
