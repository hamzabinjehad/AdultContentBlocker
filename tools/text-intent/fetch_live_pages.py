import json,re,sys,urllib.request,html,concurrent.futures as cf
from html.parser import HTMLParser
URLS="""https://www.yourbrainonporn.com/
https://www.yourbrainonporn.com/rebooting-porn-use-faqs/
https://fightthenewdrug.org/get-the-facts/
https://fightthenewdrug.org/how-porn-can-become-addictive/
https://nofap.com/
https://nofap.com/porn-addiction/
https://www.covenanteyes.com/blog/how-to-quit-porn/
https://en.wikipedia.org/wiki/Pornography_addiction
https://en.wikipedia.org/wiki/Pornography
https://en.wikipedia.org/wiki/Sex_education
https://en.wikipedia.org/wiki/Human_sexual_activity
https://ar.wikipedia.org/wiki/إباحية
https://ar.wikipedia.org/wiki/تربية_جنسية
https://ar.wikipedia.org/wiki/إدمان_الإباحية
https://www.mayoclinic.org/diseases-conditions/compulsive-sexual-behavior/symptoms-causes/syc-20360434
https://www.nhs.uk/live-well/sexual-health/
https://www.plannedparenthood.org/learn/sex-pleasure-and-sexual-dysfunction/sex-and-pleasure/porn
https://www.psychologytoday.com/us/basics/porn-addiction
https://www.addictioncenter.com/behavioral-addictions/porn-addiction/
https://www.healthline.com/health/pornography-addiction
https://www.webmd.com/sex/porn-addiction-possible
https://islamqa.info/en/answers/39744
https://islamqa.info/ar/answers/39744
https://islamqa.info/ar/answers/20068
https://www.islamweb.net/ar/fatwa/3605/
https://aboutislam.net/counseling/ask-about-islam/can-get-rid-pornography-addiction/
https://www.goodreads.com/book/show/22665671-your-brain-on-porn
https://www.gutenberg.org/files/1342/1342-h/1342-h.htm
https://www.bbc.com/news
https://www.aljazeera.net/
https://www.theguardian.com/international
https://www.bbc.com/news/technology
https://old.reddit.com/r/NoFap/
https://old.reddit.com/r/pornfree/
https://old.reddit.com/r/books/
https://stackoverflow.com/questions
https://github.com/explore
https://www.imdb.com/chart/top/
https://www.amazon.com/Your-Brain-Porn-Pornography-Addiction/dp/099316160X
https://www.apa.org/monitor/2014/04/pornography
https://www.commonsensemedia.org/articles/how-to-talk-to-kids-about-pornography
https://www.verywellmind.com/what-is-porn-addiction-22136
https://mawdoo3.com/أضرار_الأفلام_الإباحية
https://www.aljazeera.net/health/
https://sunnah.com/
https://quran.com/24
https://www.khanacademy.org/
https://www.youtube.com/
https://www.pinterest.com/ideas/
https://medium.com/tag/addiction""".split()
class T(HTMLParser):
    BLOCK={'p','div','li','br','h1','h2','h3','h4','h5','tr','td','section','article','ul','ol','a','span' }
    def __init__(s): super().__init__(); s.out=[]; s.skip=0; s.title=''; s.in_title=False; s.meta=''; s.h=[]; s.in_h=False
    def handle_starttag(s,tag,attrs):
        if tag in('script','style','noscript','template','svg'): s.skip+=1
        if tag=='title': s.in_title=True
        if tag in('h1','h2'): s.in_h=True; s.h.append('')
        if tag=='meta':
            a=dict(attrs)
            if a.get('name')=='description' or a.get('property')=='og:description': s.meta+=' '+(a.get('content') or '')
        if tag in('p','div','li','br','h1','h2','h3','h4','tr','section','article'): s.out.append('\n')
    def handle_endtag(s,tag):
        if tag in('script','style','noscript','template','svg') and s.skip: s.skip-=1
        if tag=='title': s.in_title=False
        if tag in('h1','h2'): s.in_h=False
        if tag in('p','div','li','h1','h2','h3','h4','tr'): s.out.append('\n')
    def handle_data(s,d):
        if s.in_title: s.title+=d
        elif not s.skip:
            s.out.append(d)
            if s.in_h and s.h: s.h[-1]+=d
def get(u):
    try:
        q=urllib.request.Request(urllib.parse.quote(u,safe=':/?=&%'),headers={'User-Agent':'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15','Accept-Language':'en,ar;q=0.8'})
        raw=urllib.request.urlopen(q,timeout=25).read(3_000_000).decode('utf8','ignore')
        t=T(); t.feed(raw); body=re.sub(r'[ \t\r\f]+',' ',''.join(t.out)); body=re.sub(r'\n\s*\n+','\n',body).strip()
        return u,{'label':'benign','src':'real','zones':{'title':t.title.strip()[:2000],'meta':t.meta.strip()[:2000],'heading':'\n'.join(x.strip() for x in t.h[:40])[:4000],'body':body[:200000]}}
    except Exception as e: return u,str(e)[:80]
import urllib.parse
pages={}
with cf.ThreadPoolExecutor(8) as ex:
    for u,r in ex.map(get,URLS):
        if isinstance(r,dict) and len(r['zones']['body'].split())>40: pages[u]=r; print('ok  ',len(r['zones']['body'].split()),u)
        else: print('FAIL',r if isinstance(r,str) else 'short',u)
json.dump(pages,open('data/real_pages.json','w'),ensure_ascii=False); print(len(pages),'pages')
