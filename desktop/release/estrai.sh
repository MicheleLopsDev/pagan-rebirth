#!/bin/sh
# Pagan Rebirth: estrae le risorse dalla propria copia di Ultima VIII (2.12 inglese) in games/u8/estratto.
# Uso: ./estrai.sh "/cartella/del/gioco"
DIR="$(cd "$(dirname "$0")" && pwd)"
if [ -z "$1" ]; then echo "Uso: ./estrai.sh \"/cartella/del/gioco\""; exit 1; fi
exec "$DIR/bin/PaganRebirth" --extract "$1" "$DIR/games/u8/estratto"
