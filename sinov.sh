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
sh('am','start','-W','-n','uz.antela.app/.MainActivity','--ez','sinov','true');time.sleep(20);shot('1-ochilish')
tap('Рус') and tap('Eng');shot('2-ozbekcha');tap('Skip');shot('3-kirish')
for n in nodes():
    if n.getAttribute('class')=='android.widget.EditText':
        a,b,c,d=map(int,re.findall(r'\d+',n.getAttribute('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2));time.sleep(1);break
sh('input','text','Kamol');time.sleep(1);shot('4-klaviatura');sh('input','keyevent','ENTER');time.sleep(4);shot('5-ruxsat');tap('Allow');shot('5b-chatlar')
sh('svc','wifi','disable');sh('svc','data','disable');time.sleep(4);shot('D-ulanmoqda');sh('svc','wifi','enable');sh('svc','data','enable');time.sleep(5)
tap('Video',wait=5);shot('6-clips');tap('Settings');shot('7-sozlamalar');tap('Profile');shot('8-profil')
sh('input','keyevent','BACK');time.sleep(2);shot('9-orqaga')
def ed(last=True):
    E=[n for n in nodes() if n.getAttribute('class')=='android.widget.EditText']
    if E:
        a,b,c,d=map(int,re.findall(r'\d+',E[-1 if last else 0].getAttribute('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2));time.sleep(2)
    else:print('MAYDON YOQ')
tap('Chats');shot('A1-chatlar');tap('Invite a friend',wait=4);shot('A2-taklif')
if not any(n.getAttribute('text')=='Profile' for n in nodes()):sh('input','keyevent','BACK');time.sleep(2)
tap('Menu') or tap('Menyu');shot('A3-menyu');tap('Saved messages',exact=False)
tap('Attach',wait=3);shot('B-ruxsat')
for k in ('Allow all','Allow','Allow all photos'):
    if any(k==n.getAttribute('text') for n in nodes()):tap(k,wait=4);break
shot('B-galereya')
P=[n for n in nodes() if re.match('Photo \\d|Video \\d',n.getAttribute('content-desc') or n.getAttribute('text') or '')]
print('RASMLAR',[(n.getAttribute('content-desc'),n.getAttribute('text'),n.getAttribute('bounds')) for n in P])
for n in P[:3]:
    a,b,c,d=map(int,re.findall(r'\d+',n.getAttribute('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2));time.sleep(2)
shot('B1-tanlandi');tap('Send',wait=5);shot('B3-albom')
tap('Open video',exact=False,wait=4);shot('B4-video');sh('input','keyevent','BACK');time.sleep(2)
tap('Attach',wait=3);shot('C-panel');tap('File');shot('C1-fayl');tap('Choose a file',exact=False,wait=5);shot('C3-hujjat');tap('Audio',wait=3);shot('C31-audio');tap('kuyi',exact=False,wait=5) or tap('sinov.mp3',exact=False,wait=5);shot('C4-fayllar');tap('Send',wait=4);shot('C5-musiqa')
tap('Attach',wait=3);tap('File');tap('Choose music',exact=False,wait=4);shot('Z1-ruxsat');tap('Allow',wait=4);shot('Z2-musiqalar');tap('kuyi',exact=False,wait=2);shot('Z3-tanlandi');tap('Send (1)',wait=6);shot('Z4-yuborish');tap('Send',wait=4);shot('Z5-chat')
tap('Play',exact=False,wait=3);shot('C6-ijro')
if not any(n.getAttribute('class')=='android.widget.EditText' for n in nodes()):sh('input','keyevent','BACK');time.sleep(2)
if any(n.getAttribute('text') in('File','Choose a file') for n in nodes()):sh('input','keyevent','BACK');time.sleep(2)
ed();sh('input','text','Birinchi');time.sleep(1);tap('Send');shot('C2-yozildi');sh('input','keyevent','BACK');time.sleep(2)
if not any(n.getAttribute('text')=='Profile' for n in nodes()):sh('input','keyevent','BACK');time.sleep(2)
sh('am','start','-a','android.intent.action.SEND','-t','text/plain','--es','android.intent.extra.TEXT','Boshqa-ilovadan','-n','uz.antela.app/.MainActivity','--ez','sinov','true');time.sleep(4);shot('S1-ulash');tap('Saved messages',exact=False,wait=3);shot('S2-ulash');sh('input','keyevent','BACK');time.sleep(2)
if not any(n.getAttribute('text')=='Profile' for n in nodes()):sh('input','keyevent','BACK');time.sleep(2)
tap('New chat',wait=3);tap('New channel',wait=3);ed(False);sh('input','text','Kitobxon');time.sleep(1);shot('K1-kanal')
for _ in range(3):
    N=[n for n in nodes() if n.getAttribute('content-desc') in ('Next','Continue','Done','Create') or n.getAttribute('text') in ('Next','Continue','Done','Create')]
    if not N:break
    a,b,c,d=map(int,re.findall(r'\d+',N[-1].getAttribute('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2));time.sleep(2)
shot('K2-ochildi')
for _ in range(4):
    if any(n.getAttribute('text')=='Profile' for n in nodes()):break
    sh('input','keyevent','BACK');time.sleep(2)
tap('Profile');shot('E-profil');sh('input','swipe','160','463','160','145','300');time.sleep(2)
tap('Settings');tap('Account',exact=False,wait=3);sh('input','swipe','160','434','160','203','300');time.sleep(1);tap('Switch account',exact=False);shot('E0-almashtirish');tap('Add account',exact=False);time.sleep(2);shot('E1-yangi')
ed();sh('input','text','Vali');sh('input','keyevent','ENTER');time.sleep(6);shot('F-vali');ed(False);shot('L1-qidiruv');sh('input','text','kitob');time.sleep(2);shot('L2-topildi');tap('Kitobxon',exact=False,wait=3);shot('L3-korish');tap('Subscribe',wait=3);shot('L4-obuna')
sh('input','keyevent','BACK');time.sleep(2);shot('L5-qaytdi');sh('input','keyevent','BACK');time.sleep(2);shot('L6-royxat');tap('New chat',wait=3);shot('G0-kontakt');tap('Kamol',exact=False);shot('G-chat')
ed();sh('input','text','Salom');time.sleep(1);tap('Send',wait=1);shot('H-tepadan');time.sleep(2)
sh('cmd','statusbar','expand-notifications');time.sleep(3);shot('I-parda');print([(n.getAttribute('text'),n.getAttribute('content-desc'),n.getAttribute('clickable'),n.getAttribute('resource-id'),n.getAttribute('bounds')) for n in nodes() if 'Vali' in n.getAttribute('text')+n.getAttribute('content-desc') or 'expandableNotificationRow' in n.getAttribute('resource-id') or n.getAttribute('text')=='Salom'])
print('TUGMALAR',[n.getAttribute('text') for n in nodes() if n.getAttribute('text') in ('Reply','Mark as read','Ответить','Javob berish','O‘qildi','Прочитано')])
tap('Salom',wait=6);shot('J-ochildi')
print([n.getAttribute('text') for n in nodes()][:60])
sh('cmd','statusbar','collapse');time.sleep(2);shot('J2-ilova')
D=sh('dumpsys','package','uz.antela.app');print('LAUNCHER',re.findall(r'uz.antela.app/.Belgi\d',D)[:4])
for _ in range(4):
    if any(n.getAttribute('text')=='Settings' for n in nodes()):break
    sh('input','keyevent','BACK');time.sleep(2)
tap('Settings',wait=3);sh('input','swipe','160','434','160','145','400');time.sleep(2);tap('Appearance',exact=False,wait=3);sh('input','swipe','160','492','160','87','300');time.sleep(1);sh('input','swipe','160','492','160','87','300');time.sleep(1);tap('App icon',exact=False,wait=3) or (sh('input','swipe','160','492','160','203','300'),time.sleep(1),tap('App icon',exact=False,wait=3));shot('M1-belgi');tap('Bright',exact=False,wait=6) or tap('Vivid',exact=False,wait=6);shot('M2-belgi');sh('input','keyevent','HOME');time.sleep(3);sh('input','swipe','160','551','160','145','300');time.sleep(4);shot('M3-boshekran');print('YOQILGAN',re.findall(r'(?:enabled|disabled)Components:[^=]{0,300}',sh('dumpsys','package','uz.antela.app'))[:2])
sh('am','start','-W','-n','uz.antela.app/.MainActivity','--ez','sinov','true');time.sleep(4);shot('M4-qayta')
print(sh('dumpsys','notification','--noredact')[:0])
tap('Back',wait=2);tap('Back',wait=2)
tap('Video',wait=3);tap('Long',wait=3);shot('V1-videolar');tap('Add video',wait=4);shot('V2-tanlash')
V=[n for n in nodes() if re.search('(?i)video|media item',n.getAttribute('content-desc')) and n.getAttribute('bounds')!='[0,0][0,0]' and re.search('taken|Media|sinov|0:0',n.getAttribute('content-desc')+n.getAttribute('text'))]
print('VIDEOLAR',[(n.getAttribute('content-desc'),n.getAttribute('bounds')) for n in V][:6],[n.getAttribute('content-desc') for n in nodes() if n.getAttribute('content-desc')][:20])
if V:
    a,b,c,d=map(int,re.findall(r'\d+',V[0].getAttribute('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2));time.sleep(3)
    for k in ('Done','Add','Add (1)','Select'):
        if any(n.getAttribute('text')==k for n in nodes()):tap(k,wait=3);break
    time.sleep(3);shot('V3-qayerga');tap('Long video',exact=False,wait=5);shot('V4-tahrir');tap('Posting settings',exact=False,wait=2);shot('V5-sozlama');tap('360p',wait=1);tap('Done',wait=2);shot('V6-360')
    tap('Post',wait=2);sh('input','text','Sinovvideo');time.sleep(2);shot('V7-nom');tap('Post',wait=1);shot('V8-tayyorlanmoqda');time.sleep(20);shot('V9-tayyor');print('ZIP',sp.run('adb logcat -d -s ANTELA-zip | tail -4',shell=True,capture_output=True,text=True).stdout)
    sh('am','force-stop','uz.antela.app');time.sleep(2);sh('am','start','-W','-n','uz.antela.app/.MainActivity','--ez','sinov','true');time.sleep(15);tap('Video',wait=4);tap('Long',wait=5);shot('W1-qayta');sh('input','tap','160','150');time.sleep(4);shot('W2-ijro');sh('input','keyevent','BACK');time.sleep(2)
tap('Chats',last=True,wait=3);tap('News',wait=4);shot('N1-mavzular');tap('Nature',wait=1);tap('Food',wait=1);tap('Music',wait=1);tap('Done (3)',wait=5);shot('N2-news');tap('Write a post',wait=3);sh('input','text','Birinchi%spostim');time.sleep(1);shot('N3-yozish');tap('Post',wait=4);shot('N4-joylandi');sh('input','swipe','160','420','160','120','300');time.sleep(3);shot('N5-pastda');sh('input','keyevent','BACK');time.sleep(2);shot('N6-orqaga')
tap('News',wait=3)
tap('Write a post',wait=3);tap('Emoji',wait=9);shot('X1-emoji');tap('Normal',wait=3);shot('X2-oddiy');sh('input','keyevent','BACK');time.sleep(2)
tap('Profile',wait=9);shot('X3-profil');tap('Menu',wait=3);tap('Favorite song',exact=False,wait=4);shot('Z6-sevimli');tap('kuyi',exact=False,wait=6);shot('Z7-profil');tap('kuyi',exact=False,wait=3);shot('Z8-ijro');tap('Menu',wait=3);shot('X4-menyu');tap('Profile color',exact=False,wait=4);shot('X5-rang');sh('input','keyevent','BACK');time.sleep(2);shot('X6-orqaga')
tap('Settings',wait=3);shot('X7-sozlama');tap('Data and storage',exact=False,wait=4);shot('X8-internet');sh('input','keyevent','BACK');time.sleep(2);tap('Power saving',exact=False,wait=4);shot('X9-quvvat');sh('input','keyevent','BACK');time.sleep(2);tap('My work',exact=False,wait=3);shot('Y1-ijod')
PY
timeout 60 adb logcat -d | grep -iE "chromium|AndroidRuntime|antela" > logcat.txt || true
if grep -q "FATAL EXCEPTION" logcat.txt; then grep -A 20 "FATAL EXCEPTION" logcat.txt; exit 1; fi
timeout 30 adb shell pidof uz.antela.app
