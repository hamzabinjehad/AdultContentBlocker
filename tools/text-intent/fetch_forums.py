import json,sys,time,urllib.request
UA={'User-Agent':'research-script/1.0'}
subs={'NoFap':1500,'pornfree':1500,'PornAddiction':1200,'MuslimNoFap':1200,'loveafterporn':800,'NoFapChristians':800,'sexeducation':600,'TheGirlSurvivalGuide':300,'relationship_advice':600,'offmychest':500,'books':500,'CasualConversation':500}
out=open('reddit.jsonl','w')
for sub,want in subs.items():
    before=None; got=0; tries=0
    while got<want and tries<60:
        tries+=1
        u=f'https://arctic-shift.photon-reddit.com/api/posts/search?subreddit={sub}&limit=100&sort=desc'+(f'&before={before}' if before else '')
        try: d=json.load(urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=40)).get('data') or []
        except Exception as e: time.sleep(5); continue
        if not d: break
        for p in d:
            t=p.get('selftext') or ''
            if len(t)>250 and t not in('[removed]','[deleted]'):
                out.write(json.dumps({'sub':sub,'title':p.get('title',''),'text':t[:6000]})+'\n'); got+=1
        before=d[-1]['created_utc']; time.sleep(0.7)
    print(sub,got,flush=True)
