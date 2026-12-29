create extension if not exists http with schema extensions;
do $x$ declare t text; begin
perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','25000');
select content into t from extensions.http_get('https://raw.githubusercontent.com/serzodbek/antela/495e98e03b4d9b752f055a180926b2bca5a6b682/server/clips.sql');
if md5(t)<>'6bdbf9ff59e665624ad69125ab3dedf0' then raise exception 'Fayl yuklanmadi, qayta Run bosing'; end if;
execute t; end $x$;
drop extension http;
select 'ANTELA Clips tayyor' as natija, count(*) as jadvallar from pg_tables where schemaname='public' and tablename like 'clip%';
