"""Fetch encyclopedia text that TALKS ABOUT sexuality/pornography (hard negatives) plus general neutral text."""
import json,sys,time,urllib.request,urllib.parse,random
UA={'User-Agent':'text-classifier-research/1.0 (local script)'}
def api(lang,**p):
    p.update(format='json',formatversion=2)
    u=f'https://{lang}.wikipedia.org/w/api.php?'+urllib.parse.urlencode(p)
    for i in range(5):
        time.sleep(1.6)
        try: return json.load(urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=30))
        except Exception as e: time.sleep(20*(i+1))
    return {}
Q={'en':["pornography addiction","effects of pornography","anti-pornography movement","sex education","sexual health","human sexuality","sexual intercourse","pornography laws","NoFap","sexual abstinence","chastity","content-control software","internet censorship pornography","erectile dysfunction","sexually transmitted infection","puberty","sexual consent","sex therapy","sexual addiction","masturbation","prostitution law","human trafficking","sexual assault","child sexual abuse prevention","obscenity law","pornography industry","age verification pornography","revenge porn law","sexual orientation","contraception","reproductive health","rape statistics","sex differences","modesty religion","zina Islam","lust sin","compulsive sexual behaviour disorder","dopamine addiction","internet addiction disorder","feminist views on pornography","history of erotic depictions","Kinsey Reports","Masters and Johnson","sexual dysfunction","sexology","adolescent sexuality","religious views on pornography","Fight the New Drug","sexual revolution","censorship in film nudity"],
 'ar':["إدمان الإباحية","إباحية","تربية جنسية","صحة جنسية","جنسانية بشرية","جماع","قوانين الإباحية","عفة","زنا","غض البصر","حجب المواقع","ضعف الانتصاب","أمراض منقولة جنسيا","بلوغ","إدمان الجنس","استمناء","دعارة","اتجار بالبشر","اعتداء جنسي","تحرش جنسي","اغتصاب","منع الحمل","صحة إنجابية","علم الجنس","شهوة","توبة","إدمان الإنترنت","حياء","ثقافة جنسية","آثار الإباحية","رقابة على الإنترنت","زواج","طلاق","حمل","دورة شهرية","ختان","عقم","هرمونات جنسية","هوية جنسية","عذرية"]}
NEUTRAL=300
out=open(sys.argv[1],'w')
def pages(lang,titles,kind):
    for i in range(0,len(titles),20):
        d=api(lang,action='query',prop='extracts',explaintext=1,exlimit='max',titles='|'.join(titles[i:i+20]),exsectionformat='plain')
        # extracts returns only 1 full page per request unless exintro; loop individually when needed
        for p in d.get('query',{}).get('pages',[]):
            if p.get('extract'): out.write(json.dumps({'lang':lang,'kind':kind,'title':p['title'],'text':p['extract']},ensure_ascii=False)+'\n')
seen=set()
import itertools
for lang,q in [x for pair in itertools.zip_longest([('en',q) for q in Q['en']],[('ar',q) for q in Q['ar']]) for x in pair if x]:
    if True:
        d=api(lang,action='query',list='search',srsearch=q,srlimit=14,srnamespace=0)
        ts=[h['title'] for h in d.get('query',{}).get('search',[]) if h['title'] not in seen]
        seen.update(ts)
        for t in ts: pages(lang,[t],'about')
        print(lang,q,len(ts),flush=True)
for lang in Q:
    got=0
    while got<NEUTRAL:
        d=api(lang,action='query',generator='random',grnnamespace=0,grnlimit=20,prop='extracts',explaintext=1,exintro=1,exlimit='max')
        for p in d.get('query',{}).get('pages',[]):
            if len(p.get('extract',''))>300:
                out.write(json.dumps({'lang':lang,'kind':'neutral','title':p['title'],'text':p['extract']},ensure_ascii=False)+'\n'); got+=1
    print(lang,'neutral',got,flush=True)
