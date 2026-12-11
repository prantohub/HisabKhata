; Hisab Khata for Windows: installer (built by .github/workflows/windows.yml)
#ifndef AppVer
  #define AppVer "1.0.0"
#endif

[Setup]
AppId={{6F1C2A7E-4B3D-4C8A-9E21-5A1B2C3D4E5F}
AppName=Hisab Khata
AppVersion={#AppVer}
AppVerName=Hisab Khata {#AppVer}
AppPublisher=Pranto Rahman
AppPublisherURL=https://hisabkhatabd.site.je/
AppSupportURL=https://hisabkhatabd.site.je/
DefaultDirName={localappdata}\Programs\Hisab Khata
DefaultGroupName=Hisab Khata
DisableProgramGroupPage=yes
DisableDirPage=yes
PrivilegesRequired=lowest
OutputDir=out
OutputBaseFilename=HisabKhata-Setup
SetupIconFile=HisabKhata.ico
UninstallDisplayIcon={app}\HisabKhata.exe
Compression=lzma2
SolidCompression=yes
WizardStyle=modern

[Tasks]
Name: "desktopicon"; Description: "Create a desktop icon"; GroupDescription: "Shortcuts:"

[Files]
Source: "HisabKhata.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "HisabKhata.ico"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\Hisab Khata"; Filename: "{app}\HisabKhata.exe"; IconFilename: "{app}\HisabKhata.ico"
Name: "{group}\Uninstall Hisab Khata"; Filename: "{uninstallexe}"
Name: "{userdesktop}\Hisab Khata"; Filename: "{app}\HisabKhata.exe"; IconFilename: "{app}\HisabKhata.ico"; Tasks: desktopicon

[Run]
Filename: "{app}\HisabKhata.exe"; Description: "Open Hisab Khata now"; Flags: nowait postinstall skipifsilent
