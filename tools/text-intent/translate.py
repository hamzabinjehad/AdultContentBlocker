"""English -> Arabic copies of both sides, so Arabic has stories and chat lures AND recovery talk (not only titles vs fatwas)."""
import pandas as pd, torch, sys, re, time
from transformers import MarianMTModel, MarianTokenizer
N='Helsinki-NLP/opus-mt-tc-big-en-ar'; dev='mps' if torch.backends.mps.is_available() else 'cpu'
tok=MarianTokenizer.from_pretrained(N); m=MarianMTModel.from_pretrained(N).to(dev).eval()
df=pd.read_json('data/passages.jsonl',lines=True); df=df[(df.lang=='lat')&(df.text.str.len()<500)&(df.text.map(str.isascii))]
def take(srcs,n): 
    d=df[df.src.isin(srcs)]; return d.sample(min(n,len(d)),random_state=3)
pick=pd.concat([take(['litero','dirty','lit'],2600),take(['sext','erp'],900),take(['gw','ph_en','ph_list'],700),
  take(['rd_NoFap','rd_pornfree','rd_PornAddiction','rd_MuslimNoFap','rd_title','rd_loveafterporn','rd_NoFapChristians','rd_sexeducation'],2300),
  take(['med_sex','mh_sex','news_sex','wiki_about'],700),take(['fiction','classic','news','mh','tweet','yt_title'],1500)]).reset_index(drop=True)
S=[]  # (row, order, sentence)
for i,x in enumerate(pick.text):
    for k,s in enumerate([s for s in re.split(r'(?<=[.!?])\s+',x) if s.strip()][:6]): S.append((i,k,s[:400]))
S.sort(key=lambda r:len(r[2])); out={}; t=time.time()
for b in range(0,len(S),40):
    part=S[b:b+40]
    with torch.no_grad():
        enc=tok([p[2] for p in part],return_tensors='pt',padding=True,truncation=True,max_length=96).to(dev)
        g=m.generate(**enc,num_beams=1,max_new_tokens=120)
    for p,tr in zip(part,tok.batch_decode(g,skip_special_tokens=True)): out.setdefault(p[0],{})[p[1]]=tr
    if b%2000==0: print(b,len(S),round(time.time()-t),flush=True)
rows=[{'text':' '.join(v for _,v in sorted(out[i].items())),'label':int(pick.label[i]),'src':'mt_'+pick.src[i],'doc':'mt:'+pick.doc[i],'lang':'ar','split':pick.split[i]} for i in out]
pd.DataFrame(rows).to_json('data/mt_ar.jsonl',orient='records',lines=True,force_ascii=False); print('done',len(rows),round(time.time()-t))
