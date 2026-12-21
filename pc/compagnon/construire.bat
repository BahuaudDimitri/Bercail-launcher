@echo off
rem Compile envoyer.exe avec le csc.exe de .NET Framework 4, deja present sur Windows, puis joue ses tests.
cd /d "%~dp0"
set CSC=%WINDIR%\Microsoft.NET\Framework64\v4.0.30319\csc.exe
if not exist "%CSC%" set CSC=%WINDIR%\Microsoft.NET\Framework\v4.0.30319\csc.exe
"%CSC%" /nologo /codepage:65001 /out:envoyer.exe envoyer.cs Json.cs Hook.cs Install.cs Tests.cs || exit /b 1
"%~dp0envoyer.exe" --test || exit /b 1
if exist "%~dp0hook.mjs" (
    where node >nul 2>nul && (
        node "%~dp0hook.mjs" --test || exit /b 1
    )
)
