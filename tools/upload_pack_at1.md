# Раздача ресурспака с at1

Пак: `https://at1.mfs-site.top/pack/FrostFront-Pack-0.2.0.zip` (sha1 см. `resource-pack-sha1` в `server.properties`).

Файл лежит на at1: `/var/www/pack/FrostFront-Pack-0.2.0.zip`, отдаётся nginx через
`/etc/nginx/snippets/frostfront-pack.conf` (подключён в server-блоке 443 `at1.mfs-site.top`).

Обновить пак после пересборки:
1. `pscp -pw <pw> pack/FrostFront-Pack-X.zip root@147.45.67.252:/var/www/pack/`
2. поправить имя файла в `frostfront-pack.conf` (alias отдаёт каталог, так что достаточно нового имени и URL в server.properties)
3. обновить `resource-pack=` и `resource-pack-sha1=` в server/server.properties.
