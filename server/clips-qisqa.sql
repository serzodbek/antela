create extension if not exists http with schema extensions;
do $x$ declare t text; begin
perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','25000');
select content into t from extensions.http_get('https://raw.githubusercontent.com/serzodbek/antela/6e2de66263341851bb959a02906d56e5131fd643/server/clips.sql');
if md5(t)<>'ed3044aa4ccd1081d98f6e01ac084291' then raise exception 'Fayl yuklanmadi, qayta Run bosing'; end if;
execute t; end $x$;
drop extension http;
select 'ANTELA serveri yangilandi' as natija, count(*) as funksiyalar from pg_proc where pronamespace='public'::regnamespace and proname in('panel','people','pulse','chat_state','put_invite','gone_of','set_look','my_stats','push_take','call_send');
