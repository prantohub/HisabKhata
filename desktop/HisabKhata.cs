// Hisab Khata for Windows.
// Opens https://hisabkhatabd.site.je/ in its own app window (no address bar, no tabs) using
// Microsoft Edge, which comes with Windows 10 and 11. Google Chrome is used if Edge is missing.
// The window keeps its own profile, so sign-in and the books on this computer stay with the app.
using System;
using System.Diagnostics;
using System.IO;
using System.Windows.Forms;

[assembly: System.Reflection.AssemblyTitle("Hisab Khata")]
[assembly: System.Reflection.AssemblyProduct("Hisab Khata")]
[assembly: System.Reflection.AssemblyDescription("Business ledger for shops and companies")]
[assembly: System.Reflection.AssemblyCompany("Pranto Rahman")]
[assembly: System.Reflection.AssemblyVersion("1.0.0.0")]

static class HisabKhata
{
    const string Url = "https://hisabkhatabd.site.je/";

    [STAThread]
    static void Main()
    {
        string browser = Find(new[] {
            @"%ProgramFiles(x86)%\Microsoft\Edge\Application\msedge.exe",
            @"%ProgramFiles%\Microsoft\Edge\Application\msedge.exe",
            @"%LocalAppData%\Microsoft\Edge\Application\msedge.exe",
            @"%ProgramFiles%\Google\Chrome\Application\chrome.exe",
            @"%ProgramFiles(x86)%\Google\Chrome\Application\chrome.exe",
            @"%LocalAppData%\Google\Chrome\Application\chrome.exe"
        });

        if (browser == null)
        {
            // no Edge or Chrome: open the website in the default browser instead
            try { Process.Start(new ProcessStartInfo(Url) { UseShellExecute = true }); }
            catch (Exception)
            {
                MessageBox.Show("Please install Microsoft Edge or Google Chrome, then open Hisab Khata again.\n\n" + Url,
                    "Hisab Khata", MessageBoxButtons.OK, MessageBoxIcon.Information);
            }
            return;
        }

        string profile = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "HisabKhata", "Window");
        try { Directory.CreateDirectory(profile); } catch (Exception) { }

        string args = "--app=\"" + Url + "\"" +
                      " --user-data-dir=\"" + profile + "\"" +
                      " --no-first-run --no-default-browser-check" +
                      " --window-size=1280,820";
        try
        {
            Process.Start(new ProcessStartInfo(browser, args) { UseShellExecute = false });
        }
        catch (Exception e)
        {
            MessageBox.Show("Hisab Khata could not start.\n\n" + e.Message, "Hisab Khata",
                MessageBoxButtons.OK, MessageBoxIcon.Warning);
        }
    }

    static string Find(string[] paths)
    {
        foreach (string p in paths)
        {
            string full = Environment.ExpandEnvironmentVariables(p);
            if (full.IndexOf('%') < 0 && File.Exists(full)) return full;
        }
        return null;
    }
}
