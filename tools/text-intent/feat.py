"""Shared text -> feature ids. The JS and Java ports must match this file exactly (see parity fixtures)."""
import sys, re
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / 'blocklist'))
from terms import normalize
_WORD=re.compile(r"[^\W_]+")
MAXW=24  # code units of a word that are read
def words(text): return [w[:MAXW] for w in _WORD.findall(normalize(text))]
def fnv(s):
    h=0x811c9dc5
    b=s.encode('utf-16-le')
    for i in range(0,len(b),2):
        h^=b[i]|(b[i+1]<<8); h=(h*16777619)&0xffffffff
    return h
_cache={}
def word_feats(w,vocab,V,B,NMIN=3,NMAX=5):
    """ids for one word: its vocabulary row (if listed) and hashed letter groups of '<w>'."""
    k=w
    r=_cache.get(k)
    if r is None:
        out=[]
        i=vocab.get(w)
        if i is not None: out.append(i)
        s='<'+w+'>'
        for n in range(NMIN,NMAX+1):
            for a in range(0,len(s)-n+1): out.append(V+fnv(s[a:a+n])%B)
        r=_cache[k]=out
    return r
def feats(text,vocab,V,B,B2,maxwords=160):
    ws=words(text)[:maxwords]; uni=[]
    for w in ws: uni.extend(word_feats(w,vocab,V,B))
    bi=[fnv(ws[i]+' '+ws[i+1])%B2 for i in range(len(ws)-1)]
    return uni,bi
