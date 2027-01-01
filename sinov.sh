# Emulyatorda ilovani ochib, ro‘yxatdan o‘tib, bo‘limlarni aylanib chiqadi.
set -e
adb install -r ANTELA.apk
adb shell cmd uimode night yes || true
adb shell mkdir -p /sdcard/Pictures /sdcard/Movies /sdcard/Music /sdcard/Download || true
adb push sinov.jpg /sdcard/Pictures/ && adb push sinov.mp4 /sdcard/Movies/ && adb push sinov.webm /sdcard/Movies/ && adb push sinov.mp3 /sdcard/Music/
for f in Pictures/sinov.jpg Movies/sinov.mp4 Movies/sinov.webm Music/sinov.mp3; do adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/$f || true; done
adb logcat -c
timeout 1500 python3 -u - <<'PY'
import subprocess as sp,time,re,xml.dom.minidom as M
def ad(*a,t=0):
    try:return sp.run(['adb',*a],capture_output=True,text=not t,timeout=60).stdout
    except sp.TimeoutExpired:print('OSILDI',a[:4]);return b'' if t else ''
sh=lambda *a:ad('shell',*a)
def shot(n):open(n+'.png','wb').write(ad('exec-out','screencap','-p',t=1))
def nodes():
    for _ in range(4):
        sh('uiautomator','dump','/sdcard/u.xml');x=sh('cat','/sdcard/u.xml')
        try:return M.parseString(x[x.index('<?xml'):]).getElementsByTagName('node')
        except Exception:time.sleep(1)
    return []
def tap(t,exact=True,last=False,wait=2):
    L=[n for n in nodes() if any((v==t if exact else t in v) for v in (n.getAttribute('text'),n.getAttribute('content-desc')))]
    if not L and t!='Wait' and any(n.getAttribute('text')=='Wait' for n in nodes()):tap('Wait',wait=3);return tap(t,exact,last,wait)
    if not L and not getattr(tap,'q',0):
        tap.q=1;time.sleep(4)
        try:return tap(t,exact,last,wait)
        finally:tap.q=0
    if not L:print('TOPILMADI',t,[n.getAttribute('text') for n in nodes()][:40]);return 0
    a,b,c,d=map(int,re.findall(r'\d+',L[-1 if last else 0].getAttribute('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2));time.sleep(wait);print('bosildi',t);return 1
sh('settings','put','global','anr_show_background','0');time.sleep(15);sh('am','start','-W','-n','uz.antela.app/.MainActivity','--ez','sinov','true');time.sleep(20);shot('1-ochilish')
tap('Рус') and tap('Eng');shot('2-ozbekcha');tap('Skip');shot('3-kirish')
for n in nodes():
    if n.getAttribute('class')=='android.widget.EditText':
        a,b,c,d=map(int,re.findall(r'\d+',n.getAttribute('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2));time.sleep(1);break
sh('input','text','Kamol');time.sleep(1);shot('4-klaviatura');sh('input','keyevent','ENTER');time.sleep(4);shot('5-ruxsat');tap('Allow');shot('5b-chatlar')

def ed(last=True):
    E=[n for n in nodes() if n.getAttribute('class')=='android.widget.EditText']
    if E:
        a,b,c,d=map(int,re.findall(r'\d+',E[-1 if last else 0].getAttribute('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2));time.sleep(2)
    else:print('MAYDON YOQ')

for q in ('POST_NOTIFICATIONS','RECORD_AUDIO','CAMERA'):sh('pm','grant','uz.antela.app','android.permission.'+q)
sh('appops','set','uz.antela.app','SYSTEM_ALERT_WINDOW','allow');sh('appops','set','uz.antela.app','REQUEST_INSTALL_PACKAGES','allow')
sh('am','force-stop','uz.antela.app');time.sleep(2);ad('logcat','-c');sh('am','start','-n','uz.antela.app/.MainActivity','--ez','sinov','true');time.sleep(8)
home=lambda:sh('input','keyevent','HOME');back=lambda:sh('am','start','-n','uz.antela.app/.MainActivity')
done=set();t0=time.time()
def act(k):
    if k=='1':shot('X1-pleyer');home();time.sleep(2);sh('cmd','statusbar','expand-notifications');time.sleep(2);shot('X1b-parda');time.sleep(4);sh('cmd','statusbar','collapse');back()
    if k=='2':shot('X2-pdf')
    if k=='B':
        home();time.sleep(3);sh('cmd','statusbar','expand-notifications');time.sleep(3);shot('XB-xabar');sh('input','swipe','500','900','500','400');time.sleep(2);shot('XB2-xabar');sh('cmd','statusbar','collapse');back()
    if k=='3':home();time.sleep(17);sh('cmd','statusbar','expand-notifications');time.sleep(2);shot('X3-eslatma');sh('cmd','statusbar','collapse');back()
    if k=='4':home();time.sleep(4);shot('X4-pip');back()
    if k=='5':
        time.sleep(2);shot('X5-sorov');tap('Start') or tap('Start now') or tap('Share screen') or tap('Next');time.sleep(1);home();time.sleep(2);sh('input','swipe','500','1500','500','600');time.sleep(2);shot('X5b-ekran')
    if k=='6':time.sleep(1);shot('X6-chizma');back()
    if k=='7':tap('https://example.com/',exact=False,wait=6);shot('X7-sayt');tap('More',wait=2);shot('X7b-menyu');sh('input','keyevent','BACK');sh('input','keyevent','BACK')
    if k=='8':
        time.sleep(2);shot('X8-vidjet');tap('Add to home screen') or tap('Add automatically') or tap('ADD AUTOMATICALLY');home();time.sleep(2);L8=[n for n in nodes() if n.getAttribute('content-desc')=='ANTELA' or n.getAttribute('text')=='ANTELA'];print('BELGI',len(L8));b8=list(map(int,re.findall(r'\d+',L8[-1].getAttribute('bounds')))) if L8 else [0,0,1,1];x8,y8=str((b8[0]+b8[2])//2),str((b8[1]+b8[3])//2);sh('input','swipe',x8,y8,x8,y8,'1500');time.sleep(2);shot('X8b-bosh');print('YORLIQ',re.findall('shortLabel=[^,]*',sh('dumpsys','shortcut'))[:12]);back()
    if k=='9':shot('X9-qora');sh('input','keyevent','APP_SWITCH');time.sleep(2);shot('X9b-oxirgi');back()
    if k=='A':
        time.sleep(25);shot('XA-ornat');tap('Update');time.sleep(12);shot('XAb');print('VERSIYA',[l for l in sh('dumpsys','package','uz.antela.app').splitlines() if 'versionCode' in l][:2])
while time.time()-t0<420:
    g=ad('logcat','-d')
    for i in 'B123456789A':
        if 'BOSQICH'+i+'.' in g and i not in done:
            done.add(i)
            try:act(i)
            except Exception as e:print('ACTXATO',i,e)
    if 'QT6 TUGADI' in g or 'A' in done:break
    time.sleep(.7)
print('\n'.join(l for l in ad('logcat','-d').splitlines() if 'QT6' in l or 'ANTELA-' in l or 'FATAL' in l or 'AndroidRuntime' in l or 'ForegroundService' in l)[-14000:])
PY
timeout 60 adb logcat -d | grep -iE "chromium|AndroidRuntime|antela" > logcat.txt || true
if grep -q "FATAL EXCEPTION" logcat.txt; then grep -A 20 "FATAL EXCEPTION" logcat.txt; exit 1; fi
timeout 30 adb shell pidof uz.antela.app
