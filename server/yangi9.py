# hikoya, bloklash, ovoz berish, “yozmoqda”, yangi telefonga ko‘chish, Group Guard, xato xabarnomasi
import os
_d=os.path.dirname(os.path.abspath(__file__));exec(open(_d+'/ikki.py').read().split('with P() as p:')[0].replace('os.path.dirname(os.path.abspath('+'__fi'+'le__))','_d'))
if os.environ.get('LOCAL'):A.kd=lambda s,e:None
with P() as p:
    b=p.chromium.launch(args=['--autoplay-policy=no-user-gesture-required'])
    a=A(b,'A9');a.reg('Ali','ali9@test.uz','parol-12345');T('Ali',a.till("S.reg&&!!S.sv&&$('lock').hidden",15000))
    B=A(b,'B9');B.reg('Vali','vali9@test.uz','parol-12345');T('Vali',B.till("S.reg&&!!S.sv&&$('lock').hidden",15000))
    ua=a.ev('S.sv.uid');ub=B.ev('S.sv.uid')
    a.ev(f"svR('open_private',{{p_user:'{ub}'}}).then(id=>svR('send_message',{{p_chat:id,p_client:crypto.randomUUID(),p_body:'Salom'}})).then(()=>svFull(S))");T('chat bor',a.till("!!S.chats.find(c=>c.pu)?.sid") and B.till("!!S.chats.find(c=>c.pu)?.sid",15000))
    a.till("!!window.svJ");B.till("!!window.svJ");a.W(6500)
    # hikoya
    a.ev(f"(S.sto.unshift({{me:1,n:S.me,t:'Birinchi hikoyam',img:{IMG},c:0,at:Date.now()}}),all(1),stS(1),1)");T('hikoya serverga ketdi',a.till("S.sto[0].ok9===1",15000),a.ev("JSON.stringify(S.sto).slice(0,300)"))
    B.ev("(stS(1),1)");T('Valida ko‘rindi',B.till("S.sto.some(y=>y.uid&&y.t==='Birinchi hikoyam'&&IMG.test(y.img||''))",15000),B.ev("JSON.stringify(S.sto).slice(0,400)"));B.ev("(location.hash='chatlar',all(1),1)");B.W(500);B.sh('hikoya doira')
    B.ev("(story(S.sto.findIndex(y=>y.uid)),1)");B.W(900);B.sh('hikoya ochiq');n0=B.ev("S.chats.find(c=>c.pu).m.length");B.ev("($('view').classList.add('syo'),1)");B.W(300);B.g.click('.syr [data-sx9="🔥"]');B.W(700);B.sh('hikoya reaksiya');T('reaksiya chatga bormadi',B.ev("S.chats.find(c=>c.pu).m.length")==n0)
    B.g.fill('.syf input','Zo‘r-ku!');B.g.press('.syf input','Enter');T('izoh chatga bordi',a.till("last(S.chats.find(c=>c.pu))[1]==='Zo‘r-ku!'",12000));B.cl();a.W(1500)
    a.ev("(stWh(S.sto.find(y=>y.me)),1)");a.W(1200);t=a.g.inner_text('#act');T('ko‘rganlarda ism va reaksiya','Vali' in t and '🔥' in t,t);a.sh('korganlar');a.cl()
    a.ev("(S.sto=S.sto.filter(y=>!y.me),save(),stS(1),1)");a.W(2500);B.ev("(stS(1),1)");T('o‘chirilgani yo‘qoldi',B.till("!S.sto.some(y=>y.uid)",12000))
    # yozmoqda
    a.W(5500);ca=a.ev("S.chats.find(c=>c.pu).id");cb=B.ev("S.chats.find(c=>c.pu).id");a.g.evaluate('h=>location.hash=h',ca);B.g.evaluate('h=>location.hash=h',cb);a.W(600);B.W(600);a.g.type('#txt','Salom yozyapman',delay=60);T('yozmoqda ko‘rindi',B.till("/yozmoqda/.test($('hs').textContent)",6000),B.g.inner_text('#hs'));B.sh('yozmoqda');T('yozmoqda o‘chdi',B.till("!/yozmoqda/.test($('hs').textContent)",12000));a.g.fill('#txt','')
    # so‘rovnoma
    a.ev("(()=>{const c=get(S.cur);c.m.push([1,'Qayerda?',Date.now(),0,{poll:{o:[['Uyda',0],['Bog‘da',0]],an:false,my:[]}}]);deliver(c,last(c));all(1);return 1})()");T('so‘rovnoma keldi',B.till("!!last(get(S.cur))[4]?.poll",12000));B.W(400);B.g.locator('#msgs .po').nth(1).click();T('ovoz Aliga yetdi',a.till("last(get(S.cur))[4].poll.o[1][1]===1",12000),a.ev("JSON.stringify(last(get(S.cur))[4])"));T('ovoz bermagan natijani ko‘rmaydi',a.ev("!voted(last(get(S.cur))[4].poll)"));a.g.locator('#msgs .po').nth(0).click();T('ikkalasi sanaldi',B.till("last(get(S.cur))[4].poll.o[0][1]===1&&last(get(S.cur))[4].poll.o[1][1]===1",12000),B.ev("JSON.stringify(last(get(S.cur))[4])"));B.sh('ovozlar')
    # jild va yangi telefon
    B.ev("(()=>{const c=get(S.cur);S.fo.push({id:'f1',n:'Do‘stlar',c:[c.id]});c.top=1;c.n='Ali aka';S.dq='🔥';all(1);save();return 1})()");T('holat saqlandi',B.till("!!S.ysg",15000));g0=B.ev("S.ysg");B.W(7000)
    C=A(b,'C9');C.g.click('[data-md="1"]');C.g.fill('#re8','vali9@test.uz');C.g.fill('#rp8','parol-12345');C.g.click('#lock .ok');T('yangi telefonda kirdi',C.till("S.reg&&!!S.sv&&$('lock').hidden",15000));T('jild, qadash, ism ko‘chdi',C.till("S.fo.some(f=>f.n==='Do‘stlar'&&f.c.length===1)&&S.chats.find(c=>c.pu)?.top===1&&S.chats.find(c=>c.pu).n==='Ali aka'&&S.dq==='🔥'",25000),C.ev("JSON.stringify([S.fo,S.chats.filter(c=>c.pu).map(c=>[c.n,c.top]),S.dq,S.ys0])"));T('ovozim ham ko‘chdi',C.till("voted(S.chats.find(c=>c.pu).m.find(m=>m[4]?.poll)[4].poll)",12000));C.sh('yangi telefon');C.cx.close()
    # bloklash
    B.ev("(()=>{get(S.cur).bl=1;all(1);save();return 1})()");T('blok serverga ketdi',B.till("(S.bl9||[]).length===1",15000));a.say('Bloklanganman');T('blokda yuborilmadi',a.till("last(get(S.cur))[4].er===1",10000),a.ev("JSON.stringify(last(get(S.cur)))"));a.cl();B.ev("(()=>{get(S.cur).bl=0;all(1);save();return 1})()");T('blok olindi',B.till("(S.bl9||[]).length===0",15000));a.say('Endi yozaman');T('blokdan keyin keldi',B.till("last(get(S.cur))[1]==='Endi yozaman'",12000))
    # Group Guard
    G=a.ev("svR('create_chat',{p_kind:'g',p_title:'Qoriq',p_public:true}).then(async id=>{await svR('edit_chat',{p_chat:id,p_title:'Qoriq',p_public:true,p_settings:{gd:{on:1,link:1}}});return id})") ;B.ev(f"svR('join_chat',{{p_chat:'{G}'}}).then(()=>svFull(S))");T('guruhda',B.till(f"!!S.chats.find(c=>c.sid==='{G}')",12000));B.g.evaluate('h=>location.hash=h',B.ev(f"S.chats.find(c=>c.sid==='{G}').id"));B.W(700);B.say('kiring https://yomon.uz');B.W(1800);T('havola o‘chirildi',B.ev("!get(S.cur).m.some(m=>/yomon.uz/.test(m[1]))"),B.ev("JSON.stringify(get(S.cur).m.slice(-2))"));B.sh('guard');B.say('oddiy gap');T('oddiy gap ketdi',B.till("last(get(S.cur))[1]==='oddiy gap'&&!!last(get(S.cur))[4].id9",9000));T('bugun 1 ta',a.ev(f"svR('guard_stats',{{p_chat:'{G}'}})").get('today')==1)
    # News: ko‘p rasm, so‘rovnoma, iqtibos, izohga javob
    a.ev(f"(()=>{{const I={IMG};npAd({{tt:'Uch rasm',ds:'',c:I,ims:[I,I+'',I]}});npAd({{tt:'Qaysi biri?',ds:'',pl:{{o:['Birinchi','Ikkinchi'],e:0}}}});return 1}})()");T('News serverga ketdi',a.till("NP.filter(c=>c.sid).length===2",25000),a.ev("JSON.stringify(NP.map(c=>[c.tt,c.sid,c.up]))"))
    B.ev("npF(0,1)");T('3 ta rasm yetdi',B.till("npAll().some(c=>c.tt==='Uch rasm'&&c.ims?.length===3)",12000),B.ev("JSON.stringify(npAll().slice(0,3))"));B.ev("nrPf()");B.ev("nrV(npAll().find(c=>c.pl),1)");T('ovoz sanaldi',B.till("npAll().find(c=>c.pl).pv?.c?.[1]===1",9000),B.ev("JSON.stringify(npAll().find(c=>c.pl))"));a.ev("(NP.forEach(c=>c.pt=0),nrPf(),1)");T('ovoz bermagan natijani ko‘rmaydi',a.till("NP.find(c=>c.pl).pv?.n===1&&!NP.find(c=>c.pl).pv.c",9000),a.ev("JSON.stringify(NP.find(c=>c.pl).pv)"))
    B.ev("(cmO(npAll().find(c=>c.tt==='Uch rasm')),1)");B.W(900);B.g.fill('.c9f input','Zo‘r rasmlar');B.g.press('.c9f input','Enter');T('izoh ketdi',B.till("!!npAll().find(c=>c.tt==='Uch rasm').cm.find(x=>x.rid)",9000));B.sh('izohlar');a.ev("(cmO(NP.find(c=>c.tt==='Uch rasm')),1)");a.W(1500);a.g.click('.cm9 [data-c1]');a.g.fill('.c9f input','Rahmat!');a.g.press('.c9f input','Enter');a.W(1500);B.ev("cmTr(cmC)");T('javob tagida',B.g.locator('.cm9.q').count()==1 or B.till("document.querySelectorAll('.cm9.q').length===1",6000),B.ev("JSON.stringify(cmC.cm)"));B.cl();a.cl()
    a.ev("(npAd({tt:'Fikrim',ds:'',q:{id:NP.find(c=>c.tt==='Uch rasm').sid,n:'Ali',t:'Uch rasm',c:NP.find(c=>c.tt==='Uch rasm').c}}),1)");a.till("NP.every(c=>c.sid)",15000);B.ev("npF(0,1)");T('iqtibos yetdi',B.till("npAll().some(c=>c.q?.t==='Uch rasm')",9000))
    # xato xabarnomasi
    B.ev("(erL('Sinov xatosi','at x'),1)");B.W(17000);E=a.ev("svR('errs_get')");T('xato egaga ko‘rindi',any(x['msg']=='Sinov xatosi' for x in E or []),str(E)[:300])
    b.close()
print('JAMI XATO' if bad else 'HAMMASI TOZA',bad);sys.exit(1 if bad else 0)
