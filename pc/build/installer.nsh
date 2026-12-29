; M.A.R.K installer extras.
; The app itself ships every Electron DLL in the install folder. Some PCs
; (and some emulators/games launched from M.A.R.K) also need Microsoft's
; Visual C++ v14 runtime. If it is missing, offer to download the official
; redistributable directly from Microsoft and run it. Nothing is bundled
; from third-party DLL sites, and declining never blocks M.A.R.K itself.
!macro customInstall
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
!macroend
