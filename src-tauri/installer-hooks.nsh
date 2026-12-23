!macro NSIS_HOOK_POSTINSTALL
  ; دوباره‌سازی میانبرها با آیکون صریح و تازه‌سازی کش آیکون ویندوز
  Delete "$DESKTOP\Ravand.lnk"
  CreateShortcut "$DESKTOP\Ravand.lnk" "$INSTDIR\ravand.exe" "" "$INSTDIR\icons\ravand.ico" 0
  Delete "$SMPROGRAMS\Ravand.lnk"
  CreateShortcut "$SMPROGRAMS\Ravand.lnk" "$INSTDIR\ravand.exe" "" "$INSTDIR\icons\ravand.ico" 0
  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
!macroend
