@echo off
echo ===== Ravand Dev Mode =====
where cargo >nul 2>nul
if errorlevel 1 goto nocargo
cargo install tauri-cli --version "^2" --locked
if errorlevel 1 goto fail
cd src-tauri
cargo tauri dev
pause
exit /b 0
:nocargo
echo Rust is not installed. Install it from rustup.rs and run again.
pause
exit /b 1
:fail
echo FAILED. Copy the error text above and send it.
pause
exit /b 1
