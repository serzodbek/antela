// Admin panel, cheklovlar, o‘chirilgan hisoblar
import {createClient} from '@supabase/supabase-js';
import {randomUUID as U} from 'crypto';
const E=process.env,URL=E.API_URL,AK=E.ANON_KEY||E.PUBLISHABLE_KEY,SK=E.SERVICE_ROLE_KEY||E.SECRET_KEY,O={auth:{persistSession:false,autoRefreshToken:false}};
let bad=0;const T=(n,v,x)=>{console.log(v?'ok  ':'XATO',n,v?'':JSON.stringify(x)?.slice(0,300));if(!v)bad++};
const adm=createClient(URL,SK,O);
const mk=async n=>{const c=createClient(URL,AK,O),e=n.toLowerCase()+Date.now()+'@test.uz',{data,error}=await adm.auth.admin.createUser({email:e,password:'parol-12345',email_confirm:true,user_metadata:{name:n}});if(error)throw error;await c.auth.signInWithPassword({email:e,password:'parol-12345'});c.id=data.user.id;c.em=e;c.R=async(f,b)=>{const r=await c.rpc(f,b);return r.error?{err:r.error.message}:r.data};return c};
const A=await mk('Alisher'),B=await mk('Bobur'),G=await mk('Gulnora'),an=createClient(URL,AK,O);
await adm.from('profiles').update({owner:false}).eq('owner',true);const up=await adm.from('profiles').update({owner:true}).eq('id',G.id);T('ega tayyor',!up.error,up);
for(const [f,b] of [['panel'],['people'],['person',{p_user:B.id}],['set_limit',{p_user:B.id,p_days:1}],['notify',{p_text:'x'}],['tickets_of'],['answer',{p_id:1}],['other_reports'],['report_done',{p_id:1}],['log_of']]){T('begonaga yopiq: '+f,(await A.R(f,b||{})).err==='denied');T('kirmaganga yopiq: '+f,!!(await an.rpc(f,b||{})).error)}
for(const t of ['limits','notices','tickets','admin_log','reports'])T('jadval yopiq: '+t,!((await A.from(t).select('*')).data?.length));
await A.R('seen_now');await B.R('seen_now');await A.R('seen_now');let p=await G.R('panel');T('raqamlar',p.days?.length===7&&p.days[6].n>=2&&p.people>=3&&p.online>=2,p);
T('email bilan topiladi',(await G.R('people',{p_q:A.em}))[0]?.id===A.id);T('ism bilan',(await G.R('people',{p_q:'bobu'})).some(x=>x.id===B.id));T('foiz belgisi hammani chiqarmaydi',(await G.R('people',{p_q:'%'})).length===0);
const pc=await A.R('open_private',{p_user:B.id}),say=(c,t)=>c.R('send_message',{p_chat:pc,p_client:U(),p_body:t});T('yozildi',!(await say(A,'salom')).err);
await G.R('set_limit',{p_user:A.id,p_days:1,p_reason:'Spam'});T('cheklangan yoza olmaydi',(await say(A,'x')).err==='limited');T('cheklangan guruh ocholmaydi',(await A.R('create_chat',{p_kind:'g',p_title:'G'})).err==='limited');
T('cheklovni o‘zi oladimi: yo‘q',(await A.R('set_limit',{p_user:A.id,p_days:0})).err==='denied');const ow=await A.R('open_private',{p_user:G.id});T('egaga yoza oladi',!(await A.R('send_message',{p_chat:ow,p_client:U(),p_body:'uzr'})).err);
let u=await A.R('pulse',{p_after:0});T('xabar keldi',u.limit?.reason==='Spam'&&u.notices.some(n=>n.kind==='lim'),u);T('boshqaga kelmaydi',!(await B.R('pulse',{p_after:0})).notices.length);
const k=await A.R('ask',{p_kind:'apl',p_text:'Xato bo‘libdi'});T('murojaat ketdi',k>0,k);T('ega ko‘radi',(await G.R('tickets_of')).some(x=>x.id===k&&x.by.id===A.id));await G.R('answer',{p_id:k,p_text:'Olib tashladik'});await G.R('set_limit',{p_user:A.id,p_days:0});T('yana yozadi',!(await say(A,'rahmat')).err);
T('egani cheklab bo‘lmaydi',(await G.R('set_limit',{p_user:G.id,p_days:1})).err==='denied');
await G.R('notify',{p_text:'Hammaga'});T('hammaga keldi',(await B.R('pulse',{p_after:0})).notices.some(n=>n.body==='Hammaga'));const D=await mk('Diyor');T('yangi odamga eski xabar kelmaydi',!(await D.R('pulse',{p_after:0})).notices.length);
const v=await D.R('clip_add',{p_id:U(),p_lv:false,p_title:'',p_body:'post',p_data:{},p_video:null,p_cover:null,p_dur:0,p_nw:true});await G.R('set_limit',{p_user:D.id,p_days:null,p_ban:true});if(!v.err)T('bloklangan odam posti ko‘rinmaydi',!(await A.R('clips_feed',{p_ids:[v.id]})).length);else console.log('post:',v);
await B.R('report',{p_reason:'Haqorat',p_user:A.id});const rr=(await G.R('other_reports')).find(x=>x.who?.id===A.id);T('shikoyat',!!rr);await G.R('report_done',{p_id:rr.id});T('ko‘rildi',!(await G.R('other_reports')).some(x=>x.id===rr.id));
const g=await A.R('create_chat',{p_kind:'g',p_title:'Do‘stlar',p_users:[B.id]});console.log('guruh',JSON.stringify(g).slice(0,120));
await B.R('delete_account');T('kirib bo‘lmaydi',!!(await createClient(URL,AK,O).auth.signInWithPassword({email:B.em,password:'parol-12345'})).error);
const L=await A.R('my_chats'),x=L.find(z=>(z.chat||z).id===pc);T('yozishma qoldi, hisob o‘chirilgan',x?.peer?.gone===true&&x.peer.name==='',x);T('o‘chirilganga yozilmaydi',(await say(A,'hey')).err==='gone');T('eski kalit bilan yozolmaydi',!!(await say(B,'men')).err);T('eski kalit bilan ismini tiklolmaydi',!!(await B.R('save_profile',{p_name:'Yana'})).err);
T('xabarlar o‘qiladi',(await A.from('messages').select('*').eq('chat_id',pc)).data?.length>=2);T('qidiruvda yo‘q',!(await A.R('search_all',{p_q:'bobur'})).length);T('gone_of',(await A.R('gone_of',{p_ids:[A.id,B.id]})).join()===B.id);
T('tarix',(await G.R('log_of')).map(z=>z.act).join().includes('ban'));
console.log(bad?'JAMI XATO '+bad:'ADMIN TOZA');process.exit(bad?1:0);
