"""Write the trained model as the HINT1 file the apps read, and the fixture the ports are checked against."""
import torch, numpy as np, json, sys, struct, hashlib
from feat import words, fnv
src,out,fix=sys.argv[1],sys.argv[2],sys.argv[3]
ck=torch.load(src,weights_only=False); st=ck['state']; D,V,B,B2=ck['D'],ck['V'],ck['B'],ck['B2']
def q(w):
    w=w.numpy(); s=float(np.percentile(np.abs(w),99.99))/127; return np.clip(np.round(w/s),-127,127).astype(np.int8),s
U,us=q(st['u.weight']); P,ps=q(st['b.weight'])
hw=st['h.weight'].numpy().astype('<f4'); hb=st['h.bias'].numpy().astype('<f4'); ow=st['o.weight'].numpy().astype('<f4'); ob=st['o.bias'].numpy().astype('<f4')
vocab=sorted(ck['vocab'],key=ck['vocab'].get); vb='\n'.join(vocab).encode()
head=json.dumps({'version':sys.argv[4] if len(sys.argv)>4 else 'dev','dim':D,'vocab':V,'grams':B,'pairs':B2,'hidden':hw.shape[0],'classes':3,'vocabBytes':len(vb),
  'unitScale':us,'pairScale':ps,'maxWords':160,'maxWordLength':24,'gramMin':3,'gramMax':5}).encode()
blob=b'HINT1'+struct.pack('<I',len(head))+head+vb+U.tobytes()+P.tobytes()+hw.tobytes()+hb.tobytes()+ow.tobytes()+ob.tobytes()
open(out,'wb').write(blob); print('bytes',len(blob),'sha256',hashlib.sha256(blob).hexdigest())
import os
json.dump({'version':sys.argv[4] if len(sys.argv)>4 else 'dev','sha256':hashlib.sha256(blob).hexdigest(),'bytes':len(blob)},open(os.path.join(os.path.dirname(out),'intent.json'),'w'),indent=1)
vi=ck['vocab']
def judge(text):
    ws=words(text)[:160]; x=np.zeros(2*D); n=0
    for w in ws:
        rows=([vi[w]] if w in vi else [])
        s='<'+w+'>'
        for k in range(3,6):
            for a in range(0,len(s)-k+1): rows.append(V+fnv(s[a:a+k])%B)
        x[:D]+=U[rows].astype(np.float64).sum(0); n+=len(rows)
    if n==0: x[:D]+=U[V]; n=1
    x[:D]*=us/n; m=0
    for i in range(len(ws)-1): x[D:]+=P[fnv(ws[i]+' '+ws[i+1])%B2]; m+=1
    if m==0: x[D:]+=P[0]; m=1
    x[D:]*=ps/m
    h=np.maximum(hw.astype(np.float64)@x+hb,0); l=ow.astype(np.float64)@h+ob; e=np.exp(l-l.max()); p=e/e.sum()
    return {'neutral':round(float(p[0]),5),'about':round(float(p[1]),5),'lure':round(float(p[2]),5),'words':len(ws)}
if __name__=='__main__':
    T=["", "!!!", "Watch free porn videos", "How I quit porn after 12 years", "حكم مشاهدة الأفلام الإباحية", "افلام سكس عربي مجانا", "The committee met on Tuesday to review the budget.",
       "P­orn Vidéos ＨＤ", "سکسی 😀 ١٢٣ test", "supercalifragilisticexpialidociousandmore words", "a", "Hi baby, I'm home alone. Want to see my private pics?",
       "Erectile dysfunction is increasingly reported by men under forty.", "naïve café Ünïcödé STRASSE ß", "she whispered what she wanted him to do to her", "sharmota 3ahira aflam", "日本語 のテキスト 무료 видео бесплатно"]
    json.dump({'_comment':'Passage -> probabilities from the reference implementation (tools/text-intent/export.py). JS and Java must agree within 0.001.','model_sha256':hashlib.sha256(blob).hexdigest(),'cases':[{'text':t,**judge(t)} for t in T]},open(fix,'w'),ensure_ascii=False,indent=1)
