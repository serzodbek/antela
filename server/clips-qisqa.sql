create extension if not exists http with schema extensions;
do $x$ declare t text; begin
perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','25000');
select content into t from extensions.http_get('https://raw.githubusercontent.com/serzodbek/antela/559d60c4d0b723b93b22f4a3f334a6d2337c2997/server/clips.sql');
if md5(t)<>'62fb3680ccc304328e7d0b972413cb13' then raise exception 'Fayl yuklanmadi, qayta Run bosing'; end if;
execute t; end $x$;
drop extension http;
select 'ANTELA serveri yangilandi' as natija, count(*) as funksiyalar from pg_proc where pronamespace='public'::regnamespace and proname in('panel','people','pulse','chat_state','put_invite','gone_of','set_look','my_stats');
