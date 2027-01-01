-- ANTELA Clips. antela.sql dan keyin ishga tushiriladi, qayta ishga tushirsa ham zarar qilmaydi.
create table if not exists public.clips(
 id uuid primary key, owner uuid not null references public.profiles on delete cascade, lv boolean not null default false,
 title text not null default '', body text not null default '', data jsonb not null default '{}',
 video text not null, cover text, dur real not null default 0, size bigint not null default 0,
 likes_n int not null default 0, comments_n int not null default 0, views_n int not null default 0,
 hidden boolean not null default false, checked boolean not null default false,
 created_at timestamptz not null default clock_timestamp(), edited_at timestamptz);
create table if not exists public.clip_likes(clip_id uuid references public.clips on delete cascade, user_id uuid references public.profiles on delete cascade, created_at timestamptz not null default now(), primary key(clip_id,user_id));
create table if not exists public.clip_comments(id bigint generated always as identity primary key, clip_id uuid not null references public.clips on delete cascade, user_id uuid not null references public.profiles on delete cascade, body text not null, pinned boolean not null default false, likes_n int not null default 0, created_at timestamptz not null default now());
create table if not exists public.clip_comment_likes(comment_id bigint references public.clip_comments on delete cascade, user_id uuid references public.profiles on delete cascade, primary key(comment_id,user_id));
create table if not exists public.clip_views(clip_id uuid references public.clips on delete cascade, user_id uuid references public.profiles on delete cascade, n int not null default 1, ratio real not null default 0, secs real not null default 0, created_at timestamptz not null default now(), primary key(clip_id,user_id));
create table if not exists public.follows(user_id uuid references public.profiles on delete cascade, target uuid references public.profiles on delete cascade, created_at timestamptz not null default now(), primary key(user_id,target));
alter table public.reports add column if not exists clip_id uuid;
alter table public.clips add column if not exists vis text not null default 'all' check(vis in('all','fol','link','me'));
alter table public.clips add column if not exists com boolean not null default true;
alter table public.clips add column if not exists shown_at timestamptz;
-- News: rasm, matn yoki video, videosiz ham bo‘ladi
alter table public.clips add column if not exists nw boolean not null default false;
alter table public.clips alter column video drop not null;
update public.clips set shown_at=created_at where shown_at is null;
alter table public.clips alter column shown_at set default clock_timestamp();
alter table public.clips alter column shown_at set not null;
drop index if exists public.clips_f;drop index if exists public.clips_o;
drop function if exists public.clip_add(uuid,boolean,text,text,jsonb,text,text,real);
drop function if exists public.clip_edit(uuid,text,text,jsonb,text);
drop function if exists public.clip_add(uuid,boolean,text,text,jsonb,text,text,real,text,boolean,timestamptz);
drop function if exists public.clips_feed(boolean,timestamptz,int,text,text,uuid,uuid[],boolean);
create index if not exists clips_f on public.clips(lv,shown_at desc) where not hidden;
create index if not exists clips_n on public.clips(shown_at desc) where nw and not hidden;
create index if not exists clips_o on public.clips(owner,shown_at desc);
create index if not exists clips_t on public.clips using gin(lower(title||' '||body) extensions.gin_trgm_ops);
create index if not exists clip_comments_c on public.clip_comments(clip_id,id);
create index if not exists clip_comments_u on public.clip_comments(user_id,created_at);
create index if not exists follows_t on public.follows(target);
create index if not exists reports_c on public.reports(clip_id) where clip_id is not null;

-- jadvallarga to‘g‘ridan-to‘g‘ri kirish yo‘q, hammasi funksiya orqali
do $$declare t text;begin
 foreach t in array array['clips','clip_likes','clip_comments','clip_comment_likes','clip_views','follows'] loop
  execute format('alter table public.%I enable row level security',t);execute format('revoke all on public.%I from public,anon,authenticated',t);end loop;
end$$;

create table if not exists public.limits(user_id uuid primary key references public.profiles on delete cascade, ban boolean not null default false, until timestamptz, reason text not null default '', created_at timestamptz not null default now());
create or replace function priv.boss() returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.profiles where id=(select auth.uid()) and owner)$$;
create or replace function priv.apart(u uuid) returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.blocks b where b.owner=u and b.user_id=(select auth.uid()) or b.owner=(select auth.uid()) and b.user_id=u)$$;
-- egasi hammasini; boshqalar vaqti kelgan va o‘ziga ochilganini; ANTELA egasi shaxsiylarini ko‘rmaydi
-- tanish: p_o p_v bilan yozishgan (unga o‘zi yozgan) yoki kontaktiga qo‘shgan. Kuzatish yo‘q, o‘rnida shu ishlaydi
create or replace function priv.friend(p_o uuid,p_v uuid) returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.contacts k where k.owner=p_o and k.user_id=p_v) or exists(select 1 from public.chats h join public.messages m on m.chat_id=h.id where h.pair=least(p_o::text,p_v::text)||':'||greatest(p_o::text,p_v::text) and m.sender=p_o)$$;
alter table public.profiles add column if not exists gone boolean not null default false;
alter table public.profiles add column if not exists look jsonb not null default '{}';
create or replace function priv.look_of(p public.profiles) returns jsonb language sql stable security definer set search_path='' as
$$select case when p.id=auth.uid() or coalesce(p.privacy->>'bday','all')='all' or p.privacy->>'bday'='contacts' and priv.friend(p.id,auth.uid()) then p.look else p.look-'bd' end$$;
create or replace function priv.clip_see(x public.clips) returns boolean language sql stable security definer set search_path='' as
$$select x.owner=(select auth.uid()) or x.vis<>'me' and x.shown_at<=now() and (priv.boss() or not x.hidden and not priv.apart(x.owner) and not exists(select 1 from public.limits l where l.user_id=x.owner and l.ban and (l.until is null or l.until>now())) and (x.vis in('all','link') or priv.friend(x.owner,(select auth.uid()))))$$;
create or replace function priv.clip_ok(c uuid) returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.clips x where x.id=c and priv.clip_see(x))$$;
create or replace function priv.clip_row(c public.clips) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',c.id,'nw',c.nw,'lv',c.lv,'title',c.title,'body',c.body,'data',c.data,'video',c.video,'cover',c.cover,'dur',c.dur,'size',c.size,'at',c.shown_at,'vis',c.vis,'com',c.com,'likes',c.likes_n,'comments',c.comments_n,'views',c.views_n,'hidden',c.hidden,
 'liked',exists(select 1 from public.clip_likes l where l.clip_id=c.id and l.user_id=(select auth.uid())),
 'by',jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'photo',p.photo,'owner',p.owner)) from public.profiles p where p.id=c.owner$$;

-- har odam 300 MB, hammasi 900 MB gacha: bepul joy bir kishiga ketib qolmasin
create or replace function public.clip_room() returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('file',52428800,'left',greatest(0,least(case when priv.boss() then 900000000 else 300000000 end-coalesce((select sum(size) from public.clips where owner=auth.uid()),0),900000000-coalesce((select sum(size) from public.clips),0))))$$;
create or replace function public.clip_add(p_id uuid,p_lv boolean,p_title text,p_body text,p_data jsonb,p_video text,p_cover text,p_dur real,p_vis text default 'all',p_com boolean default true,p_at timestamptz default null,p_nw boolean default false) returns jsonb language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();c public.clips;z bigint;x text;
begin
 if me is null then raise exception 'no_auth';end if;
 select * into c from public.clips where id=p_id;
 if c.id is not null then if c.owner<>me then raise exception 'denied';end if;return priv.clip_row(c);end if;
 if length(coalesce(p_title,''))>100 or length(coalesce(p_body,''))>2000 or pg_column_size(coalesce(p_data,'{}'))>40000 or p_dur is null or p_dur<0 or p_dur>86400 or not coalesce(p_nw,false) and (p_dur<=0 or p_video is null) then raise exception 'bad_input';end if;
 if coalesce(p_vis,'all') not in('all','fol','link','me') or p_at>now()+interval '1 year' then raise exception 'bad_input';end if;
 if p_lv and btrim(coalesce(p_title,''))='' or p_lv and p_nw then raise exception 'bad_input';end if;
 if p_nw and btrim(coalesce(p_title,''))='' and btrim(coalesce(p_body,''))='' and p_video is null and p_cover is null then raise exception 'bad_input';end if;
 if (select count(*) from public.clips where owner=me and nw=coalesce(p_nw,false) and created_at>now()-interval '1 day')>=30*(1+coalesce(p_nw,false)::int) then raise exception 'too_many';end if;
 foreach x in array array_remove(array[p_video,p_cover],null) loop
  if split_part(x,'/',1)<>me::text or not exists(select 1 from storage.objects where bucket_id='clips' and name=x) then raise exception 'no_file';end if;end loop;
 perform pg_advisory_xact_lock(7772);
 select coalesce(sum((metadata->>'size')::bigint),0) into z from storage.objects where bucket_id='clips' and name like me::text||'/'||p_id::text||'/%';
 if z>(public.clip_room()->>'left')::bigint then raise exception 'no_room';end if;
 insert into public.clips(id,owner,nw,lv,title,body,data,video,cover,dur,size,vis,com,shown_at) values(p_id,me,coalesce(p_nw,false),coalesce(p_lv,false),btrim(coalesce(p_title,'')),coalesce(p_body,''),coalesce(p_data,'{}'),p_video,p_cover,p_dur,z,coalesce(p_vis,'all'),coalesce(p_com,true),greatest(clock_timestamp(),coalesce(p_at,clock_timestamp()))) returning * into c;
 return priv.clip_row(c);
end$$;
create or replace function public.clip_edit(p_id uuid,p_title text,p_body text,p_data jsonb,p_cover text default null,p_vis text default null,p_com boolean default null,p_at timestamptz default null) returns void language plpgsql security definer set search_path='' as $$
begin
 if length(coalesce(p_title,''))>100 or length(coalesce(p_body,''))>2000 or pg_column_size(coalesce(p_data,'{}'))>40000 then raise exception 'bad_input';end if;
 if p_vis is not null and p_vis not in('all','fol','link','me') or p_at>now()+interval '1 year' then raise exception 'bad_input';end if;
 if nullif(p_cover,'') is not null and (split_part(p_cover,'/',1)<>auth.uid()::text or not exists(select 1 from storage.objects where bucket_id='clips' and name=p_cover)) then raise exception 'no_file';end if;
 update public.clips set title=btrim(coalesce(p_title,title)),body=coalesce(p_body,body),data=coalesce(p_data,data),cover=case when p_cover='' and nw then null else coalesce(nullif(p_cover,''),cover) end,vis=coalesce(p_vis,vis),com=coalesce(p_com,com),shown_at=case when shown_at>now() and p_at is not null then greatest(now(),p_at) else shown_at end,edited_at=now() where id=p_id and owner=auth.uid();
 if not found then raise exception 'denied';end if;
end$$;
-- o‘chirilgach fayllar ro‘yxatini qaytaradi
create or replace function public.clip_del(p_id uuid) returns text[] language plpgsql security definer set search_path='' as $$
declare o uuid;f text[];
begin
 select owner into o from public.clips where id=p_id;if o is null then return '{}';end if;
 if o<>auth.uid() and not priv.boss() then raise exception 'denied';end if;
 select coalesce(array_agg(name),'{}') into f from storage.objects where bucket_id='clips' and name like o::text||'/'||p_id::text||'/%';
 if o<>auth.uid() then perform priv.logit('hide',o,(select coalesce(nullif(title,''),body) from public.clips where id=p_id));end if;
 delete from public.clips where id=p_id;return f;
end$$;

create or replace function public.clips_feed(p_lv boolean default null,p_before timestamptz default null,p_limit int default 20,p_q text default null,p_alt text default null,p_user uuid default null,p_ids uuid[] default null,p_follow boolean default false,p_nw boolean default false,p_tp text[] default null) returns setof jsonb language plpgsql stable security definer set search_path='' as $$
declare q text:=lower(btrim(coalesce(p_q,''),'# '));a text:=lower(btrim(coalesce(p_alt,''),'# '));n int:=least(greatest(coalesce(p_limit,20),1),50);
begin
 if auth.uid() is null or length(q)>64 or length(a)>64 or cardinality(p_ids)>100 or cardinality(p_tp)>20 then return;end if;
 q:=replace(replace(replace(q,'\','\\'),'%','\%'),'_','\_');a:=replace(replace(replace(coalesce(nullif(a,''),lower(btrim(coalesce(p_q,''),'# '))),'\','\\'),'%','\%'),'_','\_');
 return query select priv.clip_row(c) from public.clips c where (p_ids is not null or c.nw=coalesce(p_nw,false)) and (p_tp is null or c.data->>'tp'=any(p_tp)) and (p_lv is null or c.lv=p_lv) and (p_before is null or c.shown_at<p_before) and (p_user is null or c.owner=p_user) and (p_ids is null or c.id=any(p_ids))
  and (not coalesce(p_follow,false) or priv.friend(auth.uid(),c.owner) or exists(select 1 from public.members m where m.user_id=auth.uid() and m.role in('owner','admin','member') and m.chat_id=priv.uid_of(c.data->>'hs')))
  and priv.clip_see(c) and (c.owner=auth.uid() or not c.hidden and not priv.apart(c.owner)) and (c.vis<>'link' or p_ids is not null or c.owner=auth.uid())
  and (q='' or lower(c.title||' '||c.body) like '%'||q||'%' or lower(c.title||' '||c.body) like '%'||a||'%' or exists(select 1 from public.profiles p where p.id=c.owner and (lower(p.name) like '%'||q||'%' or lower(p.name) like '%'||a||'%')))
  order by case when q<>'' then case when lower(c.title) like q||'%' or lower(c.title) like a||'%' then 0 when lower(c.title) like '%'||q||'%' or lower(c.title) like '%'||a||'%' then 1 else 2 end else 0 end,c.shown_at desc limit n;
end$$;

create or replace function public.clip_like(p_id uuid,p_on boolean) returns int language plpgsql security definer set search_path='' as $$
declare k int:=0;r int;
begin
 if auth.uid() is null or not priv.clip_ok(p_id) then raise exception 'denied';end if;
 if p_on then insert into public.clip_likes(clip_id,user_id) values(p_id,auth.uid()) on conflict do nothing;get diagnostics k=row_count;
 else delete from public.clip_likes where clip_id=p_id and user_id=auth.uid();get diagnostics k=row_count;k:=-k;end if;
 update public.clips set likes_n=likes_n+k where id=p_id returning likes_n into r;return r;
end$$;
create or replace function public.clip_comment(p_id uuid,p_body text) returns bigint language plpgsql security definer set search_path='' as $$
declare r bigint;
begin
 if auth.uid() is null or not priv.clip_ok(p_id) then raise exception 'denied';end if;
 if not exists(select 1 from public.clips where id=p_id and (com or owner=auth.uid())) then raise exception 'closed';end if;
 if length(btrim(coalesce(p_body,''))) not between 1 and 500 then raise exception 'bad_input';end if;
 if (select count(*) from public.clip_comments where user_id=auth.uid() and created_at>now()-interval '1 minute')>=10 then raise exception 'too_fast';end if;
 insert into public.clip_comments(clip_id,user_id,body) values(p_id,auth.uid(),btrim(p_body)) returning id into r;
 update public.clips set comments_n=comments_n+1 where id=p_id;return r;
end$$;
create or replace function public.clip_comments_of(p_id uuid,p_limit int default 200) returns setof jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',m.id,'body',m.body,'pinned',m.pinned,'likes',m.likes_n,'at',m.created_at,'liked',exists(select 1 from public.clip_comment_likes l where l.comment_id=m.id and l.user_id=(select auth.uid())),
 'by',jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'photo',p.photo,'owner',p.owner)) from public.clip_comments m join public.profiles p on p.id=m.user_id where m.clip_id=p_id and auth.uid() is not null and priv.clip_ok(p_id) and not priv.apart(m.user_id)
 order by m.pinned desc,m.id desc limit least(greatest(coalesce(p_limit,200),1),300)$$;
create or replace function public.clip_comment_act(p_id bigint,p_act text) returns void language plpgsql security definer set search_path='' as $$
declare m public.clip_comments;o uuid;k int;
begin
 select * into m from public.clip_comments where id=p_id;if m.id is null or auth.uid() is null or not priv.clip_ok(m.clip_id) then raise exception 'denied';end if;
 select owner into o from public.clips where id=m.clip_id;
 if p_act='del' then
  if auth.uid() not in(m.user_id,o) and not priv.boss() then raise exception 'denied';end if;
  delete from public.clip_comments where id=p_id;update public.clips set comments_n=greatest(0,comments_n-1) where id=m.clip_id;
 elsif p_act in('pin','unpin') then
  if auth.uid()<>o then raise exception 'denied';end if;
  update public.clip_comments set pinned=false where clip_id=m.clip_id and pinned;if p_act='pin' then update public.clip_comments set pinned=true where id=p_id;end if;
 elsif p_act='like' then insert into public.clip_comment_likes values(p_id,auth.uid()) on conflict do nothing;get diagnostics k=row_count;update public.clip_comments set likes_n=likes_n+k where id=p_id;
 elsif p_act='unlike' then delete from public.clip_comment_likes where comment_id=p_id and user_id=auth.uid();get diagnostics k=row_count;update public.clip_comments set likes_n=likes_n-k where id=p_id;
 else raise exception 'bad_input';end if;
end$$;
-- muallifning o‘z ko‘rishi hisobga olinmaydi, bir odam bir marta sanaladi
create or replace function public.clip_view(p_id uuid,p_new boolean,p_ratio real default 0,p_secs real default 0) returns void language plpgsql security definer set search_path='' as $$
declare k boolean;
begin
 if auth.uid() is null or not priv.clip_ok(p_id) or exists(select 1 from public.clips where id=p_id and owner=auth.uid()) then return;end if;
 insert into public.clip_views as v(clip_id,user_id,ratio,secs) values(p_id,auth.uid(),least(1,greatest(0,coalesce(p_ratio,0))),least(86400,greatest(0,coalesce(p_secs,0))))
 on conflict(clip_id,user_id) do update set n=v.n+case when p_new then 1 else 0 end,ratio=greatest(v.ratio,excluded.ratio),secs=least(1e7,v.secs+excluded.secs) returning (xmax=0) into k;
 if k then update public.clips set views_n=views_n+1 where id=p_id;end if;
end$$;
create or replace function public.clip_stats(p_id uuid) returns jsonb language sql stable security definer set search_path='' as
$$select coalesce(jsonb_agg(jsonb_build_object('n',v.n,'m',v.ratio,'s',v.secs)),'[]') from (select v.* from public.clip_views v join public.clips c on c.id=v.clip_id where c.id=p_id and c.owner=auth.uid() order by v.created_at desc limit 2000) v$$;

create or replace function priv.today() returns date language sql stable set search_path='' as $$select (now() at time zone 'Asia/Tashkent')::date$$;
drop function if exists public.follow(uuid,boolean);
create or replace function public.set_look(p_look jsonb) returns void language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null or jsonb_typeof(p_look)<>'object' or pg_column_size(p_look)>1500 or (p_look->'mz'->>'p') is not null and split_part(p_look->'mz'->>'p','/',1)<>auth.uid()::text then raise exception 'bad_input';end if;
 update public.profiles set look=p_look where id=auth.uid();
end$$;
-- o‘z postlari va videolari hisobi: 14 kunlik ko‘rishlar, layk va izohlar
create or replace function public.my_stats() returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('days',(select jsonb_agg(jsonb_build_object('d',d::date,'n',(select count(*) from public.clip_views v join public.clips c on c.id=v.clip_id where c.owner=auth.uid() and v.user_id<>auth.uid() and v.created_at>=(d at time zone 'Asia/Tashkent') and v.created_at<((d+interval '1 day') at time zone 'Asia/Tashkent'))) order by d) from generate_series(priv.today()-13,priv.today(),interval '1 day') d),
 'likes',(select count(*) from public.clip_likes l join public.clips c on c.id=l.clip_id where c.owner=auth.uid() and l.user_id<>auth.uid()),
 'coms',(select count(*) from public.clip_comments m join public.clips c on c.id=m.clip_id where c.owner=auth.uid() and m.user_id<>auth.uid()),
 'views',(select count(*) from public.clip_views v join public.clips c on c.id=v.clip_id where c.owner=auth.uid() and v.user_id<>auth.uid())) where auth.uid() is not null$$;
create or replace function public.author(p_user uuid) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'username',p.username,'photo',p.photo,'bio',p.bio,'owner',p.owner,'gone',p.gone,'look',priv.look_of(p),'likes',(select count(*) from public.clip_likes l join public.clips c on c.id=l.clip_id where c.owner=p.id and c.vis='all' and not c.hidden),
 'videos',(select count(*) from public.clips c where c.owner=p.id and not c.nw and c.lv and not c.hidden and c.vis<>'link' and priv.clip_see(c)),'shorts',(select count(*) from public.clips c where c.owner=p.id and not c.nw and not c.lv and not c.hidden and c.vis<>'link' and priv.clip_see(c)),'posts',(select count(*) from public.clips c where c.owner=p.id and c.nw and not c.hidden and c.vis<>'link' and priv.clip_see(c))) from public.profiles p where p.id=p_user and auth.uid() is not null and not priv.apart(p.id)$$;
-- yangiliklar: kuzatilganlarning videolari, videolarimga izoh va layklar
create or replace function public.clip_news(p_since timestamptz) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('now',now(),
 'vids',coalesce((select jsonb_agg(x) from (select priv.clip_row(c) x from public.clips c where c.shown_at>p_since and c.owner<>auth.uid() and priv.friend(auth.uid(),c.owner) and not c.hidden and c.vis in('all','fol') and priv.clip_see(c) order by c.shown_at desc limit 20) q),'[]'),
 'coms',coalesce((select jsonb_agg(x) from (select jsonb_build_object('clip',c.id,'nw',c.nw,'title',coalesce(nullif(c.title,''),case when c.nw then left(c.body,80) else '' end),'body',m.body,'at',m.created_at,'name',p.name,'photo',p.photo,'uid',p.id,'cid',m.id) x from public.clip_comments m join public.clips c on c.id=m.clip_id and c.owner=auth.uid() join public.profiles p on p.id=m.user_id where m.created_at>p_since and m.user_id<>auth.uid() order by m.id desc limit 30) q),'[]'),
 'likes',coalesce((select jsonb_agg(x) from (select jsonb_build_object('clip',c.id,'nw',c.nw,'title',coalesce(nullif(c.title,''),case when c.nw then left(c.body,80) else '' end),'at',l.created_at,'name',p.name,'photo',p.photo,'uid',p.id) x from public.clip_likes l join public.clips c on c.id=l.clip_id and c.owner=auth.uid() join public.profiles p on p.id=l.user_id where l.created_at>p_since and l.user_id<>auth.uid() order by l.created_at desc limit 30) q),'[]'),
 'fols','[]'::jsonb) where auth.uid() is not null$$;

-- shikoyat: 5 xil odam shikoyat qilsa, egasi tekshirguncha yashirinadi
create or replace function public.clip_report(p_id uuid,p_reason text) returns void language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null or not priv.clip_ok(p_id) or (select count(*) from public.reports where user_id=auth.uid() and created_at>now()-interval '1 day')>=50 then raise exception 'denied';end if;
 if exists(select 1 from public.reports where user_id=auth.uid() and clip_id=p_id) then return;end if;
 insert into public.reports(user_id,clip_id,target,reason) select auth.uid(),c.id,c.owner,left(coalesce(p_reason,''),1000) from public.clips c where c.id=p_id;
 update public.clips set hidden=true where id=p_id and not checked and (select count(distinct user_id) from public.reports where clip_id=p_id)>=5;
end$$;
create or replace function public.clip_reports() returns setof jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('n',count(*),'why',(array_agg(distinct r.reason))[1:5],'at',max(r.created_at),'clip',priv.clip_row(c)) from public.reports r join public.clips c on c.id=r.clip_id where priv.boss() and not c.checked group by c.id order by count(*) desc limit 100$$;
create or replace function public.clip_judge(p_id uuid,p_ok boolean) returns void language plpgsql security definer set search_path='' as $$
begin if not priv.boss() then raise exception 'denied';end if;update public.clips set hidden=not p_ok,checked=true where id=p_id;insert into public.admin_log(act,target,name,info) select case when p_ok then 'keep' else 'hide' end,c.owner,coalesce(nullif(p.name,''),'ID '||p.num),left(coalesce(nullif(c.title,''),c.body),200) from public.clips c join public.profiles p on p.id=c.owner where c.id=p_id;end$$;

-- ===== O‘chirilgan hisoblar: yozishma qoladi, ismi va rasmi o‘chadi =====
alter table public.profiles add column if not exists gone boolean not null default false;
alter table public.profiles drop constraint if exists profiles_id_fkey;
create or replace function priv.bye_user() returns trigger language plpgsql security definer set search_path='' as $$
declare h record;u uuid;
begin
 delete from public.clips where owner=old.id;delete from public.follows where user_id=old.id or target=old.id;if to_regclass('public.stories') is not null then delete from public.stories where owner=old.id;end if;delete from public.contacts where owner=old.id;delete from public.user_state where user_id=old.id;delete from public.blocks where owner=old.id;
 for h in select id from public.chats where owner=old.id and kind<>'p' and not deleted loop
  select user_id into u from public.members where chat_id=h.id and role in('admin','member') order by role,joined_at limit 1;
  if u is null then update public.chats set deleted=true where id=h.id;else update public.members set role='member' where chat_id=h.id and user_id=old.id;update public.members set role='owner',rights='{}' where chat_id=h.id and user_id=u;update public.chats set owner=u where id=h.id;end if;
 end loop;
 update public.profiles set name='',username=null,bio='',photo=null,look='{}',privacy='{}',num=-abs(num),gone=true where id=old.id;return old;
end$$;
drop trigger if exists antela_bye_user on auth.users;
create trigger antela_bye_user after delete on auth.users for each row execute function priv.bye_user();
create or replace function priv.stay_gone() returns trigger language plpgsql set search_path='' as $$begin if old.gone then raise exception 'gone';end if;return new;end$$;
drop trigger if exists antela_stay_gone on public.profiles;create trigger antela_stay_gone before update on public.profiles for each row execute function priv.stay_gone();
create or replace function public.delete_account() returns void language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null then raise exception 'no_auth';end if;
 if exists(select 1 from public.profiles where id=auth.uid() and owner) then raise exception 'denied';end if;
 delete from auth.users where id=auth.uid();
end$$;
create or replace function public.gone_of(p_ids uuid[]) returns uuid[] language sql stable security definer set search_path='' as
$$select coalesce(array_agg(x),'{}') from unnest(p_ids[1:200]) x where auth.uid() is not null and not exists(select 1 from public.profiles p where p.id=x and not p.gone)$$;
create or replace function public.my_chats() returns table(chat jsonb,me jsonb,peer jsonb,last jsonb,unread bigint) language sql stable security definer set search_path='' as $$
 select to_jsonb(h),jsonb_build_object('role',m.role,'rights',m.rights,'last_read',m.last_read,'joined_at',m.joined_at),
  (select jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'username',p.username,'photo',p.photo,'bio',p.bio,'owner',p.owner,'gone',p.gone,'look',priv.look_of(p),'last_read',o.last_read) from public.members o join public.profiles p on p.id=o.user_id where h.kind='p' and o.chat_id=h.id and o.user_id<>m.user_id limit 1),
  (select to_jsonb(x) from public.messages x where x.chat_id=h.id and not x.deleted and priv.sees_msg(h.id,x.created_at) order by x.id desc limit 1),
  (select count(*) from (select 1 from public.messages x where x.chat_id=h.id and x.id>m.last_read and not x.deleted and not x.data?'sv' and x.sender is distinct from m.user_id and priv.sees_msg(h.id,x.created_at) limit 1000) q)
 from public.members m join public.chats h on h.id=m.chat_id where m.user_id=auth.uid() and m.role in('owner','admin','member') and not h.deleted order by h.last_at desc limit 500$$;

-- ===== Guruh va kanallar: huquqlar, so‘rov bilan kirish, sekin rejim, qadash =====
drop function if exists public.join_chat(uuid,text);
do $$declare c text;begin
 select conname into c from pg_constraint where conrelid='public.members'::regclass and contype='c' and pg_get_constraintdef(oid) like '%banned%' limit 1;
 if c is not null then execute format('alter table public.members drop constraint %I',c);end if;
 alter table public.members add constraint members_role_check check(role in('owner','admin','member','left','banned','ask'));
end$$;
-- egasi hammasini qila oladi; adminga berilgan huquqlar (belgilanmagan bo‘lsa: o‘chirish, qadash, qo‘shish bor, haydash va sozlash yo‘q)
create or replace function priv.has(c uuid,k text) returns boolean language sql stable security definer set search_path='' as
$$select coalesce((select m.role='owner' or m.role='admin' and coalesce(m.rights->>k,case when k in('del','pin','inv') then '1' else '0' end) in('1','true') from public.members m where m.chat_id=c and m.user_id=(select auth.uid())),false)$$;
create or replace function priv.sees(c uuid) returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.chats h where h.id=c and not h.deleted and (priv.inside(c) or h.kind<>'p' and priv.role_of(c) is distinct from 'banned' and (h.is_public or h.kind='g' and exists(select 1 from public.chats k where k.linked=h.id and priv.inside(k.id)))))$$;
create or replace function priv.can_post(c uuid) returns boolean language plpgsql stable security definer set search_path='' as $$
declare h public.chats;r text;me uuid:=auth.uid();o uuid;
begin
 select * into h from public.chats where id=c and not deleted;r:=priv.role_of(c);
 if h.id is null or r is null or r in('left','banned','ask') then return false;end if;
 if h.kind='k' then return r='owner' or r='admin' and coalesce((select rights->>'post' from public.members where chat_id=c and user_id=me),'true')<>'false';end if;
 if h.kind='g' then return r<>'member' or coalesce(h.settings->>'only_admins','')<>'true' and coalesce((select case when coalesce((rights->>'till')::numeric,0)>0 and (rights->>'till')::numeric<extract(epoch from now())*1000 then 'true' else rights->>'send' end from public.members where chat_id=c and user_id=me),'true')<>'false';end if;
 select user_id into o from public.members where chat_id=c and user_id<>me limit 1;
 if o is null then return true;end if;
 if exists(select 1 from public.blocks b where b.owner=o and b.user_id=me or b.owner=me and b.user_id=o) then return false;end if;
 return coalesce((select privacy->>'write' from public.profiles where id=o),'all')<>'contacts'
  or exists(select 1 from public.contacts where owner=o and user_id=me) or exists(select 1 from public.messages where chat_id=c and sender=o);
end$$;
create or replace function public.send_message(p_chat uuid,p_client uuid,p_body text default '',p_data jsonb default '{}',p_reply bigint default null) returns public.messages language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();r public.messages;k text;ad boolean;an boolean;
begin
 if me is null or not priv.can_post(p_chat) then raise exception 'denied';end if;
 if length(coalesce(p_body,''))>4096 or pg_column_size(coalesce(p_data,'{}'))>32000 then raise exception 'too_long';end if;
 if btrim(coalesce(p_body,''))='' and coalesce(p_data,'{}')='{}' then raise exception 'empty';end if;
 select m.* into r from public.messages m join priv.authors a on a.msg_id=m.id where m.chat_id=p_chat and m.client_id=p_client and a.user_id=me;
 if r.id is not null then return r;end if;
 if (select count(*) from priv.authors a join public.messages m on m.id=a.msg_id where a.user_id=me and m.id>coalesce((select max(id) from public.messages),0)-5000 and m.created_at>now()-interval '10 seconds')>=25 then raise exception 'too_fast';end if;
 select kind into k from public.chats where id=p_chat;ad:=priv.admin_of(p_chat);an:=k='g' and p_data->>'an' in('1','true') and priv.has(p_chat,'an');
 if k<>'p' and not coalesce(ad,false) then p_data:=p_data-'an'-'sv'-'by';elsif k='g' and not an then p_data:=p_data-'an';end if;
 if p_reply is not null and not exists(select 1 from public.messages where id=p_reply and chat_id=p_chat) then p_reply:=null;end if;
 insert into public.messages(chat_id,sender,client_id,body,data,reply_to) values(p_chat,case when k='k' or an then null else me end,p_client,coalesce(p_body,''),coalesce(p_data,'{}'),p_reply) returning * into r;
 insert into priv.authors values(r.id,me);
 update public.chats set last_at=r.created_at where id=p_chat;
 update public.members set last_read=greatest(last_read,r.id) where chat_id=p_chat and user_id=me;
 return r;
end$$;
create or replace function public.delete_messages(p_ids bigint[]) returns int language plpgsql security definer set search_path='' as $$
declare n int;
begin
 update public.messages m set deleted=true,body='',data='{}',edited_at=now() where m.id=any(p_ids[1:200]) and not m.deleted and priv.inside(m.chat_id)
  and (exists(select 1 from priv.authors a where a.msg_id=m.id and a.user_id=auth.uid()) or exists(select 1 from public.chats h where h.id=m.chat_id and (h.kind='p' or priv.has(h.id,'del'))));
 get diagnostics n=row_count;return n;
end$$;
create or replace function public.join_chat(p_chat uuid default null,p_code text default null,p_note text default null) returns uuid language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();c uuid;r text;i public.invites;q boolean;
begin
 if me is null then raise exception 'no_auth';end if;
 if p_code is not null then
  select * into i from public.invites where code=upper(p_code) and not revoked and (expires_at is null or expires_at>now()) and (max_uses is null or uses<max_uses) for update;
  c:=i.chat_id;if c is null then raise exception 'bad_code';end if;
 else select id into c from public.chats h where h.id=p_chat and h.kind<>'p' and (h.is_public or exists(select 1 from public.chats k where k.linked=h.id and priv.inside(k.id)));end if;
 if c is null or exists(select 1 from public.chats where id=c and deleted) then raise exception 'denied';end if;
 r:=priv.role_of(c);if r='banned' then raise exception 'banned';end if;
 if r in('owner','admin','member') then return c;end if;
 q:=coalesce((select settings->>'rq1' from public.chats where id=c),'')='1';
 insert into public.members(chat_id,user_id,role,rights) values(c,me,case when q then 'ask' else 'member' end,case when q then jsonb_build_object('t',left(coalesce(p_note,''),80)) else '{}' end) on conflict(chat_id,user_id) do update set role=excluded.role,rights=excluded.rights,joined_at=now(),last_read=0;
 if p_code is not null then update public.invites set uses=uses+1 where code=i.code;end if;if q then return null;end if;return c;
end$$;
create or replace function public.add_members(p_chat uuid,p_users uuid[]) returns int language plpgsql security definer set search_path='' as $$
declare n int;me uuid:=auth.uid();
begin
 if not priv.inside(p_chat) or not exists(select 1 from public.chats h where h.id=p_chat and h.kind<>'p' and not h.deleted and (priv.has(p_chat,'inv') or h.kind='g' and coalesce(h.settings->>'members_add','true')='true')) then raise exception 'denied';end if;
 if cardinality(p_users)>200 then raise exception 'too_many';end if;
 insert into public.members(chat_id,user_id) select p_chat,p.id from public.profiles p where p.id=any(p_users) and p.id<>me
  and coalesce(p.privacy->>'add','all')<>'none' and not exists(select 1 from public.blocks b where b.owner=p.id and b.user_id=me)
  and (exists(select 1 from public.contacts k where k.owner=me and k.user_id=p.id) or exists(select 1 from public.chats h join public.messages m on m.chat_id=h.id where h.pair=least(me::text,p.id::text)||':'||greatest(me::text,p.id::text) and m.sender=p.id))
 on conflict(chat_id,user_id) do update set role='member',rights='{}',joined_at=now() where members.role in('ask') and priv.has(p_chat,'inv');
 get diagnostics n=row_count;return n;
end$$;
create or replace function public.set_member(p_chat uuid,p_user uuid,p_role text,p_rights jsonb default '{}') returns void language plpgsql security definer set search_path='' as $$
declare me text:=priv.role_of(p_chat);o text;
begin
 select role into o from public.members where chat_id=p_chat and user_id=p_user;
 if me is null or me not in('owner','admin') or o is null or o='owner' or p_user=auth.uid() or p_role not in('admin','member','left','banned') or pg_column_size(p_rights)>2000
  or exists(select 1 from public.chats where id=p_chat and kind='p') then raise exception 'denied';end if;
 if o='ask' and not priv.has(p_chat,'inv') or o<>'ask' and not priv.has(p_chat,'ban') then raise exception 'denied';end if;
 if me='admin' and (o='admin' or p_role='admin') then raise exception 'denied';end if;
 if o in('left','banned') and p_role in('admin','member') then p_role:='left';end if;
 update public.members set joined_at=case when o='ask' then now() else joined_at end,role=p_role,rights=coalesce(p_rights,'{}') where chat_id=p_chat and user_id=p_user;
end$$;
create or replace function public.edit_chat(p_chat uuid,p_title text default null,p_about text default null,p_photo text default null,p_public boolean default null,p_settings jsonb default null,p_linked uuid default null) returns void language plpgsql security definer set search_path='' as $$
begin
 if not priv.has(p_chat,'inf') or p_public is not null and priv.role_of(p_chat)<>'owner' or p_linked is not null and priv.role_of(p_linked) is distinct from 'owner' then raise exception 'denied';end if;
 if p_title is not null and length(btrim(p_title)) not between 1 and 128 or length(coalesce(p_about,''))>500 or length(coalesce(p_photo,''))>300 or pg_column_size(p_settings)>8000 then raise exception 'bad_input';end if;
 update public.chats set title=coalesce(btrim(p_title),title),about=coalesce(p_about,about),photo=coalesce(p_photo,photo),is_public=coalesce(p_public,is_public),settings=case when p_settings is null then settings else (p_settings-'pins')||jsonb_build_object('pins',coalesce(settings->'pins','[]')) end,linked=coalesce(p_linked,linked) where id=p_chat and kind<>'p' and not deleted;
end$$;
create or replace function public.peek_invite(p_code text) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',h.id,'kind',h.kind,'title',h.title,'about',h.about,'photo',h.photo,'members',h.members_n,'public',h.is_public,'verified',h.verified,'ask',coalesce(h.settings->>'rq1','')='1') from public.invites i join public.chats h on h.id=i.chat_id
 where auth.uid() is not null and i.code=upper(p_code) and not i.revoked and not h.deleted and (i.expires_at is null or i.expires_at>now()) and (i.max_uses is null or i.uses<i.max_uses)$$;
-- guruh va kanal raqami: birinchi 50 tasi egasiga ajratilgan
alter table public.chats add column if not exists num bigint;
create sequence if not exists priv.chat_seq start 51;create sequence if not exists priv.chat_own start 1;
create or replace function priv.chat_num() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if new.kind<>'p' and new.num is null then if exists(select 1 from public.profiles where id=new.owner and owner) and (select last_value from priv.chat_own)<50 then new.num:=1000+nextval('priv.chat_own');else new.num:=1000+nextval('priv.chat_seq');end if;end if;return new;
end$$;
drop trigger if exists antela_chat_num on public.chats;create trigger antela_chat_num before insert on public.chats for each row execute function priv.chat_num();
update public.chats set num=1000+nextval('priv.chat_seq') where kind<>'p' and num is null;
create unique index if not exists chats_num on public.chats(num);
create or replace function public.put_invite(p_chat uuid,p_code text,p_max int default null,p_until timestamptz default null) returns void language plpgsql security definer set search_path='' as $$
begin
 if not priv.has(p_chat,'inv') or p_code!~'^[A-HJKMNP-Z2-9]{10}$' or p_max<1 or (select count(*) from public.invites where chat_id=p_chat)>=100 or exists(select 1 from public.chats where id=p_chat and kind='p') then raise exception 'denied';end if;
 insert into public.invites(code,chat_id,max_uses,expires_at) values(p_code,p_chat,p_max,p_until) on conflict do nothing;
end$$;
create or replace function public.set_pins(p_chat uuid,p_ids bigint[]) returns void language plpgsql security definer set search_path='' as $$
declare o jsonb;
begin
 if not priv.has(p_chat,'pin') or cardinality(p_ids)>50 then raise exception 'denied';end if;
 select coalesce(settings->'pins','[]') into o from public.chats where id=p_chat;
 update public.chats set settings=settings||jsonb_build_object('pins',to_jsonb(p_ids)) where id=p_chat and kind<>'p';
 if exists(select 1 from public.chats where id=p_chat and kind='g') and exists(select 1 from unnest(p_ids) x where not o@>to_jsonb(x)) then
  insert into public.messages(chat_id,sender,client_id,body,data) select p_chat,null,gen_random_uuid(),coalesce(nullif(name,''),'ID '||num)||' xabarni qadadi',jsonb_build_object('sv',1,'ev','pin') from public.profiles where id=auth.uid();
 end if;
end$$;
create or replace function public.give_chat(p_chat uuid,p_user uuid) returns void language plpgsql security definer set search_path='' as $$
begin
 if priv.role_of(p_chat) is distinct from 'owner' or p_user=auth.uid() or not exists(select 1 from public.members m join public.profiles p on p.id=m.user_id where m.chat_id=p_chat and m.user_id=p_user and m.role in('admin','member') and not p.gone) then raise exception 'denied';end if;
 update public.members set role='admin',rights='{"del":1,"pin":1,"inv":1,"ban":1,"inf":1,"an":1}' where chat_id=p_chat and user_id=auth.uid();
 update public.members set role='owner',rights='{}' where chat_id=p_chat and user_id=p_user;update public.chats set owner=p_user where id=p_chat;
end$$;
create or replace function public.unlink_chat(p_chat uuid) returns void language plpgsql security definer set search_path='' as $$
begin if priv.role_of(p_chat) is distinct from 'owner' then raise exception 'denied';end if;update public.chats set linked=null where id=p_chat;end$$;
-- guruh yoki kanal holati: a’zolar, so‘rovlar, havolalar, kim qayergacha o‘qigan
create or replace function public.chat_state(p_chat uuid) returns jsonb language plpgsql stable security definer set search_path='' as $$
declare h public.chats;a boolean:=priv.admin_of(p_chat);
begin
 select * into h from public.chats where id=p_chat and kind<>'p' and not deleted;if h.id is null or not priv.sees(p_chat) then raise exception 'denied';end if;
 return jsonb_build_object('n',h.members_n,'online',(select count(*) from public.members m join public.profiles p on p.id=m.user_id where m.chat_id=h.id and m.role in('owner','admin','member') and p.last_seen>now()-interval '90 seconds' and coalesce(p.privacy->>'seen','all')='all'),
  'members',case when h.kind='g' or a then coalesce((select jsonb_agg(x) from (select jsonb_build_object('id',p.id,'num',abs(p.num),'name',p.name,'photo',p.photo,'nc',p.look->'nc','gone',p.gone,'role',m.role,'rights',m.rights,'read',m.last_read,'at',m.joined_at) x from public.members m join public.profiles p on p.id=m.user_id where m.chat_id=h.id and m.role in('owner','admin','member') order by array_position(array['owner','admin','member'],m.role),p.last_seen desc limit 500) q),'[]') end,
  'reads',case when h.kind='k' then coalesce((select jsonb_agg(l) from (select m.last_read l from public.members m where m.chat_id=h.id and m.role in('owner','admin','member') limit 5000) q),'[]') end,
  'asks',case when priv.has(h.id,'inv') then coalesce((select jsonb_agg(jsonb_build_object('id',p.id,'name',p.name,'num',p.num,'photo',p.photo,'t',m.rights->>'t','at',m.joined_at)) from public.members m join public.profiles p on p.id=m.user_id where m.chat_id=h.id and m.role='ask' and not p.gone),'[]') end,
  'banned',case when a then coalesce((select jsonb_agg(jsonb_build_object('id',p.id,'name',p.name,'num',abs(p.num))) from (select * from public.members where chat_id=h.id and role='banned' limit 200) m join public.profiles p on p.id=m.user_id),'[]') end,
  'invites',case when priv.has(h.id,'inv') then coalesce((select jsonb_agg(jsonb_build_object('code',i.code,'n',i.uses,'max',i.max_uses,'till',i.expires_at,'off',i.revoked,'at',i.created_at) order by i.created_at desc) from public.invites i where i.chat_id=h.id),'[]') end);
end$$;
-- a’zo qo‘shildi, chiqdi: guruhga yozib qo‘yiladi
create or replace function priv.member_note() returns trigger language plpgsql security definer set search_path='' as $$
declare w text;n text;k text;i bigint;
begin
 select kind into k from public.chats where id=new.chat_id and not deleted;if k is distinct from 'g' then return null;end if;
 w:=case when new.role='member' and (tg_op='INSERT' or old.role in('left','banned','ask')) then 'join' when tg_op='UPDATE' and new.role='left' and old.role in('member','admin') then case when auth.uid()=new.user_id then 'left' else 'out' end when tg_op='UPDATE' and new.role='banned' and old.role in('member','admin') then 'out' end;
 if w is null then return null;end if;select coalesce(nullif(name,''),'ID '||num) into n from public.profiles where id=new.user_id;
 insert into public.messages(chat_id,sender,client_id,body,data) values(new.chat_id,null,gen_random_uuid(),n||case w when 'join' then ' guruhga qo‘shildi' when 'left' then ' guruhdan chiqdi' else ' guruhdan chiqarildi' end,jsonb_build_object('sv',1,'ev',w,'who',new.user_id)) returning id into i;
 update public.chats set last_at=now() where id=new.chat_id;return null;
end$$;
drop trigger if exists antela_member_note on public.members;
create trigger antela_member_note after insert or update of role on public.members for each row execute function priv.member_note();

-- ===== Admin panel: faqat egaga =====
create table if not exists public.notices(id bigint generated always as identity primary key, user_id uuid references public.profiles on delete cascade, kind text not null default 'msg', body text not null default '', data jsonb not null default '{}', created_at timestamptz not null default now());
create table if not exists public.tickets(id bigint generated always as identity primary key, user_id uuid not null references public.profiles on delete cascade, kind text not null, body text not null, reply text, done boolean not null default false, created_at timestamptz not null default now());
create table if not exists public.admin_log(id bigint generated always as identity primary key, act text not null, target uuid, name text not null default '', info text not null default '', created_at timestamptz not null default now());
create table if not exists priv.days(day date not null, user_id uuid not null, primary key(day,user_id));
alter table public.reports add column if not exists done boolean not null default false;
create index if not exists notices_u on public.notices(user_id,id);create index if not exists tickets_d on public.tickets(done,id desc);create index if not exists profiles_seen on public.profiles(last_seen desc);
do $$declare t text;begin
 foreach t in array array['limits','notices','tickets','admin_log'] loop execute format('alter table public.%I enable row level security',t);execute format('revoke all on public.%I from public,anon,authenticated',t);end loop;
end$$;
alter table priv.days enable row level security;revoke all on priv.days from public,authenticated;
create or replace function priv.need_boss() returns void language plpgsql stable security definer set search_path='' as $$begin if not priv.boss() then raise exception 'denied';end if;end$$;
create or replace function priv.limited(u uuid) returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.limits where user_id=u and (until is null or until>now()))$$;
create or replace function priv.banned(u uuid) returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.limits where user_id=u and ban and (until is null or until>now()))$$;
-- cheklangan odam yoza olmaydi; o‘chirilgan hisobga yozib bo‘lmaydi
create or replace function priv.guard() returns trigger language plpgsql security definer set search_path='' as $$
declare st jsonb;
begin
 if auth.uid() is null then return new;end if;
 if exists(select 1 from public.profiles where id=auth.uid() and gone) then raise exception 'gone';end if;
 if tg_table_name='messages' then
  if exists(select 1 from public.chats h join public.members m on m.chat_id=h.id join public.profiles p on p.id=m.user_id where h.id=new.chat_id and h.kind='p' and m.user_id<>auth.uid() and p.gone) then raise exception 'gone';end if;
  if priv.limited(auth.uid()) and not exists(select 1 from public.chats h join public.members m on m.chat_id=h.id join public.profiles p on p.id=m.user_id where h.id=new.chat_id and h.kind='p' and p.owner) then raise exception 'limited';end if;
  select settings into st from public.chats where id=new.chat_id and kind='g';
  if st is not null and priv.role_of(new.chat_id)='member' then
   if coalesce(nullif(st->>'sl','')::int,0)>0 and exists(select 1 from public.messages m join priv.authors a on a.msg_id=m.id where m.chat_id=new.chat_id and a.user_id=auth.uid() and m.created_at>now()-make_interval(secs=>(st->>'sl')::int-1)) then raise exception 'slow';end if;
   if st->'pm'->>'med'='0' and new.data?|array['img','al','fl','rv','v1','vo','cl'] or st->'pm'->>'stk'='0' and new.data?|array['st','si','as'] or st->'pm'->>'poll'='0' and new.data?'poll' or st->'pm'->>'lnk'='0' and new.body~*'(https?://|www\.|antela://)' then raise exception 'closed';end if;
  end if;
 elsif tg_table_name='chats' then if new.kind<>'p' and priv.limited(auth.uid()) then raise exception 'limited';end if;
 elsif priv.limited(auth.uid()) then raise exception 'limited';end if;
 return new;
end$$;
drop trigger if exists antela_guard on public.messages;create trigger antela_guard before insert on public.messages for each row execute function priv.guard();
drop trigger if exists antela_guard on public.clips;create trigger antela_guard before insert on public.clips for each row execute function priv.guard();
drop trigger if exists antela_guard on public.clip_comments;create trigger antela_guard before insert on public.clip_comments for each row execute function priv.guard();
drop trigger if exists antela_guard on public.chats;create trigger antela_guard before insert on public.chats for each row execute function priv.guard();

create or replace function public.seen_now() returns void language sql security definer set search_path='' as
$$update public.profiles set last_seen=now() where id=auth.uid();insert into priv.days select priv.today(),auth.uid() where auth.uid() is not null on conflict do nothing$$;
-- ilova har daqiqada so‘raydi: cheklov bormi, ANTELA’dan yangi xabar bormi
create or replace function public.pulse(p_after bigint default 0) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('last',coalesce((select max(id) from public.notices),0),'limit',(select jsonb_build_object('ban',l.ban,'until',l.until,'reason',l.reason) from public.limits l where l.user_id=auth.uid() and (l.until is null or l.until>now())),
 'notices',case when p_after<0 then '[]' else coalesce((select jsonb_agg(x) from (select jsonb_build_object('id',n.id,'kind',n.kind,'body',n.body,'data',n.data,'at',n.created_at) x from public.notices n join public.profiles p on p.id=auth.uid() where n.id>p_after and (n.user_id is null or n.user_id=auth.uid()) and n.created_at>=p.created_at order by n.id limit 30) q),'[]') end) where auth.uid() is not null$$;
create or replace function public.ask(p_kind text,p_text text) returns bigint language plpgsql security definer set search_path='' as $$
declare r bigint;
begin
 if auth.uid() is null or p_kind not in('sup','fb','apl') or length(btrim(coalesce(p_text,''))) not between 1 and 2000 then raise exception 'bad_input';end if;
 if (select count(*) from public.tickets where user_id=auth.uid() and created_at>now()-interval '1 day')>=20 then raise exception 'too_many';end if;
 insert into public.tickets(user_id,kind,body) values(auth.uid(),p_kind,btrim(p_text)) returning id into r;return r;
end$$;

create or replace function public.panel() returns jsonb language plpgsql security definer set search_path='' as $$
declare t date:=priv.today();
begin
 perform priv.need_boss();delete from priv.days where day<t-90;
 return jsonb_build_object('people',(select count(*) from public.profiles where not gone),'fresh',(select count(*) from public.profiles where not gone and (created_at at time zone 'Asia/Tashkent')::date=t),
  'online',(select count(*) from public.profiles where last_seen>now()-interval '90 seconds' and not gone),
  'days',(select jsonb_agg(jsonb_build_object('d',d::date,'n',(select count(*) from priv.days where day=d::date),'j',(select count(*) from public.profiles where (created_at at time zone 'Asia/Tashkent')::date=d::date)) order by d) from generate_series(t-6,t,interval '1 day') d),
  'msgs',(select count(*) from public.messages where not deleted),'msgs_day',(select count(*) from public.messages where not deleted and (created_at at time zone 'Asia/Tashkent')::date=t),
  'posts',(select count(*) from public.clips where nw),'vids',(select count(*) from public.clips where not nw),'groups',(select count(*) from public.chats where kind<>'p' and not deleted),
  'store',coalesce((select jsonb_object_agg(b,z) from (select bucket_id b,sum((metadata->>'size')::bigint) z from storage.objects group by 1) q),'{}'),'db',pg_database_size(current_database()),
  'reports',(select count(distinct r.clip_id) from public.reports r join public.clips c on c.id=r.clip_id where not c.checked)+(select count(*) from public.reports where clip_id is null and not done),
  'tickets',(select count(*) from public.tickets where not done),'limited',(select count(*) from public.limits where until is null or until>now()));
end$$;
create or replace function priv.person_row(p public.profiles) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',p.id,'num',abs(p.num),'name',p.name,'username',p.username,'photo',p.photo,'bio',p.bio,'owner',p.owner,'gone',p.gone,'at',p.created_at,'seen',p.last_seen,'online',p.last_seen>now()-interval '90 seconds','limit',(select jsonb_build_object('ban',l.ban,'until',l.until,'reason',l.reason) from public.limits l where l.user_id=p.id and (l.until is null or l.until>now())))$$;
create or replace function public.people(p_q text default null,p_tab text default 'all',p_off int default 0) returns setof jsonb language plpgsql stable security definer set search_path='' as $$
declare q text:=lower(btrim(coalesce(p_q,''),'@ '));e text;
begin
 perform priv.need_boss();e:=replace(replace(replace(q,'\','\\'),'%','\%'),'_','\_');
 return query select priv.person_row(p) from public.profiles p left join auth.users u on u.id=p.id where
  (q='' or lower(p.name) like '%'||e||'%' or p.num::text=q or lower(p.username) like e||'%' or lower(u.email) like '%'||e||'%')
  and case p_tab when 'new' then p.created_at>now()-interval '7 days' and not p.gone when 'on' then p.last_seen>now()-interval '90 seconds' when 'lim' then priv.limited(p.id) else true end
  order by case when p_tab='new' then p.created_at else p.last_seen end desc limit 50 offset greatest(0,coalesce(p_off,0));
end$$;
create or replace function public.person(p_user uuid) returns jsonb language plpgsql stable security definer set search_path='' as $$
declare r jsonb;
begin
 perform priv.need_boss();
 select priv.person_row(p)||jsonb_build_object('email',(select email from auth.users where id=p.id),'posts',(select count(*) from public.clips where owner=p.id and nw),'vids',(select count(*) from public.clips where owner=p.id and not nw),
  'msgs',(select count(*) from priv.authors where user_id=p.id),'reports',(select count(*) from public.reports x where x.target=p.id),'why',(select coalesce(jsonb_agg(distinct x.reason),'[]') from public.reports x where x.target=p.id),
  'size',(select coalesce(sum(size),0) from public.clips where owner=p.id)) into r from public.profiles p where p.id=p_user;return r;
end$$;
create or replace function priv.logit(a text,t uuid,i text) returns void language sql security definer set search_path='' as
$$insert into public.admin_log(act,target,name,info) values(a,t,coalesce((select coalesce(nullif(name,''),'ID '||num) from public.profiles where id=t),''),left(coalesce(i,''),300))$$;
-- p_days: 0 cheklovni oladi, null muddatsiz
create or replace function public.set_limit(p_user uuid,p_days int,p_ban boolean default false,p_reason text default '') returns void language plpgsql security definer set search_path='' as $$
declare t timestamptz:=case when p_days is null then null else now()+make_interval(days=>p_days) end;
begin
 perform priv.need_boss();if p_days<0 or p_days>3650 or not exists(select 1 from public.profiles where id=p_user and not owner) then raise exception 'denied';end if;
 if p_days=0 then delete from public.limits where user_id=p_user;insert into public.notices(user_id,kind) values(p_user,'unl');perform priv.logit('unlimit',p_user,'');return;end if;
 insert into public.limits(user_id,ban,until,reason) values(p_user,coalesce(p_ban,false),t,left(coalesce(p_reason,''),300)) on conflict(user_id) do update set ban=excluded.ban,until=excluded.until,reason=excluded.reason,created_at=now();
 insert into public.notices(user_id,kind,body,data) values(p_user,'lim',left(coalesce(p_reason,''),300),jsonb_build_object('until',t,'ban',coalesce(p_ban,false)));
 perform priv.logit(case when p_ban then 'ban' else 'limit' end,p_user,coalesce(p_days::text,'')||'|'||coalesce(p_reason,''));
end$$;
create or replace function public.notify(p_text text,p_user uuid default null) returns bigint language plpgsql security definer set search_path='' as $$
declare r bigint;
begin
 perform priv.need_boss();if length(btrim(coalesce(p_text,''))) not between 1 and 2000 then raise exception 'bad_input';end if;
 insert into public.notices(user_id,body) values(p_user,btrim(p_text)) returning id into r;perform priv.logit(case when p_user is null then 'all' else 'write' end,p_user,p_text);return r;
end$$;
create or replace function public.tickets_of(p_done boolean default false) returns setof jsonb language plpgsql stable security definer set search_path='' as $$
begin perform priv.need_boss();return query select jsonb_build_object('id',t.id,'kind',t.kind,'body',t.body,'reply',t.reply,'done',t.done,'at',t.created_at,'by',priv.person_row(p)) from public.tickets t join public.profiles p on p.id=t.user_id where t.done=p_done order by t.id desc limit 100;end$$;
create or replace function public.answer(p_id bigint,p_text text default null) returns void language plpgsql security definer set search_path='' as $$
declare t public.tickets;
begin
 perform priv.need_boss();update public.tickets set done=true,reply=nullif(btrim(coalesce(p_text,'')),'') where id=p_id returning * into t;if t.id is null then raise exception 'denied';end if;
 if t.reply is not null then insert into public.notices(user_id,kind,body,data) values(t.user_id,'ans',left(t.reply,2000),jsonb_build_object('q',left(t.body,120)));end if;perform priv.logit('answer',t.user_id,coalesce(t.reply,''));
end$$;
create or replace function public.other_reports() returns setof jsonb language plpgsql stable security definer set search_path='' as $$
begin perform priv.need_boss();return query select jsonb_build_object('id',r.id,'why',r.reason,'at',r.created_at,'msg',(select left(m.body,400) from public.messages m where m.id=r.msg_id),'chat',(select h.title from public.chats h where h.id=r.chat_id and h.kind<>'p'),'who',(select priv.person_row(p) from public.profiles p where p.id=r.target),'by',(select jsonb_build_object('name',p.name,'num',p.num) from public.profiles p where p.id=r.user_id))
 from public.reports r where r.clip_id is null and not r.done order by r.id desc limit 100;end$$;
create or replace function public.report_done(p_id bigint) returns void language plpgsql security definer set search_path='' as $$
begin perform priv.need_boss();update public.reports set done=true where id=p_id;end$$;
create or replace function public.log_of() returns setof jsonb language plpgsql stable security definer set search_path='' as $$
begin perform priv.need_boss();return query select jsonb_build_object('act',l.act,'uid',l.target,'name',l.name,'info',l.info,'at',l.created_at) from public.admin_log l order by l.id desc limit 200;end$$;

do $$declare f record;begin
 for f in select p.oid::regprocedure s from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='priv' and p.proname in('boss','apart','clip_ok','clip_row','clip_see','bye_user','stay_gone','has','friend','look_of','sees','can_post','member_note','chat_num','today','need_boss','limited','banned','guard','person_row','logit') or n.nspname='public' and p.proname in('clip_room','clip_add','clip_edit','clip_del','clips_feed','clip_like','clip_comment','clip_comments_of','clip_comment_act','clip_view','clip_stats','set_look','my_stats','author','clip_news','clip_report','clip_reports','clip_judge','delete_account','send_message','delete_messages','join_chat','add_members','set_member','edit_chat','peek_invite','put_invite','set_pins','give_chat','unlink_chat','chat_state','gone_of','my_chats','seen_now','pulse','ask','panel','people','person','set_limit','notify','tickets_of','answer','other_reports','report_done','log_of') loop
  execute format('revoke all on function %s from public,anon',f.s);execute format('grant execute on function %s to authenticated',f.s);end loop;
end$$;

-- fayllar: nomi topib bo‘lmaydigan ochiq havola, yozish va o‘chirish faqat egasiga
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types) values('clips','clips',true,52428800,array['video/mp4','video/webm','video/quicktime','video/x-matroska','video/3gpp','image/jpeg','image/png','image/webp','audio/*']) on conflict(id) do update set public=true,file_size_limit=excluded.file_size_limit,allowed_mime_types=excluded.allowed_mime_types;
create or replace function priv.clip_space() returns boolean language sql stable security definer set search_path='' as
$$select coalesce(sum((metadata->>'size')::bigint),0)<(case when priv.boss() then 950000000 else 330000000 end) and count(*)<2000 from storage.objects where bucket_id='clips' and name like (select auth.uid())::text||'/%'$$;
revoke all on function priv.clip_space() from public;grant execute on function priv.clip_space() to authenticated;
drop policy if exists antela_clips_w on storage.objects;drop policy if exists antela_clips_r on storage.objects;drop policy if exists antela_clips_u on storage.objects;drop policy if exists antela_clips_d on storage.objects;
create policy antela_clips_w on storage.objects for insert to authenticated with check(bucket_id='clips' and (storage.foldername(name))[1]=(select auth.uid())::text and priv.uid_of((storage.foldername(name))[2]) is not null and priv.clip_space());
create policy antela_clips_r on storage.objects for select to authenticated using(bucket_id='clips' and ((storage.foldername(name))[1]=(select auth.uid())::text or priv.boss()));
create policy antela_clips_u on storage.objects for update to authenticated using(bucket_id='clips' and (storage.foldername(name))[1]=(select auth.uid())::text) with check(bucket_id='clips' and (storage.foldername(name))[1]=(select auth.uid())::text);
create policy antela_clips_d on storage.objects for delete to authenticated using(bucket_id='clips' and ((storage.foldername(name))[1]=(select auth.uid())::text or priv.boss()));

-- ichki yordamchilar: foydalanuvchi to‘g‘ridan-to‘g‘ri chaqira olmaydi
revoke all on function priv.logit(text,uuid,text),priv.person_row(public.profiles),priv.limited(uuid),priv.banned(uuid),priv.guard(),priv.bye_user(),priv.stay_gone(),priv.member_note(),priv.chat_num(),priv.friend(uuid,uuid),priv.look_of(public.profiles) from public,anon,authenticated;

-- ===== Bildirishnoma (ilova yopiq turganda) va qo‘ng‘iroq =====
create table if not exists priv.devices(key text primary key, user_id uuid not null references public.profiles on delete cascade, at timestamptz not null default now());
create index if not exists devices_u on priv.devices(user_id);
create table if not exists priv.turn(id int primary key default 1 check(id=1), ice jsonb not null default '[]');
create table if not exists public.signals(id bigint generated always as identity primary key, call uuid not null, from_id uuid not null references public.profiles on delete cascade, to_id uuid not null references public.profiles on delete cascade, kind text not null check(kind in('ring','ok','sdp','ice','bye','busy')), data jsonb not null default '{}', created_at timestamptz not null default now());
create index if not exists signals_t on public.signals(to_id,id);create index if not exists signals_c on public.signals(call,id);
alter table priv.devices enable row level security;alter table priv.turn enable row level security;revoke all on priv.devices,priv.turn from public,anon,authenticated;
alter table public.signals enable row level security;revoke all on public.signals from public,anon,authenticated;grant select on public.signals to authenticated;
drop policy if exists antela_sig on public.signals;create policy antela_sig on public.signals for select to authenticated using(to_id=(select auth.uid()));
do $$begin if exists(select 1 from pg_publication where pubname='supabase_realtime') and not exists(select 1 from pg_publication_tables where pubname='supabase_realtime' and tablename='signals') then alter publication supabase_realtime add table public.signals;end if;end$$;
-- ===== Google (Firebase) orqali uyg‘otish =====
-- Google’ga faqat bo‘sh “uyg‘on” signali ketadi, xabar matni ketmaydi. Kalit Supabase Vault ichida shifrlangan turadi.
do $$begin create extension if not exists pg_net;exception when others then null;end$$;
do $$begin create extension if not exists pg_cron;exception when others then null;end$$;
do $$begin create extension if not exists supabase_vault cascade;exception when others then null;end$$;
alter table priv.devices add column if not exists fcm text,add column if not exists fok boolean not null default false,add column if not exists ft timestamptz;
create table if not exists priv.fcm(id int primary key default 1 check(id=1),project text,email text,tok text,until timestamptz,req bigint,req_at timestamptz,try_at timestamptz not null default now(),err text,base text not null default 'https://fcm.googleapis.com',turl text not null default 'https://oauth2.googleapis.com/token');
insert into priv.fcm(id) values(1) on conflict do nothing;
create table if not exists priv.fcm_q(id bigint generated always as identity primary key,key text not null,k text not null,at timestamptz not null default now());
create table if not exists priv.fcm_sent(req bigint primary key,key text not null,at timestamptz not null default now());
alter table priv.fcm enable row level security;alter table priv.fcm_q enable row level security;alter table priv.fcm_sent enable row level security;
revoke all on priv.fcm,priv.fcm_q,priv.fcm_sent from public,anon,authenticated;
create or replace function priv.b64u(b bytea) returns text language sql immutable set search_path='' as $$select rtrim(translate(encode(b,'base64'),E'+/\n','-_'),'=')$$;
create or replace function priv.b2n(b bytea) returns numeric language plpgsql immutable set search_path='' as $$
declare h text:=encode(b,'hex');r numeric:=0;i int;
begin
 h:=repeat('0',(8-length(h)%8)%8)||h;
 for i in 0..length(h)/8-1 loop r:=r*4294967296+('x'||substr(h,i*8+1,8))::bit(32)::bigint;end loop;return r;
end$$;
create or replace function priv.n2b(n numeric,len int) returns bytea language plpgsql immutable set search_path='' as $$
declare h text:='';x numeric:=n;
begin
 while x>0 loop h:=lpad(to_hex((x%4294967296)::bigint),8,'0')||h;x:=div(x,4294967296);end loop;
 return decode(right(lpad(h,greatest(len*2,length(h)),'0'),len*2),'hex');
end$$;
create or replace function priv.powm(b numeric,e bytea,m numeric) returns numeric language plpgsql immutable set search_path='' as $$
declare t numeric[]:=array[1::numeric];r numeric:=1;h text:=encode(e,'hex');i int;j int;
begin
 for i in 1..15 loop t:=t||((t[i]*(b%m))%m);end loop;
 for i in 1..length(h) loop
  if r<>1 then for j in 1..4 loop r:=(r*r)%m;end loop;end if;
  j:=strpos('0123456789abcdef',substr(h,i,1));if j>1 then r:=(r*t[j])%m;end if;
 end loop;return r;
end$$;
-- PKCS#8 kalitdan RSA sonlari: [versiya,n,e,d,p,q,dp,dq,qinv]
create or replace function priv.rsa_parts(pem text) returns bytea[] language plpgsql immutable set search_path='' as $$
declare b bytea:=decode(regexp_replace(regexp_replace(pem,'-----[^-]+-----','','g'),'\s','','g'),'base64');p int:=0;l int;c int;s int;i int;r bytea[]:='{}';
begin
 for s in 1..14 loop
  l:=get_byte(b,p+1);p:=p+2;
  if l>127 then c:=l-128;l:=0;for i in 1..c loop l:=l*256+get_byte(b,p);p:=p+1;end loop;end if;
  -- 1: umumiy, 4: o‘ram, 5: kalit (ichiga kiriladi); 2, 3: o‘tkazib yuboriladi
  if s in(2,3) then p:=p+l;elsif s>5 then r:=r||substr(b,p+1,l);p:=p+l;end if;
 end loop;return r;
end$$;
create or replace function priv.rs256(msg text,pem text) returns bytea language plpgsql immutable set search_path='' as $$
declare k bytea[]:=priv.rsa_parts(pem);n numeric:=priv.b2n(k[2]);p numeric:=priv.b2n(k[5]);q numeric:=priv.b2n(k[6]);len int:=length(k[2])-case when get_byte(k[2],0)=0 then 1 else 0 end;c numeric;a numeric;z numeric;h bytea;
begin
 h:=decode('3031300d060960864801650304020105000420','hex')||sha256(convert_to(msg,'UTF8'));
 c:=priv.b2n(decode('0001'||repeat('ff',len-3-length(h))||'00','hex')||h);
 a:=priv.powm(c,k[7],p);z:=priv.powm(c,k[8],q);
 return priv.n2b(z+((((a-z)%p+p)*priv.b2n(k[9]))%p)*q,len);
end$$;
create or replace function priv.fcm_key() returns jsonb language plpgsql stable security definer set search_path='' as $$
declare r text;
begin
 if to_regnamespace('vault') is null then return null;end if;
 execute 'select decrypted_secret from vault.decrypted_secrets where name=''antela_fcm'' limit 1' into r;return r::jsonb;
exception when others then return null;
end$$;
create or replace function priv.fcm_send(p_key text,p_k text) returns void language plpgsql security definer set search_path='' as $$
declare f priv.fcm;d text;r bigint;
begin
 select * into f from priv.fcm where id=1;select fcm into d from priv.devices where key=p_key;if d is null or f.tok is null then return;end if;
 r:=net.http_post(url:=f.base||'/v1/projects/'||f.project||'/messages:send',body:=jsonb_build_object('message',jsonb_build_object('token',d,'data',jsonb_build_object('k',p_k),'android',jsonb_build_object('priority','HIGH','ttl',case when p_k in('r','b','t') then '45s' else '86400s' end))),headers:=jsonb_build_object('Content-Type','application/json','Authorization','Bearer '||f.tok),timeout_milliseconds:=10000);
 insert into priv.fcm_sent(req,key) values(r,p_key) on conflict do nothing;
end$$;
-- har daqiqada: ruxsatnomani yangilab turadi, kutib qolganlarni yuboradi, o‘chib ketgan telefonlarni tozalaydi
create or replace function priv.fcm_tick() returns void language plpgsql security definer set search_path='' as $$
declare f priv.fcm;s jsonb;x record;t bigint:=extract(epoch from now())::bigint;j text;
begin
 select * into f from priv.fcm where id=1 for update skip locked;if f.id is null or f.project is null then return;end if;
 if f.req is not null then
  select status_code c,content b,error_msg e into x from net._http_response where id=f.req;
  if found then
   if x.c=200 then f.tok:=x.b::jsonb->>'access_token';f.until:=now()+make_interval(secs=>coalesce((x.b::jsonb->>'expires_in')::int,3600)-60);f.err:=null;
   else f.err:=left(coalesce(x.c::text||' ','')||coalesce(x.b,x.e,''),300);f.try_at:=now()+interval '2 minutes';end if;
   f.req:=null;
  elsif f.req_at<now()-interval '1 minute' then f.req:=null;end if;
 end if;
 for x in select q.req,q.key,r.status_code c,r.content b from priv.fcm_sent q join net._http_response r on r.id=q.req loop
  if x.c in(403,404) and x.b~'UNREGISTERED|SENDER_ID_MISMATCH|NOT_FOUND' then update priv.devices set fcm=null,fok=false where key=x.key;
  elsif x.c=401 then f.until:=null;elsif x.c is distinct from 200 then f.err:=left(coalesce(x.c::text||' ','')||coalesce(x.b,''),300);end if;
  delete from priv.fcm_sent where req=x.req;
 end loop;
 delete from priv.fcm_sent where at<now()-interval '15 minutes';
 if f.req is null and f.try_at<=now() and (f.until is null or f.until<now()+interval '10 minutes') then
  s:=priv.fcm_key();
  if s is not null then
   j:=priv.b64u(convert_to('{"alg":"RS256","typ":"JWT"}','UTF8'))||'.'||priv.b64u(convert_to(jsonb_build_object('iss',s->>'client_email','scope','https://www.googleapis.com/auth/firebase.messaging','aud','https://oauth2.googleapis.com/token','iat',t-30,'exp',t+3500)::text,'UTF8'));
   j:=j||'.'||priv.b64u(priv.rs256(j,s->>'private_key'));
   f.req:=net.http_post(url:=f.turl,body:=jsonb_build_object('grant_type','urn:ietf:params:oauth:grant-type:jwt-bearer','assertion',j),headers:='{"Content-Type":"application/json"}'::jsonb,timeout_milliseconds:=10000);f.req_at:=now();
  end if;
 end if;
 update priv.fcm set tok=f.tok,until=f.until,req=f.req,req_at=f.req_at,try_at=f.try_at,err=f.err where id=1;
 delete from priv.fcm_q where at<now()-interval '1 day';
 if f.until>now() then for x in with d as(delete from priv.fcm_q where id in(select id from priv.fcm_q order by id limit 500) returning key,k) select distinct key,k from d loop perform priv.fcm_send(x.key,x.k);end loop;end if;
 if extract(minute from now())=7 then begin delete from cron.job_run_details where end_time<now()-interval '6 hours';exception when others then null;end;end if;
end$$;
drop function if exists priv.ping(uuid);
-- telefonga “yangilik bor” degan bo‘sh turtki: ichida xabar matni yo‘q. m: xabar, r: jiringlash, b: qo‘ng‘iroq tugadi
create or replace function priv.ping(u uuid,p_k text default 'm') returns void language plpgsql security definer set search_path='' as $$
declare d record;g boolean;c boolean;
begin
 select until>now(),project is not null into g,c from priv.fcm where id=1;
 for d in select key,fcm,fok from priv.devices where user_id=u and (fok or at>now()-interval '30 days') loop
  if d.fcm is not null and c then
   begin if g then perform priv.fcm_send(d.key,p_k);elsif p_k='m' then insert into priv.fcm_q(key,k) values(d.key,p_k);end if;exception when others then null;end;
  end if;
  if d.fcm is null or not d.fok or g is not true then begin perform realtime.send('{}'::jsonb,'n','p:'||md5(d.key||':antela'),false);exception when others then null;end;end if;
 end loop;
end$$;
-- telefon o‘z Google manzilini aytadi; p_ok: sinov signali yetib keldi, endi doimiy aloqa kerak emas
create or replace function public.push_fcm(p_key text,p_token text,p_ok boolean default false) returns jsonb language plpgsql security definer set search_path='' as $$
declare d priv.devices;g boolean;t text:=nullif(p_token,'');
begin
 select * into d from priv.devices where key=p_key for update;if d.key is null then return null;end if;
 if t is not null and (length(t)>1000 or t!~'^[A-Za-z0-9_:.-]{20,}$') then raise exception 'denied';end if;
 begin perform priv.fcm_tick();exception when others then null;end;
 select until>now() into g from priv.fcm where id=1;g:=coalesce(g,false);
 update priv.devices set fcm=t,fok=coalesce(p_ok,false) and t is not null and g,at=now() where key=p_key;
 if g and t is not null and not coalesce(p_ok,false) and (d.ft is null or d.ft<now()-interval '15 seconds') then update priv.devices set ft=now() where key=p_key;perform priv.fcm_send(p_key,'t');end if;
 return jsonb_build_object('on',g);
end$$;
create or replace function public.fcm_state() returns jsonb language plpgsql security definer set search_path='' as $$
begin
 perform priv.need_boss();begin perform priv.fcm_tick();exception when others then update priv.fcm set err=left(sqlerrm,300) where id=1;end;
 return(select jsonb_build_object('set',project is not null,'on',coalesce(until>now(),false),'err',err,'project',project,'phones',(select count(distinct fcm) from priv.devices where fok),'all',(select count(*) from priv.devices where at>now()-interval '30 days'),'cron',to_regnamespace('cron') is not null and to_regnamespace('net') is not null) from priv.fcm where id=1);
end$$;
create or replace function public.set_fcm(p_json text) returns jsonb language plpgsql security definer set search_path='' as $$
declare j jsonb;i uuid;
begin
 perform priv.need_boss();
 begin j:=p_json::jsonb;exception when others then raise exception 'bad_key';end;
 if j->>'type' is distinct from 'service_account' or coalesce(j->>'project_id','')!~'^[a-z0-9-]{4,40}$' or coalesce(j->>'client_email','')='' or coalesce(j->>'private_key','')!~'BEGIN PRIVATE KEY' then raise exception 'bad_key';end if;
 begin perform priv.rs256('sinov',j->>'private_key');exception when others then raise exception 'bad_key';end;
 execute 'select id from vault.secrets where name=''antela_fcm''' into i;
 if i is null then execute 'select vault.create_secret($1,''antela_fcm'',''Firebase'')' using j::text;else execute 'select vault.update_secret($1,$2)' using i,j::text;end if;
 update priv.fcm set project=j->>'project_id',email=j->>'client_email',tok=null,until=null,req=null,err=null,try_at=now() where id=1;
 return public.fcm_state();
end$$;
do $$begin perform cron.schedule('antela-fcm','* * * * *','select priv.fcm_tick()');exception when others then null;end$$;
revoke all on function priv.b64u(bytea),priv.b2n(bytea),priv.n2b(numeric,int),priv.powm(numeric,bytea,numeric),priv.rsa_parts(text),priv.rs256(text,text),priv.fcm_key(),priv.fcm_send(text,text),priv.fcm_tick() from public,anon,authenticated;
revoke all on function public.push_fcm(text,text,boolean),public.fcm_state(),public.set_fcm(text) from public,anon;
grant execute on function public.push_fcm(text,text,boolean) to anon,authenticated;grant execute on function public.fcm_state(),public.set_fcm(text) to authenticated;
create or replace function priv.msg_ping() returns trigger language plpgsql security definer set search_path='' as $$
declare u uuid;
begin
 if new.data?'sv' or new.deleted then return null;end if;
 for u in select mb.user_id from public.members mb where mb.chat_id=new.chat_id and mb.role in('owner','admin','member') and mb.user_id is distinct from auth.uid() and exists(select 1 from priv.devices d where d.user_id=mb.user_id) limit 1000 loop perform priv.ping(u);end loop;
 return null;
end$$;
drop trigger if exists antela_ping on public.messages;create trigger antela_ping after insert on public.messages for each row execute function priv.msg_ping();
create or replace function public.push_on() returns text language plpgsql security definer set search_path='' as $$
declare k text;
begin
 if auth.uid() is null then raise exception 'denied';end if;
 delete from priv.devices where at<now()-interval '60 days' and not fok or key in(select key from priv.devices where user_id=auth.uid() order by at desc offset 4);
 k:=replace(gen_random_uuid()::text||gen_random_uuid()::text,'-','');insert into priv.devices(key,user_id) values(k,auth.uid());return k;
end$$;
create or replace function public.push_off(p_key text) returns void language sql security definer set search_path='' as $$delete from priv.devices where key=p_key$$;
create or replace function priv.ring_of(u uuid) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',s.id,'call',s.call,'from',s.from_id,'name',coalesce(nullif(p.name,''),'ID '||p.num),'v',coalesce(s.data->>'v','0')='1','at',s.created_at,'sid',(select h.id from public.chats h join public.members a on a.chat_id=h.id and a.user_id=s.from_id join public.members b on b.chat_id=h.id and b.user_id=s.to_id where h.kind='p' limit 1))
 from public.signals s join public.profiles p on p.id=s.from_id where s.to_id=u and s.kind='ring' and s.created_at>now()-interval '45 seconds' and not exists(select 1 from public.signals z where z.call=s.call and z.kind in('ok','bye','busy')) order by s.id desc limit 1$$;
-- kalit faqat shu telefonda: yangi xabarlar va jiringlayotgan qo‘ng‘iroqni beradi
create or replace function public.push_take(p_key text,p_after bigint default -1) returns jsonb language plpgsql security definer set search_path='' as $$
declare u uuid;r jsonb;m bigint;
begin
 update priv.devices set at=now() where key=p_key returning user_id into u;if u is null then return null;end if;
 select coalesce(max(id),0) into m from public.messages;
 if p_after>=0 then select jsonb_agg(x order by i) into r from (select g.id i,jsonb_build_object('id',g.id,'sid',h.id,'k',h.kind,'t',case when h.kind='p' then coalesce(nullif(p.name,''),'ID '||p.num) else h.title end,'n',case when h.kind='g' then p.name end,'b',left(g.body,240),'d',(select key from jsonb_object_keys(g.data) key where key in('img','al','fl','rv','vo','st','si','as','poll','geo','ct','cl','v1','pk','ca') limit 1),'av',case when h.kind in('p','g') then p.photo end,'hv',case when h.kind<>'p' then h.photo end,'im',case when g.data?'v1' or coalesce(g.data->>'sp','')='1' then null when left(g.data->>'img',3)='~s:' then substr(g.data->>'img',4) when jsonb_typeof(g.data->'al')='array' and left(g.data->'al'->>0,3)='~s:' then substr(g.data->'al'->>0,4) end,'vs',case when jsonb_typeof(g.data->'vo'->'s')='number' then (g.data->'vo'->>'s')::numeric::int end,'at',(extract(epoch from g.created_at)*1000)::bigint) x
  from public.members mb join public.chats h on h.id=mb.chat_id and not h.deleted join public.messages g on g.chat_id=h.id left join public.profiles p on p.id=g.sender
  where mb.user_id=u and mb.role in('owner','admin','member') and g.id>greatest(p_after,mb.last_read) and g.created_at>greatest(now()-interval '2 days',mb.joined_at-interval '1 minute') and not g.deleted and not g.data?'sv' and not exists(select 1 from priv.authors a where a.msg_id=g.id and a.user_id=u) and not exists(select 1 from public.blocks b where b.owner=u and b.user_id=g.sender) order by g.id desc limit 15) q;end if;
 return jsonb_build_object('last',m,'items',coalesce(r,'[]'),'ring',priv.ring_of(u),'note',(select coalesce(max(n.id),0) from public.notices n join public.profiles p on p.id=u where (n.user_id is null or n.user_id=u) and n.created_at>=p.created_at));
end$$;
-- bildirishnomadan, ilova ochilmasdan: javob yozish va “O‘qildi”. Hamma tekshiruv odatdagi yuborishning o‘zi
create or replace function priv.as_key(p_key text) returns uuid language plpgsql security definer set search_path='' as $$
declare u uuid;
begin
 if length(coalesce(p_key,''))<>64 then return null;end if;
 update priv.devices set at=now() where key=p_key returning user_id into u;
 if u is not null then perform set_config('request.jwt.claim.sub',u::text,true);perform set_config('request.jwt.claims',jsonb_build_object('sub',u,'role','authenticated')::text,true);end if;
 return u;
end$$;
create or replace function public.push_send(p_key text,p_sid uuid,p_client uuid,p_body text) returns jsonb language plpgsql security definer set search_path='' as $$
declare u uuid;r public.messages;
begin
 u:=priv.as_key(p_key);if u is null then return null;end if;
 r:=public.send_message(p_sid,p_client,left(p_body,4000),'{}'::jsonb,null);
 return jsonb_build_object('id',r.id);
end$$;
create or replace function public.push_read(p_key text,p_sid uuid) returns jsonb language plpgsql security definer set search_path='' as $$
declare u uuid;m bigint;
begin
 u:=priv.as_key(p_key);if u is null then return null;end if;
 select max(id) into m from public.messages where chat_id=p_sid;
 if m is not null then perform public.mark_read(p_sid,m);end if;
 return jsonb_build_object('ok',true);
end$$;
-- bildirishnomadagi rasm: telefon kaliti bilan faqat o‘z chatidagi faylni o‘qiydi
create or replace function priv.key_sees(p_chat uuid) returns boolean language plpgsql stable security definer set search_path='' as $$
declare k text;
begin
 begin k:=current_setting('request.headers',true)::json->>'x-antela-key';exception when others then return false;end;
 if length(coalesce(k,''))<>64 or p_chat is null then return false;end if;
 return exists(select 1 from priv.devices d join public.members m on m.user_id=d.user_id and m.chat_id=p_chat and m.role in('owner','admin','member') where d.key=k);
end$$;
revoke all on function priv.as_key(text),priv.key_sees(uuid) from public,anon,authenticated;grant execute on function priv.key_sees(uuid) to anon;grant usage on schema priv to anon;grant execute on function priv.uid_of(text) to anon;
revoke all on function public.push_send(text,uuid,uuid,text),public.push_read(text,uuid) from public;grant execute on function public.push_send(text,uuid,uuid,text),public.push_read(text,uuid) to anon,authenticated;
drop policy if exists antela_media_k on storage.objects;create policy antela_media_k on storage.objects for select to anon using(bucket_id='media' and priv.key_sees(priv.uid_of((storage.foldername(name))[1])));
-- shu telefondagi ochiq turmagan akkaunt va yopiq ilova uchun: ANTELA’dan kelgan xabarlar (faqat akkaunt ochilgandan keyin yuborilganlari)
create or replace function public.push_notes(p_key text,p_after bigint default -1) returns jsonb language plpgsql stable security definer set search_path='' as $$
declare u uuid;
begin
 select user_id into u from priv.devices where key=p_key;if u is null then return null;end if;
 return jsonb_build_object('last',coalesce((select max(id) from public.notices),0),'notices',case when p_after<0 then '[]'::jsonb else coalesce((select jsonb_agg(x) from (select jsonb_build_object('id',n.id,'kind',n.kind,'body',n.body,'data',n.data,'at',n.created_at) x from public.notices n join public.profiles p on p.id=u where n.id>p_after and (n.user_id is null or n.user_id=u) and n.created_at>=p.created_at order by n.id limit 30) q),'[]'::jsonb) end);
end$$;
create or replace function priv.note_ping() returns trigger language plpgsql security definer set search_path='' as $$
declare u uuid;
begin
 for u in select distinct d.user_id from priv.devices d where (new.user_id is null or d.user_id=new.user_id) and (d.fok or d.at>now()-interval '30 days') limit 3000 loop perform priv.ping(u);end loop;return null;
end$$;
drop trigger if exists antela_note_ping on public.notices;create trigger antela_note_ping after insert on public.notices for each row execute function priv.note_ping();
create or replace function public.call_send(p_call uuid,p_to uuid,p_kind text,p_data jsonb default '{}') returns bigint language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();r bigint;
begin
 if me is null or p_to is null or p_to=me or p_call is null or p_kind not in('ring','ok','sdp','ice','bye','busy') then raise exception 'denied';end if;
 if length(coalesce(p_data,'{}')::text)>24000 then raise exception 'too_long';end if;
 if not exists(select 1 from public.chats h join public.members a on a.chat_id=h.id and a.user_id=me join public.members b on b.chat_id=h.id and b.user_id=p_to where h.kind='p' and not h.deleted) or exists(select 1 from public.blocks where owner=p_to and user_id=me or owner=me and user_id=p_to) or exists(select 1 from public.profiles where id in(me,p_to) and gone) or priv.limited(me) then raise exception 'denied';end if;
 if exists(select 1 from public.signals where call=p_call and not (from_id in(me,p_to) and to_id in(me,p_to))) then raise exception 'denied';end if;
 if p_kind='ring' then
  if (select count(*) from public.signals where from_id=me and kind='ring' and created_at>now()-interval '1 minute')>=6 then raise exception 'too_fast';end if;
  if exists(select 1 from public.signals where call=p_call) then raise exception 'denied';end if;
 elsif not exists(select 1 from public.signals where call=p_call) then raise exception 'denied';
 elsif (select count(*) from public.signals where call=p_call and from_id=me)>400 then raise exception 'too_fast';end if;
 delete from public.signals where created_at<now()-interval '6 hours';
 insert into public.signals(call,from_id,to_id,kind,data) values(p_call,me,p_to,p_kind,coalesce(p_data,'{}')) returning id into r;
 if p_kind in('ring','bye') then perform priv.ping(p_to,case p_kind when 'ring' then 'r' else 'b' end);elsif p_kind in('ok','busy') then perform priv.ping(me);end if;
 return r;
end$$;
create or replace function public.push_deny(p_key text,p_call uuid) returns void language plpgsql security definer set search_path='' as $$
declare u uuid;o uuid;
begin
 select user_id into u from priv.devices where key=p_key;if u is null then return;end if;
 select from_id into o from public.signals where call=p_call and to_id=u and kind='ring' and created_at>now()-interval '2 minutes';
 if o is null or exists(select 1 from public.signals where call=p_call and kind in('ok','bye','busy')) then return;end if;
 insert into public.signals(call,from_id,to_id,kind,data) values(p_call,u,o,'busy','{"r":"no"}');perform priv.ping(u);
end$$;
create or replace function public.call_now() returns jsonb language sql stable security definer set search_path='' as $$select priv.ring_of(auth.uid())$$;
create or replace function public.call_get(p_call uuid,p_after bigint default 0) returns setof jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',id,'call',call,'from_id',from_id,'to_id',to_id,'kind',kind,'data',data) from public.signals where call=p_call and to_id=auth.uid() and id>p_after order by id limit 300$$;
create or replace function public.call_ice() returns jsonb language sql stable security definer set search_path='' as $$select coalesce((select ice from priv.turn where id=1),'[]') where auth.uid() is not null$$;
create or replace function public.set_turn(p_ice jsonb) returns void language plpgsql security definer set search_path='' as $$begin perform priv.need_boss();insert into priv.turn(id,ice) values(1,coalesce(p_ice,'[]')) on conflict(id) do update set ice=excluded.ice;end$$;
revoke all on function priv.ping(uuid,text),priv.msg_ping(),priv.note_ping(),priv.ring_of(uuid) from public,anon,authenticated;
revoke all on function public.push_on(),public.push_off(text),public.push_deny(text,uuid),public.push_take(text,bigint),public.push_notes(text,bigint),public.call_send(uuid,uuid,text,jsonb),public.call_now(),public.call_get(uuid,bigint),public.call_ice(),public.set_turn(jsonb) from public,anon;
grant execute on function public.push_on(),public.push_off(text),public.push_deny(text,uuid),public.push_take(text,bigint),public.push_notes(text,bigint),public.call_send(uuid,uuid,text,jsonb),public.call_now(),public.call_get(uuid,bigint),public.call_ice(),public.set_turn(jsonb) to authenticated;
grant execute on function public.push_off(text),public.push_deny(text,uuid),public.push_take(text,bigint),public.push_notes(text,bigint) to anon;

-- ikkalamiz ham a’zo bo‘lgan guruhlar (faqat men ham ichida bo‘lganlari qaytadi)
create or replace function public.common_groups(p_user uuid) returns jsonb language sql stable security definer set search_path='' as
$$select coalesce(jsonb_agg(h.id order by h.last_at desc),'[]'::jsonb) from public.members a join public.members b on b.chat_id=a.chat_id and b.user_id=p_user and b.role in('owner','admin','member') join public.chats h on h.id=a.chat_id and h.kind='g' and not h.deleted where a.user_id=auth.uid() and a.role in('owner','admin','member') and p_user<>auth.uid()$$;
revoke all on function public.common_groups(uuid) from public,anon;grant execute on function public.common_groups(uuid) to authenticated;

-- ===== Hikoyalar: 24 soat turadi =====
create table if not exists public.stories(id uuid primary key, owner uuid not null references public.profiles on delete cascade, data jsonb not null default '{}', files text[] not null default '{}', vis text not null default 'all' check(vis in('all','con','sel')), sel uuid[] not null default '{}', created_at timestamptz not null default now());
create table if not exists public.story_views(story_id uuid references public.stories on delete cascade, user_id uuid references public.profiles on delete cascade, emoji text, at timestamptz not null default now(), primary key(story_id,user_id));
create index if not exists stories_o on public.stories(owner,created_at desc);
alter table public.stories enable row level security;alter table public.story_views enable row level security;revoke all on public.stories,public.story_views from public,anon,authenticated;
-- kim ko‘radi: egasi bilan yozishgan yoki uning kontaktidagi odam; “kontaktlar” va “tanlanganlar” torroq
create or replace function priv.story_see(x public.stories) returns boolean language sql stable security definer set search_path='' as
$$select x.owner=(select auth.uid()) or x.created_at>now()-interval '24 hours' and not priv.apart(x.owner) and not exists(select 1 from public.profiles p where p.id=x.owner and p.gone) and not exists(select 1 from public.limits l where l.user_id=x.owner and l.ban and (l.until is null or l.until>now()))
 and case x.vis when 'sel' then (select auth.uid())=any(x.sel) when 'con' then exists(select 1 from public.contacts k where k.owner=x.owner and k.user_id=(select auth.uid())) else priv.friend(x.owner,(select auth.uid())) end$$;
create or replace function priv.story_file(p text) returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.stories x where x.owner=priv.uid_of(split_part(p,'/',1)) and p=any(x.files) and priv.story_see(x))$$;
create or replace function public.story_add(p_id uuid,p_data jsonb,p_files text[] default '{}',p_vis text default 'all',p_sel uuid[] default '{}') returns timestamptz language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();f text;t timestamptz;
begin
 if me is null or p_id is null or priv.limited(me) then raise exception 'denied';end if;
 select created_at into t from public.stories where id=p_id and owner=me;if t is not null then return t;end if;
 if pg_column_size(coalesce(p_data,'{}'))>40000 or coalesce(array_length(p_files,1),0)>12 or coalesce(array_length(p_sel,1),0)>500 then raise exception 'too_long';end if;
 if (select count(*) from public.stories where owner=me and created_at>now()-interval '24 hours')>=60 then raise exception 'too_many';end if;
 foreach f in array coalesce(p_files,'{}') loop if split_part(f,'/',1)<>me::text or not exists(select 1 from storage.objects where bucket_id='stories' and name=f) then raise exception 'no_file';end if;end loop;
 delete from public.stories where created_at<now()-interval '25 hours';
 insert into public.stories(id,owner,data,files,vis,sel) values(p_id,me,coalesce(p_data,'{}'),coalesce(p_files,'{}'),coalesce(p_vis,'all'),coalesce(p_sel,'{}')) returning created_at into t;return t;
end$$;
create or replace function public.story_del(p_id uuid) returns text[] language sql security definer set search_path='' as $$delete from public.stories where id=p_id and owner=auth.uid() returning files$$;
create or replace function public.stories_feed() returns jsonb language sql stable security definer set search_path='' as
$$select coalesce(jsonb_agg(jsonb_build_object('id',x.id,'uid',x.owner,'num',p.num,'name',p.name,'photo',p.photo,'owner',p.owner,'data',x.data,'at',x.created_at,'seen',v.user_id is not null,'rx',v.emoji,
 'n',case when x.owner=auth.uid() then (select count(*) from public.story_views z where z.story_id=x.id) end) order by x.created_at),'[]') from (select * from public.stories where created_at>now()-interval '24 hours' order by created_at desc limit 2000) x join public.profiles p on p.id=x.owner left join public.story_views v on v.story_id=x.id and v.user_id=auth.uid() where auth.uid() is not null and priv.story_see(x)$$;
-- ko‘rdi va reaksiya: null = faqat ko‘rdi, '' = reaksiyani oldi
create or replace function public.story_seen(p_id uuid,p_emoji text default null) returns void language plpgsql security definer set search_path='' as $$
declare x public.stories;
begin
 select * into x from public.stories where id=p_id;if x.id is null or x.owner=auth.uid() then return;end if;if not priv.story_see(x) or length(p_emoji)>32 then raise exception 'denied';end if;
 insert into public.story_views(story_id,user_id,emoji) values(p_id,auth.uid(),nullif(p_emoji,'')) on conflict(story_id,user_id) do update set emoji=case when p_emoji is null then public.story_views.emoji else nullif(p_emoji,'') end;
end$$;
create or replace function public.story_who(p_id uuid) returns jsonb language sql stable security definer set search_path='' as
$$select coalesce(jsonb_agg(jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'photo',p.photo,'rx',v.emoji,'at',v.at) order by (v.emoji is not null) desc,v.at desc),'[]') from (select * from public.story_views where story_id=p_id order by at desc limit 1000) v join public.profiles p on p.id=v.user_id where exists(select 1 from public.stories s where s.id=p_id and s.owner=auth.uid())$$;
insert into storage.buckets(id,name,public,file_size_limit) values('stories','stories',false,26214400) on conflict(id) do update set public=false,file_size_limit=26214400;
drop policy if exists antela_sto_w on storage.objects;drop policy if exists antela_sto_r on storage.objects;drop policy if exists antela_sto_d on storage.objects;
create policy antela_sto_w on storage.objects for insert to authenticated with check(bucket_id='stories' and (storage.foldername(name))[1]=(select auth.uid())::text);
create policy antela_sto_r on storage.objects for select to authenticated using(bucket_id='stories' and ((storage.foldername(name))[1]=(select auth.uid())::text or created_at<now()-interval '26 hours' or priv.story_file(name)));
-- vaqti o‘tgan fayllarni istalgan telefon tozalaydi, joy band bo‘lib qolmaydi
create policy antela_sto_d on storage.objects for delete to authenticated using(bucket_id='stories' and ((storage.foldername(name))[1]=(select auth.uid())::text or created_at<now()-interval '26 hours'));
create or replace function public.stories_old() returns setof text language sql stable security definer set search_path='' as $$select name from storage.objects where bucket_id='stories' and created_at<now()-interval '26 hours' and auth.uid() is not null limit 100$$;

-- ===== So‘rovnoma: ovozlar hammada bir xil =====
create table if not exists public.poll_votes(msg_id bigint references public.messages on delete cascade, user_id uuid references public.profiles on delete cascade, opt int[] not null, at timestamptz not null default now(), primary key(msg_id,user_id));
alter table public.poll_votes enable row level security;revoke all on public.poll_votes from public,anon,authenticated;
create or replace function public.poll_vote(p_msg bigint,p_opt int[]) returns jsonb language plpgsql security definer set search_path='' as $$
declare m public.messages;p jsonb;n int;c jsonb;
begin
 select * into m from public.messages where id=p_msg and not deleted for update;p:=m.data->'poll';
 if m.id is null or p is null or not priv.inside(m.chat_id) then raise exception 'denied';end if;
 n:=jsonb_array_length(p->'o');if coalesce(array_length(p_opt,1),0)>n or exists(select 1 from unnest(p_opt) o where o<0 or o>=n) or coalesce(array_length(p_opt,1),0)>1 and not coalesce((p->>'multi') in('1','true'),false) then raise exception 'bad_input';end if;
 if (p->>'end') is not null and (p->>'end')::numeric>0 and (p->>'end')::numeric<extract(epoch from now())*1000 then raise exception 'ended';end if;
 if p->>'quiz' is not null and exists(select 1 from public.poll_votes where msg_id=p_msg and user_id=auth.uid()) then raise exception 'denied';end if;
 if coalesce(array_length(p_opt,1),0)=0 then delete from public.poll_votes where msg_id=p_msg and user_id=auth.uid();else insert into public.poll_votes values(p_msg,auth.uid(),p_opt) on conflict(msg_id,user_id) do update set opt=excluded.opt,at=now();end if;
 select jsonb_build_object('n',(select count(*) from public.poll_votes where msg_id=p_msg),'c',(select jsonb_agg((select count(*) from public.poll_votes v where v.msg_id=p_msg and i=any(v.opt)) order by i) from generate_series(0,n-1) i)) into c;
 update public.messages set data=data||jsonb_build_object('pv',c) where id=p_msg;return c;
end$$;
create or replace function public.polls_mine(p_ids bigint[]) returns jsonb language sql stable security definer set search_path='' as $$select coalesce(jsonb_object_agg(msg_id,opt),'{}') from public.poll_votes where user_id=auth.uid() and msg_id=any(p_ids[1:500])$$;
-- ochiq ovozda kim nimani tanlagani; faqat ovoz bergan yoki tugagan bo‘lsa
create or replace function public.poll_who(p_msg bigint) returns jsonb language sql stable security definer set search_path='' as
$$select coalesce(jsonb_agg(jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'photo',p.photo,'opt',v.opt)),'[]') from (select * from public.poll_votes where msg_id=p_msg order by at desc limit 500) v join public.profiles p on p.id=v.user_id join public.messages m on m.id=v.msg_id where priv.inside(m.chat_id) and m.data->'poll'->>'an'='false' and exists(select 1 from public.poll_votes z where z.msg_id=p_msg and z.user_id=auth.uid())$$;

-- ===== “Yozmoqda…” =====
create table if not exists public.typing(chat_id uuid references public.chats on delete cascade, user_id uuid references public.profiles on delete cascade, kind text not null default 't', at timestamptz not null default now(), primary key(chat_id,user_id));
alter table public.typing enable row level security;revoke all on public.typing from public,anon,authenticated;grant select on public.typing to authenticated;
drop policy if exists antela_typ on public.typing;create policy antela_typ on public.typing for select to authenticated using(user_id<>(select auth.uid()) and priv.inside(chat_id));
create or replace function public.typing_now(p_chat uuid,p_kind text default 't') returns void language plpgsql security definer set search_path='' as $$
begin if p_kind not in('t','v','r','p','x') or not priv.can_post(p_chat) or (select kind from public.chats where id=p_chat)='k' then return;end if;
 insert into public.typing values(p_chat,auth.uid(),p_kind,now()) on conflict(chat_id,user_id) do update set kind=excluded.kind,at=now();end$$;
do $$declare t text;begin if exists(select 1 from pg_publication where pubname='supabase_realtime') then foreach t in array array['typing'] loop if not exists(select 1 from pg_publication_tables where pubname='supabase_realtime' and schemaname='public' and tablename=t) then execute format('alter publication supabase_realtime add table public.%I',t);end if;end loop;end if;end$$;

-- ===== Yangi telefonda: sozlamalar, kontaktlar, bloklanganlar =====
create or replace function public.my_state() returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('data',(select data from public.user_state where user_id=auth.uid()),'at',(select updated_at from public.user_state where user_id=auth.uid()),
 'blocks',(select coalesce(jsonb_agg(jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'photo',p.photo)),'[]') from public.blocks b join public.profiles p on p.id=b.user_id where b.owner=auth.uid()),
 'contacts',(select coalesce(jsonb_agg(jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'as',k.name,'photo',p.photo,'bio',p.bio,'username',p.username,'owner',p.owner)),'[]') from public.contacts k join public.profiles p on p.id=k.user_id where k.owner=auth.uid() and not p.gone))$$;

-- ===== Group Guard: guruhni server qo‘riqlaydi, egasi oflayn bo‘lsa ham =====
create table if not exists public.guard_log(id bigint generated always as identity primary key, chat_id uuid not null references public.chats on delete cascade, user_id uuid references public.profiles on delete cascade, why text not null, body text not null default '', at timestamptz not null default now());
create index if not exists guard_c on public.guard_log(chat_id,at desc);alter table public.guard_log enable row level security;revoke all on public.guard_log from public,anon,authenticated;
create or replace function priv.group_guard() returns trigger language plpgsql security definer set search_path='' as $$
declare h public.chats;g jsonb;w text;b text:=lower(coalesce(new.body,''));k int;
begin
 if new.sender is null or new.data?'sv' then return new;end if;
 select * into h from public.chats where id=new.chat_id;g:=h.settings->'gd';
 if h.kind<>'g' or g is null or coalesce(g->>'on','0') not in('1','true') or coalesce(priv.role_of(new.chat_id),'')<>'member' then return new;end if;
 if coalesce(g->>'link','0') in('1','true') and (b~'(https?://|www\.|t\.me/)' or b~'\m[a-z0-9-]+\.(com|ru|uz|net|org|xyz|top|info|site|shop|online|me|io|click|link|app|biz|live|vip)\M') then w:='link';
 elsif jsonb_typeof(g->'w')='array' and exists(select 1 from jsonb_array_elements_text(g->'w') q where btrim(q)<>'' and exists(select 1 from regexp_split_to_table(regexp_replace(b,'[‘’ʻʼ`'']','','g'),'[^[:alnum:]]+') z where z like replace(replace(regexp_replace(lower(btrim(q)),'[‘’ʻʼ`'']','','g'),'%',''),'_','')||'%')) then w:='word';
 elsif coalesce(g->>'dup','0') in('1','true') and length(b)>5 and exists(select 1 from public.messages m where m.chat_id=new.chat_id and m.sender=new.sender and m.created_at>now()-interval '10 minutes' and lower(m.body)=b and not m.deleted) then w:='dup';
 elsif coalesce(g->>'flood','0') in('1','true') and (select count(*) from public.messages m where m.chat_id=new.chat_id and m.sender=new.sender and m.created_at>now()-interval '8 seconds')>=5 then w:='flood';end if;
 if w is null then return new;end if;
 insert into public.guard_log(chat_id,user_id,why,body) values(new.chat_id,new.sender,w,left(new.body,160));
 delete from public.guard_log where chat_id=new.chat_id and at<now()-interval '30 days';
 select count(*) into k from public.guard_log where chat_id=new.chat_id and user_id=new.sender and at>now()-interval '1 hour';
 if k>=3 then update public.members set rights=coalesce(rights,'{}')||jsonb_build_object('send','false','till',((extract(epoch from now())+3600)*1000)::bigint) where chat_id=new.chat_id and user_id=new.sender and role='member';end if;
 new.deleted:=true;new.body:='';new.data:=jsonb_build_object('gd',w,'gk',k);new.edited_at:=now();return new;
end$$;
drop trigger if exists antela_zguard on public.messages;create trigger antela_zguard before insert on public.messages for each row execute function priv.group_guard();
create or replace function public.guard_stats(p_chat uuid) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('today',(select count(*) from public.guard_log where chat_id=p_chat and at>date_trunc('day',now() at time zone 'Asia/Tashkent') at time zone 'Asia/Tashkent'),'week',(select count(*) from public.guard_log where chat_id=p_chat and at>now()-interval '7 days'),
 'by',(select coalesce(jsonb_object_agg(why,n),'{}') from (select why,count(*) n from public.guard_log where chat_id=p_chat and at>now()-interval '7 days' group by 1) q),
 'last',(select coalesce(jsonb_agg(jsonb_build_object('n',coalesce(nullif(p.name,''),'ID '||p.num),'w',l.why,'t',l.body,'at',l.at)),'[]') from (select * from public.guard_log where chat_id=p_chat order by at desc limit 50) l left join public.profiles p on p.id=l.user_id)) where priv.admin_of(p_chat)$$;

-- ===== Kanal statistikasi: kunlar bo‘yicha =====
create or replace function public.chat_days(p_chat uuid,p_days int default 7) returns jsonb language sql stable security definer set search_path='' as
$$with g as (select ((now() at time zone 'Asia/Tashkent')::date-i) d from generate_series(0,least(greatest(p_days,1),90)-1) i) select jsonb_build_object('n',(select count(*) from public.members where chat_id=p_chat and role in('owner','admin','member')),
 'join',(select jsonb_agg((select count(*) from public.members m where m.chat_id=p_chat and m.role in('owner','admin','member') and (m.joined_at at time zone 'Asia/Tashkent')::date=d::date) order by d) from g),
 'msg',(select jsonb_agg((select count(*) from public.messages x where x.chat_id=p_chat and not x.deleted and not x.data?'sv' and (x.created_at at time zone 'Asia/Tashkent')::date=d::date) order by d) from g),
 'rx',(select count(*) from public.reactions r join public.messages x on x.id=r.msg_id where r.chat_id=p_chat and r.emoji is not null and x.created_at>now()-make_interval(days=>least(greatest(p_days,1),90))),
 'top',(select coalesce(jsonb_agg(q),'[]') from (select x.id,left(x.body,80) t,(select count(*) from public.members m where m.chat_id=p_chat and m.last_read>=x.id) v from public.messages x where x.chat_id=p_chat and not x.deleted and not x.data?'sv' and x.created_at>now()-make_interval(days=>least(greatest(p_days,1),90)) order by 3 desc,1 desc limit 3) q))
 from (select 1) z where priv.admin_of(p_chat)$$;

-- ===== Murojaat holati: yuborildi, ko‘rildi, javob berildi =====
alter table public.tickets add column if not exists seen_at timestamptz;
create or replace function public.my_tickets() returns jsonb language sql stable security definer set search_path='' as $$select coalesce(jsonb_agg(q order by q.id desc),'[]') from (select id,kind,left(body,300) body,reply,done,seen_at is not null or done as seen,created_at at from public.tickets where user_id=auth.uid() order by id desc limit 20) q$$;
create or replace function public.tickets_seen(p_ids bigint[]) returns void language plpgsql security definer set search_path='' as $$begin perform priv.need_boss();update public.tickets set seen_at=now() where id=any(p_ids[1:200]) and seen_at is null;end$$;

-- ===== Xato xabarnomasi: xabar matni yuborilmaydi =====
create table if not exists public.errs(id bigint generated always as identity primary key, sig text not null unique, msg text not null, stack text not null default '', ver text not null default '', ua text not null default '', n int not null default 1, users uuid[] not null default '{}', first_at timestamptz not null default now(), last_at timestamptz not null default now(), done boolean not null default false);
alter table public.errs enable row level security;revoke all on public.errs from public,anon,authenticated;
create or replace function public.err_add(p_msg text,p_stack text default '',p_ver text default '',p_ua text default '') returns void language plpgsql security definer set search_path='' as $$
declare g text;
begin
 if auth.uid() is null or coalesce(p_msg,'')='' then return;end if;g:=md5(left(p_msg,300)||coalesce(p_ver,''));
 if not exists(select 1 from public.errs where sig=g) and (select count(*) from public.errs where auth.uid()=any(users) and last_at>now()-interval '1 day')>=30 then return;end if;
 insert into public.errs(sig,msg,stack,ver,ua,users) values(g,left(p_msg,300),left(coalesce(p_stack,''),1500),left(coalesce(p_ver,''),40),left(coalesce(p_ua,''),200),array[auth.uid()])
 on conflict(sig) do update set n=public.errs.n+1,last_at=now(),done=false,ua=excluded.ua,users=case when auth.uid()=any(public.errs.users) or cardinality(public.errs.users)>=200 then public.errs.users else public.errs.users||auth.uid() end;
 delete from public.errs where last_at<now()-interval '60 days';
end$$;
create or replace function public.errs_get() returns jsonb language plpgsql stable security definer set search_path='' as $$begin perform priv.need_boss();return(select coalesce(jsonb_agg(jsonb_build_object('id',id,'msg',msg,'stack',stack,'ver',ver,'ua',ua,'n',n,'u',cardinality(users),'at',last_at,'done',done)),'[]') from (select * from public.errs order by done,last_at desc limit 100) q);end$$;
create or replace function public.err_done(p_id bigint) returns void language plpgsql security definer set search_path='' as $$begin perform priv.need_boss();update public.errs set done=not done where id=p_id;end$$;

-- ===== News: so‘rovnoma; video: natijalar va ulashishlar =====
alter table public.clips add column if not exists shares_n int not null default 0;
create table if not exists public.clip_votes(clip_id uuid references public.clips on delete cascade, user_id uuid references public.profiles on delete cascade, opt int not null, primary key(clip_id,user_id));
alter table public.clip_votes enable row level security;revoke all on public.clip_votes from public,anon,authenticated;
create or replace function public.clip_polls(p_ids uuid[]) returns jsonb language sql stable security definer set search_path='' as
$$select coalesce(jsonb_object_agg(c.id,jsonb_build_object('my',v.opt,'n',(select count(*) from public.clip_votes z where z.clip_id=c.id),'c',case when v.opt is not null or coalesce((c.data->'pl'->>'e')::numeric,0) between 1 and extract(epoch from now())*1000 then (select jsonb_agg((select count(*) from public.clip_votes z where z.clip_id=c.id and z.opt=i) order by i) from generate_series(0,jsonb_array_length(c.data->'pl'->'o')-1) i) end)),'{}')
 from public.clips c left join public.clip_votes v on v.clip_id=c.id and v.user_id=auth.uid() where c.id=any(p_ids[1:200]) and jsonb_typeof(c.data->'pl'->'o')='array' and priv.clip_see(c)$$;
create or replace function public.clip_vote(p_clip uuid,p_opt int) returns jsonb language plpgsql security definer set search_path='' as $$
declare c public.clips;
begin
 select * into c from public.clips where id=p_clip;if c.id is null or auth.uid() is null or not priv.clip_see(c) or jsonb_typeof(c.data->'pl'->'o') is distinct from 'array' then raise exception 'denied';end if;
 if p_opt<0 or p_opt>=jsonb_array_length(c.data->'pl'->'o') then raise exception 'bad_input';end if;if coalesce((c.data->'pl'->>'e')::numeric,0) between 1 and extract(epoch from now())*1000 then raise exception 'ended';end if;
 insert into public.clip_votes values(p_clip,auth.uid(),p_opt) on conflict(clip_id,user_id) do update set opt=excluded.opt;return public.clip_polls(array[p_clip])->p_clip::text;
end$$;
create or replace function public.clip_shared(p_clip uuid) returns void language sql security definer set search_path='' as $$update public.clips c set shares_n=shares_n+1 where id=p_clip and auth.uid() is not null and owner<>auth.uid() and priv.clip_see(c)$$;
-- izohga javob: tagma-tag ko‘rinadi
alter table public.clip_comments add column if not exists reply_to bigint references public.clip_comments on delete set null;
create or replace function public.clip_reply(p_id uuid,p_body text,p_to bigint) returns bigint language plpgsql security definer set search_path='' as $$
declare i bigint;t bigint;begin select coalesce(reply_to,id) into t from public.clip_comments where id=p_to and clip_id=p_id;i:=public.clip_comment(p_id,p_body);update public.clip_comments set reply_to=t where id=i and user_id=auth.uid();return i;end$$;
create or replace function public.clip_tree(p_id uuid) returns jsonb language sql stable security definer set search_path='' as $$select coalesce(jsonb_object_agg(id,reply_to),'{}') from public.clip_comments where clip_id=p_id and reply_to is not null and priv.clip_ok(p_id)$$;
create or replace function public.clips_by(p_ids uuid[]) returns jsonb language sql stable security definer set search_path='' as $$select coalesce(jsonb_agg(priv.clip_row(c)),'[]') from public.clips c where c.id=any(p_ids[1:60]) and priv.clip_see(c)$$;
create or replace function public.clip_result(p_clip uuid) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('views',c.views_n,'likes',c.likes_n,'comments',c.comments_n,'shares',c.shares_n,'people',(select count(*) from public.clip_views v where v.clip_id=c.id),'avg',(select coalesce(avg(least(v.ratio,1)),0) from public.clip_views v where v.clip_id=c.id),
 'curve',(select jsonb_agg((select count(*) from public.clip_views v where v.clip_id=c.id and v.ratio>=i/20.0-0.001) order by i) from generate_series(0,20) i),
 'hours',(select jsonb_agg((select count(*) from public.clip_views v where v.clip_id=c.id and extract(hour from v.created_at at time zone 'Asia/Tashkent')=i) order by i) from generate_series(0,23) i),
 'days',(select jsonb_agg((select count(*) from public.clip_views v where v.clip_id=c.id and (v.created_at at time zone 'Asia/Tashkent')::date=(now() at time zone 'Asia/Tashkent')::date-i) order by i desc) from generate_series(0,13) i))
 from public.clips c where c.id=p_clip and (c.owner=auth.uid() or priv.boss())$$;

do $$declare f record;begin
 for f in select p.oid::regprocedure s from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.proname in('story_add','story_del','stories_feed','story_seen','story_who','stories_old','poll_vote','polls_mine','poll_who','typing_now','my_state','guard_stats','chat_days','my_tickets','tickets_seen','err_add','errs_get','err_done','clip_polls','clip_vote','clip_shared','clips_by','clip_result','clip_reply','clip_tree') loop execute format('revoke all on function %s from public,anon',f.s);execute format('grant execute on function %s to authenticated',f.s);end loop;
end$$;
revoke all on function priv.group_guard(),priv.story_see(public.stories),priv.story_file(text) from public,anon;grant execute on function priv.story_file(text),priv.story_see(public.stories) to authenticated;
revoke execute on function priv.story_see(public.stories) from authenticated;

-- ===== 2027-yanvar: notanish odam kartasi, taklif kartasi, yangi do‘stlar, umumiy chat mavzusi =====
alter table public.profiles add column if not exists name_at timestamptz;
alter table public.profiles add column if not exists photo_at timestamptz;
create table if not exists priv.marks(k text primary key,at timestamptz not null default now());insert into priv.marks(k) values('prof_at') on conflict do nothing;revoke all on priv.marks from public,anon,authenticated;
-- hisob ochilgan birinchi soatdagi o‘zgarishlar sanalmaydi
create or replace function priv.prof_at() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if old.created_at<now()-interval '1 hour' then
  if new.name is distinct from old.name and old.name<>'' then new.name_at:=now();end if;
  if new.photo is distinct from old.photo then new.photo_at:=now();end if;
 end if;return new;
end$$;
drop trigger if exists antela_prof_at on public.profiles;create trigger antela_prof_at before update of name,photo on public.profiles for each row execute function priv.prof_at();
-- faqat men bilan umumiy chati bor odam haqida
create or replace function public.stranger(p_user uuid) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('since',p.created_at,'name_at',p.name_at,'photo_at',p.photo_at,'trk',(select at from priv.marks where k='prof_at'),'num',p.num) from public.profiles p where p.id=p_user and p_user<>auth.uid() and exists(select 1 from public.members a join public.members b on b.chat_id=a.chat_id and b.user_id=p_user where a.user_id=auth.uid() and a.role in('owner','admin','member'))$$;
-- taklif: kim havola ochgan, guruhda qaysi tanishlarim bor
alter table public.invites add column if not exists made uuid;
alter table public.invites alter column made set default auth.uid();
create or replace function public.peek_invite(p_code text) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',h.id,'kind',h.kind,'title',h.title,'about',h.about,'photo',h.photo,'members',h.members_n,'public',h.is_public,'verified',h.verified,'ask',coalesce(h.settings->>'rq1','')='1','pb',h.settings->'pb',
 'by',(select p.name from public.profiles p where p.id=i.made and not p.gone),
 'online',case when h.kind='g' then (select count(*) from public.members m join public.profiles p on p.id=m.user_id where m.chat_id=h.id and m.role in('owner','admin','member') and p.last_seen>now()-interval '75 seconds') end,
 'known',case when h.kind='g' then (select jsonb_build_object('n',count(*),'l',coalesce(jsonb_agg(jsonb_build_object('id',q.id,'name',q.name)) filter(where q.rn<=3),'[]')) from (select p.id,p.name,row_number() over(order by p.last_seen desc) rn from public.members m join public.profiles p on p.id=m.user_id where m.chat_id=h.id and m.role in('owner','admin','member') and p.id<>auth.uid() and not p.gone and (exists(select 1 from public.contacts c where c.owner=auth.uid() and c.user_id=p.id) or exists(select 1 from public.chats z join public.members a on a.chat_id=z.id and a.user_id=auth.uid() join public.members b on b.chat_id=z.id and b.user_id=p.id where z.kind='p'))) q) end)
 from public.invites i join public.chats h on h.id=i.chat_id
 where auth.uid() is not null and i.code=upper(p_code) and not i.revoked and not h.deleted and (i.expires_at is null or i.expires_at>now()) and (i.max_uses is null or i.uses<i.max_uses)$$;
-- mendan keyin kelib, birinchi bo‘lib men bilan yozishgan odamlar
create or replace function public.my_guests() returns jsonb language sql stable security definer set search_path='' as
$$select coalesce(jsonb_agg(jsonb_build_object('id',q.id,'num',q.num,'name',q.name,'at',q.created_at) order by q.created_at desc),'[]') from (
 select p.id,p.num,p.name,p.created_at from public.members a join public.chats z on z.id=a.chat_id and z.kind='p' join public.members b on b.chat_id=z.id and b.user_id<>a.user_id join public.profiles p on p.id=b.user_id and not p.gone join public.profiles me on me.id=a.user_id
 where a.user_id=auth.uid() and p.created_at>me.created_at and z.created_at<p.created_at+interval '7 days' and not exists(select 1 from public.members b2 join public.chats z2 on z2.id=b2.chat_id and z2.kind='p' where b2.user_id=p.id and z2.created_at<z.created_at) order by p.created_at desc limit 100) q$$;
-- shaxsiy chatda ikkalasiga bir xil mavzu
create or replace function public.chat_theme(p_chat uuid,p_th text) returns void language plpgsql security definer set search_path='' as $$
begin
 if coalesce(p_th,'') !~ '^[a-z]{0,16}$' or not exists(select 1 from public.members m join public.chats h on h.id=m.chat_id and h.kind='p' where m.chat_id=p_chat and m.user_id=auth.uid() and m.role in('owner','admin','member')) then raise exception 'denied';end if;
 update public.chats set settings=settings||jsonb_build_object('th',coalesce(p_th,''),'thb',auth.uid(),'tht',extract(epoch from now())::bigint) where id=p_chat;
end$$;
do $$declare f record;begin
 for f in select p.oid::regprocedure s from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.proname in('stranger','peek_invite','my_guests','chat_theme') loop
  execute format('revoke all on function %s from public,anon',f.s);execute format('grant execute on function %s to authenticated',f.s);end loop;
end$$;
revoke all on function priv.prof_at() from public,anon,authenticated;

select 'ANTELA Clips serveri tayyor' as natija;
