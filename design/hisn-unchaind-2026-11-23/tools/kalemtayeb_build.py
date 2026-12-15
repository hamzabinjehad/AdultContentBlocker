import json,re,difflib,collections
exec(open('ktmatch.py').read().split('items=json.load')[0].split('BK={}')[0])
H=re.compile('[ً-ٰٟـ]')
def n(s): return H.sub('',s).replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ة','ه').replace('ى','ي')
T=[('gaze',r'النظر|البصر|بصره|ابصار|النظره|الشهو|العشق|عشق|الهوي|هواه|الزنا|الفاحش|الفواحش|الصور|العفه|عفه|الفرج|فرجه',5),
('sin',r'الذنوب|ذنب|المعاصي|معصي|الخطايا|خطيئ|السيئات|الاثم',5),('tawba',r'توب|التوبه|التائب|استغفار|الاستغفار|يستغفر|الانابه|اناب',5),
('sabr',r'الصبر|صبر|الصابر',4),('nafs',r'النفس|نفسه|الشيطان|ابليس|وسوس|الخاطر|الخواطر|الخطرات',4),('qalb',r'القلب|قلبه|القلوب',3),
('waqt',r'الوقت|الاوقات|العمر|عمره|الساعه|اضاعه',4),('dhikr',r'الذكر|ذكر الله|الذاكر|الدعاء|دعاء|يدعو',3),('salah',r'الصلاه|صلاته|القران|التلاوه',2),
('hubb',r'محبه الله|المحبه|محبته|المحب|الحب',2),('hamm',r'الهم|الغم|الحزن|ضيق|السرور|انشراح|الفرح|اللذه|لذه|النعيم',3),('akhira',r'الجنه|الاخره|الموت|القبر|النار|القيامه',2)]
have=[]
for l in open('/Users/x/Desktop/GitHub/AdultContentBlocker/android/app/src/hisn/assets/sayings/sayings.tsv'):
  f=l.rstrip('\n').split('\t')
  if f[0]=='Q': have.append(norm(f[9].replace('\\n',' '))[0])
R=json.load(open('kt/matched.json'))
BAD=re.compile(r'ﷺ|صلى الله عليه وسلم|رسول الله|النبي|قال الله|يقول الله|منام|رايت في|رؤيا|الحديث|حديث')
out=[];why=collections.Counter();seen=[]
for r in R:
  if r['v']=='none': continue
  bt=r['bt']; nb,_=norm(bt); ns,_=norm(r['t'])
  if r['v']=='repaired' and difflib.SequenceMatcher(None,ns,nb,autojunk=False).ratio()<0.85: why['badrepair']+=1; continue
  if not (40<=len(bt)<=520): why['len']+=1; continue
  if BAD.search(n(bt)) or BAD.search(bt): why['prophet/dream']+=1; continue
  m=nb[len(nb)//2-15:len(nb)//2+15]
  if any(m in h for h in have): why['have']+=1; continue
  if any(m in s or s[len(s)//2-15:len(s)//2+15] in nb for s in seen): why['dup']+=1; continue
  seen.append(nb)
  nt=n(bt); mask=0; sc=0; tags=[]
  for i,(k,rx,w) in enumerate(T):
    c=len(re.findall(rx,nt))
    if c: mask|=1<<i; sc+=w*min(c,3); tags.append(k)
  if not mask & (sum(1<<i for i in range(9))|(1<<10)): why['offtopic']+=1; continue
  r.update(mask=mask,sc=sc,tags=tags); out.append(r)
print(why,len(out))
out.sort(key=lambda r:-r['sc'])
json.dump(out,open('kt/cands.json','w'),ensure_ascii=False)
print(collections.Counter(r['book'] for r in out).most_common())
import json,re,collections
exec(open('ktfilter.py').read().split("R=json.load")[0])
PICK=[0,3,11,14,17,18,21,25,26,30,31,32,38,39,46,47,48,49,53,58,59,60,62,66,67,68,72,73,74,75,76,79,80,81,85,86,88,90,91,101,102,105,106,107,108,109,111,112,115,116,
121,122,123,124,125,127,130,133,140,142,143,144,145,146,148,149,157,159,162,164,165,172,174,175,186,188,200,201,202,211,214,215,216,219,220,221,224,231,
244,248,251,252,253,256,261,268,269,276,279,280,283,284,285,286,288,300,301,302,304,309,316,317,318,321,322,325,326,327,329,330,331,332,334,335,336,337,338,340,341,359,360,361,363,364,371,372,376,378,384,393,395,398,399,400,402,407,408,412,417,420,433,435,440,442,443,444,454]
C=json.load(open('kt/cands2.json'))
D=json.load(open('kt/data-v3.json')); TB={b['id']:b for b in (D['books'] if isinstance(D['books'],list) else D['books'].values())}
AU={'القيم':('ابن القيم','Ibn al-Qayyim'),'الجوزي':('ابن الجوزي','Ibn al-Jawzi'),'تيمية':('ابن تيمية','Ibn Taymiyya'),'رجب':('ابن رجب','Ibn Rajab')}
A={int(k):v for k,v in D['authors'].items()} if isinstance(D['authors'],dict) else {a['id']:a for a in D['authors']}
def clean(t):
  t=t.replace('\r','')
  t=re.sub(r'(?<=[ء-يً-ْ\]])[٠-٩]+','',t)          # footnote marks glued to words
  t=re.sub(r'(^|\n|\s)[٠-٩]+-\s*',r'\1',t)                    # editor's paragraph numbers
  t=re.sub(r'\n\s*\n',' \n',t)
  t=re.sub(r'(?<![.!؟?:»"\)﴾])\s*\n\s*',' ',t)                 # page joins mid-sentence
  t=re.sub(r'^(?:ال[ء-ي]+(?: [ء-ي]+)?|السبب [ء-ي]+): ','',t)    # "السابع: " list labels
  t=re.sub(r'[ \t]+',' ',t); t='\n'.join(l.strip() for l in t.split('\n') if l.strip())
  if t.count('﴿')>t.count('﴾'): t+='﴾'
  if t.count('«')>t.count('»'): t+='»'
  if t.count('"')%2: t+='"'
  return t.strip()
TRIM={201:'من قارب الفتنة، بعدت عنه السلامة، ومن ادعى الصبر، وكل إلى نفسه.'}
lines=open('/Users/x/Desktop/GitHub/AdultContentBlocker/android/app/src/hisn/assets/sayings/sayings.tsv',encoding='utf-8').read().rstrip('\n').split('\n')
books=[l.split('\t')[1:5] for l in lines if l.startswith('B\t')]
newB=[];rows=[]
for k in PICK:
  c=C[k]; tb=TB[c['b']]; name=tb['name']
  title,_,ed=name.partition(' - ')
  au=A.get(tb['author_id'],{}).get('name','')
  ar,en=next(v for kk,v in AU.items() if kk in au)
  key=[title,ed,ar,en]
  idx=next((i for i,b in enumerate(books) if b[0]==title and b[1]==ed),None)
  if idx is None: books.append(key); newB.append(key); idx=len(books)-1
  t=TRIM.get(k) or clean(c['bt'])
  nt=n(t); mask=0; sc=0
  for i,(kk,rx,w) in enumerate(T):
    cc=len(re.findall(rx,nt))
    if cc: mask|=1<<i; sc+=w*min(cc,3)
  sc+=8
  vol=str(c.get('vol') or ''); vol='' if vol in ('1','0') else vol
  assert '\t' not in t
  rows.append(['Q',str(idx),str(c['printed']),vol,str(mask),str(sc),'0','book',f"https://app.turath.io/book/{c['b']}?page={c['pos']}",t.replace('\n','\\n')])
# final duplicate check against library, 40-char windows
have=[norm(l.split('\t')[9].replace('\\n',' '))[0] for l in lines if l.startswith('Q\t')]
H2=''.join(have)
out=[];drop=[]
for r in rows:
  nb=norm(r[9])[0]
  w=[nb[i:i+40] for i in range(0,max(1,len(nb)-40),20)]
  if any(x in H2 for x in w): drop.append(r[9][:60]); continue
  H2+='|'+nb; out.append(r)
print('rows',len(out),'dropped as already in library',len(drop)); [print('  -',d) for d in drop]
print('new books',len(newB)); [print('  ',b) for b in newB]
json.dump({'B':newB,'Q':out},open('kt/new_rows.json','w'),ensure_ascii=False)
for r in out[:5]+out[-3:]: print(r[1:9], r[9][:110])
import json,re
exec(open('ktbuild.py').read().split("lines=open")[0]); exec(open('ktmatch.py').read().split("items=json.load")[0])
PICK=[k for k in PICK if k not in (318,399)]
START={111:('تلك الخواطر بحر',1),256:('تلك الخواطر بمنزلة',1),378:('هذه المصيبة هي دواء',1),116:('عبد الله بن خبيق قال',0)}
END={443:'سوي الله',201:'وكل الي نفسه'}
LIG={'﷿':'عز وجل','﵎':'تبارك وتعالى','﵁':'رضي الله عنه','﵂':'رضي الله عنها','﵄':'رضي الله عنهما','﵃':'رضي الله عنهم',
'﷾':'سبحانه وتعالى','﵇':'عليه السلام','﵉':'عليهما السلام','﵈':'عليهم السلام','﵀':'رحمه الله','ﷻ':'جل جلاله','﵅':'رضي الله عنهم','﵏':'رحمهم الله','﵍':'جل وعلا','﵊':'عليه الصلاة والسلام','﵌':'صلى الله عليه وسلم'}
CLOSE='.!؟?)»"﴾]…'; OPEN='«"(﴿['
def recut(k,c):
  full,nn,idx,starts=book(c['b']); nb=norm(c['bt'])[0]; i=nn.find(nb); j=i+len(nb)
  lead=0
  if k in START:
    ph,lead=START[k]; p=norm(ph)[0]; i2=nn.find(p,max(0,i-300)); assert 0<=i2<j,(k,i2); i=i2
  if k in END:
    p=norm(END[k])[0]; j2=nn.find(p,i); assert j2>0,k; j=j2+len(p)
  s=idx[i]; e=idx[j-1]+1
  while e<len(full) and ('ً'<=full[e]<='ٟ' or full[e]=='ٰ'): e+=1
  n0=0
  while e<len(full) and full[e] in CLOSE and n0<3: e+=1; n0+=1
  while s>0 and full[s-1] in OPEN: s-=1
  st=[x for x in starts if x[0]<=s][-1]
  return ('…' if lead else '')+full[s:e], st
def clean2(t):
  for a,b in LIG.items(): t=t.replace(a,b)
  t=t.replace('\r','')
  t=re.sub(r'\s*•\s*','\n',t)
  t=re.sub(r'(?<=[ء-يً-ْ\]])[٠-٩]+','',t)
  t=re.sub(r'(^|\n|\s)[٠-٩]+-\s*',r'\1',t)
  t=re.sub(r'\n\s*\n',' \n',t)
  t=re.sub(r'(?<![.!؟?:»"\)﴾])\s*\n\s*',' ',t)
  t=re.sub(r'[ \t]+',' ',t); t='\n'.join(l.strip() for l in t.split('\n') if l.strip())
  return t.strip()
lines=open('/Users/x/Desktop/GitHub/AdultContentBlocker/android/app/src/hisn/assets/sayings/sayings.tsv',encoding='utf-8').read().rstrip('\n').split('\n')[:713]
assert lines[-1].startswith('Q\t') and sum(l.startswith('Q\t') for l in lines)==633
books=[l.split('\t')[1:5] for l in lines if l.startswith('B\t')]
newB=[];rows=[];meta=[]
for k in PICK:
  c=C[k]; tb=TB[c['b']]; title,_,ed=tb['name'].partition(' - ')
  au=A.get(tb['author_id'],{}).get('name',''); ar,en=next(v for kk,v in AU.items() if kk in au)
  idx_=next((i for i,b in enumerate(books) if b[0]==title and b[1]==ed),None)
  if idx_ is None: books.append([title,ed,ar,en]); newB.append([title,ed,ar,en]); idx_=len(books)-1
  raw,st=recut(k,c); t=clean2(raw)
  nt=n(t); mask=0; sc=0
  for i,(kk,rx,w) in enumerate(T):
    cc=len(re.findall(rx,nt))
    if cc: mask|=1<<i; sc+=w*min(cc,3)
  vol=str(st[3] or ''); vol='' if vol in ('1','0') else vol
  assert '\t' not in t and not re.search('[﴾-﷿]',t.replace('ﷺ','').replace('﴾','').replace('﴿',''))
  rows.append(['Q',str(idx_),str(st[2]),vol,str(mask),str(sc+8),'0','book',f"https://app.turath.io/book/{c['b']}?page={st[1]}",t.replace('\n','\\n')])
  meta.append(dict(kalemtayeb_item=c['id'],kalemtayeb_section=c['sub'],turath_book=c['b'],pos=st[1],printed=st[2],match=c['v'],site_text=c['t']))
have=[norm(l.split('\t')[9].replace('\\n',' '))[0] for l in lines if l.startswith('Q\t')]; H2='|'.join(have)
out=[];om=[];drop=0
for r,m in zip(rows,meta):
  nb=norm(r[9])[0]; w=[nb[i:i+40] for i in range(0,max(1,len(nb)-40),20)]
  if any(x in H2 for x in w): drop+=1; continue
  H2+='|'+nb; out.append(r); om.append(m)
print('rows',len(out),'dropped dup',drop,'new books',len(newB))
open('/Users/x/Desktop/GitHub/AdultContentBlocker/android/app/src/hisn/assets/sayings/sayings.tsv','w',encoding='utf-8').write('\n'.join(lines)+'\n'+''.join('B\t'+'\t'.join(b)+'\n' for b in newB)+''.join('\t'.join(r)+'\n' for r in out))
json.dump(om,open('/Users/x/Desktop/GitHub/AdultContentBlocker/design/hisn-unchaind-2026-11-23/tools/kalemtayeb_picks.json','w'),ensure_ascii=False,indent=0)
for r in out:
  t=r[9]
  if t[-1] not in '.!؟?)»"﴾]…': pass
for k in (111,256,378,116,443,62,301,244,107):
  pass
