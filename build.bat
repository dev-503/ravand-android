@echo off
echo ===== Building Ravand (رَوَند) =====
where cargo >nul 2>nul
if errorlevel 1 goto nocargo
cargo install tauri-cli --version "^2" --locked
if errorlevel 1 goto fail
echo --- Running core tests ---
cargo test -p ravand-core
if errorlevel 1 goto fail
cd src-tauri
echo --- Forcing icon refresh ---
cargo clean -p ravand
cargo tauri build
if errorlevel 1 goto fail
echo.
echo DONE. Installer is in: src-tauri\target\release\bundle\nsis
echo Standalone exe is in : src-tauri\target\release\ravand.exe
echo If the desktop icon is still old run: ie4uinit.exe -ClearIconCache
pause
exit /b 0
:nocargo
echo Rust is not installed. Install it from rustup.rs and run again.
pause
exit /b 1
:fail
echo BUILD FAILED. Copy the error text above and send it.
pause
exit /b 1
