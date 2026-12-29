# Emulyatorda ilovani ochib, ro‘yxatdan o‘tib, bo‘limlarni aylanib chiqadi.
set -e
adb install -r ANTELA.apk
adb shell cmd uimode night yes || true
adb shell mkdir -p /sdcard/Pictures /sdcard/Movies /sdcard/Music /sdcard/Download || true
adb push sinov.jpg /sdcard/Pictures/ && adb push sinov.mp4 /sdcard/Movies/ && adb push sinov.webm /sdcard/Movies/ && adb push sinov.mp3 /sdcard/Music/
for f in Pictures/sinov.jpg Movies/sinov.mp4 Movies/sinov.webm Music/sinov.mp3; do adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/$f || true; done
adb logcat -c
python3 - <<'PY'
import subprocess as sp,time,re,xml.dom.minidom as M
sh=lambda *a:sp.run(['adb','shell',*a],capture_output=True,text=True).stdout
def shot(n):open(n+'.png','wb').write(sp.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def nodes():
    for _ in range(4):
        sh('uiautomator','dump','/sdcard/u.xml');x=sh('cat','/sdcard/u.xml')
        try:return M.parseString(x[x.index('<?xml'):]).getElementsByTagName('node')
        except Exception:time.sleep(1)
    return []
def tap(t,exact=True,last=False,wait=2):
    L=[n for n in nodes() if any((v==t if exact else t in v) for v in (n.getAttribute('text'),n.getAttribute('content-desc')))]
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
tap('Clips',wait=3);tap('Videos',wait=3);shot('V1-videolar');tap('Add video',wait=4);shot('V2-tanlash')
V=[n for n in nodes() if re.search('(?i)video|media item',n.getAttribute('content-desc')) and n.getAttribute('bounds')!='[0,0][0,0]' and re.search('taken|Media|sinov|0:0',n.getAttribute('content-desc')+n.getAttribute('text'))]
print('VIDEOLAR',[(n.getAttribute('content-desc'),n.getAttribute('bounds')) for n in V][:6],[n.getAttribute('content-desc') for n in nodes() if n.getAttribute('content-desc')][:20])
if V:
    a,b,c,d=map(int,re.findall(r'\d+',V[0].getAttribute('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2));time.sleep(3)
    for k in ('Done','Add','Add (1)','Select'):
        if any(n.getAttribute('text')==k for n in nodes()):tap(k,wait=3);break
    time.sleep(3);shot('V3-qayerga');tap('Long video',exact=False,wait=5);shot('V4-tahrir');tap('Posting settings',exact=False,wait=2);shot('V5-sozlama');tap('360p',wait=1);tap('Done',wait=2);shot('V6-360')
    tap('Post',wait=2);sh('input','text','Sinovvideo');time.sleep(2);shot('V7-nom');tap('Post',wait=1);shot('V8-tayyorlanmoqda');time.sleep(20);shot('V9-tayyor');print('ZIP',sp.run('adb logcat -d -s ANTELA-zip | tail -4',shell=True,capture_output=True,text=True).stdout)
    sh('am','force-stop','uz.antela.app');time.sleep(2);sh('am','start','-W','-n','uz.antela.app/.MainActivity','--ez','sinov','true');time.sleep(15);tap('Clips',wait=4);tap('Videos',wait=5);shot('W1-qayta');sh('input','tap','160','150');time.sleep(4);shot('W2-ijro');sh('input','keyevent','BACK');time.sleep(2)
tap('Chats',last=True,wait=3);tap('News',wait=4);shot('N1-mavzular');tap('Nature',wait=1);tap('Books',wait=1);tap('Music',wait=1);tap('Done (3)',wait=5);shot('N2-news');tap('Write a post',wait=3);sh('input','text','Birinchi%spostim');time.sleep(1);shot('N3-yozish');tap('Post',wait=4);shot('N4-joylandi');sh('input','swipe','160','420','160','120','300');time.sleep(3);shot('N5-pastda');sh('input','keyevent','BACK');time.sleep(2);shot('N6-orqaga')
PY
adb logcat -d | grep -iE "chromium|AndroidRuntime|antela" > logcat.txt || true
if grep -q "FATAL EXCEPTION" logcat.txt; then grep -A 20 "FATAL EXCEPTION" logcat.txt; exit 1; fi
adb shell pidof uz.antela.app
