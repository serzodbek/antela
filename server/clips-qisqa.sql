create extension if not exists http with schema extensions;
do $x$ declare t text; begin
perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','25000');
select content into t from extensions.http_get('https://raw.githubusercontent.com/serzodbek/antela/bd51a5ddfdd467c4fa36d3e1b0737bbcc873c6ac/server/clips.sql');
if md5(t)<>'8c2047d08cb12135748821977480982b' then raise exception 'Fayl yuklanmadi, qayta Run bosing'; end if;
execute t; end $x$;
drop extension http;
select 'ANTELA Clips tayyor' as natija, count(*) as jadvallar from pg_tables where schemaname='public' and tablename like 'clip%';
