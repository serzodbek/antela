// Google (Firebase) signali: kalit, ruxsatnoma, yuborish, hujumlar. Google o‘rnida shu yerdagi soxta server turadi.
import {createClient} from '@supabase/supabase-js';
import {randomUUID as U,generateKeyPairSync,createVerify,createHash} from 'crypto';
import http from 'http';import {execFileSync} from 'child_process';
const E=process.env,URL_=E.API_URL,AK=E.ANON_KEY||E.PUBLISHABLE_KEY,SK=E.SERVICE_ROLE_KEY||E.SECRET_KEY,O={auth:{persistSession:false,autoRefreshToken:false}};
let bad=0;const T=(n,v,x)=>{console.log(v?'ok  ':'XATO',n,v?'':JSON.stringify(x)?.slice(0,500));if(!v)bad++},W=t=>new Promise(r=>setTimeout(r,t));
const sql=q=>execFileSync('psql',[E.DB_URL,'-Atqc',q]).toString().trim(),till=async(f,n=60)=>{for(let i=0;i<n;i++){const v=await f();if(v)return v;await W(500)}return null};
const adm=createClient(URL_,SK,O),R=c=>async(f,b={})=>{const {data,error}=await c.rpc(f,b);return error?{err:error.message}:data};
const mk=async n=>{const c=createClient(URL_,AK,O),e='f'+n+Date.now()+'@test.uz',{data,error}=await adm.auth.admin.createUser({email:e,password:'parol-12345',email_confirm:true,user_metadata:{name:n}});if(error)throw error;await c.auth.signInWithPassword({email:e,password:'parol-12345'});c.R=R(c);c.id=data.user.id;return c};
const A=await mk('Alisher'),B=await mk('Barno'),G=await mk('Ega'),an=createClient(URL_,AK,O);an.R=R(an);
await adm.from('profiles').update({owner:false}).eq('owner',true);await adm.from('profiles').update({owner:true}).eq('id',G.id);
T('kengaytmalar',sql("select string_agg(extname,',' order by extname) from pg_extension where extname in('pg_net','pg_cron','supabase_vault')")==='pg_cron,pg_net,supabase_vault',sql('select string_agg(extname,\',\') from pg_extension'));
T('har daqiqalik ish',sql("select count(*) from cron.job where jobname='antela-fcm'")==='1');
const {publicKey,privateKey}=generateKeyPairSync('rsa',{modulusLength:2048,publicKeyEncoding:{type:'spki',format:'pem'},privateKeyEncoding:{type:'pkcs8',format:'pem'}});
const key={type:'service_account',project_id:'antela-sinov',client_email:'sinov@antela-sinov.iam.gserviceaccount.com',private_key:privateKey,token_uri:'https://yomon.example/token'};
// Google’ning o‘zi so‘rovni tushunadimi: imzo to‘g‘ri, lekin bunday akkaunt yo‘q
T('begona kalit qo‘yolmaydi',(await A.R('set_fcm',{p_json:JSON.stringify(key)})).err==='denied');T('begona holatni ko‘rmaydi',!!(await A.R('fcm_state')).err&&!!(await an.R('fcm_state')).err);
T('buzuq fayl',(await G.R('set_fcm',{p_json:'{'})).err==='bad_key'&&(await G.R('set_fcm',{p_json:'{"project_info":1}'})).err==='bad_key'&&(await G.R('set_fcm',{p_json:JSON.stringify({...key,private_key:'-----BEGIN PRIVATE KEY-----\nAAAA\n-----END PRIVATE KEY-----'})})).err==='bad_key');
let s=await G.R('set_fcm',{p_json:JSON.stringify(key)});T('kalit qabul qilindi',s.set===true&&!s.on,s);
s=await till(async()=>{const z=await G.R('fcm_state');return z.err&&z});console.log('GOOGLE JAVOBI',JSON.stringify(s));T('Google so‘rovni o‘qidi (akkaunt yo‘q deydi)',/invalid_grant|account not found/i.test(s?.err||''),s);
// soxta Google
const log=[];let mode='ok';const srv=http.createServer((q,r)=>{let b='';q.on('data',d=>b+=d);q.on('end',()=>{let j={};try{j=JSON.parse(b)}catch(e){}log.push({u:q.url,h:q.headers,j});r.setHeader('content-type','application/json');if(q.url==='/token')return r.end('{"access_token":"RUXSAT","expires_in":3599}');if(mode==='yoq'){r.statusCode=404;return r.end('{"error":{"status":"NOT_FOUND","details":[{"errorCode":"UNREGISTERED"}]}}')}if(mode==='401'){r.statusCode=401;return r.end('{}')}r.end('{"name":"x"}')})});await new Promise(r=>srv.listen(8899,'0.0.0.0',r));
const H='http://'+(E.HOSTIP||'172.17.0.1')+':8899';sql(`update priv.fcm set turl='${H}/token',base='${H}',err=null,req=null,until=null,try_at=now()`);
T('ulandi',!!(await till(async()=>(await G.R('fcm_state')).on)),await G.R('fcm_state'));
const tk=log.find(x=>x.u==='/token')?.j.assertion||'..',[h,p,g]=tk.split('.'),cl=JSON.parse(Buffer.from(p||'e30','base64url'));T('imzo',createVerify('RSA-SHA256').update(h+'.'+p).verify(publicKey,g,'base64url'));T('ma’lumot',cl.iss===key.client_email&&cl.exp-cl.iat<=3600&&cl.aud.includes('oauth2.googleapis.com'),cl);
// telefon
const k=await B.R('push_on'),tok='telefon'+'a'.repeat(40)+':APA91_x-y';T('soxta kalit',(await an.R('push_fcm',{p_key:'x',p_token:tok}))===null);T('yomon manzil',!!(await an.R('push_fcm',{p_key:k,p_token:'"}; drop'})).err);
const M=()=>log.filter(x=>x.u.includes('messages:send'));let r=await an.R('push_fcm',{p_key:k,p_token:tok});T('ulanish',r.on===true,r);T('sinov signali',!!(await till(()=>M().some(x=>x.j.message.data.k==='t'))),log.slice(-2));
T('manzil va ruxsat',M()[0]?.u==='/v1/projects/antela-sinov/messages:send'&&M()[0].h.authorization==='Bearer RUXSAT'&&M()[0].j.message.token===tok&&M()[0].j.message.android.priority==='HIGH',M()[0]);
const tp='p:'+createHash('md5').update(k+':antela').digest('hex');let got=0;const ch=an.channel(tp).on('broadcast',{event:'n'},()=>got++);await new Promise(r=>{ch.subscribe(s=>s==='SUBSCRIBED'&&r());setTimeout(r,8000)});await W(500);
await an.R('push_fcm',{p_key:k,p_token:tok,p_ok:true});T('telefon soni',(await G.R('fcm_state')).phones===1);
const pc=await A.R('open_private',{p_user:B.id});log.length=0;const t0=Date.now();await A.R('send_message',{p_chat:pc,p_client:U(),p_body:'Juda maxfiy gap'});
T('xabarda signal',!!(await till(()=>M().length,20)),log);console.log('KECHIKISH',Date.now()-t0,'ms');await W(1500);T('bitta signal',M().length===1&&M()[0].j.message.data.k==='m',M());T('Google’ga matn ketmadi',!/maxfiy|Alisher/.test(JSON.stringify(log)));T('ulangan telefonga ortiqcha turtki yo‘q',got===0,got);
log.length=0;await B.R('send_message',{p_chat:pc,p_client:U(),p_body:'o‘zim'});await W(2500);T('o‘z xabariga signal yo‘q',!M().length,M());
const q=U();await A.R('call_send',{p_call:q,p_to:B.id,p_kind:'ring'});T('jiringlash',!!(await till(()=>M().some(x=>x.j.message.data.k==='r'&&x.j.message.android.ttl==='45s'),20)),M());await A.R('call_send',{p_call:q,p_to:B.id,p_kind:'bye'});T('to‘xtash',!!(await till(()=>M().some(x=>x.j.message.data.k==='b'),20)),M());
log.length=0;await G.R('notify',{p_text:'E’lon'});T('e’lon',!!(await till(()=>M().length,20)));
// ruxsatnoma tugasa: xabar yo‘qolmaydi
sql("update priv.fcm set until=now()-interval '1 minute',req=null,try_at=now()");log.length=0;got=0;await A.R('send_message',{p_chat:pc,p_client:U(),p_body:'kutsin'});T('navbatda',sql('select count(*) from priv.fcm_q')==='1');T('zaxira turtki',!!(await till(()=>got,20)));T('cron o‘zi yangilab yubordi',!!(await till(()=>M().length,360)),log);T('navbat bo‘sh',sql('select count(*) from priv.fcm_q')==='0');
// ilova o‘chirilgan telefon
mode='yoq';await A.R('send_message',{p_chat:pc,p_client:U(),p_body:'x'});await W(2500);await G.R('fcm_state');T('o‘chgan telefon tozalandi',!!(await till(async()=>{await G.R('fcm_state');return sql(`select fcm is null and not fok from priv.devices where key='${k}'`)==='t'},20)));mode='ok';
await an.R('push_fcm',{p_key:k,p_token:tok,p_ok:true});await an.R('push_fcm',{p_key:k,p_token:''});T('uzildi',sql(`select fcm is null from priv.devices where key='${k}'`)==='t');
T('kalit jadvalda ochiq emas',!sql('select row_to_json(f)::text from priv.fcm f').includes('PRIVATE KEY')&&!sql("select string_agg(secret,'') from vault.secrets").includes('PRIVATE KEY'));T('jadvallar yopiq',!!(await an.schema('priv').from('fcm').select('*')).error);
T('almashtirish',(await G.R('set_fcm',{p_json:JSON.stringify({...key,project_id:'antela-ikki'})})).project==='antela-ikki'&&sql("select count(*) from vault.secrets where name='antela_fcm'")==='1');
sql("update priv.fcm set project=null,tok=null,until=null,req=null,err=null,turl=default,base=default;delete from vault.secrets where name='antela_fcm';delete from priv.fcm_q;delete from priv.fcm_sent");srv.close();
console.log(bad?'JAMI XATO '+bad:'FCM TOZA');process.exit(bad?1:0);
