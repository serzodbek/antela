create extension if not exists http with schema extensions;
do $x$ declare t text; begin
perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','25000');
select content into t from extensions.http_get('https://raw.githubusercontent.com/serzodbek/antela/44dbdccb7350b04304357b33ddcecdff370d19d0/server/clips.sql');
if md5(t)<>'8409760828ba75174e135deb602d3b78' then raise exception 'Fayl yuklanmadi, qayta Run bosing'; end if;
execute t; end $x$;
drop extension http;
select 'ANTELA serveri yangilandi' as natija, count(*) as funksiyalar from pg_proc where pronamespace='public'::regnamespace and proname in('panel','people','pulse','chat_state','put_invite','gone_of','set_look','my_stats','push_take','call_send');
