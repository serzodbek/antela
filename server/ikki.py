# Ikki (va uchinchi) qurilma bilan sinov: haqiqiy sahifa + mahalliy Supabase
import os,sys,http.server,threading,functools,json
from playwright.sync_api import sync_playwright as P
D=os.path.dirname(os.path.abspath(__file__))+'/ilova';bad=[]
class H(http.server.SimpleHTTPRequestHandler):
    def log_message(s,*a):pass
    def do_GET(s):
        if s.path.split('?')[0].split('#')[0] in('/','/index.html'):
            b=open(D+'/index.html',encoding='utf8').read().replace('let pt=null;/*T*/','window.X=s=>eval(s);let pt=null;',1).replace('const OBN=1;','const OBN=0;').encode();s.send_response(200);s.send_header('Content-Type','text/html; charset=utf-8');s.send_header('Content-Length',str(len(b)));s.end_headers();s.wfile.write(b)
        else:super().do_GET()
threading.Thread(target=http.server.ThreadingHTTPServer(('127.0.0.1',8099),functools.partial(H,directory=D)).serve_forever,daemon=True).start()
def T(n,c,d=''):
    print('ok  ' if c else 'XATO',n,'' if c else str(d)[:500],flush=True)
    if not c:bad.append(n)
INIT="window.SVX="+json.dumps({'u':os.environ['API_URL'],'k':os.environ.get('ANON_KEY') or os.environ['PUBLISHABLE_KEY']})+";window.AL=[];window.AntelaApp={save:()=>true,theme:()=>{},askNotify:()=>{},pending:()=>'',clear:()=>{},notify:(...a)=>AL.push(a.slice(0,5)),share:()=>{}};"
import urllib.request,re,time
KD={}
def kod(e):
    for _ in range(40):
        try:
            L=json.load(urllib.request.urlopen('http://127.0.0.1:54324/api/v1/search?query=to:'+e))['messages']
            if L and L[0]['ID']!=KD.get(e):
                KD[e]=L[0]['ID'];m=json.load(urllib.request.urlopen('http://127.0.0.1:54324/api/v1/message/'+L[0]['ID']));return re.search(r'\b\d{6,8}\b',m['Text']).group()
        except Exception as x:pass
        time.sleep(.3)
    return '000000'
class A:
    n=0
    def __init__(s,b,nm):
        s.nm=nm;s.cx=b.new_context(viewport={'width':390,'height':800},locale='uz-UZ',color_scheme='dark',has_touch=True);s.cx.add_init_script(INIT);s.g=s.cx.new_page();s.g.set_default_timeout(6000);s.qad()
        s.g.on('pageerror',lambda e:T(nm+' js',0,str(e)+(e.stack or '')[:400]));s.g.on('console',lambda m:m.type=='error' and print('  ',nm,m.text[:200]));s.g.goto('http://127.0.0.1:8099/');s.W(2500)
    def qad(s):
        # kirish sahifasi bittalab so‘raydi: keyingi maydon ko‘rinmasa, “Davom etish” bosiladi
        g=s.g;f0=g.fill
        def f(q,v,**k):
            if q in('#re8','#rp8') and not g.locator(q).count() and g.locator('#lock .krp').count():g.click('#lock .ok');g.wait_for_timeout(200)
            return f0(q,v,**k)
        g.fill=f
        c0=g.click
        def c(q,**k):
            if q=='[data-md="1"]' and not g.locator(q).count() and g.locator('[data-md="0"]').count():return
            return c0(q,**k)
        g.click=c
    def W(s,t):s.g.wait_for_timeout(t)
    def ev(s,x):return s.g.evaluate('x=>X(x)',x)
    def sh(s,t):A.n+=1;s.g.screenshot(path=f'{A.n:02d}-{s.nm}-{t}.png')
    def till(s,x,t=9000):
        for _ in range(t//200):
            try:
                if s.ev(x):return True
            except Exception as e:pass
            s.W(200)
        return False
    def cl(s):s.ev("(document.querySelectorAll('dialog[open]').forEach(d=>d.close()),1)");s.W(100)
    def reg(s,n,e,p):s.g.fill('#rn',n);s.g.fill('#re8',e);s.g.fill('#rp8',p);s.g.click('#lock .ok');s.kd(e)
    def kd(s,e):
        s.g.wait_for_selector('#rk8');s.g.fill('#rk8',kod(e));s.g.click('#lock .ok')
    def say(s,t):s.g.fill('#txt',t);s.g.click('#send');s.W(150)
IMG='''(()=>{const k=document.createElement('canvas');k.width=500;k.height=400;const g=k.getContext('2d');for(let i=0;i<400;i++){g.fillStyle='hsl('+i*7%360+',80%,50%)';g.fillRect(i*37%500,i*53%400,40,40)}return k.toDataURL('image/jpeg',.9)})()'''
with P() as p:
    b=p.chromium.launch(args=['--autoplay-policy=no-user-gesture-required'])
    a=A(b,'Ali');a.sh('kirish');a.g.fill('#rn','Ali');a.g.fill('#re8','ali@test.uz');a.g.fill('#rp8','qisqa');a.g.click('#lock .ok');a.W(300);T('qisqa parol',"8 ta" in a.g.inner_text('#re'));a.g.fill('#rp8','parol-12345');a.W(100);a.sh('kuch');a.g.click('#lock .ok');a.g.wait_for_selector('#rk8');a.sh('kod');k=kod('ali@test.uz');a.g.fill('#rk8','111111');a.g.click('#lock .ok');T('noto‘g‘ri kod',a.till("/eskirgan/.test($('re').textContent)"),a.g.inner_text('#re'));a.g.reload();a.W(2500);T('qayta ochilganda kod oynasi turadi',a.g.locator('#rk8').count()==1);a.g.fill('#rk8',k);a.g.click('#lock .ok')
    T('Ali kirdi',a.till("S.reg&&!!S.sv&&$('lock').hidden"),a.g.inner_text('#lock')[:200]);T('Ali ID 1, egasi',a.ev("S.id===1&&AC===''&&G.list.join()===''"),a.ev("JSON.stringify([S.id,AC,G.list])"));a.sh('royxat')
    B=A(b,'Vali');B.g.click('[data-md="1"]');B.g.fill('#re8','ali@test.uz');B.g.fill('#rp8','notogri-parol');B.g.click('#lock .ok');T('noto‘g‘ri parol',B.till("/noto‘g‘ri/.test($('re').textContent)"));B.sh('notogri');B.g.click('[data-md="0"]');B.reg('Vali','vali@test.uz','parol-12345')
    T('yangi hisob xatosiz',True);T('Vali kirdi',B.till("S.reg&&!!S.sv&&$('lock').hidden"),B.g.inner_text('#lock')[:200]);T('Vali ID 51, egasi emas',B.ev("S.id===51&&AC==='b'&&G.list.join()==='b'&&!G.list.includes('')"),B.ev("JSON.stringify([S.id,AC,G.list])"));B.W(3500);B.sh('royxat')
    B.ev("(S.page='soz',list(),1)");B.W(300);T('admin panel ko‘rinmaydi',B.g.locator('[data-w=adm]').count()==0);B.ev("(S.page='chat',list(),1)")
    T('jonli aloqa',a.till("!!window.svJ") and B.till("!!window.svJ"))
    B.g.click('#find');B.g.fill('#find','ali');T('qidiruvda topildi',B.till("[...document.querySelectorAll('#list [data-gs]')].some(b=>/Ali/.test(b.textContent))"),B.g.inner_text('#list')[:300]);B.sh('qidiruv');B.g.locator('#list [data-gs]').first.click();B.W(400);B.say('Salom, Ali!');B.sh('yozdi')
    T('Aliga yetib keldi',a.till("S.chats.some(c=>c.pu&&last(c)?.[1]==='Salom, Ali!')"),a.ev("JSON.stringify(S.chats.filter(c=>c.pu))"));T('o‘qilmagan 1',a.ev("S.chats.find(c=>c.pu).u")==1,a.ev("S.chats.find(c=>c.pu)?.u"));T('bildirishnoma',a.till("window.AL.some(x=>x[3]==='Salom, Ali!')"),a.g.evaluate('JSON.stringify(AL)'));a.sh('keldi')
    T('yuborildi, bitta belgi',B.till("(()=>{const c=S.chats.find(c=>c.pu),m=last(c);return m[4].id9&&!m[4].pn&&(c.pl||0)<m[4].id9})()"));B.sh('bitta')
    ci=a.ev("S.chats.find(c=>c.pu).id");a.g.evaluate('h=>location.hash=h',ci);a.W(800);T('o‘qildi, ikki belgi',B.till("(()=>{const c=S.chats.find(c=>c.pu),m=last(c);return c.pl>=m[4].id9})()"),B.ev("JSON.stringify(S.chats.find(c=>c.pu))"));B.sh('ikkita')
    # javob
    a.ev("(ctx={t:'Salom, Ali!',ts:last(get(S.cur))[2]},1)");a.say('Vaalaykum assalom');T('javob keldi',B.till("last(S.chats.find(c=>c.pu))[1]==='Vaalaykum assalom'"));T('javob bog‘landi',B.ev("(()=>{const c=S.chats.find(c=>c.pu),m=last(c);return m[4].rt===c.m[0][2]})()"),B.ev("JSON.stringify(S.chats.find(c=>c.pu).m)"))
    B.ev("(()=>{const c=S.chats.find(c=>c.pu);rxT(c,last(c),'🔥');return 1})()");T('reaksiya keldi',a.till("last(get(S.cur))[4].rs?.['🔥']===1"),a.ev("JSON.stringify(last(get(S.cur)))"));B.ev("(()=>{const c=S.chats.find(c=>c.pu);rxT(c,last(c),'🔥');return 1})()");T('reaksiya olindi',a.till("!last(get(S.cur))[4].rs"))
    a.ev("(()=>{const m=last(get(S.cur));m[1]='Vaalaykum assalom!!';m[4].ed=Date.now();save();return 1})()");T('tahrir keldi',B.till("(()=>{const m=last(S.chats.find(c=>c.pu));return m[1]==='Vaalaykum assalom!!'&&m[4].ed})()"),B.ev("JSON.stringify(last(S.chats.find(c=>c.pu)))"));B.sh('tahrir')
    # rasm, ovoz
    a.ev(f"(()=>{{const c=get(S.cur);c.m.push([1,'Rasm izohi',Date.now(),0,{{img:{IMG}}}]);deliver(c,last(c));all();return 1}})()");T('rasm keldi',B.till("(()=>{const m=last(S.chats.find(c=>c.pu));return m[1]==='Rasm izohi'&&IMG.test(m[4].img||'')})()",20000),B.ev("JSON.stringify(last(S.chats.find(c=>c.pu))).slice(0,300)"));B.W(500);B.sh('rasm')
    a.g.evaluate("""async()=>{const n=8000,b=new DataView(new ArrayBuffer(44+n));const w=(o,s)=>[...s].forEach((c,i)=>b.setUint8(o+i,c.charCodeAt()));w(0,'RIFF');b.setUint32(4,36+n,1);w(8,'WAVEfmt ');b.setUint32(16,16,1);b.setUint16(20,1,1);b.setUint16(22,1,1);b.setUint32(24,8000,1);b.setUint32(28,8000,1);b.setUint16(32,1,1);b.setUint16(34,8,1);w(36,'data');b.setUint32(40,n,1);window.WB=new Blob([b],{type:'audio/wav'})}""")
    a.ev("(()=>{mput('vv1',window.WB);const c=get(S.cur);c.m.push([1,'',Date.now(),0,{vo:{id:'vv1',s:1,d:'0:01',w:[3,5,8,4]}}]);deliver(c,last(c));all();return 1})()");T('ovoz keldi',B.till("(()=>{const v=last(S.chats.find(c=>c.pu))[4].vo;return v&&!!FM[v.id]})()",20000),B.ev("JSON.stringify(last(S.chats.find(c=>c.pu)))"));B.sh('ovoz')
    # hammada o'chirish
    a.ev("(()=>{const c=get(S.cur),m=c.m.find(m=>m[1]==='Rasm izohi');delAll(c,m);c.m=c.m.filter(x=>x!==m);all(1);return 1})()");T('hammada o‘chdi',B.till("!S.chats.find(c=>c.pu).m.some(m=>m[1]==='Rasm izohi')"))
    # internet uzilishi
    B.cx.set_offline(True);B.W(500);B.g.evaluate("location.hash=X('S.chats.find(c=>c.pu).id')");B.W(400);B.say('Internetsiz yozildi');B.W(800);T('kutmoqda',B.ev("!!last(S.chats.find(c=>c.pu))[4].pn"));B.sh('internetsiz');a.say('Sen yo‘qligingda yozdim');a.W(500);B.cx.set_offline(False)
    T('ulangach ketdi',a.till("get(S.cur).m.some(m=>m[1]==='Internetsiz yozildi')",25000),a.ev("JSON.stringify(get(S.cur).m.map(m=>m[1]))"));T('yo‘qligida kelgani ham keldi',B.till("S.chats.find(c=>c.pu).m.some(m=>m[1]==='Sen yo‘qligingda yozdim')",20000));T('takror yo‘q',a.ev("get(S.cur).m.filter(m=>m[1]==='Internetsiz yozildi').length")==1);T('B da takror yo‘q',B.ev("(()=>{const L=S.chats.find(c=>c.pu).m.map(m=>m[4].id9);return new Set(L).size===L.length&&L.every(Boolean)})()"),B.ev("JSON.stringify(S.chats.find(c=>c.pu).m.map(m=>[m[1],m[4].id9]))"));B.sh('ulandi')
    T('onlayn',a.till("get(S.cur).on8===1",30000));a.sh('onlayn')
    # profil
    a.ev(f"(()=>{{S.me='Ali Valiyev';S.ph={IMG};all(1);return 1}})()");a.W(2500);B.ev("(svS1?0:0,1)") if False else None;B.g.reload();B.W(3000);T('qayta ochilganda saqlangan',B.till("S.chats.find(c=>c.pu)?.m.length>=5"),B.ev("JSON.stringify([S.reg,!!S.sv,AC,G.list,S.chats.length])"));T('ism va rasm yangilandi',B.till("(()=>{const c=S.chats.find(c=>c.pu);return c.n==='Ali Valiyev'&&IMG.test(c.ph||'')})()",12000),B.ev("JSON.stringify([S.chats.find(c=>c.pu).n,(S.chats.find(c=>c.pu).ph||'').length])"));B.sh('qayta')
    # uchinchi qurilma: Vali boshqa telefondan
    C=A(b,'Vali2');C.g.click('[data-md="1"]');C.g.fill('#re8','vali@test.uz');C.g.fill('#rp8','parol-12345');C.g.click('#lock .ok');T('boshqa telefondan kirdi',C.till("S.reg&&!!S.sv&&S.id===51",12000),C.g.inner_text('#lock')[:200]);T('eski yozishma keldi',C.till("S.chats.find(c=>c.pu)?.m.length>=5",15000),C.ev("JSON.stringify(S.chats.map(c=>[c.n,c.m.length]))"));C.g.evaluate("location.hash=X('S.chats.find(c=>c.pu).id')");C.W(900);C.sh('tarix');T('meniki o‘ngda',C.ev("S.chats.find(c=>c.pu).m.find(m=>m[1]==='Salom, Ali!')[0]")==1)
    C.say('Boshqa telefondan');T('ikkinchi telefonimga ham keldi',B.till("S.chats.find(c=>c.pu).m.some(m=>m[1]==='Boshqa telefondan'&&m[0]===1)"));T('Aliga ham',a.till("get(S.cur).m.some(m=>m[1]==='Boshqa telefondan'&&!m[0])"));a.sh('oxiri')
    # QR va ID bilan
    D3=A(b,'Zara');D3.reg('Zara','zara@test.uz','parol-12345');D3.till("S.reg&&!!S.sv");D3.W(800);D3.ev("(nKo(),1)");D3.g.fill('#nk1','51');T('ID bilan topildi',D3.till("!!document.querySelector('#nkr [data-nw]')"));D3.sh('id');D3.g.click('#nkr [data-nw]');D3.W(300);D3.say('Zaraman');T('yangi odamdan keldi',B.till("S.chats.some(c=>c.n==='Zara'&&last(c)?.[1]==='Zaraman')",12000));B.sh('zara');T('Ali ko‘rmaydi',not a.ev("S.chats.some(c=>c.n==='Zara')"))
    # bitta telefonda ikki hisob, chiqish va qayta kirish
    D3.ev("(newAcc(),1)");D3.W(300);D3.reg('Zara ikkinchi','zara2@test.uz','parol-12345');T('ikkinchi hisob',D3.till("S.reg&&!!S.sv&&S.me==='Zara ikkinchi'",12000),D3.g.inner_text('#lock')[:200]);T('ikki hisob joyida',D3.ev("G.list.length")==2 and not D3.ev("G.list.includes('')"),D3.ev("JSON.stringify([G.list,AC])"));T('yozishmalar aralashmagan',D3.ev("S.chats.filter(c=>c.pu).length")==0)
    D3.ev("(svXt(),1)");D3.W(1500);T('chiqdi, birinchisi qoldi',D3.till("S.me==='Zara'&&G.list.length===1"),D3.ev("JSON.stringify([S.me,G.list,AC])"));D3.ev("(svXt(),1)");D3.W(800);T('kirish oynasi',D3.g.locator('.sv8').count()==1);D3.g.fill('#re8','zara@test.uz');D3.g.fill('#rp8','parol-12345');D3.g.click('#lock .ok');T('qayta kirdi, yozishma qaytdi',D3.till("S.reg&&S.chats.some(c=>c.pu&&c.m.some(m=>m[1]==='Zaraman'))",12000),D3.ev("JSON.stringify(S.chats.map(c=>[c.n,c.m.length]))"));D3.sh('qaytdi')
    # eski (serversiz) foydalanuvchi ulanadi
    E=A(b,'Eski');E.ev("(S.reg=1,S.me='Eski',S.chats.push({id:'z1',k:'g',own:1,n:'Eski guruh',m:[[1,'a',5,0,{}]],u:0,mb:[]}),dirty=1,flush(),1)");E.g.reload();E.W(2500);E.sh('ulash');E.g.fill('#re8','eski@test.uz');E.g.fill('#rp8','parol-12345');E.g.click('#lock .ok');E.kd('eski@test.uz');T('eski foydalanuvchi ulandi',E.till("S.reg&&!!S.sv&&S.id>51",12000),E.g.inner_text('#lock')[:200]);T('eski guruhi joyida',E.ev("S.chats.some(c=>c.n==='Eski guruh')")and not E.ev("G.list.includes('')"));E.W(800);E.g.reload();E.W(2500);T('qayta ochilganda joyida',E.till("S.me==='Eski'&&!!S.sv&&S.chats.some(c=>c.n==='Eski guruh')"),E.ev("JSON.stringify([S.me,G.list,AC])"));E.sh('eski')
    # telefonda ikki eski akkaunt bor, ega ikkinchisida turib kiradi
    F=A(b,'Ega2');F.ev("(S.reg=1,S.me='Asosiy',dirty=1,flush(),AC='b',G.list=['','b'],G.cur='b',S=fresh(1),S.reg=1,S.id=51,S.me='Ikkinchi',svG(),dirty=1,flush(),1)");F.g.reload();F.W(2500);F.sh('ikki eski akkaunt');T('o‘tish tugmasi',F.g.locator('[data-go8]').count()==1)
    F.g.click('[data-md="1"]');F.g.fill('#re8','ali@test.uz');F.g.fill('#rp8','parol-12345');F.g.click('#lock .ok');T('asosiyga ulandi',F.till("AC===''&&S.id===1&&!!S.sv&&S.me==='Asosiy'&&$('lock').hidden",12000),F.g.inner_text('#lock')[:200]+F.ev("JSON.stringify([AC,S.id,S.me])"));T('ikkinchisi joyida',F.ev("G.list.join()===',b'&&rd('b').me==='Ikkinchi'&&!rd('b').sv"));F.W(1500);F.sh('ulandi')
    F.ev("(go('b'),1)");F.W(800);T('ikkinchisi ulashni so‘raydi',not F.ev("$('lock').hidden"));F.g.click('[data-md="1"]');F.g.fill('#re8','ali@test.uz');F.g.fill('#rp8','parol-12345');F.g.click('#lock .ok');T('o‘sha hisobga o‘tkazdi',F.till("AC===''&&S.id===1&&$('lock').hidden",12000),F.g.inner_text('#lock')[:200]);F.ev("(go('b'),1)");F.W(600);F.g.click('[data-go8=""]');F.W(700);T('tugma bilan qaytdi',F.ev("AC===''&&$('lock').hidden"));T('xabar yozadi',F.till("!!window.svJ"));F.sh('oxir')
    # ortiqcha akkauntlarni o'chirish
    F.ev("(G.sv2='',1)");T('ortiqcha akkaunt so‘raldi',F.till("/Ortiqcha/.test(document.querySelector('#act')?.textContent||'')"),'');F.W(300);F.sh('ortiqcha');F.g.click('#act >> text="O‘chirish"');F.W(600);T('bitta qoldi',F.ev("G.list.join()===''&&!rd('b')&&S.me==='Asosiy'"),F.ev("JSON.stringify(G.list)"))
    # bitta emailga bitta hisob, parolni tiklash
    R=A(b,'Tikla');R.g.fill('#rn','Boshqa');R.g.fill('#re8','ALI@test.uz');R.g.fill('#rp8','parol-99999');R.g.click('#lock .ok');T('band email',R.till("/hisob ochilgan/.test($('re').textContent)"),R.g.inner_text('#lock')[:300]);R.sh('band')
    R.g.click('[data-md="1"]');R.g.fill('#re8','zara@test.uz');R.g.click('[data-fg]');R.W(200);T('email ko‘chdi',R.g.input_value('#re8')=='zara@test.uz');R.sh('unutdim');R.g.click('#lock .ok');R.g.wait_for_selector('#rk8');R.W(200);R.sh('tiklash kodi');R.g.fill('#rk8',kod('zara@test.uz'));R.g.click('#lock .ok');R.g.wait_for_selector('#rp8');R.g.fill('#rp8','yangi-parol-77');R.sh('yangi parol');R.g.click('#lock .ok');T('yangi parol bilan kirdi',R.till("S.reg&&S.me==='Zara'&&$('lock').hidden",12000),R.g.inner_text('#lock')[:200])
    R.ev("(WX.akk(),1)");R.W(400);R.sh('akkaunt');T('email ko‘rinadi','zara@test.uz' in R.g.inner_text('#pg'));R.g.click('#pg [data-w1=pw8]');R.W(300);R.g.fill('#q0','xato-parol-1');R.g.fill('#q1','uchinchi-88');R.g.click('#frm .ok');R.W(1500);r=os.popen
    R.ev("(svPw(),1)");R.W(200);R.sh('parol almashtirish');R.g.fill('#q0','yangi-parol-77');R.g.fill('#q1','uchinchi-88');R.g.click('#frm .ok');R.W(2500);R.ev("(document.querySelectorAll('dialog[open]').forEach(d=>d.close()),svXt(),1)");R.W(900);R.g.fill('#re8','zara@test.uz');R.g.fill('#rp8','yangi-parol-77');R.g.click('#lock .ok');T('eski parol ishlamaydi',R.till("/noto‘g‘ri/.test($('re').textContent)"));R.g.fill('#rp8','uchinchi-88');R.g.click('#lock .ok');T('ichkarida almashtirilgan parol ishlaydi',R.till("S.reg&&S.me==='Zara'",12000),R.g.inner_text('#lock')[:200])
    b.close()
print('JAMI XATO' if bad else 'HAMMASI TOZA',bad);sys.exit(1 if bad else 0)
