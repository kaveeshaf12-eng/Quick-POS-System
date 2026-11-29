[Setup]
AppName=Quick POS System
AppVersion=1.0.0
AppPublisher=K Fernando
DefaultDirName={autopf}\Quick POS System
DefaultGroupName=Quick POS System
OutputDir=installer-output
OutputBaseFilename=QuickPOS_Setup
SetupIconFile=pos_icon.ico
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
PrivilegesRequired=admin

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Dirs]
Name: "{localappdata}\QuickPOSSystem"; Permissions: users-full
Name: "{app}\runtime"; Attribs: hidden system
Name: "{app}\app"; Attribs: hidden system

[Files]
Source: "dist\Quick POS System\Quick POS System.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "pos_icon.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "dist\Quick POS System\runtime\*"; DestDir: "{app}\runtime"; Attribs: hidden system; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "dist\Quick POS System\app\*"; DestDir: "{app}\app"; Attribs: hidden system; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\Quick POS System"; Filename: "{app}\Quick POS System.exe"; WorkingDir: "{localappdata}\QuickPOSSystem"; IconFilename: "{app}\pos_icon.ico"
Name: "{autodesktop}\Quick POS System"; Filename: "{app}\Quick POS System.exe"; WorkingDir: "{localappdata}\QuickPOSSystem"; IconFilename: "{app}\pos_icon.ico"; Tasks: desktopicon

[Run]
Filename: "{app}\Quick POS System.exe"; WorkingDir: "{localappdata}\QuickPOSSystem"; Description: "Launch Quick POS System"; Flags: nowait postinstall skipifsilent

[Code]
procedure InitializeWizard;
begin
  WizardForm.FilenameLabel.Visible := False;
end;
