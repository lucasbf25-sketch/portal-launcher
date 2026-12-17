#!/bin/bash
# Navega pelo Portal no emulador e tira prints de cada tela.
set -x
mkdir -p shots
A=app/build/outputs/apk/debug/app-debug.apk
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "shots/$1.png"; }
adb install -r "$A"
adb shell appops set com.lucas.portal SYSTEM_ALERT_WINDOW allow
adb shell cmd package set-home-activity com.lucas.portal/.MainActivity
adb logcat -c
adb shell input keyevent KEYCODE_HOME
shot 01_home 8
# gaveta (deslizar para cima)
adb shell input swipe 540 1700 540 500 250
shot 02_gaveta
adb shell input tap 540 640
sleep 1
adb shell input text "cal"
shot 03_busca
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_HOME
sleep 2
# fixar app no dock: abre gaveta e segura o primeiro app
adb shell input swipe 540 1700 540 500 250
sleep 3
adb shell input swipe 270 1000 270 1000 900
shot 04_menu_app 2
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_HOME
sleep 2
# missões (deslizar para o lado)
adb shell input swipe 950 1200 100 1200 250
shot 05_missoes
adb shell input swipe 100 1200 950 1200 250
sleep 2
# ajustes (segurar área vazia)
adb shell input swipe 540 1150 540 1150 1200
shot 06_ajustes
adb shell input keyevent KEYCODE_BACK
sleep 1
# tela de bloqueio
adb shell am start -n com.lucas.portal/.LockActivity
shot 07_bloqueio 5
adb shell input swipe 540 1800 540 300 300
shot 08_desbloqueado
# bloqueio real: desliga e liga a tela com o serviço
adb shell input keyevent KEYCODE_SLEEP
sleep 3
adb shell input keyevent KEYCODE_WAKEUP
shot 09_tela_ligada 4
adb logcat -d > shots/logcat.txt
grep -E "FATAL EXCEPTION|AndroidRuntime" -A 25 shots/logcat.txt > shots/crashes.txt || echo "sem crashes" > shots/crashes.txt
adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" > shots/atividade.txt
exit 0
