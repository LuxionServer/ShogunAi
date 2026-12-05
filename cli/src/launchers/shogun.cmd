@echo off
setlocal
>&2 echo shogun is now taxilane and stops working after January 10, 2027. Run taxilane migrate.
set TAXILANE_INVOKED_AS=shogun
if exist "%~dp0taxilane.cmd" goto sibling_cmd
if exist "%~dp0taxilane.bat" goto sibling_bat
call taxilane %*
exit /b %ERRORLEVEL%
:sibling_cmd
call "%~dp0taxilane.cmd" %*
exit /b %ERRORLEVEL%
:sibling_bat
call "%~dp0taxilane.bat" %*
exit /b %ERRORLEVEL%
