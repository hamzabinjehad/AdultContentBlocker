"""Self-contained reader and production packet, with the original untitled image keys."""
import html,base64,subprocess,zipfile,io,csv
from direction import *
from functools import lru_cache

esc=html.escape
@lru_cache(None)
def still(p,w=528):
    img=subprocess.check_output([FF,'-v','error','-i',p,'-vf',f'scale={w}:-2','-frames:v','1','-f','image2pipe','-c:v','mjpeg','-q:v','3','pipe:1'])
    return 'data:image/jpeg;base64,'+base64.b64encode(img).decode()
def timecode(t):
    return f'00:{int(t//60):02d}:{int(t%60):02d}:{round(t%1*24):02d}'
def shotCard(c):
    mode='HIGGSFIELD' if c.id in actions else 'EDIT'
    keys=keylist(c)
    image=still(fpath(keys[0]),440 if c.id not in (31,32,50) else 212)
    lines=f'<span class="by">{esc(c.role)}</span><strong>{esc(c.line)}</strong><span lang="ar" dir="rtl">{ar[c.id]}</span>' if c.line else '<span class="by">NO VOICE</span>'
    filestxt=' · '.join(map(fname,keys))
    return f"""<article id="s{c.id:02}" class="shot" dir="ltr" lang="en">
    <img alt="Shot {c.id}" src="{image}" loading="lazy" class="{'ui' if c.id in (31,32,50) else ''}">
    <div><small>{c.id:02} &nbsp; / &nbsp; {tc(c.start)} → {tc(c.end)} &nbsp; / &nbsp; {c.length:g}s</small>
    <div class="lines">{lines}</div>
    <p>{esc(c.action)}</p><p class="sound">{esc(c.sound)}</p>
    <details class="direction"><summary>{mode} &nbsp; · &nbsp; {'Motion prompt' if c.id in actions else 'Cut note'}</summary>
    <span class="files">{esc(filestxt)}</span><p class="prompt">{esc(prompt(c))}</p>
    <button class="copy">{'Copy prompt' if c.id in actions else 'Copy note'}</button>
    </details></div></article>"""

def part(n,info):
    a,b,title,name,key,body,dirn=info
    start,end=cuts[a-1].start,cuts[b-1].end
    return f"""<section id="ch{n}" class="scene">
    <div class="spread">
    <figure><img alt="{esc(title)}" src="{still(fpath(key),816)}"><figcaption dir="ltr">{n:02} &nbsp; / &nbsp; {esc(name)} <span>{tc(start)} — {tc(end)}</span></figcaption></figure>
    <div><small>المشهد &nbsp; {n:02}</small><h2>{esc(title)}</h2><p>{esc(body)}</p><aside>{esc(dirn)}</aside></div>
    </div>
    <details class="chapter"><summary>اللقطات والحوار &nbsp; · &nbsp; <bdi>{a:02} – {b:02}</bdi></summary>
    {''.join(shotCard(c) for c in cuts[a-1:b])}</details></section>"""

def renderBook():
    css=(HERE/'book.css').read_text()
    poster=still(HERE/'Five-Minutes-poster.png',1540)
    nav=''.join(f'<a href="#ch{i}">{i:02}</a>' for i in range(1,9))
    return f"""<!doctype html><html dir="rtl" lang="ar"><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width,initial-scale=1">
    <title>خمس دقائق فقط — Unlure · Five Minutes</title><style>{css}</style></head>
    <body><header id="top" dir="ltr"><b>Unlure</b><span>STORY &nbsp; / &nbsp; 01–08</span><nav>{nav}</nav><a href="#notes">المراجع</a></header>
    <main>
    <img class="poster" src="{poster}" alt="Five Minutes · 五分だけ">
    <div class="intro">
    <div><small dir="ltr">UNLURE &nbsp; / &nbsp; 02:46 &nbsp; / &nbsp; 24 FPS</small><h1>خمس دقائق فقط</h1></div>
    <div><p>يحاول طالب عمارة أن يصلح جسرًا مكسورًا، ويخفي عن الجميع سبب غيابه عن عرض مشروعه. في ورشة صغيرة، يتعلّم أن يترك يده ترتاح.</p>
    <p class="sub">قصة مصوّرة من ثمانية مشاهد. افتح كل مشهد لقراءة الحوار بالإنجليزية وترجمته العربية وتعليمات التحريك. اللقطات الخمسون مرتّبة بحسب توقيت الفيلم.</p>
    <button id="all">عرض كل اللقطات</button> <a class="en" href="#studio">Higgsfield guide ↙</a></div>
    </div>
    {''.join(part(i,t) for i,t in enumerate(parts,1))}
    <section id="studio" dir="ltr" lang="en" class="notes"><small>PRODUCTION &nbsp; / &nbsp; ENGLISH</small><h2>From drawings to motion</h2>
    <div class="grid"><div><h3>First pass</h3><p>Begin with <a class="jump" href="#s47">47 · Ren’s reply</a>. Load smile1.png through smile4.png as separate references, in that order. Use Seedance 2.5 multimodal reference mode at 16:9. Start at 720p where available. Choose the shortest duration that covers 3.5 seconds and trim the take to the cut. Review the eyes, jaw, hand and background bridge before generating more.</p>
    <p>Then prioritize <a class="jump" href="#s01">01 · tap</a>, <a class="jump" href="#s20">20 · breakdown</a>, <a class="jump" href="#s24">24 · Ito</a> and <a class="jump" href="#s33">33–34 · breath</a>. Shots 33 and 34 share a single five-second performance. Use the same tap take in 01, 19 and 30. The full edit has 38 motion prompts and 12 editorial notes.</p></div>
    <div><h3>Performance and sound</h3><p>Ren, 24, narrates to one friend. Keep his voice ordinary in the opening. Let the first real pause fall before he asks for help. Emi, 25, is hurt by doing their joint work alone. Her line about the railings is a practical condition for trusting him again. Ito, 70, answers while working. Save his smile for the clamp.</p>
    <p>Keep dialogue, type, logo and UI out of generated footage. Record the English lines against the 39 timed cues. Use the same dry metal sound at 01:26.5 and 01:45. Lose the score briefly under the exhale. The two preview cuts contain captioned dialogue, original music and guide effects.</p></div></div>
    <p class="sub">The install bar is a story graphic. The closed-page and breathing shots use the product artwork. Confirm the release build and availability before a public call to download. The current Unlure brief schedules Android and Mac for 1 January 2027.</p>
    <a target="_blank" rel="noopener" href="https://higgsfield.ai/enterprise-help-center/platform/seedance-prompt-guides">Seedance reference guide ↗</a> &nbsp;
    <a target="_blank" rel="noopener" href="https://higgsfield.ai/creator-hub/help-center/ai-models/how-do-i-use-seedance">Higgsfield settings ↗</a></section>
    <section id="notes" class="notes"><small>البحث والمراجع</small><h2>لماذا نُري الطريق المضيء؟</h2>
    <div class="grid"><div><h3>الرغبة والمتعة</h3>
    <p>قارنت <a href="https://pubmed.ncbi.nlm.nih.gov/28409565/">دراسة تصوير دماغي</a> ٢٨ رجلًا طلبوا المساعدة بسبب صعوبة التحكم في المشاهدة بـ٢٤ رجلًا آخرين. ظهر فرق عند الإشارات التي تسبق الصور، ولم يظهر الفرق نفسه عند عرض الصور. لهذا اخترنا نقرة المصباح. الطريق المضيء اجتهاد فني، والدراسة لا تثبت موت خلايا الدماغ.</p>
    <h3>لماذا حزن رين؟</h3><p>وجدت <a href="https://pubmed.ncbi.nlm.nih.gov/40483829/">دراسة تابعت ٤٣٦٣ بالغًا عامًا كاملًا</a> ارتباطًا بين الاستخدام الإشكالي والضيق النفسي عند مقارنة الأشخاص. لا يمكننا افتراض أن المشاهدة تسبّب الاكتئاب لكل إنسان. لذلك نجد رين أحيانًا وحيدًا قبل أن يفتح الهاتف، ثم نرى ما يؤلمه حين يُخلف وعده.</p></div>
    <div><h3>دور الحجب</h3>
    <p>تذكر <a href="https://www.mayoclinic.org/diseases-conditions/compulsive-sexual-behavior/diagnosis-treatment/drc-20360453">مايو كلينك</a> برامج حجب المواقع ضمن وسائل تساعد على وضع حدود. هذه إشارة عامة إلى نوع الأداة. لم تختبر الدراسات المذكورة تطبيق Unlure. نجاح رين وعلاقته بإيمي أحداث في قصته. من يجد صعوبة مستمرة تؤثر في حياته يمكنه طلب المساعدة من مختص.</p>
    <h3>المرجع السينمائي</h3>
    <p>في <a href="https://www.youtube.com/watch?v=HUngLgGRJpo" dir="ltr">Nuggets</a> تتغيّر دلالة الفعل مع تكراره. أخذنا مبدأ التكرار واخترنا حركة الإصبع والجسر والمشبك لهذه القصة. راجعنا أيضًا <a href="https://www.youtube.com/@dayonefilmsofficial" dir="ltr">Day One Films</a> لدراسة عنوان مباشر لفيلم قصير عن الموضوع. أرقام المشاهدة السابقة لا تضمن انتشار فيلم جديد.</p></div></div></section>
    <footer dir="ltr"><b>Five Minutes</b><a href="#top">↑ &nbsp; العودة إلى البداية</a></footer>
    </main>
    <script>
    document.querySelectorAll('.copy').forEach(button=>button.onclick=async()=>{{
      let node=button.parentElement.querySelector('.prompt'),msg=button.innerText
      try{{await navigator.clipboard.writeText(node.textContent);button.innerText='Copied'}}
      catch(e){{let range=document.createRange(),sel=window.getSelection();range.selectNodeContents(node);sel.removeAllRanges();sel.addRange(range);button.innerText=document.execCommand('copy')?'Copied':'Selected · press Copy'}}
      setTimeout(()=>button.innerText=msg,1800)
    }})
    let all=document.querySelector('#all')
    all.onclick=()=>{{
      let elements=[...document.querySelectorAll('.chapter')],mode=elements.some(n=>!n.open)
      elements.forEach(n=>n.open=mode)
      all.textContent=mode?'إخفاء اللقطات':'عرض كل اللقطات'
    }}
    document.querySelectorAll('.jump').forEach(a=>a.onclick=()=>{{
      let el=document.querySelector(a.getAttribute('href'))
      el.closest('.chapter').open=true
      el.querySelector('details').open=true
    }})
    </script></body></html>"""
if __name__=='__main__':(HERE/'Five-Minutes.html').write_text(renderBook())

