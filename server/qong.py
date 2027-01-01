# Haqiqiy qo‘ng‘iroq: ikki telefon, ovoz va video ular o‘rtasida to‘g‘ridan-to‘g‘ri yuradi
import os
W0=os.path.dirname(os.path.abspath(__file__));exec(open(W0+'/ikki.py',encoding='utf8').read().split("with P() as p:")[0].replace('_'+'_file__','W0+"/x"'))
LOC=os.environ.get('LOCAL')
INIT+="window.BGL=[];window.CLL=[];AntelaApp.bg=j=>BGL.push(j);AntelaApp.bgState=()=>4;AntelaApp.call=(...a)=>CLL.push(a);AntelaApp.ring=o=>CLL.push(['jiring',o]);"
with P() as p:
    b=p.chromium.launch(args=['--use-fake-ui-for-media-stream','--use-fake-device-for-media-stream','--autoplay-policy=no-user-gesture-required','--disable-features=WebRtcHideLocalIpsWithMdns'])
    def yangi(n):
        x=A(b,n);x.cx.grant_permissions(['microphone','camera']);x.reg(n,n.lower()+'@test.uz','parol-12345') if not LOC else (x.g.fill('#rn',n),x.g.fill('#re8',n.lower()+'@test.uz'),x.g.fill('#rp8','parol-12345'),x.g.click('#lock .ok'));T(n+' kirdi',x.till("S.reg&&!!S.sv&&$('lock').hidden",15000));x.W(2600);x.cl();return x
    a=yangi('Ali');B=yangi('Vali')
    B.ev("(svFind('1').then(L=>svO(L.find(z=>z.nid===1))),1)");B.W(900);B.say('Salom');T('Ali oldi',a.till("S.chats.some(c=>c.pu&&c.m.length)",12000))
    ca="S.chats.find(c=>c.pu&&c.m.length)"
    T('fon kaliti',a.till("!!S.pk&&BGL.length>0",12000),a.ev("JSON.stringify([S.pk,BGL.length,S.pkE])"));j=json.loads(a.ev("BGL.at(-1)"));T('sozlama',j['acc'][0]['key']==a.ev("S.pk") and j['url'] and j['lang']=='uz',j)
    a.ev(f"(callP({ca},0),1)");a.W(300);a.sh('chaqirish');T('jiringladi',B.till("CA?.q&&CA.in&&!CA.ac",12000));B.W(400);B.sh('kiruvchi');T('ovozi yoqildi',B.ev("CLL.some(x=>x[0]==='jiring'&&x[1])"))
    B.g.click('[data-c7=y]');T('ulandi A',a.till("CA?.on>0",20000),a.ev("JSON.stringify([CA?.tx,CA?.pc?.connectionState,CA?.pc?.iceConnectionState])"));T('ulandi B',B.till("CA?.on>0",9000));a.W(2500);a.sh('suhbat')
    ST="(async()=>{let r=0;(await CA.pc.getStats()).forEach(s=>{if(s.type==='inbound-rtp'&&s.kind==='%s')r+=s.bytesReceived});return r})()"
    x1=a.g.evaluate("x=>X(x)",ST%'audio');a.W(1500);x2=a.g.evaluate("x=>X(x)",ST%'audio');T('ovoz kelyapti',x2>x1>0,[x1,x2]);y=B.g.evaluate("x=>X(x)",ST%'audio');T('ovoz boryapti',y>0,y)
    a.g.click('[data-c7=m]');a.W(600);T('mikrofoni o‘chdi',B.ev("CA.rm")==True);a.g.click('[data-c7=m]')
    T('ovozli oynada kamera yo‘q',a.g.locator('[data-c7=v]').count()==0);T('shovqin tugmasi',a.g.locator('[data-c7=q]').count()==1);a.g.click('[data-c7=q]');a.W(900);T('shovqin yoqilganda ham ovoz boryapti',B.till("CA?.on>0",3000));a.ev('(CA.vd=1,qgV(),qgD(),1)');T('video ko‘rindi',B.till("CA.rv&&$('cal').querySelector('.qgr').videoWidth>0",12000),B.ev("JSON.stringify([CA.rv,$('cal').querySelector('.qgr').videoWidth])"));B.W(500);B.sh('video');a.sh('mening videom');a.g.click('[data-c7=h]');a.W(300);T('kichraydi',a.g.locator('#cab').count()==1);a.g.click('#cab');a.g.click('[data-c7=v]');T('video o‘chdi',B.till("!CA.rv",5000))
    a.g.click('[data-c7=e]');T('ikkalasida tugadi',B.till("!CA&&!$('cal')",9000));T('yozuvi',a.ev(ca+".m.at(-1)[4].ca.ok")==1);T('Valida ham yozuv',B.till("S.chats.find(c=>c.pu).m.at(-1)[4]?.ca?.ok===1",12000),B.ev("JSON.stringify(S.chats.find(c=>c.pu).m)"));T('karnay tozalandi',a.ev("CLL.filter(x=>x[0]!=='jiring').at(-1)[0]")==False)
    # rad etish
    a.W(400);B.ev("(callP(S.chats.find(c=>c.pu),1),1)");T('teskari jiringladi',a.till("CA?.in&&CA.v0===1",12000));a.sh('video kiruvchi');a.g.click('[data-c7=n]');T('rad etildi',B.till("!CA",9000));a.W(600)
    # chaqirgan odam o‘zi bekor qildi
    a.ev(f"(callP({ca},0),1)");T('yana',B.till("CA?.in",12000));a.g.click('[data-c7=e]');T('bekor bo‘ldi',B.till("!CA",9000));B.W(500)
    # bildirishnomadan ochish: ilova keyin ochiladi
    a.ev(f"(callP({ca},0),1)");B.ev("(qgSt.clear(),1)");T('uchinchi',B.till("CA?.in",12000));i=B.ev("CA.id");B.ev("(()=>{const x=CA;CA=null;qgCl(x);qgSt.clear();anOpen(AC+'|~ring|'+x.id+'|1');return 1})()");T('bildirishnomadan ulandi',a.till("CA?.on>0",20000),B.ev("JSON.stringify([CA?.tx,CA?.id])"));B.g.click('[data-c7=e]');T('tugadi',a.till("!CA",9000))
    # ikkalasi bir vaqtda
    a.W(500);a.ev(f"(callP({ca},0),1)");B.ev("(callP(S.chats.find(c=>c.pu),0),1)");T('bir vaqtda ulandi',a.till("CA?.on>0",25000) and B.till("CA?.on>0",9000),[a.ev("JSON.stringify([CA?.id,CA?.out,CA?.tx])"),B.ev("JSON.stringify([CA?.id,CA?.out,CA?.tx])")]);a.ev("(CA&&qgX(),1)");B.till("!CA",9000);B.ev("(CA&&qgX(),1)")
print('JAMI %d XATO: %s'%(len(bad),bad) if bad else 'QONGIROQ TOZA');sys.exit(1 if bad else 0)
