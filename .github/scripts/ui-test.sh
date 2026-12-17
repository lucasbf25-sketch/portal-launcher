#!/bin/bash
# Navega pelo Portal no emulador e tira prints de cada tela.
set -x
mkdir -p shots
A=app/build/outputs/apk/debug/app-debug.apk
shot() { sleep "${2:-3}"; timeout 20 adb exec-out screencap -p > "shots/$1.png"; }
# acha um texto na tela e devolve o centro "x y"
where() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep -F "text=\"$1\"" | head -1 \
    | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' \
    | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
adb install -r "$A"
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher || true
adb shell appops set com.lucas.portal SYSTEM_ALERT_WINDOW allow
adb shell pm grant com.lucas.portal android.permission.RECORD_AUDIO
adb shell appops set com.lucas.portal GET_USAGE_STATS allow
adb shell pm grant com.lucas.portal android.permission.ACCESS_COARSE_LOCATION
adb emu geo fix -51.0069 -29.6383 || true
sleep 2
adb emu geo fix -51.0069 -29.6383 || true
adb shell cmd package set-home-activity com.lucas.portal/.MainActivity
adb logcat -c
(adb logcat -v time > shots/logcat_live.txt 2>&1 &)
adb shell input keyevent KEYCODE_HOME
shot 01_home 25
# gaveta (deslizar para cima)
adb shell input swipe 540 1450 540 500 350
shot 02_gaveta
adb shell input text "cal"
P=$(where "Buscar aplicativo…"); [ -n "$P" ] && adb shell input tap $P && sleep 1 && adb shell input text "cal"
shot 03_busca
# segurar um app e fixar no dock
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_HOME
sleep 2
adb shell input swipe 540 1450 540 500 350
sleep 3
P=$(where "Chrome"); [ -n "$P" ] && adb shell input swipe $P $P 900
shot 04_menu_app 2
P=$(where "Fixar no dock"); [ -n "$P" ] && adb shell input tap $P
adb shell input keyevent KEYCODE_HOME
shot 05_home_dock 3
# missões
adb shell input swipe 950 1200 100 1200 200
sleep 2
P=$(where "+"); [ -n "$P" ] && adb shell input tap $P
sleep 2
adb shell input text "Treinar%sbateria"
shot 06_nova_missao 2
P=$(where "CRIAR"); [ -z "$P" ] && P=$(where "Criar"); [ -n "$P" ] && adb shell input tap $P
shot 07_missoes 2
adb shell input swipe 950 1200 100 1200 200
shot 07b_almas 4
adb shell input keyevent KEYCODE_HOME
sleep 2
# ajustes (segurar área vazia) e ligar a tela de bloqueio
adb shell input keyevent KEYCODE_HOME
sleep 2
adb shell input swipe 540 1000 540 1000 1200
shot 08_ajustes
P=$(where "Tela de bloqueio Portal"); [ -n "$P" ] && adb shell input tap $P
sleep 1
P=$(where "Fogo reage à música"); [ -n "$P" ] && adb shell input tap $P
sleep 1
P=$(where "Veneno"); [ -n "$P" ] && adb shell input tap $P
shot 08b_tema_veneno 2
sleep 2
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_HOME
sleep 2
# bloqueio de verdade: apaga e acende a tela
adb shell input keyevent KEYCODE_SLEEP
sleep 4
adb shell input keyevent KEYCODE_WAKEUP
shot 09_bloqueio 4
adb shell input swipe 540 1800 540 300 300
shot 10_desbloqueado 3
# fogo: toca um áudio de teste e volta para a tela inicial
python3 -c "
import wave,struct,math
w=wave.open('tom.wav','w');w.setnchannels(1);w.setsampwidth(2);w.setframerate(22050)
w.writeframes(b''.join(struct.pack('<h',int(3000*math.sin(i*2*math.pi*220/22050))) for i in range(22050*60)));w.close()"
adb push tom.wav /sdcard/Music/tom.wav
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Music/tom.wav
sleep 2
adb shell am start -a android.intent.action.VIEW -d file:///sdcard/Music/tom.wav -t audio/wav
shot 11_fogo_com_player 6
shot 12_fogo 1
shot 13_fogo 1
# corvo esquentando: abre o bloqueio e toca a música por cima
adb shell input keyevent KEYCODE_BACK
sleep 2
adb shell am start -n com.lucas.portal/.LockActivity
sleep 4
adb shell am start -a android.intent.action.VIEW -d file:///sdcard/Music/tom.wav -t audio/wav
shot 14_corvo_8s 8
shot 15_corvo_22s 14
timeout 20 adb shell dumpsys audio | grep -iE "isMusicActive|player piid.*state:started" | head -5 > shots/audio.txt
timeout 30 adb logcat -d > shots/logcat.txt || cp shots/logcat_live.txt shots/logcat.txt
grep PortalFx shots/logcat.txt | tail -20 > shots/energia.txt
grep -E "FATAL EXCEPTION|AndroidRuntime|ANR in com.lucas|lowmemorykiller|Out of memory" -A 25 shots/logcat.txt > shots/crashes.txt || echo "sem crashes" > shots/crashes.txt
timeout 20 adb shell dumpsys activity activities | grep -E "topResumedActivity" > shots/atividade.txt
exit 0
