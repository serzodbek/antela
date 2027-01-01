# 31 yangilanish: katta fayl foizi, bekor qilish, himoyalangan kanal, bildirishnomadan javob ikki marta ketmasligi
import os
W0=os.path.dirname(os.path.abspath(__file__));exec(open(W0+'/lenta.py',encoding='utf8').read().split("with P() as p:")[0].replace('_'+'_file__','W0+"/x"'))
LOC=os.environ.get('LOCAL')
with P() as p:
    b=p.chromium.launch()
    def yangi(n):
        x=A(b,n);x.reg(n,n.lower()+'@test.uz','parol-12345') if not LOC else (x.g.fill('#rn',n),x.g.fill('#re8',n.lower()+'@test.uz'),x.g.fill('#rp8','parol-12345'),x.g.click('#lock .ok'));T(n+' kirdi',x.till("S.reg&&!!S.sv&&$('lock').hidden",15000));x.W(2600);x.cl();return x
    a=yangi('Ega');B=yangi('Vali')
    B.ev("(svFind('1').then(L=>svO(L.find(z=>z.nid===1))),1)");B.W(900);B.say('Salom')
    T('tanishdi',a.till("S.chats.some(c=>c.pu&&c.m.length)",12000));p1="S.chats.find(c=>c.pu)"
    UP="window.UL=[];window.AntelaApp=new Proxy({up:x=>UL.push(x)},{get:(t,k)=>k in t?t[k]:typeof k==='string'&&['notify','clear','near','lock','from','rem','bg','theme','theme2','media'].includes(k)?()=>0:undefined})"
    a.g.evaluate("()=>{"+UP+"}");a.ev(f"(location.hash={p1}.id,1)");a.W(700)
    F=lambda n,mb:f"(()=>{{const u=new Uint8Array({mb}*1048576);for(let i=0;i<u.length;i+=65536)crypto.getRandomValues(u.subarray(i,i+65536));mput('{n}',new File([u],'{n}.zip',{{type:'application/zip'}}));post('',{{fl:{{id:'{n}',n:'{n}.zip',z:u.length,ty:'application/zip',s:0}}}});return 1}})()"
    a.ev(F('katta',6));T('katta fayl ketdi',a.till(p1+".m.at(-1)[4].id9>0",60000),a.ev(f"JSON.stringify({p1}.m.at(-1))"));a.W(2200);L=a.g.evaluate("()=>UL");T('foiz bildirishnomada',any('"p":' in x and 'MB' in x for x in L) and L[-1]=='',L[-3:])
    T('suhbatdosh oldi',B.till(p1+".m.some(m=>m[4]?.fl?.n==='katta.zip')",15000));T('hajmi butun',B.till("(()=>{const m="+p1+".m.find(m=>m[4]?.fl?.n==='katta.zip');if(!m)return 0;mload(m[4].fl.id);return !!FM[m[4].fl.id]})()",40000))
    a.cx.route('**/storage/v1/object/media/**',lambda r:setattr(a,"_r",r));a.ev(F('bekor',3));a.W(2500);a.g.evaluate("()=>anUpX()");T('bekor qilindi',a.till("!"+p1+".m.some(m=>m[4]?.fl?.n==='bekor.zip')",8000));a.cx.unroute('**/storage/v1/object/media/**');a.W(1500);a.say('Keyingi xabar');T('navbat davom etdi',B.till(p1+".m.some(m=>m[1]==='Keyingi xabar')",12000))
    # bildirishnomadan javob: bitta cid ikki marta kelsa ham bitta xabar
    a.ev("(window.__c=crypto.randomUUID(),1)");a.g.evaluate("()=>{const t=X(\"AC+'|'+S.chats.find(c=>c.pu).id\");AntelaApp.acts=()=>JSON.stringify([{tag:t,t:'Javobim',cid:window.__c},{tag:t,t:'Javobim',cid:window.__c}]);anAct();anAct()}");T('javob bordi',B.till(p1+".m.some(m=>m[1]==='Javobim')",12000));B.W(1500);T('bir marta',B.ev(p1+".m.filter(m=>m[1]==='Javobim').length")==1)
    # himoyalangan kanal
    a.ev("(ncG('k',{n:'Himoyali',d:'sinov',M:new Set()},[]),1)");k="S.chats.find(c=>c.k==='k'&&c.sid&&!c.sys&&!c.nw9)";T('kanal',a.till(k,12000));a.W(1200);a.cl()
    a.ev(f"(({k}).ct=1,gsv(ownC({k})),location.hash=({k}).id,1)");a.W(700);a.say('Faqat obunachilarga');a.ev(f"(invPg({k}),1)");a.till(k+".l0?.length>0",9000);kod=a.ev(k+".lnk[0].id");a.cl()
    B.ev(f"(joinL('{kod}'),1)");B.W(1200);B.g.click('#act [data-in]');T('obuna',B.till(k+"?.m.length>0",12000));T('himoya keldi',B.till(k+".ct===1",9000),B.ev(f"JSON.stringify({k}).slice(0,400)"));B.ev(f"(location.hash={k}.id,1)");B.W(700);T('obunachida yopiq',B.ev('ctOn()')==True);T('egasida ochiq',a.ev('ctOn()')==False)
    b.close()
print('YANGI31','TOZA' if not bad else 'XATO',bad);raise SystemExit(1 if bad else 0)
