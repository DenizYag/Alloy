@echo off
rem Runde 10/11/12: baut die App (ohne Tests) als eigenes Programm im Ordner Alloy\ (jpackage, Wunsch R11-1 und R11-7):
rem Alloy\Alloy.exe startet Java im eigenen Prozess, darum zeigen Task-Manager und Taskleiste "Alloy" mit dem Alloy-Symbol (vorher javaw).
rem Dazu eine eigene Java-Laufzeit (jlink) in Alloy\runtime. Alloy.exe im Hauptordner (tools\Starter.cs) startet Alloy\Alloy.exe.
rem Schneller Start (Runde 11): die JAR wird entpackt, dazu ein Klassenarchiv (CDS, Alloy\app\alloy.jsa) aus einem Trainingslauf.
rem Der Trainingslauf nutzt einen Wegwerf-Datenordner unter %TEMP%; die echte Datenbank (data\) wird nie angefasst. Die App findet data\
rem weiter ueber die pom.xml im Hauptordner (DatenPfad). Die App darf beim Bauen nicht laufen. Dauert etwa zwei Minuten.
setlocal
cd /d "%~dp0.."
set "MVN=C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.3\plugins\maven\lib\maven3\bin\mvn.cmd"
if not exist "%MVN%" set "MVN=mvn"
if "%JAVA_HOME%"=="" if exist "%USERPROFILE%\.jdks\temurin-21.0.12.1" set "JAVA_HOME=%USERPROFILE%\.jdks\temurin-21.0.12.1"
set "JAVA=%JAVA_HOME%\bin\java.exe"
if not exist "%JAVA_HOME%\bin\jpackage.exe" (
    echo Kein JDK 21 mit jpackage gefunden. Bitte JAVA_HOME auf ein JDK 21 setzen.
    goto fehler
)
call "%MVN%" -q package -DskipTests || goto fehler
set "JAR="
for %%f in (target\studienplaner-*.jar) do (
    echo %%f | findstr /i /c:".original" >nul || set "JAR=%%f"
)
if "%JAR%"=="" goto fehler
set "BAU=target\alloy-bau"
if exist "%BAU%" rd /s /q "%BAU%"
"%JAVA%" -Djarmode=tools -jar "%JAR%" extract --destination "%BAU%\eingabe" || goto fehler
for %%f in ("%BAU%\eingabe\studienplaner-*.jar") do move /y "%%f" "%BAU%\eingabe\studienplaner.jar" >nul
rem Laufzeit: Java SE und was Spring, Hibernate, JavaFX und deutsche Datumsformate brauchen; mit Grund-Klassenarchiv fuer CDS
"%JAVA_HOME%\bin\jlink.exe" --add-modules java.se,jdk.unsupported,jdk.crypto.ec,jdk.localedata,jdk.charsets,jdk.zipfs,jdk.management,jdk.net,jdk.accessibility ^
    --strip-debug --no-man-pages --no-header-files --generate-cds-archive --output "%BAU%\laufzeit" || goto fehler
"%JAVA_HOME%\bin\jpackage.exe" --type app-image --name Alloy --icon src\main\resources\icons\alloy.ico --description Alloy --vendor Alloy ^
    --input "%BAU%\eingabe" --main-jar studienplaner.jar --runtime-image "%BAU%\laufzeit" --dest "%BAU%\paket" ^
    --java-options "-XX:SharedArchiveFile=$APPDIR\alloy.jsa" --java-options "-Xshare:auto" --java-options "-XX:TieredStopAtLevel=1" ^
    --java-options "-Dspring.data.jpa.repositories.bootstrap-mode=lazy" || goto fehler
rem Alloy\ und app\ enthalten nur Gebautes: neu anlegen (app\ war der Ordner bis Runde 11)
if exist Alloy rd /s /q Alloy
if exist app rd /s /q app
move "%BAU%\paket\Alloy" Alloy >nul || goto fehler
set "TRAINING=%TEMP%\alloy-cds-training"
if exist "%TRAINING%" rd /s /q "%TRAINING%"
echo Klassenarchiv wird erstellt (Trainingslauf mit leerem Datenordner) ...
rem Das Archiv passt nur zum selben Klassenpfad wie in Alloy\app\Alloy.cfg: erst die Haupt-JAR, dann lib\ alphabetisch
set "CP=%CD%\Alloy\app\studienplaner.jar"
for /f "delims=" %%f in ('dir /b /on "Alloy\app\lib\*.jar"') do call set "CP=%%CP%%;%CD%\Alloy\app\lib\%%f"
"Alloy\runtime\bin\java.exe" -XX:ArchiveClassesAtExit=Alloy\app\alloy.jsa -XX:TieredStopAtLevel=1 -Dspring.data.jpa.repositories.bootstrap-mode=lazy ^
    -Dspring.context.exit=onRefresh -Dstudienplaner.datenordner="%TRAINING%" -Dtestruhe=an -cp "%CP%" de.studienplaner.Launcher >nul 2>&1
if exist "%TRAINING%" rd /s /q "%TRAINING%"
if not exist Alloy\app\alloy.jsa echo Hinweis: kein Klassenarchiv, die App startet trotzdem (etwas langsamer).
"%WINDIR%\Microsoft.NET\Framework64\v4.0.30319\csc.exe" /nologo /target:winexe /win32icon:src\main\resources\icons\alloy.ico /out:Alloy.exe /reference:System.Windows.Forms.dll tools\Starter.cs || goto fehler
echo Fertig: Alloy\Alloy.exe (und Alloy.exe im Hauptordner als Verknuepfung dorthin)
exit /b 0
:fehler
echo Bau fehlgeschlagen.
exit /b 1
