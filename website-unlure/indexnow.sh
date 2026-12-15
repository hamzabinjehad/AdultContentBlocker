#!/bin/sh
# Tell Bing, Yandex and other IndexNow engines that every page in the sitemap changed.
# Run after `npx wrangler deploy`. Bing feeds ChatGPT search and Copilot.
cd "$(dirname "$0")"
URLS=$(grep -o '<loc>[^<]*' public/sitemap.xml | sed 's/<loc>//' | sed 's/.*/"&"/' | paste -sd, -)
curl -s -o /dev/null -w "IndexNow: %{http_code} (200 or 202 means accepted)\n" -X POST https://api.indexnow.org/indexnow \
  -H "Content-Type: application/json; charset=utf-8" \
  -d "{\"host\":\"unlure.app\",\"key\":\"ab25c7e2d64b00b0513f8facf41773ea\",\"keyLocation\":\"https://unlure.app/ab25c7e2d64b00b0513f8facf41773ea.txt\",\"urlList\":[$URLS]}"
