; M.A.R.K — Windows x64 installer (assisted NSIS, per user, no admin needed).
; Built without Wine from dist/win-unpacked (electron-builder --win dir).
; Ships every Electron DLL in the install folder. If the Microsoft
; Visual C++ v14 runtime is missing, it offers to download the official
; redistributable straight from Microsoft (no loose-DLL sites); declining never blocks M.A.R.K.
Unicode True
!include "MUI2.nsh"
!include "LogicLib.nsh"
!include "FileFunc.nsh"

!define APP_NAME "M.A.R.K"
!define APP_VERSION "1.3.0"
!define APP_PUBLISHER "Danilo"
!define APP_EXE "M.A.R.K.exe"
!define APP_DIR "dist/win-unpacked"

Name "${APP_NAME}"
OutFile "dist/M.A.R.K-Setup.exe"
InstallDir "$LOCALAPPDATA\Programs\M.A.R.K"
InstallDirRegKey HKCU "Software\M.A.R.K" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma
BrandingText "M.A.R.K — Stark Hub"

VIProductVersion "1.3.0.0"
VIAddVersionKey "ProductName" "M.A.R.K"
VIAddVersionKey "FileDescription" "M.A.R.K — Stark Hub para PC (instalador)"
VIAddVersionKey "CompanyName" "Danilo"
VIAddVersionKey "FileVersion" "1.3.0.0"
VIAddVersionKey "ProductVersion" "1.3.0.0"

!define MUI_ICON "assets/icon.ico"
!define MUI_UNICON "assets/icon.ico"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\${APP_EXE}"
!define MUI_FINISHPAGE_RUN_TEXT "Abrir o M.A.R.K agora"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "PortugueseBR"

Function .onInit
  SetRegView 64
FunctionEnd

Section "M.A.R.K" SecMain
  SetOutPath "$INSTDIR"
  ; Close a running copy so updating never hits locked files (data stays).
  nsExec::ExecToLog 'taskkill /IM "${APP_EXE}" /F'
  Pop $0
  Sleep 500
  File /r "${APP_DIR}\*.*"
  CreateDirectory "$SMPROGRAMS\M.A.R.K"
  CreateShortcut "$SMPROGRAMS\M.A.R.K\M.A.R.K.lnk" "$INSTDIR\${APP_EXE}" "" "$INSTDIR\${APP_EXE}" 0
  CreateShortcut "$DESKTOP\M.A.R.K.lnk" "$INSTDIR\${APP_EXE}" "" "$INSTDIR\${APP_EXE}" 0
  WriteUninstaller "$INSTDIR\Desinstalar M.A.R.K.exe"
  WriteRegStr HKCU "Software\M.A.R.K" "InstallDir" "$INSTDIR"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K" "DisplayName" "M.A.R.K"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K" "DisplayVersion" "${APP_VERSION}"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K" "Publisher" "${APP_PUBLISHER}"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K" "DisplayIcon" "$INSTDIR\${APP_EXE}"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K" "UninstallString" '"$INSTDIR\Desinstalar M.A.R.K.exe"'
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K" "NoModify" 1
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K" "NoRepair" 1
  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  IntFmt $0 "0x%08X" $0
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K" "EstimatedSize" "$0"

  ; Microsoft Visual C++ v14 runtime (DLLs games/emulators often ask for).
  ${IfNot} ${FileExists} "$WINDIR\System32\vcruntime140.dll"
  ${OrIfNot} ${FileExists} "$WINDIR\System32\msvcp140.dll"
    MessageBox MB_YESNO|MB_ICONQUESTION "Falta neste PC o runtime Microsoft Visual C++ (DLLs vcruntime140/msvcp140), usado por muitos jogos e emuladores.$\r$\n$\r$\nQuer baixar agora o instalador oficial direto da Microsoft e instalar? O Windows pode pedir permissão de administrador.$\r$\n$\r$\nSe clicar em Não, o M.A.R.K instala normalmente mesmo assim." /SD IDYES IDYES markInstallVc IDNO markSkipVc
    markInstallVc:
      DetailPrint "Baixando o Microsoft Visual C++ Redistributable (x64) da Microsoft..."
      inetc::get /USERAGENT "M.A.R.K installer" "https://aka.ms/vc14/vc_redist.x64.exe" "$PLUGINSDIR\vc_redist.x64.exe" /END
      Pop $0
      ${If} $0 == "OK"
        DetailPrint "Instalando o Microsoft Visual C++ Redistributable (x64)..."
        ExecWait '"$PLUGINSDIR\vc_redist.x64.exe" /install /passive /norestart' $1
        ${If} $1 == 0
        ${OrIf} $1 == 1638
        ${OrIf} $1 == 3010
          DetailPrint "Runtime Microsoft Visual C++ pronto."
        ${Else}
          MessageBox MB_OK|MB_ICONEXCLAMATION "O runtime da Microsoft não terminou de instalar (código $1). O M.A.R.K foi instalado mesmo assim; se algum jogo/emulador reclamar de DLL, instale o 'Microsoft Visual C++ Redistributable x64' pelo site da Microsoft." /SD IDOK
        ${EndIf}
      ${Else}
        MessageBox MB_OK|MB_ICONEXCLAMATION "Não consegui baixar o runtime da Microsoft agora ($0), provavelmente sem internet. O M.A.R.K foi instalado mesmo assim; se algum jogo/emulador reclamar de DLL, instale o 'Microsoft Visual C++ Redistributable x64' pelo site da Microsoft." /SD IDOK
      ${EndIf}
    markSkipVc:
  ${EndIf}
SectionEnd

Section "Uninstall"
  nsExec::ExecToLog 'taskkill /IM "${APP_EXE}" /F'
  Pop $0
  Sleep 500
  Delete "$DESKTOP\M.A.R.K.lnk"
  Delete "$SMPROGRAMS\M.A.R.K\M.A.R.K.lnk"
  RMDir "$SMPROGRAMS\M.A.R.K"
  ; Remove only program files. Library/settings stay:
  ; AppData\Roaming\M.A.R.K is never touched and an M.A.R.K-dados folder
  ; in the install folder is preserved too.
  RMDir /r "$INSTDIR\locales"
  RMDir /r "$INSTDIR\resources"
  Delete "$INSTDIR\${APP_EXE}"
  Delete "$INSTDIR\chrome_100_percent.pak"
  Delete "$INSTDIR\chrome_200_percent.pak"
  Delete "$INSTDIR\d3dcompiler_47.dll"
  Delete "$INSTDIR\ffmpeg.dll"
  Delete "$INSTDIR\icudtl.dat"
  Delete "$INSTDIR\libEGL.dll"
  Delete "$INSTDIR\libGLESv2.dll"
  Delete "$INSTDIR\LICENSE.electron.txt"
  Delete "$INSTDIR\LICENSES.chromium.html"
  Delete "$INSTDIR\resources.pak"
  Delete "$INSTDIR\snapshot_blob.bin"
  Delete "$INSTDIR\v8_context_snapshot.bin"
  Delete "$INSTDIR\vk_swiftshader.dll"
  Delete "$INSTDIR\vk_swiftshader_icd.json"
  Delete "$INSTDIR\vulkan-1.dll"
  Delete "$INSTDIR\Desinstalar M.A.R.K.exe"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\M.A.R.K"
  DeleteRegKey HKCU "Software\M.A.R.K"
SectionEnd
