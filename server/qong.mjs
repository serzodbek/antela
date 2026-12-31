// Bildirishnoma va qo‘ng‘iroq: qoidalar va hujumlar
import {createClient} from '@supabase/supabase-js';
import {randomUUID as U} from 'crypto';
const E=process.env,URL=E.API_URL,AK=E.ANON_KEY||E.PUBLISHABLE_KEY,SK=E.SERVICE_ROLE_KEY||E.SECRET_KEY,O={auth:{persistSession:false,autoRefreshToken:false}};
let bad=0;const T=(n,v,x)=>{console.log(v?'ok  ':'XATO',n,v?'':JSON.stringify(x)?.slice(0,400));if(!v)bad++},W=t=>new Promise(r=>setTimeout(r,t));
const adm=createClient(URL,SK,O),R=c=>async(f,b={})=>{const {data,error}=await c.rpc(f,b);return error?{err:error.message}:data};
const mk=async n=>{const c=createClient(URL,AK,O),e=n+Date.now()+'@test.uz',{data,error}=await adm.auth.admin.createUser({email:e,password:'parol-12345',email_confirm:true,user_metadata:{name:n}});if(error)throw error;await c.auth.signInWithPassword({email:e,password:'parol-12345'});c.id=data.user.id;c.R=R(c);return c};
const A=await mk('Alisher'),B=await mk('Barno'),C=await mk('Chaqqon'),an=createClient(URL,AK,O);an.R=R(an);
const pc=await A.R('open_private',{p_user:B.id});
// umumiy guruhlar va kontakt ismi
{await A.R('set_contact',{p_user:B.id,p_on:true});const g=await A.R('create_chat',{p_kind:'g',p_title:'Umumiy',p_users:[B.id]}),gi=g?.id||g;T('umumiy guruh',(await A.R('common_groups',{p_user:B.id})).includes(gi)&&(await B.R('common_groups',{p_user:A.id})).includes(gi),g);T('begonaga ko‘rinmaydi',!(await C.R('common_groups',{p_user:A.id})).includes(gi)&&!!(await an.R('common_groups',{p_user:A.id})).err);
await B.R('set_contact',{p_user:C.id,p_on:true,p_name:'Chaqqon do‘stim'});let k=(await B.R('my_state')).contacts.find(x=>x.id===C.id);T('kontakt ismi',k?.as==='Chaqqon do‘stim'&&k.name==='Chaqqon',k);await B.R('set_contact',{p_user:C.id,p_on:true,p_name:null});k=(await B.R('my_state')).contacts.find(x=>x.id===C.id);T('ism olindi',!!k&&!k.as,k);await B.R('set_contact',{p_user:C.id,p_on:false});T('kontakt o‘chdi',!(await B.R('my_state')).contacts.some(x=>x.id===C.id))}
const k=await B.R('push_on');T('kalit',typeof k==='string'&&k.length===64,k);T('kirmagan kalit ololmaydi',!!(await an.R('push_on')).err);
let t=await an.R('push_take',{p_key:k});T('boshlanish',t.items.length===0&&t.ring===null,t);const l0=t.last;
T('soxta kalit',(await an.R('push_take',{p_key:'x',p_after:0}))===null);T('jadval yopiq',!!(await an.from('signals').select('id').limit(1)).error);
// turtki jonli kanalda keladi, ichida matn yo‘q
const {createHash}=await import('crypto'),tp='p:'+createHash('md5').update(k+':antela').digest('hex');let got=[];const ch=an.channel(tp).on('broadcast',{event:'n'},m=>got.push(m));await new Promise(r=>{ch.subscribe(s=>s==='SUBSCRIBED'&&r());setTimeout(r,8000)});
await A.R('send_message',{p_chat:pc,p_client:U(),p_body:'Salom, maxfiy gap'});for(let i=0;i<40&&!got.length;i++)await W(200);T('turtki keldi',got.length>0,got);T('ichida matn yo‘q',!JSON.stringify(got).includes('maxfiy'),got);
t=await an.R('push_take',{p_key:k,p_after:l0});T('xabar',t.items.length===1&&t.items[0].b==='Salom, maxfiy gap'&&t.items[0].t==='Alisher'&&t.items[0].sid===pc,t);
await B.R('mark_read',{p_chat:pc,p_id:t.items[0].id});T('o‘qilgani kelmaydi',(await an.R('push_take',{p_key:k,p_after:l0})).items.length===0);
await B.R('send_message',{p_chat:pc,p_client:U(),p_body:'O‘zim'});T('o‘z xabari kelmaydi',(await an.R('push_take',{p_key:k,p_after:l0})).items.length===0);
// qo‘ng‘iroq
const q=U();T('notanishga qo‘ng‘iroq yo‘q',!!(await C.R('call_send',{p_call:U(),p_to:B.id,p_kind:'ring'})).err);T('kirmagan',!!(await an.R('call_send',{p_call:U(),p_to:B.id,p_kind:'ring'})).err);T('jiringlamay turib javob yo‘q',!!(await A.R('call_send',{p_call:U(),p_to:B.id,p_kind:'ok'})).err);
let sig=[];const b9=B.channel('s').on('postgres_changes',{event:'INSERT',schema:'public',table:'signals'},m=>sig.push(m.new));await new Promise(r=>{b9.subscribe(s=>s==='SUBSCRIBED'&&setTimeout(r,2500));setTimeout(r,9000)});
got=[];const r1=await A.R('call_send',{p_call:q,p_to:B.id,p_kind:'ring',p_data:{v:1,sdp:'v=0'}});T('jiringladi',r1>0,r1);for(let i=0;i<40&&!(sig.length&&got.length);i++)await W(200);T('jonli keldi',sig.length===1&&sig[0].call===q,sig);T('turtki ham',got.length>0);
t=await an.R('push_take',{p_key:k,p_after:l0});T('telefon jiringlaydi',t.ring?.call===q&&t.ring.name==='Alisher'&&t.ring.v===true&&t.ring.sid===pc,t);T('call_now',(await B.R('call_now'))?.call===q);
T('begona aralasha olmaydi',!!(await C.R('call_send',{p_call:q,p_to:B.id,p_kind:'bye'})).err);T('begona ko‘rmaydi',(await C.R('call_get',{p_call:q})).length===0&&(await C.from('signals').select('id')).data.length===0);
await A.R('call_send',{p_call:q,p_to:B.id,p_kind:'ice',p_data:{c:[1]}});T('kechikkan signallar',(await B.R('call_get',{p_call:q})).length===2);await B.R('call_send',{p_call:q,p_to:A.id,p_kind:'ok',p_data:{sdp:'x'}});T('javobdan keyin jiringlamaydi',(await an.R('push_take',{p_key:k,p_after:l0})).ring===null);T('chaqiruvchi oldi',(await A.R('call_get',{p_call:q}))[0]?.kind==='ok');
{await A.R('set_block',{p_user:C.id,p_on:false});const z=U();await W(100);const r=await A.R('call_send',{p_call:z,p_to:B.id,p_kind:'ring'});T('ikkinchi',r>0,r);await an.R('push_deny',{p_key:'x',p_call:z});T('begona rad etolmaydi',(await A.R('call_get',{p_call:z})).length===0);await an.R('push_deny',{p_key:k,p_call:z});T('kalit bilan rad etildi',(await A.R('call_get',{p_call:z}))[0]?.data?.r==='no');}
T('uzun signal',!!(await A.R('call_send',{p_call:q,p_to:B.id,p_kind:'ice',p_data:{x:'a'.repeat(25000)}})).err);
let n=0;for(let i=0;i<8;i++)if((await A.R('call_send',{p_call:U(),p_to:B.id,p_kind:'ring'})).err)n++;T('bezovta qilish cheklangan',n>=2,n);
await B.R('set_block',{p_user:A.id,p_on:true});T('bloklangan qo‘ng‘iroq qilolmaydi',!!(await A.R('call_send',{p_call:q,p_to:B.id,p_kind:'ice'})).err);
T('TURN begonaga yopiq',!!(await A.R('set_turn',{p_ice:[]})).err);T('ice',Array.isArray(await A.R('call_ice')));await an.R('push_off',{p_key:k});T('o‘chdi',(await an.R('push_take',{p_key:k,p_after:0}))===null);
console.log(bad?`JAMI ${bad} XATO`:'QONG HAMMASI TOZA');process.exit(bad?1:0);
