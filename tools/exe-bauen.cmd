@echo off
rem Runde 10: baut die App (ohne Tests), legt sie nach app\studienplaner.jar und übersetzt tools\Starter.cs zu Alloy.exe im Hauptordner.
rem Die App darf dabei nicht laufen (sonst ist die JAR gesperrt). Die Datenbank (data\) wird nicht angefasst.
setlocal
cd /d "%~dp0.."
set "MVN=C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.3\plugins\maven\lib\maven3\bin\mvn.cmd"
if not exist "%MVN%" set "MVN=mvn"
if "%JAVA_HOME%"=="" if exist "%USERPROFILE%\.jdks\temurin-21.0.12.1" set "JAVA_HOME=%USERPROFILE%\.jdks\temurin-21.0.12.1"
call "%MVN%" -q package -DskipTests || goto fehler
if not exist app mkdir app
for %%f in (target\studienplaner-*.jar) do (
    echo %%f | findstr /i /c:".original" >nul || copy /y "%%f" app\studienplaner.jar >nul
)
"%WINDIR%\Microsoft.NET\Framework64\v4.0.30319\csc.exe" /nologo /target:winexe /win32icon:src\main\resources\icons\alloy.ico /out:Alloy.exe /reference:System.Windows.Forms.dll tools\Starter.cs || goto fehler
echo Fertig: Alloy.exe
exit /b 0
:fehler
echo Bau fehlgeschlagen.
exit /b 1
