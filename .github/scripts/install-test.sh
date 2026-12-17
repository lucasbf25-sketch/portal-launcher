#!/bin/bash
# Instala, atualiza por cima e desinstala o Portal, conferindo cada etapa.
set -x
mkdir -p shots
A=app/build/outputs/apk/debug/app-debug.apk
R=shots/resultado.txt
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "shots/$1.png"; }
where() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep -F "text=\"$1\"" | head -1 \
    | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' \
    | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
home_of() { adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1; }
echo "launcher original: $(home_of)" > $R

# 1) instalar
adb install "$A" && echo "1. instalar: OK" >> $R || echo "1. instalar: FALHOU" >> $R
adb shell appops set com.lucas.portal SYSTEM_ALERT_WINDOW allow
adb shell cmd package set-home-activity com.lucas.portal/.MainActivity
adb shell input keyevent KEYCODE_HOME
shot a1_portal_instalado 15
echo "   tela inicial agora: $(home_of)" >> $R

# 2) ligar a tela de bloqueio e testar
adb shell input swipe 540 1000 540 1000 1200
sleep 3
P=$(where "Tela de bloqueio Portal"); [ -n "$P" ] && adb shell input tap $P
sleep 2
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_HOME
adb shell input keyevent KEYCODE_SLEEP; sleep 4; adb shell input keyevent KEYCODE_WAKEUP
shot a2_bloqueio_portal 4
adb shell input swipe 540 1800 540 300 300
sleep 2
adb shell dumpsys activity services com.lucas.portal | grep -q "LockService" && echo "2. bloqueio ligado: serviço rodando" >> $R || echo "2. bloqueio ligado: serviço NÃO encontrado" >> $R

# 3) atualizar por cima (mesma assinatura): configurações devem continuar
adb install -r "$A" && echo "3. atualizar por cima: OK" >> $R || echo "3. atualizar por cima: FALHOU" >> $R
sleep 3
adb shell input keyevent KEYCODE_HOME
sleep 5
echo "   tela inicial depois de atualizar: $(home_of)" >> $R
adb shell run-as com.lucas.portal cat shared_prefs/portal.xml 2>/dev/null | grep -q 'name="lock" value="true"' \
  && echo "   configurações mantidas (bloqueio continua ligado)" >> $R || echo "   configurações: bloqueio não está mais ligado" >> $R
adb shell input keyevent KEYCODE_SLEEP; sleep 4; adb shell input keyevent KEYCODE_WAKEUP
shot a3_bloqueio_depois_de_atualizar 4
adb shell input swipe 540 1800 540 300 300
sleep 2

# 4) desinstalar
adb uninstall com.lucas.portal && echo "4. desinstalar: OK" >> $R || echo "4. desinstalar: FALHOU" >> $R
sleep 3
adb shell input keyevent KEYCODE_HOME
shot a4_depois_de_desinstalar 6
echo "   tela inicial depois de desinstalar: $(home_of)" >> $R
adb shell pm list packages | grep -q com.lucas.portal && echo "   app ainda aparece instalado!" >> $R || echo "   app removido por completo" >> $R
adb shell input keyevent KEYCODE_SLEEP; sleep 4; adb shell input keyevent KEYCODE_WAKEUP
shot a5_tela_ligada_sem_portal 4
adb logcat -d > shots/logcat.txt
grep -E "FATAL EXCEPTION" -A 20 shots/logcat.txt | grep -B2 -A18 "com.lucas.portal" > shots/crashes.txt || echo "sem crashes do Portal" > shots/crashes.txt
cat $R
exit 0
