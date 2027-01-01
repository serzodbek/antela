import os,re,random
W0=os.path.dirname(os.path.abspath(__file__));exec(open(W0+'/lenta.py',encoding='utf8').read().split("with P() as p:")[0].replace('_'+'_file__','W0+"/x"'))
k0=open('/tmp/N/krm.py').read();i=k0.index('OV="""');exec(k0[i:k0.index("\nS=[('chat'")])
BT=open('/tmp/N/exp.py').read().split('BT="""')[1].split('"""')[0]
seen={};cnt=0
with P() as p:
    b=p.chromium.launch(args=['--use-fake-ui-for-media-stream','--use-fake-device-for-media-stream','--autoplay-policy=no-user-gesture-required'])
    def yangi(n):
        x=A(b,n);x.g.on('response',lambda r:r.status>=400 and key('HTTP '+n,f'{r.status} {r.request.method} {r.url[21:90]} {(r.request.post_data or "")[:120]} -> {r.text()[:160]}'));x.g.fill('#rn',n);x.g.fill('#re8',n.lower()+'@test.uz');x.g.fill('#rp8','parol-12345');x.g.click('#lock .ok');T(n+' kirdi',x.till("S.reg&&!!S.sv&&$('lock').hidden",15000));x.W(2600);x.cl();return x
    cur=['']
    def key(t,m):
        q=re.sub(r'[0-9a-f-]{20,}|\d+','#',m)[:110]
        if q in seen:return 0
        seen[q]=1;print('TOPILDI',t,cur[0],'|',m,flush=True);return 1
    a=yangi('Ega');B=yangi('Vali');C=yangi('Sora')
    for x,t in ((B,'Salom, men Vali'),(C,'Salom, men Sora')):
        x.ev("(svFind('1').then(L=>svO(L.find(z=>z.nid===1))),1)");x.W(900);x.say(t)
    a.till("S.chats.filter(c=>c.pu&&c.m.length).length===2",12000)
    for k,n,d in (('g','Do‘stlar','Bizning guruh'),('k','Yangiliklar','Kanal haqida')):
        a.ev(f"(ncG('{k}',{{n:'{n}',d:'{d}',M:new Set(S.chats.filter(c=>c.n==='Vali').map(c=>c.id))}},S.chats.filter(c=>c.k==='p')),1)");T(n,a.till(f"S.chats.some(c=>c.k==='{k}'&&c.sid)",12000));a.W(1500);a.cl()
    for x in (a,B):
        for c in ("S.chats.find(c=>c.pu)","S.chats.find(c=>c.k==='g'&&c.sid)")+(("S.chats.find(c=>c.k==='k'&&c.sid)",) if x is a else ()):
            if not x.till('!!'+c,9000):T('chat yo‘q '+c,0);continue
            x.ev(f"(location.hash={c}.id,1)");x.W(600)
            for t in ('Salom hammaga','https://antela.me ga kiring, juda uzun-havola.example.com/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa','😍','**Qalin** va __qiya__ yozuv'):x.say(t);x.W(150)
            try:x.g.set_input_files('#file','/tmp/z1.png');x.W(900);x.g.screenshot(path=f'/tmp/kz/yub-{x.nm}.png');[q.click() for q in x.g.locator('dialog[open] button:has-text("Yuborish"), dialog[open] .snd, dialog[open] [aria-label^="Yubor"]').all()[:1]]
            except Exception as e:print('fayl',str(e)[:150])
            x.W(1500);x.cl()
    def kez(x,S,ich=True):
        g=x.g;g.set_default_timeout(1500);E=[];g.on('pageerror',lambda e:key('JS '+x.nm,str(e)[:150]+' '+(e.stack or '')[:260].replace('\n',' ')));g.on('console',lambda m:key('KONSOL '+x.nm,m.text[:200]) if m.type=='error' and 'Failed to load' not in m.text else 0);x.cx.on('page',lambda q:q.close() if q!=g else None)
        def op(s):
            g.evaluate("()=>{document.querySelectorAll('dialog[open]').forEach(d=>d.close());document.querySelector('#bs9')?.remove()}");x.ev("(S.page='chat',S.cur&&(location.hash='chatlar'),list(),1)");x.ev(s);x.W(420)
        def chk():
            global cnt
            for o in g.evaluate(OV)+[z for z in g.evaluate(AU) if 'YOPILGAN' not in z]:
                if '.ux' in o:continue
                if key('KO‘R '+x.nm,o):g.screenshot(path=f'/tmp/kz/k{cnt}.png');print('   rasm k%d'%cnt);cnt+=1
        for n,s in S:
            cur[0]=n
            try:op(s);g.screenshot(path=f'/tmp/kz/{x.nm}-{n}.png');chk();L=g.evaluate(BT)
            except Exception as e:print('OCHILMADI',x.nm,n,str(e)[:160].replace('\n',' '));continue
            if not ich:continue
            kc={}
            for i,t,k in L:
                kc[k]=kc.get(k,0)+1
                if kc[k]>2 or re.search('Akkauntni o‘chirish|Chiqish|Chiqib ketish|Guruhni o‘chirish|Kanalni o‘chirish|almashtir',t):continue
                try:
                    op(s);cur[0]=f'{n} > {t} [{k}]';u=g.evaluate("""i=>{const ds=[...document.querySelectorAll('dialog[open]')],R=ds.pop()||document.body;const e=R.querySelectorAll('button,[role=button],[role=switch],a[href],select,.ov,.cz')[i];if(!e)return 0;const n=document.querySelectorAll('dialog[open]').length;e.click();return 1}""",i);x.W(420);chk()
                    if x.ev("!S.reg||!$('lock').hidden"):print('QULF',cur[0]);return
                except Exception as e:print('!',cur[0],str(e)[:140].replace('\n',' '),flush=True);g.keyboard.press('Escape')
    def holat(x):
        S=[('chatlar',"1")]+[(k,f"(S.page='{k}',list(),1)") for k in ('kontakt','soz','profil')]+[('v-qisqa',"(S.page='clips',S.ctb='',clr=1,list(),1)"),('v-uzun',"(S.page='clips',S.ctb='v',list(),1)"),('news',"(S.page='chat',list(),nwGo(1),1)"),('newpost',"(npE(),1)"),('ncg',"(nC('g'),1)"),('nck',"(nC('k'),1)"),('nKo',"(nKo(),1)")]
        for i,k,o,n in x.ev("S.chats.map(c=>[c.id,c.k,!!c.own,c.n])"):
            t=f'{k}-{n}'[:22].replace('/','');S+=[(t,f"(location.hash='{i}',1)"),(t+'-menyu',f"(location.hash='{i}',setTimeout(()=>$('more').click(),150),1)"),(t+'-profil',f"(location.hash='{i}',setTimeout(()=>prof(),150),1)")]
            if k in 'gk' and o:S.append((t+'-soz',f"(location.hash='{i}',setTimeout(()=>gset(get(S.cur)),150),1)"))
            S.append((t+'-xabar',f"(location.hash='{i}',setTimeout(()=>{{const m=document.querySelector('#msgs .m:last-of-type');m&&m.dispatchEvent(new MouseEvent('contextmenu',{{bubbles:true,clientX:150,clientY:300}}))}},250),1)"))
        S+=[('wx-'+k,f"(nwGo(0),WX.{k}(),1)") for k in ['abt','acs','akk','arx','chs','crv','fo','lk','lkh','net','ntf','prv','saf','stk','sw']]+[(k,f"({k}(),1)") for k in ['devPg','remPg','dirPg','blocked','wgoM','bdP','bioP','pinPg']]
        if x is a:S+=[(k,f"({k}(),1)") for k in ['admin','pnPp','pnWr','pnVd','pnDb','pnLg','pnTk','pnRp']]
        return S
    w=os.environ.get('KIM','E')
    try:
        if w=='E':kez(a,holat(a))
        elif w=='V':kez(B,holat(B))
        else:kez(C,holat(C),False)
    finally:print('XULOSA',len(seen),bad)
