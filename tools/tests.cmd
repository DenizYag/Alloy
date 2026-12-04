@echo off
rem Fuehrt "mvn -q test" mit den uebergebenen Argumenten aus (z. B. -Pschnell oder -Dtest=XTest),
rem schreibt die volle Ausgabe nach target\testlauf.txt und zeigt nur Summe, Dauer und rote Testklassen.
rem Exit-Code = Maven-Exit-Code.
setlocal
cd /d "%~dp0.."
set "MVN=C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.3\plugins\maven\lib\maven3\bin\mvn.cmd"
if not exist "%MVN%" set "MVN=mvn"
if not exist target mkdir target
del /q target\surefire-reports\*.txt >nul 2>&1
set "START=%TIME%"
call "%MVN%" -q test %* > target\testlauf.txt 2>&1
set "CODE=%ERRORLEVEL%"
powershell -NoProfile -Command "$s=[datetime]::Parse('%START%'.Replace(',','.'));$d=(Get-Date)-$s;if($d.TotalSeconds -lt 0){$d=$d.Add([timespan]::FromDays(1))};$t=0;$f=0;$e=0;$k=0;$rot=@();Get-ChildItem target\surefire-reports\*.txt -ErrorAction SilentlyContinue|%%{$n=$_.BaseName;$l=Get-Content $_.FullName|Select-String 'Tests run:'|Select-Object -First 1;if($l -match 'Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)'){$t+=[int]$matches[1];$f+=[int]$matches[2];$e+=[int]$matches[3];$k+=[int]$matches[4];if([int]$matches[2]+[int]$matches[3] -gt 0){$rot+=$n}}};'Tests: {0}, Fehler: {1}, uebersprungen: {2}' -f $t,($f+$e),$k;'Dauer: {0:N0} s' -f $d.TotalSeconds;if($rot){'Rot ({0}): {1}' -f $rot.Count,(($rot|Select-Object -First 10) -join ', ')}"
exit /b %CODE%
