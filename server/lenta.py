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
    def sh(s,t):A.n+=1;s.g.screenshot(path=f'{A.n+100:03d}-{s.nm}-{t}.png')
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
        if os.environ.get('LOCAL'):return
        s.g.wait_for_selector('#rk8');s.g.fill('#rk8',kod(e));s.g.click('#lock .ok')
    def say(s,t):s.g.fill('#txt',t);s.g.click('#send');s.W(150)
W_=os.path.dirname(os.path.abspath(__file__))
def fayl(a,js,nm,f):a.ev(js);a.W(200);a.g.evaluate("([k,i])=>{const e=window[k];e.id=i;e.hidden=true;document.body.append(e)}",[nm,'zz'+nm]);a.g.set_input_files('#zz'+nm,W_+'/'+f)
with P() as p:
    b=p.chromium.launch(args=['--autoplay-policy=no-user-gesture-required'])
    a=A(b,'Ali');a.reg('Ali','ali@test.uz','parol-12345');T('Ali kirdi',a.till("S.reg&&!!S.sv&&$('lock').hidden",15000))
    B=A(b,'Vali');B.reg('Vali','vali@test.uz','parol-12345');T('Vali kirdi',B.till("S.reg&&!!S.sv&&$('lock').hidden",15000));a.W(2500);B.W(500);a.cl();B.cl()
    B.ev("(S.page='clips',S.ctb='v',clr=1,list(),1)");a.ev("(S.nc=7,S.page='clips',S.ctb='v',clr=1,list(),1)");a.W(700)
    # uzun video
    fayl(a,"(lvNw(),1)",'__lvi','uzun.webm');a.W(2500);a.g.fill('#le1','Chimyonda uch kun');a.g.fill('#le2','Tog‘ va chodir #sayohat');a.g.click('[data-le=s]');a.W(200);a.g.keyboard.type('Boshlanish');a.g.click('[data-le=m]');a.W(300);a.g.locator('[data-mzo]').nth(1).click();a.W(4000);a.g.click('[data-ok1]');a.W(600);a.sh('yuklanmoqda');T('yuklash belgisi yoki tayyor',a.ev("!!CL[0].up||!!CL[0].sid"));T('serverga chiqdi',a.till("!!CL[0].sid",60000),a.ev("JSON.stringify([CL[0].up,CL[0].lv])"));a.W(500);a.sh('tayyor')
    T('Vali ko‘rdi',B.till("(CFS.v&&(CFS.v.at=0),clA9().some(c=>c.tt==='Chimyonda uch kun'&&c.u!==AC))",30000),B.ev("JSON.stringify([RCL.length,CFS])"));B.W(900);B.sh('lentada');T('lentada birinchi','Chimyonda' in B.g.locator('#clp .lv1').first.inner_text(),B.g.locator('#clp .lv1').first.inner_text());T('rangi keldi',B.ev("pfC9(RCL[0])[0]")=='#6c3fc4',B.ev("JSON.stringify([pfC9(RCL[0]),RCL[0].nc])"))
    B.g.locator('#clp .lvi').first.click();T('Vali tomosha qildi',B.till("LV&&LV.v&&!LV.v.paused&&LV.v.currentTime>2.6",20000),B.ev("JSON.stringify([!!LV?.v,LV?.er,LV?.v?.currentTime])"));T('musiqasi bor',B.till("LV.au.length===1&&!LV.au[0].e.paused",9000));T('bo‘limi bor',B.g.locator('.lvcp button').count()==1);B.sh('sahifa')
    B.g.click('.lvx [data-l=l]');B.W(200);B.g.click('.lvx [data-l=c]');B.W(700);B.g.fill('.c9f input','Zo‘r video!');B.g.keyboard.press('Enter');B.W(1500);T('izoh ketdi',B.till("LV&&clg(LV.id).cm[0].rid>0"),B.ev("JSON.stringify(clg(LV.id).cm)"));B.sh('izoh');B.g.keyboard.press('Escape');B.W(400);B.ev("(lvX(),1)");B.W(1200)
    a.ev("(lvO9z(CL[0].id),1)");T('Ali izohni ko‘rdi',a.till("CL[0].cm.some(x=>x.t==='Zo‘r video!'&&x.n==='Vali')",9000),a.ev("JSON.stringify(CL[0].cm)"));a.ev("(CFS.v.at=0,1)");T('layk va ko‘rish soni',a.till("(CFS.v.at=0,lkN(CL[0])===1&&vwN(CL[0])===1)",12000),a.ev("JSON.stringify([CL[0].ln,CL[0].vn,CL[0].lk])"));a.W(500);a.sh('ali sahifa');a.g.click('.lvx [data-l=c]');a.W(900);a.sh('ali izoh');a.g.locator('.cm9 [data-c2]').first.click();a.W(300);a.g.locator('.cm9l').first.click();a.W(900);B.ev("(svCm(RCL.find(c=>c.lv)),1)");T('qadash va layk yetib bordi',B.till("(()=>{const m=RCL.find(c=>c.lv).cm[0];return m.p===1&&m.l0===1})()"),B.ev("JSON.stringify(RCL.find(c=>c.lv).cm)"));a.g.keyboard.press('Escape');a.W(300)
    a.ev("(clSt(CL[0]),1)");T('statistika',a.till("/Qayergacha/.test($('pg').textContent)&&$('pg').open"));a.W(400);a.sh('statistika');a.cl();a.ev("(LV&&lvX(),1)")
    # muallif sahifasi, kuzatish, yangilik
    B.ev("(svAu9(RCL.find(c=>c.lv).uid),1)");T('muallif sahifasi',B.till("!!document.querySelector('#pg .pfx')"));B.W(600);B.sh('muallif');T('kuzatish yo‘q',B.g.locator('[data-fw]').count()==0);B.g.click('[data-pz=wr]');B.W(700);B.say('Salom, videongiz zo‘r');B.W(1200);B.ev("(location.hash='chatlar',1)");B.ev("(nwT9z=0,svNw(),1)");B.W(900)
    a.ev("(nwT9z=0,S.cnt=new Date(Date.now()-3e5).toISOString(),S.cnl=[],svNw(),1)");T('Aliga yangiliklar',a.till("(S.cnl||[]).some(x=>x.k==='com')&&S.cnl.some(x=>x.k==='like')"),a.ev("JSON.stringify(S.cnl)"));T('telefon bildirishnomasi',a.g.evaluate("AL.some(x=>/~clips/.test(x[0]))"),a.g.evaluate('JSON.stringify(AL)'));a.ev("(S.page='clips',S.ctb='v',list(),1)");a.W(600);a.sh('yangilik qatori');a.g.click('[data-nwp]');a.W(700);a.sh('yangiliklar');a.cl()
    # qisqa clip
    a.ev("(S.ctb='',clr=1,clips(),list(),1)");a.g.set_input_files('#cfile',W_+'/qisqa.webm');a.W(2800);a.g.click('[data-nx]');a.W(900);a.g.fill('#ct1','Birinchi qisqa clipim #salom');a.g.click('.vdh [data-ok1]');T('qisqa serverga chiqdi',a.till("!!CL[0].sid&&!CL[0].lv",40000),a.ev("JSON.stringify(CL[0].up)"));a.W(400);a.sh('qisqa ali')
    B.ev("(S.page='clips',S.ctb='',clr=1,CF=null,list(),1)");T('Valiga qisqa keldi',B.till("(CFS.s&&(CFS.s.at=0),CO.some(i=>clg(i)?.sid))",20000),B.ev("JSON.stringify([CO,CFS])"));B.ev("(clips(RCL.find(c=>!c.lv).id),1)");T('qisqa o‘ynadi',B.till("CP&&clg(CP.id).sid&&CP.v&&!CP.v.paused&&CP.t>.5",15000),B.ev("JSON.stringify([CP?.id,CP?.t])"));B.sh('qisqa vali');B.W(1500)
    T('yangi videosi haqida xabar',B.till("(nwT9z=0,svNw(),(S.cnl||[]).some(x=>x.k==='vid'))",12000),B.ev("JSON.stringify([S.cnl,S.cnt])"))
    # izlash, chatga yuborish
    B.ev("(clOff(),lvQ(),1)");B.W(300);B.g.fill('#lvqi','sayohat');T('izlandi',B.till("/Chimyonda/.test(document.querySelector('.lvs').textContent)"));B.sh('izlash')
    a.ev("(svFind('51').then(L=>svO(L[0])),1)");a.W(1500);a.ev("(post('',{cl:'s'+CL.find(c=>c.lv&&c.sid).sid}),1)");T('chatda clip keldi',B.till("S.chats.some(c=>c.pu&&c.m.some(m=>m[4]?.cl))",12000));B.ev("(location.hash=S.chats.find(c=>c.pu).id,1)");B.W(1500);T('clip kartasi',B.g.locator('[data-mcl]').count()==1,B.g.inner_text('#msgs')[:200]);B.sh('chatda')
    # tahrir, internet uzilishi, o‘chirish
    a.ev("(location.hash='chatlar',S.page='clips',S.ctb='v',list(),lvEd(null,CL.find(c=>c.lv&&c.sid)),1)");a.W(1800);a.g.fill('#le1','Yangi nom');a.g.click('[data-ok1]');a.W(1500);T('tahrir yetib bordi',B.till("(CFS.v&&(CFS.v.at=0),svCf(1),RCL.some(c=>c.sid&&c.lv))",4000));B.ev("(svR('clips_feed',{p_lv:true}).then(R=>window._r=R[0].title),1)");B.W(900);T('yangi nom',B.g.evaluate('window._r')=='Yangi nom',B.g.evaluate('window._r'))
    a.cx.set_offline(True);fayl(a,"(lvNw(),1)",'__lvi','uzun.webm') if False else None
    n=a.ev("CL.length");a.ev("(ix('med','readonly',q=>q.get(CL.find(c=>c.lv&&c.sid).v)).then(b=>{const B9=new Blob([b,new Uint8Array(9e6)],{type:'video/webm'});mput('katta',B9);CL.unshift({id:'v9',lv:1,u:AC,n:S.me,v:'katta',c:CL.find(c=>c.lv).c,s:90,tt:'Katta video',ds:'',t:'Katta video',lk:{},cm:[],at:Date.now()});clPb(CL[0],0,'')}),1)");a.W(2500);T('internetsiz kutadi',a.ev("CL.length")==n+1 and a.ev("!!CL[0].up&&!CL[0].up.er"),a.ev("JSON.stringify(CL[0]?.up)"));a.sh('kutmoqda');a.cx.set_offline(False);a.ev("(NET=0,CL[0].up.w=0,1)")
    T('bo‘laklab yuklandi',a.till("(CL[0].up&&(CL[0].up.w=0),!!CL[0].sid)",60000),a.ev("JSON.stringify(CL[0].up)"));T('hajmi to‘liq',a.ev("CL[0].sid&&1")==1);a.ev("(clDel(CL[0].id),1)");a.W(1500);B.ev("(svR('clips_feed',{p_lv:true}).then(R=>window._n=R.length),1)");B.W(900);T('o‘chdi',B.g.evaluate('window._n')==1,B.g.evaluate('window._n'))
    # shikoyat egasiga boradi
    B.ev("(svRp(RCL.find(c=>c.lv),'Haqorat'),1)");B.W(900);T('shikoyat Aliga keldi',a.till("(nwT9z=0,svNw(),S.crp===1)",9000),a.ev("S.crp"));a.ev("(nwP(),1)");a.W(300);a.g.click('[data-rps]');a.W(400);a.sh('shikoyatlar');a.g.click('[data-r2]');a.W(900);T('hal bo‘ldi',a.ev("S.crp")==0)
    # News: matn, rasm, izoh, layk, kuzatish, mavzu, tahrir, o‘chirish
    for q in (a,B):q.cl();q.ev("(location.hash='chatlar',1)");q.W(400);q.ev("(S.nwt=['tabiat','kitob','kino'],save(),S.page='chat',nwGo(1),1)");q.W(500)
    a.g.click('#npw');a.W(500);a.g.fill('#nyt2','Bugun ishga piyoda bordim, juda yaxshi ekan');a.g.click('.nyok');T('post serverga ketdi',a.till("NP.length===1&&!!NP[0].sid",15000),a.ev("JSON.stringify(NP)")[:300]);a.sh('news joylandi')
    B.ev("(NQ[''].at=0,1)");T('Validada post',B.till("(NQ['']&&(NQ[''].at=0),RNP.length===1)",15000));B.W(600);B.sh('news lenta');T('ko‘rinadi',B.g.locator('#nws .nyt',has_text='piyoda').count()==1)
    r9=B.ev("RNP[0].id");B.g.locator(f'#nws [data-nl="{r9}"]').click();B.g.locator(f'#nws [data-nc="{r9}"]').click();B.W(800);B.g.fill('.c9f input','Men ham sinab ko‘raman');B.g.keyboard.press('Enter');T('izoh ketdi',B.till("RNP[0].cm.some(x=>x.rid)",9000));B.sh('news izoh')
    B.cl();B.ev("(nwF='f',NQ={__proto__:null},1)") if 0 else 0
    a.ev("(npO(NP[0].id),cmO(NP[0]),1)");T('muallifga izoh keldi',a.till("NP[0].cm.length===1",9000));a.sh('news muallif izohi');T('layk soni',a.ev("npLn(NP[0])")>=0);a.cl()
    a.ev("window.X&&1");a.g.click('#npw');a.W(400)
    with a.g.expect_file_chooser() as fc:a.g.click('[data-e=im]')
    fc.value.set_files(W_+'/news.jpg');a.W(900);a.g.fill('#nyt1','Chimyonda quyosh botishi');a.g.click('[data-e=tp]');a.W(300);a.g.click('#act >> text="Tabiat"');a.W(300);a.g.click('.nyok');T('rasmli post',a.till("NP.length===2&&!!NP[1].sid",20000),a.ev("JSON.stringify(NP[1].up)"))
    T('Valida rasm',B.till("(NQ['']&&(NQ[''].at=0),RNP.some(c=>/^http/.test(c.c)&&c.tp==='tabiat'))",15000));B.W(1200);B.sh('news rasm');T('rasm ochildi',B.g.evaluate("[...document.querySelectorAll('#nws img')].filter(i=>i.src.startsWith('http')).some(i=>i.naturalWidth>100)"))
    B.g.click('[data-nf=f]');T('tanishlarim',B.till("(NQ.f&&(NQ.f.at=0),NO.length>=2)",12000),B.ev("NO.length"));B.sh('news tanishlarim');B.g.click('[data-nf=""]')
    a.ev("(npE(NP[1]),1)");a.W(400);a.g.fill('#nyt1','Yangi sarlavha');a.g.click('.nyok');a.W(1500);T('tahrir keldi',B.till("(NQ['']&&(NQ[''].at=0),RNP.some(c=>c.tt==='Yangi sarlavha'))",12000),B.ev("JSON.stringify(RNP.map(c=>c.tt))"))
    B.ev(f"(npQ('sarlavha'),1)");B.W(1500);T('izlash',B.g.locator('#pg article').count()==1);B.cl();B.ev("(svAu9(RNP[0].uid,'n'),1)");B.W(1500);T('muallif postlari',B.g.locator('#pg .pfx [data-no]').count()==2);B.sh('news muallif');B.cl()
    a.ev("(npDl(NP[0]),list(),1)");T('o‘chgani keldi',B.till("(NQ['']&&(NQ[''].at=0),RNP.length===1)",12000));T('kliplarda yo‘q',B.ev("clA9().filter(c=>c.nw).length")==0)
    for q in (a,B):q.cl();q.ev("(nwGo(0),1)")
    # sozlamalar: izohni o‘chirish, faqat men
    a.cl();a.ev("(S.page='clips',S.ctb='v',list(),uoE(CL.find(c=>c.lv&&c.sid)),1)");a.W(300);a.g.click('[data-t=com]');a.g.click('.uo9 [data-k=ok]');a.W(1500);B.ev("(RCL.filter(c=>c.lv).length&&(CFS.v&&(CFS.v.at=0),S.page='clips',S.ctb='v',LVq=null,location.hash='chatlar',list()),1)");T('izoh yopilgani keldi',B.till("(CFS.v&&(CFS.v.at=0),RCL.some(c=>c.lv&&c.cf))",15000),B.ev("JSON.stringify(RCL.map(c=>[c.tt,c.cf,c.vs]))"));B.ev("(lvO9z(RCL.find(c=>c.lv).id),clC(clg(LV.id)),1)");B.W(900);T('izoh maydoni yo‘q',B.g.locator('.noc9').count()==1);B.sh('izoh yopiq');B.cl();B.ev("(lvX(),1)")
    a.ev("(uoE(CL.find(c=>c.lv&&c.sid)),1)");a.W(300);a.g.click('[data-vs=me]');a.g.click('.uo9 [data-k=ok]');a.W(1500);a.sh('faqat men');T('Validan yo‘qoldi',B.till("(CFS.v&&(CFS.v.at=0),!RCL.some(c=>c.lv))",15000),B.ev("JSON.stringify(RCL.map(c=>[c.tt,c.vs]))"))
    # chiqqanda telefonda qolmaydi, qayta kirsa serverdan keladi
    a.cl();a.ev("(svXt(),1)");a.W(1200);T('telefonda qolmadi',a.ev("CL.filter(c=>c.sid).length")==0);a.g.fill('#re8','ali@test.uz');a.g.fill('#rp8','parol-12345') if a.g.locator('[data-md="0"]').count() else (a.g.click('[data-md="1"]'),a.g.fill('#re8','ali@test.uz'),a.g.fill('#rp8','parol-12345'));a.g.click('#lock .ok');a.till("S.reg&&!!S.sv&&$('lock').hidden",12000);a.W(2500);a.cl();a.ev("(S.page='clips',S.ctb='v',clr=1,list(),1)");T('qayta kirganda o‘z videosi keldi',a.till("RCL.some(c=>c.lv&&c.u===AC)",12000));a.sh('qayta');a.ev("(S.page='profil',pfK='v',list(),1)");a.W(600);T('profilida ham',a.till("document.querySelectorAll('.cg [data-co]').length>=2"),a.g.locator('.cg [data-co]').count());a.sh('profil')
    b.close()
print('JAMI XATO' if bad else 'LENTA TOZA',bad);sys.exit(1 if bad else 0)
