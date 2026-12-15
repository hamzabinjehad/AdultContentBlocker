import re,html,json,sys,time,urllib.request
SUBS={653:'الفوائد',654:'الفوائد',632:'الجواب الكافي',3512:'الجواب الكافي',687:'مدارج السالكين',688:'مدارج السالكين',3406:'مدارج السالكين',
634:'إغاثة اللهفان',637:'الوابل الصيب',656:'طريق الهجرتين',3518:'طريق الهجرتين',1403:'مفتاح دار السعادة',1405:'مفتاح دار السعادة',1408:'مفتاح دار السعادة',1411:'مفتاح دار السعادة',
655:'عدة الصابرين',3426:'حادي الأرواح',3119:'روضة المحبين',3516:'غض البصر (ابن القيم)',3405:'بدائع الفوائد',770:'أسرار الصلاة',
713:'صيد الخاطر',746:'صيد الخاطر',771:'المواعظ (ابن الجوزي)',823:'بحر الدموع',830:'المدهش',928:'ذم الهوى',929:'ذم الهوى',931:'ذم الهوى',943:'ذم الهوى',3135:'حفظ العمر',956:'تنبيه النائم الغمر',
3501:'كلمات ابن تيمية',905:'العبودية',944:'الوصية الجامعة',
3412:'جامع العلوم والحكم',3436:'استنشاق نسيم الأنس',3403:'نور الاقتباس',917:'لطائف المعارف',3424:'لطائف المعارف',942:'التخويف من النار',947:'التخويف من النار',948:'التخويف من النار',1034:'أسباب المغفرة'}
out=json.load(open('kt/items.json')) if len(sys.argv)>1 else []
done={o['sub'] for o in out}
for sub,book in SUBS.items():
  if sub in done: continue
  p=1; n0=len(out)
  while p<60:
    url=f'https://kalemtayeb.com/hekam/sub/{sub}'+(f'/{p}' if p>1 else '')
    try: s=urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'Mozilla/5.0'}),timeout=30).read().decode('utf-8')
    except Exception as e: print('ERR',url,e); break
    items=re.findall(r'id="item-(\d+)".*?<blockquote class="item_nass">(.*?)</blockquote>',s,flags=re.S)
    if not items: break
    for i,t in items:
      t=html.unescape(re.sub(r'<br\s*/?>','\n',t)); t=re.sub(r'<[^>]+>','',t).replace('‏','').strip()
      out.append({'sub':sub,'book':book,'id':int(i),'t':t})
    if f'hekam/sub/{sub}/{p+1}' not in s: break
    p+=1; time.sleep(0.4)
  print(sub,book,len(out)-n0,flush=True)
  json.dump(out,open('kt/items.json','w'),ensure_ascii=False)
print('total',len(out))
