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

create or replace function priv.boss() returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.profiles where id=(select auth.uid()) and owner)$$;
create or replace function priv.apart(u uuid) returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.blocks b where b.owner=u and b.user_id=(select auth.uid()) or b.owner=(select auth.uid()) and b.user_id=u)$$;
-- egasi hammasini; boshqalar vaqti kelgan va o‘ziga ochilganini; ANTELA egasi shaxsiylarini ko‘rmaydi
create or replace function priv.clip_see(x public.clips) returns boolean language sql stable security definer set search_path='' as
$$select x.owner=(select auth.uid()) or x.vis<>'me' and x.shown_at<=now() and (priv.boss() or not x.hidden and not priv.apart(x.owner) and (x.vis in('all','link') or exists(select 1 from public.follows f where f.user_id=(select auth.uid()) and f.target=x.owner)))$$;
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
 if (select count(*) from public.clips where owner=me and nw=coalesce(p_nw,false) and created_at>now()-interval '1 day')>=case when p_nw then 60 else 30 end then raise exception 'too_many';end if;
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
 delete from public.clips where id=p_id;return f;
end$$;

create or replace function public.clips_feed(p_lv boolean default null,p_before timestamptz default null,p_limit int default 20,p_q text default null,p_alt text default null,p_user uuid default null,p_ids uuid[] default null,p_follow boolean default false,p_nw boolean default false,p_tp text[] default null) returns setof jsonb language plpgsql stable security definer set search_path='' as $$
declare q text:=lower(btrim(coalesce(p_q,''),'# '));a text:=lower(btrim(coalesce(p_alt,''),'# '));n int:=least(greatest(coalesce(p_limit,20),1),50);
begin
 if auth.uid() is null or length(q)>64 or length(a)>64 or cardinality(p_ids)>100 or cardinality(p_tp)>20 then return;end if;
 q:=replace(replace(replace(q,'\','\\'),'%','\%'),'_','\_');a:=replace(replace(replace(coalesce(nullif(a,''),lower(btrim(coalesce(p_q,''),'# '))),'\','\\'),'%','\%'),'_','\_');
 return query select priv.clip_row(c) from public.clips c where (p_ids is not null or c.nw=coalesce(p_nw,false)) and (p_tp is null or c.data->>'tp'=any(p_tp)) and (p_lv is null or c.lv=p_lv) and (p_before is null or c.shown_at<p_before) and (p_user is null or c.owner=p_user) and (p_ids is null or c.id=any(p_ids))
  and (not coalesce(p_follow,false) or exists(select 1 from public.follows f where f.user_id=auth.uid() and f.target=c.owner))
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

create or replace function public.follow(p_user uuid,p_on boolean) returns void language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null or p_user=auth.uid() or not exists(select 1 from public.profiles where id=p_user) or p_on and priv.apart(p_user) then raise exception 'denied';end if;
 if p_on then if (select count(*) from public.follows where user_id=auth.uid())>=2000 then raise exception 'too_many';end if;insert into public.follows(user_id,target) values(auth.uid(),p_user) on conflict do nothing;
 else delete from public.follows where user_id=auth.uid() and target=p_user;end if;
end$$;
create or replace function public.author(p_user uuid) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'username',p.username,'photo',p.photo,'bio',p.bio,'owner',p.owner,'followers',(select count(*) from public.follows f where f.target=p.id),'following',exists(select 1 from public.follows f where f.target=p.id and f.user_id=auth.uid()),
 'videos',(select count(*) from public.clips c where c.owner=p.id and not c.nw and c.lv and not c.hidden and c.vis<>'link' and priv.clip_see(c)),'shorts',(select count(*) from public.clips c where c.owner=p.id and not c.nw and not c.lv and not c.hidden and c.vis<>'link' and priv.clip_see(c)),'posts',(select count(*) from public.clips c where c.owner=p.id and c.nw and not c.hidden and c.vis<>'link' and priv.clip_see(c))) from public.profiles p where p.id=p_user and auth.uid() is not null and not priv.apart(p.id)$$;
-- yangiliklar: kuzatilganlarning videolari, videolarimga izoh va layklar
create or replace function public.clip_news(p_since timestamptz) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('now',now(),
 'vids',coalesce((select jsonb_agg(x) from (select priv.clip_row(c) x from public.clips c join public.follows f on f.target=c.owner and f.user_id=auth.uid() where c.shown_at>p_since and c.shown_at>f.created_at and not c.hidden and c.vis in('all','fol') and priv.clip_see(c) order by c.shown_at desc limit 20) q),'[]'),
 'coms',coalesce((select jsonb_agg(x) from (select jsonb_build_object('clip',c.id,'nw',c.nw,'title',coalesce(nullif(c.title,''),case when c.nw then left(c.body,80) else '' end),'body',m.body,'at',m.created_at,'name',p.name,'photo',p.photo,'uid',p.id,'cid',m.id) x from public.clip_comments m join public.clips c on c.id=m.clip_id and c.owner=auth.uid() join public.profiles p on p.id=m.user_id where m.created_at>p_since and m.user_id<>auth.uid() order by m.id desc limit 30) q),'[]'),
 'likes',coalesce((select jsonb_agg(x) from (select jsonb_build_object('clip',c.id,'nw',c.nw,'title',coalesce(nullif(c.title,''),case when c.nw then left(c.body,80) else '' end),'at',l.created_at,'name',p.name,'photo',p.photo,'uid',p.id) x from public.clip_likes l join public.clips c on c.id=l.clip_id and c.owner=auth.uid() join public.profiles p on p.id=l.user_id where l.created_at>p_since and l.user_id<>auth.uid() order by l.created_at desc limit 30) q),'[]'),
 'fols',coalesce((select jsonb_agg(x) from (select jsonb_build_object('at',f.created_at,'name',p.name,'photo',p.photo,'uid',p.id) x from public.follows f join public.profiles p on p.id=f.user_id where f.target=auth.uid() and f.created_at>p_since order by f.created_at desc limit 30) q),'[]')) where auth.uid() is not null$$;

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
begin if not priv.boss() then raise exception 'denied';end if;update public.clips set hidden=not p_ok,checked=true where id=p_id;end$$;

do $$declare f record;begin
 for f in select p.oid::regprocedure s from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='priv' and p.proname in('boss','apart','clip_ok','clip_row','clip_see') or n.nspname='public' and p.proname in('clip_room','clip_add','clip_edit','clip_del','clips_feed','clip_like','clip_comment','clip_comments_of','clip_comment_act','clip_view','clip_stats','follow','author','clip_news','clip_report','clip_reports','clip_judge') loop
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

select 'ANTELA Clips serveri tayyor' as natija;
