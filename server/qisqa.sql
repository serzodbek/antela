create extension if not exists http with schema extensions;
do $x$ declare t text; begin
perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','25000');
select content into t from extensions.http_get('https://raw.githubusercontent.com/serzodbek/antela/57010ee6aee2e2d6adaa80cf5f01b4b9f9ed63ef/server/antela.sql');
if md5(t)<>'6578a93ef362b8c6cf99ed562cd3325b' then raise exception 'Fayl yuklanmadi, qayta Run bosing'; end if;
execute t; end $x$;
drop extension http;
select 'ANTELA serveri tayyor' as natija, count(*) as jadvallar from pg_tables where schemaname='public';
