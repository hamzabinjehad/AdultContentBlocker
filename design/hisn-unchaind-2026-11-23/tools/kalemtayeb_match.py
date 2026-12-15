import json,re,collections
ED={'الفوائد':[212],'الجواب الكافي':[98093,158],'مدارج السالكين':[199,8370],'إغاثة اللهفان':[18612,11688],'الوابل الصيب':[18128,216],
'طريق الهجرتين':[251],'مفتاح دار السعادة':[145411,6840],'عدة الصابرين':[252,11274],'حادي الأرواح':[13652,11147],'روضة المحبين':[417,11229],
'غض البصر (ابن القيم)':[98093,417,199],'بدائع الفوائد':[145410,12003],'أسرار الصلاة':[18128,199,145410],'صيد الخاطر':[12028],
'المواعظ (ابن الجوزي)':[8160,243,6858],'بحر الدموع':[2506],'المدهش':[6940],'ذم الهوى':[6870],'حفظ العمر':[26677],'تنبيه النائم الغمر':[26678,11023],
'العبودية':[22647],'جامع العلوم والحكم':[949],'استنشاق نسيم الأنس':[151144],'نور الاقتباس':[151142],'لطائف المعارف':[1144],'التخويف من النار':[4033,151147],'أسباب المغفرة':[200]}
SK=set(chr(c) for c in range(0x064B,0x0660))|{'ٰ','ـ'}
MAP={'أ':'ا','إ':'ا','آ':'ا','ٱ':'ا','ى':'ي','ة':'ه','ؤ':'و','ئ':'ي'}
def norm(x):
  keep=[];idx=[]
  for k,ch in enumerate(x):
    if ch in SK: continue
    ch=MAP.get(ch,ch)
    if not ('ء'<=ch<='ي'): continue
    keep.append(ch); idx.append(k)
  return ''.join(keep),idx
def clean_page(t):
  t=t.split('__________')[0].split('_________')[0]
  t=re.sub(r'<[^>]+>','',t).replace('&quot;','"')
  t=re.sub(r'\s*\(\^?\*?[٠-٩0-9]+\*?\)','',t)
  t=re.sub(r'⦗[^⦘]*⦘|\[[٠-٩0-9]+\s*[أب]?\]','',t)
  return t
BK={}
def book(b):
  if b not in BK:
    d=json.load(open(f'kt/books/{b}.json'))
    full='';starts=[]
    for pos,p in enumerate(d['pages'],1):
      starts.append((len(full),pos,p['page'],p.get('vol','')))
      full+=clean_page(p['text'])+'\n'
    n,idx=norm(full)
    BK[b]=(full,n,idx,starts)
  return BK[b]
def locate(b,k):
  full,n,idx,starts=book(b); i=k
  s=[x for x in starts if x[0]<=idx[i]][-1]; return s
items=json.load(open('kt/items.json'))
res=[];stat=collections.Counter()
for it in items:
  t=it['t']; nt,_=norm(t)
  if len(nt)<25: stat['short']+=1; continue
  hit=None
  for b in ED.get(it['book'],[]):
    full,n,idx,starts=book(b)
    i=n.find(nt)
    if i>=0: hit=(b,i,i+len(nt),'exact'); break
    a,z=nt[:30],nt[-30:]
    i=n.find(a)
    if i>=0:
      j=n.find(z,i)
      if j>=0 and j+30-i<=len(nt)*1.25+20: hit=(b,i,j+30,'repaired'); break
  if not hit:
    # try every sentence: keep longest exact sentence
    stat['nomatch']+=1; res.append(dict(it,v='none')); continue
  b,i,j,v=hit; full,n,idx,starts=book(b)
  s=idx[i]; e=idx[j-1]+1
  while e<len(full) and ('ً'<=full[e]<='ٟ' or full[e]=='ٰ'): e+=1
  txt=re.sub(r'[ \t]+',' ',full[s:e]).strip()
  st=locate(b,i)
  res.append(dict(it,v=v,b=b,pos=st[1],printed=st[2],vol=st[3],bt=txt)); stat[v]+=1
print(stat)
json.dump(res,open('kt/matched.json','w'),ensure_ascii=False)
c=collections.Counter((r['book'],r['v']) for r in res)
for k in sorted(c): print(k,c[k])
