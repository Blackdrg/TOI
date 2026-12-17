@echo off
setlocal
cd /d "%~dp0"

echo ============================================================
echo  FinOps Platform - Localhost Launcher
echo ============================================================
echo  Backend : http://localhost:8080 (H2 + Flyway + TestUserBootstrap)
echo  Frontend: http://localhost:5173
echo ============================================================

start "FinOps Backend (8080)" cmd /k "cd /d "%~dp0" && gradle bootTestRun --no-daemon"

if not exist "%~dp0frontend\node_modules" (
    echo Installing frontend dependencies...
    pushd "%~dp0frontend"
    call npm install
    popd
)

start "FinOps Frontend (5173)" cmd /k "cd /d "%~dp0frontend" && npm run dev"

echo Waiting for services to start...
timeout /t 8 /nobreak >nul
start "" "http://localhost:5173"

echo.
echo Launched! Close the two terminal windows to stop the servers.
endlocal
