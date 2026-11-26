// Runde 10: Startdatei "Alloy.exe" im Hauptordner. Startet die gebaute App (app\studienplaner.jar) mit javaw, ohne Konsolenfenster.
// Arbeitsordner ist der Ordner der exe: so nutzt die App dieselbe Datenbank (data\) wie beim Start aus IntelliJ.
// Bauen: tools\exe-bauen.cmd (Maven-Paket, JAR nach app\, diese Datei mit dem csc von Windows übersetzen).
using System;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Windows.Forms;

static class Starter
{
    [STAThread]
    static void Main()
    {
        string ordner = AppDomain.CurrentDomain.BaseDirectory;
        // Runde 12: das gebaute Programm Alloy\Alloy.exe (jpackage) startet Java im eigenen Prozess; der Task-Manager zeigt "Alloy".
        string programm = Path.Combine(ordner, "Alloy", "Alloy.exe");
        if (File.Exists(programm))
        {
            Process.Start(new ProcessStartInfo(programm) { WorkingDirectory = ordner, UseShellExecute = false });
            return;
        }
        string jar = Path.Combine(ordner, "app", "studienplaner.jar");
        if (!File.Exists(jar))
        {
            MessageBox.Show("Die App ist noch nicht gebaut. Bitte einmal tools\\exe-bauen.cmd ausführen.", "Alloy");
            return;
        }
        string java = JavaFinden();
        if (java == null)
        {
            MessageBox.Show("Kein Java 21 gefunden. Bitte Java 21 installieren oder JAVA_HOME setzen.", "Alloy");
            return;
        }
        // Runde 11: schneller Start: Klassenarchiv (falls gebaut; passt es nicht, startet Java ohne), schneller Compiler,
        // Repositories erst bei Bedarf. Etwa 4 statt 9 Sekunden.
        string archiv = Path.Combine(ordner, "app", "alloy.jsa");
        string schnell = (File.Exists(archiv) ? "-XX:SharedArchiveFile=\"" + archiv + "\" -Xshare:auto " : "")
                + "-XX:TieredStopAtLevel=1 -Dspring.data.jpa.repositories.bootstrap-mode=lazy ";
        var start = new ProcessStartInfo(java, schnell + "-jar \"" + jar + "\"")
        {
            WorkingDirectory = ordner,
            UseShellExecute = false,
            CreateNoWindow = true
        };
        Process.Start(start);
    }

    // Reihenfolge: JAVA_HOME, dann die JDKs von IntelliJ (%USERPROFILE%\.jdks, Version 21 oder neuer), dann javaw aus dem PATH.
    static string JavaFinden()
    {
        string home = Environment.GetEnvironmentVariable("JAVA_HOME");
        if (!string.IsNullOrEmpty(home) && File.Exists(Path.Combine(home, "bin", "javaw.exe")))
        {
            return Path.Combine(home, "bin", "javaw.exe");
        }
        string jdks = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), ".jdks");
        if (Directory.Exists(jdks))
        {
            string treffer = Directory.GetDirectories(jdks)
                .Where(d => File.Exists(Path.Combine(d, "bin", "javaw.exe")) && Hauptversion(Path.GetFileName(d)) >= 21)
                .OrderByDescending(d => Hauptversion(Path.GetFileName(d)))
                .FirstOrDefault();
            if (treffer != null)
            {
                return Path.Combine(treffer, "bin", "javaw.exe");
            }
        }
        foreach (string teil in (Environment.GetEnvironmentVariable("PATH") ?? "").Split(';'))
        {
            try
            {
                string kandidat = Path.Combine(teil.Trim(), "javaw.exe");
                if (File.Exists(kandidat))
                {
                    return kandidat;
                }
            }
            catch (ArgumentException)
            {
                // ungültiger Eintrag im PATH
            }
        }
        return null;
    }

    // "temurin-21.0.12.1" -> 21; ohne Zahl 0
    static int Hauptversion(string name)
    {
        foreach (string teil in name.Split('-', '_'))
        {
            string ziffern = new string(teil.TakeWhile(char.IsDigit).ToArray());
            int v;
            if (ziffern.Length > 0 && int.TryParse(ziffern, out v))
            {
                return v;
            }
        }
        return 0;
    }
}
