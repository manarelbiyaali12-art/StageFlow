@echo off
pushd "%~dp0"
docker compose -p stageflow-manar --env-file .env.private -f docker-compose.yml -f docker-compose.private.yml -f docker-compose.translation.yml stop
set "result=%errorlevel%"
popd
exit /b %result%
