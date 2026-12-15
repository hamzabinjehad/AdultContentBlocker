"""Train the small intent model. Two cross-checked passes first weed out mislabelled passages
(a plain paragraph inside an erotic story, an innocent-looking video title, porn spam among tweets)."""
import pandas as pd, numpy as np, torch, time, sys, json, collections, os
from feat import feats, words
torch.manual_seed(0); np.random.seed(0); torch.set_num_threads(4)
D=int(sys.argv[1]); OUT=sys.argv[2]; EP=int(sys.argv[3]) if len(sys.argv)>3 else 5
V0=int(os.environ.get('V0',50000)); B=int(os.environ.get('NB',200000)); B2=int(os.environ.get('NB2',150000)); CAP=int(os.environ.get('CAP',12000))
import hashlib
def load(want):
    rows=[]
    for f in ['data/passages.jsonl','data/mt_ar.jsonl']:
        if not os.path.exists(f): continue
        for l in open(f):
            r=json.loads(l)
            if r['split'] in want: rows.append((r['text'],r['label'],r['src'],r['split']))
    return pd.DataFrame(rows,columns=['text','label','src','split'])
tr=load({'train'}); tr=pd.concat([g.sample(min(len(g),CAP),random_state=1) for _,g in tr.groupby('src')]).sample(frac=1,random_state=2).reset_index(drop=True)
import re as _re
_SEX=_re.compile(r"porn|\bsex|masturbat|nude|naked|erotic|prostitut|\brape|orgasm|genital|penis|vagin|intercourse|lust|fornicat|adulter",_re.I)
_ws=pd.read_parquet('data/wpsfw.parquet'); _used=set(_ws.story.sample(9000,random_state=1).index); _rest=_ws[~_ws.index.isin(_used)].story
_rng=np.random.RandomState(5); _fx=[]
for _st in _rest:
    _w=_st.replace('<newline>',' ').split()
    for _ in range(3):
        if len(_w)<40: break
        _L=int(_rng.choice([20,30,45,60,80,110])); _L=min(_L,len(_w)); _s=_rng.randint(0,len(_w)-_L+1); _c=' '.join(_w[_s:_s+_L])
        _fx.append((_c,1 if _SEX.search(_c) else 0))
tr=pd.concat([tr,pd.DataFrame({'text':[a for a,_ in _fx],'label':[b for _,b in _fx],'src':'fiction_more','split':'train'})],ignore_index=True)
_li=pd.read_parquet('data/langid.parquet'); _li=_li[_li['labels']!='en']
_lt=_li.text.tolist(); _short=[' '.join(t.split()[:int(_rng.randint(2,9))]) for t in _lt[::3]]
tr=pd.concat([tr,pd.DataFrame({'text':_lt+_short,'label':0,'src':'multi_neutral','split':'train'})],ignore_index=True)
import synth, random as _r
from pathlib import Path as _P
_terms=[t['t'] for t in json.load(open(_P(__file__).resolve().parents[2]/'seed/terms.json'))['terms'] if t['w']>=7 and t['l'] in ('de','es','fr','it','pt','en') and ' ' in t['t']]
_site=synth.site_text(24000,extra_terms=_terms); _abt=synth.about_text(14000)
_p=synth.promos(9000); _q=synth.plain_promos(9000)
_l=tr[(tr.label==2)].text.tolist(); _a=tr[(tr.label==1)&tr.src.str.startswith(('rd_','fatwa','islam','binbaz','wiki','med','mh','mt_rd'))].text.tolist(); _n=tr[tr.label==0].text.tolist()
_m=synth.mixtures(_l+_p[:3000]+_site[:6000],_a,_n,18000)
extra=pd.DataFrame({'text':_p+_q+_site+_abt+[x for x,_ in _m],'label':[2]*len(_p)+[0]*len(_q)+[2]*len(_site)+[1]*len(_abt)+[y for _,y in _m],'src':['syn_promo']*len(_p)+['syn_plain']*len(_q)+['syn_site']*len(_site)+['syn_about']*len(_abt)+['syn_mix%d'%y for _,y in _m],'split':'train'})
tr=pd.concat([tr,extra]).sample(frac=1,random_state=3).reset_index(drop=True)
print('train',len(tr),tr.label.value_counts().to_dict(),flush=True)
t0=time.time(); cnt=collections.Counter()
for x in tr.text: cnt.update(set(words(x)))
vocab={w:i for i,(w,c) in enumerate(cnt.most_common(V0)) if c>=3}; V=len(vocab)
from array import array
def csr(texts):
    U=array('i');UO=[0];Bi=array('i');BO=[0]
    for x in texts:
        u,b=feats(x,vocab,V,B,B2); U.extend(u or [V]); UO.append(len(U)); Bi.extend(b or [0]); BO.append(len(Bi))
    return np.frombuffer(U,dtype=np.int32),np.array(UO),np.frombuffer(Bi,dtype=np.int32),np.array(BO)
F=csr(tr.text); Y=tr.label.values; tr=tr.drop(columns=['text']); import feat; feat._cache.clear(); print('vocab',V,'feats',len(F[0]),round(time.time()-t0),flush=True)
def gather(flat,off,idx,drop):
    parts=[flat[off[j]:off[j+1]] for j in idx]
    if drop: parts=[p[np.random.rand(len(p))>0.1] if len(p)>6 else p for p in parts]
    lens=np.array([len(p) for p in parts]); o=np.concatenate([[0],np.cumsum(lens)[:-1]])
    return torch.from_numpy(np.concatenate(parts).astype(np.int64)),torch.from_numpy(o)
class S(torch.nn.Module):
    def __init__(s):
        super().__init__(); s.u=torch.nn.EmbeddingBag(V+B,D,mode='mean',sparse=True); s.b=torch.nn.EmbeddingBag(B2,D,mode='mean',sparse=True)
        s.h=torch.nn.Linear(2*D,64); s.o=torch.nn.Linear(64,3); s.drop=torch.nn.Dropout(0.25)
        for e in (s.u,s.b): torch.nn.init.normal_(e.weight,0,0.1)
    def forward(s,U,UO,Bi,BO): return s.o(torch.relu(s.h(s.drop(torch.cat([s.u(U,UO),s.b(Bi,BO)],1)))))
def run(m,Fx,idx,bs=4000):
    m.eval(); out=[]
    with torch.no_grad():
        for i in range(0,len(idx),bs):
            j=idx[i:i+bs]; out.append(torch.softmax(m(*gather(Fx[0],Fx[1],j,False),*gather(Fx[2],Fx[3],j,False)),-1).numpy())
    return np.concatenate(out)
def fit(idx,epochs,weights=None,tag=''):
    m=S(); o1=torch.optim.SparseAdam(list(m.u.parameters())+list(m.b.parameters()),lr=4e-3); o2=torch.optim.Adam(list(m.h.parameters())+list(m.o.parameters()),lr=2e-3)
    BS=256; total=epochs*(len(idx)//BS+1); step=0; Yt=torch.tensor(Y)
    for ep in range(epochs):
        m.train(); perm=np.random.permutation(idx); tot=0
        for i in range(0,len(perm),BS):
            j=perm[i:i+BS]; lr=max(0.05,1-step/total); step+=1
            for o,base in ((o1,4e-3),(o2,2e-3)):
                for g in o.param_groups: g['lr']=base*lr
            loss=torch.nn.functional.cross_entropy(m(*gather(F[0],F[1],j,True),*gather(F[2],F[3],j,False)),Yt[j],label_smoothing=0.05)
            loss.backward(); o1.step(); o2.step(); o1.zero_grad(); o2.zero_grad(); tot+=loss.item()
        print(f'{tag} ep {ep} loss {tot/(len(perm)/BS):.3f} {time.time()-t0:.0f}s',flush=True)
    return m
# ---- cross-checked cleaning
n=len(tr); half=np.random.permutation(n); A,Bh=half[:n//2],half[n//2:]; p=np.zeros((n,3))
mA=fit(A,3,tag='foldA'); p[Bh]=run(mA,F,Bh); mB=fit(Bh,3,tag='foldB'); p[A]=run(mB,F,A)
lure=p[:,2]; lab=tr.label.values; src=np.array([str(x) for x in tr.src])
story=np.array([x in ('lit','litero','dirty','erp') or x.startswith(('mt_lit','mt_dirty','mt_erp')) for x in src])
synthetic=np.array([x.startswith('syn_') for x in src])
drop=(((lab==2)&story&(lure<float(os.environ.get('STORY_MIN',0.5)))) | ((lab==2)&~story&(lure<0.5)) | ((lab==0)&(lure>0.95))) & ~synthetic
print('cleaning drops',drop.sum(),'of',n); print(pd.Series(src[drop]).value_counts().head(20).to_string(),flush=True)
keep=np.where(~drop)[0]
m=fit(keep,EP,tag='final')
def score(d):
    Fx=csr(d.text); return run(m,Fx,np.arange(len(d)))[:,2]
te=load({'test'}); te['p']=score(te)
for th in [0.5,0.7,0.8,0.9]: print(f'th {th}: lure recall {(te.p[te.label==2]>th).mean():.4f} about-fp {(te.p[te.label==1]>th).mean():.4f} neutral-fp {(te.p[te.label==0]>th).mean():.4f}')
print(pd.DataFrame([{'src':k,'n':len(g),'lab':g.label.iloc[0],'lure@.8':round((g.p>0.8).mean(),4)} for k,g in te.groupby('src')]).to_string(index=False))
torch.save({'state':{k:v for k,v in m.state_dict().items()},'vocab':vocab,'D':D,'V':V,'B':B,'B2':B2},OUT+'.pt')
te[['text','label','src','p']].to_json(OUT+'.test.jsonl',orient='records',lines=True,force_ascii=False)
from pathlib import Path
REPO=Path(__file__).resolve().parents[2]
cases=json.load(open(REPO/'extension/eval/corpus/intent.json'))['cases']
q=score(pd.DataFrame({'text':[c['zones']['title']+'. '+c['zones']['body'] for c in cases]}))
for c,v in zip(cases,q): print(f"{'OK  ' if (v>0.5)==(c['label']=='adult') else 'WRONG'} {v:.3f} {c['label']:6} {c['id']}")
