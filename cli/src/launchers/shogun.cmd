@echo off
setlocal
>&2 echo shogun is now taxilane and stops working after January 10, 2027. Run taxilane migrate.
set TAXILANE_INVOKED_AS=shogun
if exist "%~dp0taxilane.cmd" (
    call "%~dp0taxilane.cmd" %*
) else if exist "%~dp0taxilane.bat" (
    call "%~dp0taxilane.bat" %*
) else (
    call taxilane %*
)
exit /b %ERRORLEVEL%
