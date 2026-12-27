-- ANTELA serveri. Qayta ishga tushirsa ham zarar qilmaydi.
create extension if not exists pg_trgm with schema extensions;
create schema if not exists priv;
revoke all on schema priv from public;
grant usage on schema priv to authenticated;

create sequence if not exists priv.num_seq start 51;

create table if not exists public.profiles(
 id uuid primary key references auth.users on delete cascade,
 num bigint unique not null, name text not null default '', username text,
 bio text not null default '', photo text, owner boolean not null default false,
 privacy jsonb not null default '{}', last_seen timestamptz not null default now(), created_at timestamptz not null default now());
create table if not exists public.chats(
 id uuid primary key default gen_random_uuid(), kind text not null check(kind in('p','g','k')),
 title text not null default '', about text not null default '', photo text, username text,
 is_public boolean not null default false, verified boolean not null default false,
 owner uuid references public.profiles on delete set null, settings jsonb not null default '{}',
 pair text unique, linked uuid references public.chats on delete set null, members_n int not null default 0,
 deleted boolean not null default false, created_at timestamptz not null default now(), last_at timestamptz not null default now());
create table if not exists public.members(
 chat_id uuid references public.chats on delete cascade, user_id uuid references public.profiles on delete cascade,
 role text not null default 'member' check(role in('owner','admin','member','left','banned')),
 rights jsonb not null default '{}', last_read bigint not null default 0,
 joined_at timestamptz not null default now(), primary key(chat_id,user_id));
create table if not exists public.messages(
 id bigint generated always as identity primary key, chat_id uuid not null references public.chats on delete cascade,
 sender uuid references public.profiles on delete set null, client_id uuid not null, body text not null default '',
 data jsonb not null default '{}', reply_to bigint, created_at timestamptz not null default now(),
 edited_at timestamptz, deleted boolean not null default false, unique(chat_id,client_id));
create table if not exists priv.authors(msg_id bigint primary key references public.messages on delete cascade, user_id uuid not null references public.profiles on delete cascade);
create table if not exists public.reactions(
 msg_id bigint references public.messages on delete cascade, user_id uuid references public.profiles on delete cascade,
 chat_id uuid not null references public.chats on delete cascade, emoji text, primary key(msg_id,user_id));
create table if not exists public.contacts(owner uuid references public.profiles on delete cascade, user_id uuid references public.profiles on delete cascade, name text, primary key(owner,user_id));
create table if not exists public.blocks(owner uuid references public.profiles on delete cascade, user_id uuid references public.profiles on delete cascade, primary key(owner,user_id));
create table if not exists public.invites(code text primary key, chat_id uuid not null references public.chats on delete cascade, name text, uses int not null default 0, max_uses int, expires_at timestamptz, revoked boolean not null default false, created_at timestamptz not null default now());
create table if not exists public.reports(id bigint generated always as identity primary key, user_id uuid references public.profiles on delete set null, chat_id uuid, msg_id bigint, target uuid, reason text not null, created_at timestamptz not null default now());
create table if not exists public.user_state(user_id uuid primary key references public.profiles on delete cascade, data jsonb not null default '{}', updated_at timestamptz not null default now());

create unique index if not exists profiles_un on public.profiles(lower(username));
create unique index if not exists chats_un on public.chats(lower(username));
create index if not exists profiles_nm on public.profiles using gin(lower(name) extensions.gin_trgm_ops);
create index if not exists chats_nm on public.chats using gin(lower(title) extensions.gin_trgm_ops) where is_public;
create index if not exists members_u on public.members(user_id);
create index if not exists messages_c on public.messages(chat_id,id desc);
create index if not exists authors_u on priv.authors(user_id);
create index if not exists reactions_c on public.reactions(chat_id);
create index if not exists invites_c on public.invites(chat_id);

-- yordamchi tekshiruvlar
create or replace function priv.role_of(c uuid) returns text language sql stable security definer set search_path='' as
$$select role from public.members where chat_id=c and user_id=(select auth.uid())$$;
create or replace function priv.inside(c uuid) returns boolean language sql stable security definer set search_path='' as
$$select coalesce(priv.role_of(c) in('owner','admin','member'),false)$$;
create or replace function priv.admin_of(c uuid) returns boolean language sql stable security definer set search_path='' as
$$select coalesce(priv.role_of(c) in('owner','admin'),false)$$;
create or replace function priv.sees(c uuid) returns boolean language sql stable security definer set search_path='' as
$$select exists(select 1 from public.chats h where h.id=c and not h.deleted and (priv.inside(c) or h.is_public and h.kind<>'p' and priv.role_of(c) is distinct from 'banned'))$$;
create or replace function priv.sees_msg(c uuid,t timestamptz) returns boolean language sql stable security definer set search_path='' as
$$select priv.sees(c) and (not exists(select 1 from public.chats h where h.id=c and h.kind='g' and coalesce(h.settings->>'hide_history','')='true')
 or priv.admin_of(c) or exists(select 1 from public.members m where m.chat_id=c and m.user_id=(select auth.uid()) and m.joined_at<=t and m.role='member'))$$;
create or replace function priv.knows(u uuid) returns boolean language sql stable security definer set search_path='' as
$$select u=(select auth.uid()) or exists(select 1 from public.profiles p where p.id=u and p.owner)
 or exists(select 1 from public.contacts k where k.owner=(select auth.uid()) and k.user_id=u)
 or exists(select 1 from public.members a join public.members b using(chat_id) join public.chats h on h.id=a.chat_id
  where a.user_id=(select auth.uid()) and b.user_id=u and a.role in('owner','admin','member') and b.role in('owner','admin','member')
  and (h.kind<>'k' or a.role<>'member'))
 or exists(select 1 from public.messages m join public.chats h on h.id=m.chat_id where m.sender=u and h.is_public and h.kind='g')$$;
create or replace function priv.can_post(c uuid) returns boolean language plpgsql stable security definer set search_path='' as $$
declare h public.chats;r text;me uuid:=auth.uid();o uuid;
begin
 select * into h from public.chats where id=c and not deleted;r:=priv.role_of(c);
 if h.id is null or r is null or r in('left','banned') then return false;end if;
 if h.kind='k' then return r='owner' or r='admin' and coalesce((select rights->>'post' from public.members where chat_id=c and user_id=me),'true')<>'false';end if;
 if h.kind='g' then return r<>'member' or coalesce(h.settings->>'only_admins','')<>'true' and coalesce((select rights->>'send' from public.members where chat_id=c and user_id=me),'true')<>'false';end if;
 select user_id into o from public.members where chat_id=c and user_id<>me limit 1;
 if o is null then return true;end if;
 if exists(select 1 from public.blocks b where b.owner=o and b.user_id=me or b.owner=me and b.user_id=o) then return false;end if;
 return coalesce((select privacy->>'write' from public.profiles where id=o),'all')<>'contacts'
  or exists(select 1 from public.contacts where owner=o and user_id=me) or exists(select 1 from public.messages where chat_id=c and sender=o);
end$$;

-- yangi akkaunt: birinchisi egasi (ID 1), qolganlari 51 dan
create or replace function priv.new_user() returns trigger language plpgsql security definer set search_path='' as $$
declare f boolean;
begin
 perform pg_advisory_xact_lock(7771);
 f:=not exists(select 1 from public.profiles where owner);
 insert into public.profiles(id,num,name,owner) values(new.id,case when f then 1 else nextval('priv.num_seq') end,left(coalesce(new.raw_user_meta_data->>'name',''),64),f) on conflict do nothing;
 return new;
end$$;
drop trigger if exists antela_new_user on auth.users;
create trigger antela_new_user after insert on auth.users for each row execute function priv.new_user();

create or replace function priv.count_members() returns trigger language plpgsql security definer set search_path='' as $$
declare a int:=case when tg_op<>'INSERT' and old.role in('owner','admin','member') then 1 else 0 end;b int:=case when tg_op<>'DELETE' and new.role in('owner','admin','member') then 1 else 0 end;
begin
 if a<>b then update public.chats set members_n=members_n+b-a where id=case when tg_op='DELETE' then old.chat_id else new.chat_id end;end if;return null;
end$$;
drop trigger if exists antela_count on public.members;
create trigger antela_count after insert or update of role or delete on public.members for each row execute function priv.count_members();

-- akkaunt
create or replace function public.save_profile(p_name text default null,p_bio text default null,p_photo text default null,p_privacy jsonb default null) returns public.profiles language plpgsql security definer set search_path='' as $$
declare r public.profiles;
begin
 if p_name is not null and length(btrim(p_name)) not between 1 and 64 then raise exception 'bad_name';end if;
 if length(coalesce(p_bio,''))>200 or length(coalesce(p_photo,''))>300 or pg_column_size(p_privacy)>4000 then raise exception 'too_long';end if;
 update public.profiles set name=coalesce(btrim(p_name),name),bio=coalesce(p_bio,bio),photo=coalesce(p_photo,photo),privacy=coalesce(p_privacy,privacy),last_seen=now() where id=auth.uid() returning * into r;
 if r.id is null then raise exception 'no_auth';end if;return r;
end$$;
create or replace function public.seen_now() returns void language sql security definer set search_path='' as
$$update public.profiles set last_seen=now() where id=auth.uid()$$;
create or replace function public.set_username(p_name text,p_chat uuid default null) returns void language plpgsql security definer set search_path='' as $$
declare n text:=lower(nullif(btrim(p_name,'@ '),''));
begin
 if not exists(select 1 from public.profiles where id=auth.uid() and owner) then raise exception 'owner_only';end if;
 if n is not null then
  if n!~'^[a-z][a-z0-9_]{4,31}$' then raise exception 'bad_username';end if;
  if exists(select 1 from public.profiles where lower(username)=n and (p_chat is not null or id<>auth.uid())) or exists(select 1 from public.chats where lower(username)=n and id is distinct from p_chat) then raise exception 'taken';end if;
 end if;
 if p_chat is null then update public.profiles set username=n where id=auth.uid();
 else update public.chats set username=n,is_public=is_public or n is not null where id=p_chat and kind<>'p' and priv.role_of(p_chat)='owner';if not found then raise exception 'denied';end if;end if;
end$$;
create or replace function public.delete_account() returns void language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null then raise exception 'no_auth';end if;
 update public.messages set body='',data='{}',deleted=true where sender=auth.uid();
 update public.chats set deleted=true where owner=auth.uid() and kind<>'p';
 delete from auth.users where id=auth.uid();
end$$;

-- chatlar
create or replace function public.open_private(p_user uuid) returns uuid language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();k text;c uuid;
begin
 if me is null or not exists(select 1 from public.profiles where id=p_user) then raise exception 'denied';end if;
 k:=least(me::text,p_user::text)||':'||greatest(me::text,p_user::text);
 select id into c from public.chats where pair=k;
 if c is null then
  if (select count(*) from public.chats where owner=me and kind='p' and created_at>now()-interval '1 day')>=40 then raise exception 'too_many';end if;
  insert into public.chats(kind,pair,owner) values('p',k,me) on conflict(pair) do nothing returning id into c;
  if c is null then select id into c from public.chats where pair=k;end if;
  insert into public.members(chat_id,user_id) select c,x from (select me x union select p_user) q on conflict do nothing;
 end if;return c;
end$$;
create or replace function public.create_chat(p_kind text,p_title text,p_about text default '',p_public boolean default false,p_users uuid[] default '{}',p_photo text default null) returns uuid language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();c uuid;
begin
 if me is null or p_kind not in('g','k') or length(btrim(coalesce(p_title,''))) not between 1 and 128 or length(coalesce(p_about,''))>500 or length(coalesce(p_photo,''))>300 then raise exception 'bad_input';end if;
 if (select count(*) from public.chats where owner=me and kind<>'p' and created_at>now()-interval '1 day')>=20 or cardinality(p_users)>200 then raise exception 'too_many';end if;
 insert into public.chats(kind,title,about,is_public,owner,photo,verified) values(p_kind,btrim(p_title),coalesce(p_about,''),coalesce(p_public,false),me,p_photo,(select owner from public.profiles where id=me)) returning id into c;
 insert into public.members(chat_id,user_id,role) values(c,me,'owner');
 perform public.add_members(c,p_users);return c;
end$$;
-- faqat o‘zi yozishgan yoki kontaktidagi odamni qo‘sha oladi
create or replace function public.add_members(p_chat uuid,p_users uuid[]) returns int language plpgsql security definer set search_path='' as $$
declare n int;me uuid:=auth.uid();
begin
 if not priv.inside(p_chat) or not exists(select 1 from public.chats h where h.id=p_chat and h.kind<>'p' and not h.deleted and (priv.admin_of(p_chat) or h.kind='g' and coalesce(h.settings->>'members_add','true')='true')) then raise exception 'denied';end if;
 if cardinality(p_users)>200 then raise exception 'too_many';end if;
 insert into public.members(chat_id,user_id) select p_chat,p.id from public.profiles p where p.id=any(p_users) and p.id<>me
  and coalesce(p.privacy->>'add','all')<>'none' and not exists(select 1 from public.blocks b where b.owner=p.id and b.user_id=me)
  and (exists(select 1 from public.contacts k where k.owner=me and k.user_id=p.id) or exists(select 1 from public.chats h join public.messages m on m.chat_id=h.id where h.pair=least(me::text,p.id::text)||':'||greatest(me::text,p.id::text) and m.sender=p.id))
 on conflict(chat_id,user_id) do nothing;
 get diagnostics n=row_count;return n;
end$$;
create or replace function public.join_chat(p_chat uuid default null,p_code text default null) returns uuid language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();c uuid;r text;i public.invites;
begin
 if me is null then raise exception 'no_auth';end if;
 if p_code is not null then
  select * into i from public.invites where code=upper(p_code) and not revoked and (expires_at is null or expires_at>now()) and (max_uses is null or uses<max_uses) for update;
  c:=i.chat_id;if c is null then raise exception 'bad_code';end if;
 else select id into c from public.chats where id=p_chat and is_public and kind<>'p';end if;
 if c is null or exists(select 1 from public.chats where id=c and deleted) then raise exception 'denied';end if;
 r:=priv.role_of(c);if r='banned' then raise exception 'banned';end if;
 if r in('owner','admin','member') then return c;end if;
 insert into public.members(chat_id,user_id) values(c,me) on conflict(chat_id,user_id) do update set role='member',rights='{}',joined_at=now();
 if p_code is not null then update public.invites set uses=uses+1 where code=i.code;end if;return c;
end$$;
-- havola egasi haqida qo‘shilishdan oldin ma’lumot
create or replace function public.peek_invite(p_code text) returns jsonb language sql stable security definer set search_path='' as
$$select jsonb_build_object('id',h.id,'kind',h.kind,'title',h.title,'about',h.about,'photo',h.photo,'members',h.members_n,'public',h.is_public,'verified',h.verified) from public.invites i join public.chats h on h.id=i.chat_id
 where auth.uid() is not null and i.code=upper(p_code) and not i.revoked and not h.deleted and (i.expires_at is null or i.expires_at>now()) and (i.max_uses is null or i.uses<i.max_uses)$$;
create or replace function public.make_invite(p_chat uuid,p_name text default null,p_max int default null,p_until timestamptz default null) returns text language plpgsql security definer set search_path='' as $$
declare k text;a text:='ABCDEFGHJKMNPQRSTUVWXYZ23456789';b bytea;
begin
 if not priv.admin_of(p_chat) or (select count(*) from public.invites where chat_id=p_chat)>=100 then raise exception 'denied';end if;
 b:=decode(replace(gen_random_uuid()::text,'-',''),'hex');
 select string_agg(substr(a,1+get_byte(b,g)%31,1),'' order by g) into k from unnest(array[0,1,2,3,4,5,9,10,11,12]) g;
 insert into public.invites(code,chat_id,name,max_uses,expires_at) values(k,p_chat,left(p_name,64),p_max,p_until);return k;
end$$;
create or replace function public.revoke_invite(p_code text) returns void language sql security definer set search_path='' as
$$update public.invites set revoked=true where code=upper(p_code) and priv.admin_of(chat_id)$$;
create or replace function public.leave_chat(p_chat uuid) returns void language plpgsql security definer set search_path='' as $$
begin
 if priv.role_of(p_chat)='owner' then update public.chats set deleted=true where id=p_chat and kind<>'p';
 else update public.members set role='left' where chat_id=p_chat and user_id=auth.uid() and role in('admin','member') and exists(select 1 from public.chats where id=p_chat and kind<>'p');end if;
end$$;
create or replace function public.set_member(p_chat uuid,p_user uuid,p_role text,p_rights jsonb default '{}') returns void language plpgsql security definer set search_path='' as $$
declare me text:=priv.role_of(p_chat);o text;
begin
 select role into o from public.members where chat_id=p_chat and user_id=p_user;
 if me is null or me not in('owner','admin') or o is null or o='owner' or p_user=auth.uid() or p_role not in('admin','member','left','banned') or pg_column_size(p_rights)>2000
  or exists(select 1 from public.chats where id=p_chat and kind='p') then raise exception 'denied';end if;
 if me='admin' and (o='admin' or p_role='admin') then raise exception 'denied';end if;
 if o in('left','banned') and p_role in('admin','member') then p_role:='left';end if;
 update public.members set role=p_role,rights=coalesce(p_rights,'{}') where chat_id=p_chat and user_id=p_user;
end$$;
create or replace function public.edit_chat(p_chat uuid,p_title text default null,p_about text default null,p_photo text default null,p_public boolean default null,p_settings jsonb default null,p_linked uuid default null) returns void language plpgsql security definer set search_path='' as $$
begin
 if not priv.admin_of(p_chat) or p_public is not null and priv.role_of(p_chat)<>'owner' or p_linked is not null and priv.role_of(p_linked) is distinct from 'owner' then raise exception 'denied';end if;
 if p_title is not null and length(btrim(p_title)) not between 1 and 128 or length(coalesce(p_about,''))>500 or length(coalesce(p_photo,''))>300 or pg_column_size(p_settings)>8000 then raise exception 'bad_input';end if;
 update public.chats set title=coalesce(btrim(p_title),title),about=coalesce(p_about,about),photo=coalesce(p_photo,photo),is_public=coalesce(p_public,is_public),settings=coalesce(p_settings,settings),linked=coalesce(p_linked,linked) where id=p_chat and kind<>'p' and not deleted;
end$$;

-- xabarlar
create or replace function public.send_message(p_chat uuid,p_client uuid,p_body text default '',p_data jsonb default '{}',p_reply bigint default null) returns public.messages language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();r public.messages;k text;
begin
 if me is null or not priv.can_post(p_chat) then raise exception 'denied';end if;
 if length(coalesce(p_body,''))>4096 or pg_column_size(coalesce(p_data,'{}'))>32000 then raise exception 'too_long';end if;
 if btrim(coalesce(p_body,''))='' and coalesce(p_data,'{}')='{}' then raise exception 'empty';end if;
 select m.* into r from public.messages m join priv.authors a on a.msg_id=m.id where m.chat_id=p_chat and m.client_id=p_client and a.user_id=me;
 if r.id is not null then return r;end if;
 if (select count(*) from priv.authors a join public.messages m on m.id=a.msg_id where a.user_id=me and m.id>coalesce((select max(id) from public.messages),0)-5000 and m.created_at>now()-interval '10 seconds')>=25 then raise exception 'too_fast';end if;
 if p_reply is not null and not exists(select 1 from public.messages where id=p_reply and chat_id=p_chat) then p_reply:=null;end if;
 select kind into k from public.chats where id=p_chat;
 insert into public.messages(chat_id,sender,client_id,body,data,reply_to) values(p_chat,case when k='k' then null else me end,p_client,coalesce(p_body,''),coalesce(p_data,'{}'),p_reply) returning * into r;
 insert into priv.authors values(r.id,me);
 update public.chats set last_at=r.created_at where id=p_chat;
 update public.members set last_read=greatest(last_read,r.id) where chat_id=p_chat and user_id=me;
 return r;
end$$;
create or replace function public.edit_message(p_id bigint,p_body text,p_data jsonb default null) returns void language plpgsql security definer set search_path='' as $$
declare m public.messages;
begin
 select * into m from public.messages where id=p_id and not deleted;
 if m.id is null or not priv.can_post(m.chat_id) or not (exists(select 1 from priv.authors where msg_id=p_id and user_id=auth.uid()) or m.sender is null and priv.admin_of(m.chat_id)) then raise exception 'denied';end if;
 if length(coalesce(p_body,''))>4096 or pg_column_size(p_data)>32000 then raise exception 'too_long';end if;
 update public.messages set body=coalesce(p_body,body),data=coalesce(p_data,data),edited_at=now() where id=p_id;
end$$;
create or replace function public.delete_messages(p_ids bigint[]) returns int language plpgsql security definer set search_path='' as $$
declare n int;
begin
 update public.messages m set deleted=true,body='',data='{}',edited_at=now() where m.id=any(p_ids[1:200]) and not m.deleted and priv.inside(m.chat_id)
  and (exists(select 1 from priv.authors a where a.msg_id=m.id and a.user_id=auth.uid()) or exists(select 1 from public.chats h where h.id=m.chat_id and (h.kind='p' or priv.admin_of(h.id))));
 get diagnostics n=row_count;return n;
end$$;
create or replace function public.react(p_id bigint,p_emoji text) returns void language plpgsql security definer set search_path='' as $$
declare c uuid;
begin
 select chat_id into c from public.messages m where id=p_id and not deleted and priv.sees_msg(m.chat_id,m.created_at);
 if c is null or not priv.inside(c) or length(p_emoji)>32 then raise exception 'denied';end if;
 insert into public.reactions values(p_id,auth.uid(),c,p_emoji) on conflict(msg_id,user_id) do update set emoji=excluded.emoji;
end$$;
create or replace function public.mark_read(p_chat uuid,p_id bigint) returns void language sql security definer set search_path='' as
$$update public.members set last_read=least(p_id,(select max(id) from public.messages where chat_id=p_chat)) where chat_id=p_chat and user_id=auth.uid() and last_read<p_id$$;

-- bosh ro‘yxat: chatlar, oxirgi xabar, o‘qilmaganlar soni
create or replace function public.my_chats() returns table(chat jsonb,me jsonb,peer jsonb,last jsonb,unread bigint) language sql stable security definer set search_path='' as $$
 select to_jsonb(h),jsonb_build_object('role',m.role,'rights',m.rights,'last_read',m.last_read,'joined_at',m.joined_at),
  (select jsonb_build_object('id',p.id,'num',p.num,'name',p.name,'username',p.username,'photo',p.photo,'bio',p.bio,'owner',p.owner,'last_read',o.last_read) from public.members o join public.profiles p on p.id=o.user_id where h.kind='p' and o.chat_id=h.id and o.user_id<>m.user_id limit 1),
  (select to_jsonb(x) from public.messages x where x.chat_id=h.id and not x.deleted and priv.sees_msg(h.id,x.created_at) order by x.id desc limit 1),
  (select count(*) from (select 1 from public.messages x where x.chat_id=h.id and x.id>m.last_read and not x.deleted and x.sender is distinct from m.user_id and priv.sees_msg(h.id,x.created_at) limit 1000) q)
 from public.members m join public.chats h on h.id=m.chat_id where m.user_id=auth.uid() and m.role in('owner','admin','member') and not h.deleted order by h.last_at desc limit 500$$;

-- global qidiruv (p_alt: kirill/lotin varianti)
create or replace function public.search_all(p_q text,p_alt text default null) returns table(kind text,id uuid,title text,username text,num bigint,photo text,members int,verified boolean,score real) language plpgsql stable security definer set search_path='' as $$
declare q text:=lower(btrim(p_q,'@ '));a text;e text;f text;
begin
 a:=coalesce(nullif(lower(btrim(p_alt,'@ ')),''),q);
 if auth.uid() is null or length(q)<1 or length(q)>64 or length(a)>64 then return;end if;
 e:=replace(replace(replace(q,'\','\\'),'%','\%'),'_','\_');f:=replace(replace(replace(a,'\','\\'),'%','\%'),'_','\_');
 return query select * from (
  select h.kind,h.id,h.title,h.username,null::bigint,h.photo,h.members_n,h.verified,
   (case when lower(h.username)=q then 5 when lower(h.title) in(q,a) then 4 when lower(h.title) like e||'%' or lower(h.title) like f||'%' then 3 when lower(h.title) like '%'||e||'%' or lower(h.title) like '%'||f||'%' then 2 else 0 end+greatest(extensions.word_similarity(q,lower(h.title)),extensions.word_similarity(a,lower(h.title))))::real s
  from public.chats h where h.is_public and not h.deleted and h.kind<>'p' and priv.role_of(h.id) is distinct from 'banned'
   and (lower(h.username) like e||'%' or lower(h.title) like '%'||e||'%' or lower(h.title) like '%'||f||'%' or length(q)>3 and (extensions.word_similarity(q,lower(h.title))>0.5 or extensions.word_similarity(a,lower(h.title))>0.5))
  union all
  select 'p',p.id,p.name,p.username,p.num,p.photo,null,p.owner,
   (case when lower(p.username)=q or p.num::text=q then 5 when lower(p.name) in(q,a) then 4 when lower(p.name) like e||'%' or lower(p.name) like f||'%' then 3 else 1 end)::real
  from public.profiles p where p.name<>'' and p.id<>auth.uid() and coalesce(p.privacy->>'find','all')<>'none' and not exists(select 1 from public.blocks b where b.owner=p.id and b.user_id=auth.uid())
   and (lower(p.username) like e||'%' or p.num::text=q or length(q)>1 and (lower(p.name) like '%'||e||'%' or lower(p.name) like '%'||f||'%'))
 ) z order by 9 desc,7 desc nulls last limit 30;
end$$;

-- kontakt, blok, shikoyat, sozlamalar
create or replace function public.set_contact(p_user uuid,p_on boolean,p_name text default null) returns void language plpgsql security definer set search_path='' as $$
begin if p_on then insert into public.contacts values(auth.uid(),p_user,left(p_name,64)) on conflict(owner,user_id) do update set name=excluded.name;else delete from public.contacts where owner=auth.uid() and user_id=p_user;end if;end$$;
create or replace function public.set_block(p_user uuid,p_on boolean) returns void language plpgsql security definer set search_path='' as $$
begin if p_on and p_user<>auth.uid() then insert into public.blocks values(auth.uid(),p_user) on conflict do nothing;else delete from public.blocks where owner=auth.uid() and user_id=p_user;end if;end$$;
create or replace function public.report(p_reason text,p_chat uuid default null,p_msg bigint default null,p_user uuid default null) returns void language plpgsql security definer set search_path='' as $$
begin if auth.uid() is null or (select count(*) from public.reports where user_id=auth.uid() and created_at>now()-interval '1 day')>=50 then raise exception 'too_many';end if;insert into public.reports(user_id,chat_id,msg_id,target,reason) values(auth.uid(),p_chat,p_msg,p_user,left(p_reason,1000));end$$;
create or replace function public.save_state(p_data jsonb) returns void language plpgsql security definer set search_path='' as $$
begin if pg_column_size(p_data)>200000 then raise exception 'too_long';end if;insert into public.user_state values(auth.uid(),p_data,now()) on conflict(user_id) do update set data=excluded.data,updated_at=now();end$$;

-- kim nimani o‘qiy oladi
do $$declare t text;p record;begin
 for p in select policyname,tablename from pg_policies where schemaname='public' and policyname like 'antela%' loop execute format('drop policy %I on public.%I',p.policyname,p.tablename);end loop;
 foreach t in array array['profiles','chats','members','messages','reactions','contacts','blocks','invites','reports','user_state'] loop
  execute format('alter table public.%I enable row level security',t);execute format('revoke all on public.%I from public,anon,authenticated',t);execute format('grant select on public.%I to authenticated',t);end loop;
end$$;
alter table priv.authors enable row level security;
create policy antela_r on public.profiles for select to authenticated using(priv.knows(id));
create policy antela_r on public.chats for select to authenticated using(priv.sees(id));
create policy antela_r on public.members for select to authenticated using(user_id=(select auth.uid()) or priv.admin_of(chat_id) or priv.inside(chat_id) and exists(select 1 from public.chats h where h.id=chat_id and h.kind<>'k'));
create policy antela_r on public.messages for select to authenticated using(priv.sees_msg(chat_id,created_at));
create policy antela_r on public.reactions for select to authenticated using(priv.sees(chat_id));
create policy antela_r on public.contacts for select to authenticated using(owner=(select auth.uid()));
create policy antela_r on public.blocks for select to authenticated using(owner=(select auth.uid()));
create policy antela_r on public.invites for select to authenticated using(priv.admin_of(chat_id));
create policy antela_r on public.reports for select to authenticated using(exists(select 1 from public.profiles where id=(select auth.uid()) and owner));
create policy antela_r on public.user_state for select to authenticated using(user_id=(select auth.uid()));

-- oxirgi kirgan vaqt va maxfiylik sozlamasi ustunlari yopiq, faqat funksiya orqali
revoke select on public.profiles from authenticated;
grant select(id,num,name,username,bio,photo,owner,created_at) on public.profiles to authenticated;
create or replace function public.my_profile() returns public.profiles language sql stable security definer set search_path='' as $$select * from public.profiles where id=auth.uid()$$;
create or replace function public.last_seen(p_user uuid) returns timestamptz language sql stable security definer set search_path='' as
$$select p.last_seen from public.profiles p where p.id=p_user and priv.knows(p_user) and (coalesce(p.privacy->>'seen','all')='all' or p.privacy->>'seen'='contacts' and exists(select 1 from public.contacts k where k.owner=p.id and k.user_id=auth.uid()))$$;

-- funksiyalar faqat akkauntga kirganlarga
do $$declare f record;begin
 for f in select p.oid::regprocedure s,n.nspname from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='priv' or n.nspname='public' and p.proname in('save_profile','seen_now','set_username','delete_account','open_private','create_chat','add_members','join_chat','peek_invite','make_invite','revoke_invite','leave_chat','set_member','edit_chat','send_message','edit_message','delete_messages','react','mark_read','my_chats','search_all','set_contact','set_block','report','save_state','my_profile','last_seen') loop
  execute format('revoke all on function %s from public,anon',f.s);execute format('grant execute on function %s to authenticated',f.s);end loop;
end$$;

-- jonli yangilanish
do $$declare t text;begin
 foreach t in array array['messages','reactions','members','chats'] loop
  if not exists(select 1 from pg_publication_tables where pubname='supabase_realtime' and schemaname='public' and tablename=t) then execute format('alter publication supabase_realtime add table public.%I',t);end if;end loop;
end$$;

-- fayllar: media yopiq, avatarlar ochiq
insert into storage.buckets(id,name,public,file_size_limit) values('media','media',false,20971520) on conflict(id) do update set public=false,file_size_limit=20971520;
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types) values('avatars','avatars',true,1048576,array['image/jpeg','image/png','image/webp']) on conflict(id) do update set file_size_limit=1048576,allowed_mime_types=excluded.allowed_mime_types;
create or replace function priv.uid_of(t text) returns uuid language plpgsql immutable set search_path='' as $$begin return t::uuid;exception when others then return null;end$$;
revoke all on function priv.uid_of(text) from public;grant execute on function priv.uid_of(text) to authenticated;
drop policy if exists antela_media_r on storage.objects;drop policy if exists antela_media_w on storage.objects;drop policy if exists antela_ava_w on storage.objects;
create policy antela_media_r on storage.objects for select to authenticated using(bucket_id='media' and priv.sees(priv.uid_of((storage.foldername(name))[1])));
create policy antela_media_w on storage.objects for insert to authenticated with check(bucket_id='media' and (storage.foldername(name))[2]=(select auth.uid())::text and priv.can_post(priv.uid_of((storage.foldername(name))[1])));
create policy antela_ava_w on storage.objects for insert to authenticated with check(bucket_id='avatars' and ((storage.foldername(name))[1]='u' and (storage.foldername(name))[2]=(select auth.uid())::text or (storage.foldername(name))[1]='c' and priv.admin_of(priv.uid_of((storage.foldername(name))[2]))));

select 'ANTELA serveri tayyor' as natija;
