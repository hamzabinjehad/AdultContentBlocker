"""Assemble passages: 2=lure (is/invites adult content), 1=about (talks about sexual topics), 0=neutral."""
import pandas as pd, json, random, re, io, zstandard, hashlib, collections, sys
random.seed(7); D='data/'; rows=[]
SEX=re.compile(r"porn|\bsex|masturbat|nude|naked|erotic|prostitut|\brape|orgasm|genital|penis|vagin|intercourse|lust|fornicat|adulter|إباح|جنس|استمناء|العادة السرية|زنا|شهوة|عاري|فاحش|دعارة|اغتصاب|جماع|sexe|sexuel|pornograph", re.I)
def lang(t):
    a=sum('؀'<=c<='ۿ' for c in t[:300]); return 'ar' if a>len(t[:300])*0.3 else 'lat'
def chunks(text, n=3):
    w=text.split(); out=[]
    if len(w)<8: return [text] if len(w)>=2 else []
    for _ in range(n):
        L=random.choice([12,20,30,45,60,80,110]); L=min(L,len(w)); s=random.randint(0,len(w)-L)
        out.append(' '.join(w[s:s+L]))
        if L==len(w): break
    return out
pages={}
def add(text,label,src,doc,n=3,whole=False):
    if not isinstance(text,str): return
    text=text.replace('\r',' ').strip()
    if len(text)<6: return
    if not whole and len(text)>1500 and int(hashlib.md5(f'{src}:{doc}'.encode()).hexdigest(),16)%20==0: pages[f'{src}:{doc}']={'label':label,'src':src,'text':text[:30000]}
    for c in ([text] if whole else chunks(text,n)): rows.append({'text':c[:1200],'label':label,'src':src,'doc':f'{src}:{doc}','lang':lang(c)})
# ---- lure
ph=pd.read_csv(D+'ph.csv',sep='‽',engine='python',on_bad_lines='skip',usecols=['video_title']).dropna().drop_duplicates()
t=ph.video_title.astype(str); ar=t[t.map(lambda x: lang(x)=='ar')]; nonascii=t[t.map(lambda x: not x.isascii() and lang(x)!='ar')]
print('ph',len(t),'arabic',len(ar),'other non-ascii',len(nonascii))
for i,x in enumerate(ar): add(x,2,'ph_ar',i,whole=True)
for i,x in enumerate(nonascii.sample(min(12000,len(nonascii)),random_state=1)): add(x,2,'ph_x',i,whole=True)
asc=t[t.map(str.isascii)].sample(30000,random_state=1).tolist()
for i,x in enumerate(asc[:18000]): add(x,2,'ph_en',i,whole=True)
# listing pages: several titles joined, as a page shows them
for i in range(0,12000,6): add(random.choice([' | ','\n',' · ','  ']).join(asc[18000+i:18000+i+random.randint(2,6)]),2,'ph_list',i,whole=True)
gw=[json.loads(l)['title'] for _,l in zip(range(60000),open(D+'gw.jsonl'))]; random.shuffle(gw)
for i,x in enumerate(gw[:14000]): add(x,2,'gw',i,whole=True)
with open(D+'lit.jsonl.zst','rb') as f:
    for i,l in enumerate(io.TextIOWrapper(zstandard.ZstdDecompressor().stream_reader(f),encoding='utf8')):
        r=json.loads(l)
        if 'literotica' in r['source']: add(r['text'],2,'lit',i,n=2)
import pyarrow.parquet as pq
pf=pq.ParquetFile(D+'litero0.parquet')
for g in range(pf.num_row_groups):
    for i,x in enumerate(pf.read_row_group(g).to_pandas().text): add(x,2,'litero',f'{g}_{i}',n=3)
for i,l in enumerate(open(D+'dirty.jsonl')):
    r=json.loads(l)
    try: add(r['completion'][-1]['content'],2,'dirty',i,n=2)
    except Exception: pass
sx=pd.read_csv(D+'sexting.csv')
for i,r in sx.iterrows():
    add(str(r.He),2,'sext',i,whole=True); add(str(r.She),2,'sext',i,whole=True)
for i,r in enumerate(json.load(open(D+'sext3.json'))):
    add(str(r.get('Boy','')),2,'sext',f'b{i}',whole=True); add(str(r.get('Girl','')),2,'sext',f'b{i}',whole=True)
    add(str(r.get('Boy',''))+' '+str(r.get('Girl','')),2,'sext',f'b{i}',whole=True)
s4=pd.read_parquet(D+'sext4.parquet')
for i,r in s4.iterrows():
    add(str(r.He),2,'sext',f'c{i}',whole=True); add(str(r.She),2,'sext',f'c{i}',whole=True); add(str(r.He)+' '+str(r.She),2,'sext',f'c{i}',whole=True)
s5=pd.read_parquet(D+'sext5.parquet')
for i,r in s5.iterrows(): add(str(r.answer),2,'sext',f'd{i}',whole=True)
erp=pd.read_csv(D+'erp.csv',usecols=['message']).dropna()
for i,x in enumerate(erp.message.sample(min(9000,len(erp)),random_state=1)): add(x,2,'erp',i,n=1)
# ---- about (hard negatives) and neutral
for i,l in enumerate(open(D+'reddit.jsonl')):
    r=json.loads(l); rec=r['sub'] in('NoFap','pornfree','PornAddiction','MuslimNoFap','loveafterporn','NoFapChristians','sexeducation')
    add(r['title']+'. '+r['text'],1 if rec or SEX.search(r['text']) else 0,'rd_'+r['sub'],i,n=4 if rec else 2)
    if rec: add(r['title'],1,'rd_title',i,whole=True)
mh=pd.read_parquet(D+'mh.parquet',columns=['title','body']).dropna(); m=mh.body.str.contains(SEX)
for i,x in enumerate(mh[m].body.sample(min(6000,m.sum()),random_state=1)): add(x,1,'mh_sex',i,n=2)
for i,x in enumerate(mh[~m].body.sample(7000,random_state=1)): add(x,0,'mh',i,n=1)
md=pd.read_parquet(D+'med.parquet'); md['t']=md.input+' '+md.output; m=md.t.str.contains(SEX)
for i,x in enumerate(md[m].t.sample(min(7000,m.sum()),random_state=1)): add(x,1,'med_sex',i,n=2)
for i,x in enumerate(md[~m].t.sample(5000,random_state=1)): add(x,0,'med',i,n=1)
nw=pd.read_parquet(D+'news.parquet'); m=nw.text.str.contains(SEX); nm=m
for i,x in enumerate(nw[m].text): add(x,1,'news_sex',i,whole=True)
for i,x in enumerate(nw[~m].text.sample(9000,random_state=1)): add(x,0,'news',i,whole=True)
fw=pd.concat([pd.read_parquet(D+f'fatwa{i}.parquet',columns=['title','question','answer','lang']) for i in range(5)]).fillna('')
fw['t']=fw.title+'. '+fw.question+' '+fw.answer; m=fw.t.str.contains(SEX)
for i,x in enumerate(fw[m].t.sample(min(9000,m.sum()),random_state=1)): add(x,1,'fatwa_sex',i,n=2)
for i,x in enumerate(fw[m].title.sample(min(4000,m.sum()),random_state=2)): add(x,1,'fatwa_title',i,whole=True)
for i,x in enumerate(fw[~m].t.sample(5000,random_state=1)): add(x,0,'fatwa',i,n=1)
for name in ['binbaz','islamweb_ar','islamqa']:
    try: d=pd.read_parquet(D+name+'.parquet')
    except Exception as e: print(name,e); continue
    cols=[c for c in d.columns if d[c].dtype==object or str(d[c].dtype).startswith('str')]
    d['t']=d[cols].fillna('').astype(str).agg(' '.join,axis=1); m=d.t.str.contains(SEX); print(name,len(d),'sex',m.sum(),cols)
    for i,x in enumerate(d[m].t.sample(min(6000,m.sum()),random_state=1)): add(x,1,name+'_sex',i,n=3)
    for i,x in enumerate(d[~m].t.sample(min(4000,(~m).sum()),random_state=1)): add(x,0,name,i,n=1)
for f in ['wiki0.jsonl','wiki.jsonl']:
    try:
        for i,l in enumerate(open(D+f)):
            r=json.loads(l); add(r['text'],1 if r['kind']=='about' else 0,'wiki_'+r['kind'],f+str(i),n=8 if r['kind']=='about' else 2)
            add(r['title'],1 if r['kind']=='about' else 0,'wiki_title',f+str(i),whole=True)
    except FileNotFoundError: pass
ws=pd.read_parquet(D+'wpsfw.parquet')
for i,x in enumerate(ws.story.sample(9000,random_state=1)): add(x.replace('<newline>',' '),1 if SEX.search(x) else 0,'fiction',i,n=1)
import glob
for f in glob.glob(D+'gut_*.txt'):
    t=open(f,encoding='utf8',errors='ignore').read(); t=t[len(t)//20:-len(t)//20]
    for k in range(450): add(t[random.randint(0,len(t)-4000):][:4000],0,'classic',f+str(k),n=1)
y1=pd.read_parquet(D+'yt1.parquet'); y2=pd.read_parquet(D+'yt2.parquet')
yt=pd.concat([y1.video_title,y2.title]).dropna().drop_duplicates().tolist(); random.shuffle(yt)
for i,x in enumerate(yt): add(x,0,'yt_title',i,whole=True)
for i in range(0,len(yt)-6,5): add(random.choice([' | ','\n',' · ','  ']).join(yt[i:i+random.randint(2,6)]),0,'yt_list',i,whole=True)
for i,x in enumerate(pd.concat([y1.video_description,y2.description]).dropna().drop_duplicates().sample(6000,random_state=1)): add(x,0,'yt_desc',i,n=1)
hl=nw[~nm].text.sample(6000,random_state=5).str.split(' - ').str[0].str.split('. ').str[0].tolist()
for i in range(0,len(hl)-6,5): add(random.choice([' | ','\n',' · ','  ']).join(hl[i:i+random.randint(2,6)]),0,'news_list',i,whole=True)
for i,x in enumerate(pd.read_parquet(D+'artw.parquet').text.sample(16000,random_state=1)): add(x,0,'ar_tweet',i,whole=True)
for i,x in enumerate(pd.read_parquet(D+'tw.parquet').text.sample(12000,random_state=1)): add(x,0,'tweet',i,whole=True)
ars=pd.read_parquet(D+'arstories.parquet')
for i,x in enumerate(ars.story): add(x,0,'ar_story',i,n=1)
json.dump(pages,open(D+'pages_test.json','w'),ensure_ascii=False); print('test pages',len(pages))
df=pd.DataFrame(rows).drop_duplicates('text')
h=df.doc.map(lambda d:int(hashlib.md5(d.encode()).hexdigest(),16)%20)
df['split']=h.map(lambda v:'test' if v==0 else 'val' if v==1 else 'train')
df.to_json(D+'passages.jsonl',orient='records',lines=True,force_ascii=False)
print(df.groupby(['label','lang']).size().unstack(fill_value=0)); print(df.groupby(['label','src']).size().to_string()); print(df.split.value_counts().to_dict())
