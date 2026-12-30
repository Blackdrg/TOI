@echo off
setlocal
cd /d "%~dp0"

echo ============================================================
echo  FinOps Platform - Localhost Launcher
echo ============================================================
echo  Backend : http://127.0.0.1:8080 (bound to 127.0.0.1 only; H2 + Flyway + TestUserBootstrap)
echo  Frontend: http://localhost:5173 (127.0.0.1 only)
echo ============================================================

start "FinOps Backend (8080)" cmd /k "cd /d "%~dp0" && set SPRING_PROFILES_ACTIVE=test&& set FINOPS_BOOTSTRAP_ADMIN_USER=admin1&& set FINOPS_BOOTSTRAP_ADMIN_PASSWORD=change-me-admin&& set FINOPS_ENCRYPTION_KEY=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=&& set SPRING_DATASOURCE_URL=jdbc:h2:mem:finops;MODE=PostgreSQL;DB_CLOSE_DELAY=-1&& set SPRING_DATASOURCE_DRIVER_CLASS_NAME=org.h2.Driver&& set SPRING_DATASOURCE_USERNAME=sa&& set SPRING_DATASOURCE_PASSWORD=&& gradlew.bat bootRun --no-daemon"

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
