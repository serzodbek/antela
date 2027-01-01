# 2027-yanvar: havola kartasi, notanish karta, taklif kartasi, umumiy mavzu, xotira tozalash, kim nima bosgani
import os
_d=os.path.dirname(os.path.abspath(__file__));exec(open(_d+'/ikki.py').read().split('with P() as p:')[0].replace('os.path.dirname(os.path.abspath('+'__fi'+'le__))','_d'))
if os.environ.get('LOCAL'):A.kd=lambda s,e:None
RASM="(()=>{const c=document.createElement('canvas');c.width=c.height=300;const g=c.getContext('2d');for(let i=0;i<900;i++){g.fillStyle=`hsl(${i*37%360} 80% 50%)`;g.fillRect(i%30*10,(i/30|0)*10,10,10)}return c.toDataURL('image/jpeg',.9)})()"
with P() as p:
    b=p.chromium.launch(args=['--autoplay-policy=no-user-gesture-required'])
    a=A(b,'A22');a.reg('Ali','ali22@test.uz','parol-12345');T('Ali',a.till("S.reg&&!!S.sv&&$('lock').hidden",15000))
    B=A(b,'B22');B.reg('Vali','vali22@test.uz','parol-12345');T('Vali',B.till("S.reg&&!!S.sv&&$('lock').hidden",15000))
    ua=a.ev('S.sv.uid');ub=B.ev('S.sv.uid')
    # Vali Aliga birinchi bo'lib yozadi: Alida notanish karta
    B.ev(f"svR('open_private',{{p_user:'{ua}'}}).then(id=>svR('send_message',{{p_chat:id,p_client:crypto.randomUUID(),p_body:'Salom, tanimadingizmi'}})).then(()=>svFull(S))")
    T('chat keldi',a.till("!!S.chats.find(c=>c.pu)?.sid&&S.chats.find(c=>c.pu).m.length>0",15000));a.cl();a.ev("(location.hash=S.chats.find(c=>c.pu).id,1)");a.W(600)
    T('notanish karta',a.till("!!document.querySelector('#msgs .nt8')"),a.ev("JSON.stringify(S.chats.find(c=>c.pu)).slice(0,400)"));T('karta ma’lumoti',a.till("!!S.chats.find(c=>c.pu).sg9?.s",9000));T('tepadagi tugmalar',a.ev("!$('str').hidden"));a.W(400);a.sh('notanish')
    a.say('Endi tanidim');a.W(900);T('javobdan keyin karta ketdi',a.till("!document.querySelector('#msgs .nt8')"))
    T('kelgan do‘stlar',a.till("(window._g=0,1)") and a.g.evaluate("async()=>{const r=await X(\"svR('my_guests')\");return Array.isArray(r)}"))
    # havola kartasi rasmi bilan yetib boradi
    B.ev("(location.hash=S.chats.find(c=>c.pu).id,1)");B.W(500)
    a.ev("(window.AntelaApp={clear(){},link:(i,u)=>setTimeout(()=>lk9(i,JSON.stringify({t:'Yangi bog‘ ochildi',d:'Ko‘l bo‘yida',i:"+RASM+"})),700)},post('Qara https://sayohat.example/bog',{}),1)")
    T('karta qo‘shildi',a.till("!!last(get(S.cur))[4].lp&&!!last(get(S.cur))[4].id9",15000),a.ev("JSON.stringify(last(get(S.cur))).slice(0,300)"));T('karta yetib bordi',B.till("last(get(S.cur))[4]?.lp?.t==='Yangi bog‘ ochildi'&&IMG.test(last(get(S.cur))[4].lp.i||'')",15000),B.ev("JSON.stringify(last(get(S.cur))).slice(0,400)"));B.W(400);B.sh('havola karta')
    # umumiy mavzu
    a.ev("bgPg(get(S.cur))");a.W(400);a.g.click('#mv8 [data-th=oqshom]');a.W(200);a.sh('mavzu');a.g.click('#mv8 [data-two]');T('mavzu Valida ham',B.till("get(S.cur).th==='oqshom'&&get(S.cur).bg==='oqshom'",15000),B.ev("JSON.stringify([get(S.cur).th,get(S.cur).th9])"));T('xizmat xabari',B.ev("get(S.cur).m.some(m=>m[4]?.sv&&/mavzusini/.test(m[1]))"));a.W(1500);a.ev("(svFull(S),1)");a.W(1500);T('Alida takror yozilmadi',a.ev("get(S.cur).m.filter(m=>m[4]?.sv&&/mavzusi/.test(m[1])).length")==1)
    # xotirani tozalash va qayta yuklash
    a.ev("(post('',{img:"+RASM+"}),1)");T('rasm bordi',B.till("IMG.test(last(get(S.cur))[4]?.img||'')",20000))
    n=B.g.evaluate("()=>X(\"mxX(['i','v','o','f'],0)\")");T('tozalandi',n==1,n);T('rasm telefondan ketdi',B.ev("!last(get(S.cur))[4].img&&!!last(get(S.cur))[4].hd9"));B.W(300);B.sh('tozalangan');B.g.locator('#msgs .m').last.click();T('bosilsa qaytdi',B.till("IMG.test(last(get(S.cur))[4]?.img||'')",15000),B.ev("JSON.stringify(last(get(S.cur))).slice(0,300)"))
    # guruh, taklif kartasi, reaksiya egasi
    a.ev("(ncG('g',{n:'Futbol',d:'Har shanba',M:new Set()},[]),1)");T('guruh',a.till("S.chats.some(c=>c.k==='g'&&c.sid)",15000));a.W(800)
    k=a.g.evaluate("()=>X(\"svR('make_invite',{p_chat:S.chats.find(c=>c.k==='g').sid})\")");B.ev(f"(gkJ('{k}'),1)");T('taklif kartasi',B.till("!!document.querySelector('#act.tk8')"));t=B.g.inner_text('#act');T('kim chaqirgani va tanishlar','Ali' in t and 'chaqiryapti' in t and 'tanishingiz' in t,t);B.sh('taklif');B.g.click('#act [data-in]');T('qo‘shildi',B.till("S.chats.some(c=>c.k==='g'&&c.sid&&!c.pvw)",15000))
    a.ev("(location.hash=S.chats.find(c=>c.k==='g').id,1)");a.W(400);a.say('Kim keladi?');B.ev("(location.hash=S.chats.find(c=>c.k==='g').id,1)");T('xabar',B.till("last(get(S.cur))?.[1]==='Kim keladi?'",12000));B.ev("(()=>{const m=last(get(S.cur));m[4].rx='🔥';save();all(1);svK();return 1})()");T('reaksiya keldi',a.till("!!last(get(S.cur))[4]?.rs?.['🔥']",12000));a.ev("(rqP(get(S.cur),last(get(S.cur))),1)");a.W(300);T('ismi bilan','Vali' in a.g.inner_text('.rqp'),a.g.inner_text('.rqp'));a.sh('reaksiyalar')
print('JAMI XATO' if bad else 'HAMMASI TOZA',bad);sys.exit(1 if bad else 0)
