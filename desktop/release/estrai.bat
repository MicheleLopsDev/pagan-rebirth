@echo off
rem Pagan Rebirth: estrae le risorse dalla propria copia di Ultima VIII (2.12 inglese) in games\u8\estratto.
rem Uso: trascinare la cartella del gioco sopra questo file, oppure: estrai.bat "C:\cartella\del\gioco"
chcp 65001 >nul
if "%~1"=="" (
    echo Trascina la cartella del gioco sopra estrai.bat, oppure scrivi: estrai.bat "C:\cartella\del\gioco"
    pause
    exit /b 1
)
echo Estrazione in corso, ci vuole qualche minuto...
"%~dp0PaganRebirth.exe" --extract "%~1" "%~dp0games\u8\estratto"
type "%~dp0games\u8\estrazione.txt"
pause
