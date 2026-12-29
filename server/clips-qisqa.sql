create extension if not exists http with schema extensions;
do $x$ declare t text; begin
perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','25000');
select content into t from extensions.http_get('https://raw.githubusercontent.com/serzodbek/antela/db36397ba235e942eb309a17874ff3aeaa7a2250/server/clips.sql');
if md5(t)<>'c3837135cde03977df619a542e91d094' then raise exception 'Fayl yuklanmadi, qayta Run bosing'; end if;
execute t; end $x$;
drop extension http;
select 'ANTELA Clips tayyor' as natija, count(*) as jadvallar from pg_tables where schemaname='public' and tablename like 'clip%';
