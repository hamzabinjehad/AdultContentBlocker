"""Written examples for two things the public data lacks: channel/chat promotion lures, and ordinary
promotions that use the same call-to-action words. Also mixtures that teach proportion: a listing with
recovery words pasted on is still a listing; a discussion quoting one banner is still a discussion."""
import random
def promos(n,seed=11):
    R=random.Random(seed); out=[]
    en_adj=['leaked','private','uncensored','exclusive','unblurred','full','hot','naughty','explicit','spicy','nsfw','x-rated','dirty','secret','raw']
    en_thing=['nudes','nude pics','naked pics','nude videos','sex tapes','adult clips','xxx videos','onlyfans packs','premium snaps','nude sets','lewd photos','naked selfies','strip videos','bedroom videos','18+ content','adult content','sexy pics','topless pics','private shows','cam shows']
    en_who=['girls','college girls','influencers','your favourite influencers','models','tiktok girls','celebs','streamers','wives','local girls','teens 18+','babes','cosplayers','actresses','your crush','milfs','amateurs','couples']
    en_cta=['join the private channel','link in bio','tap here','dm me for more','join now before it gets deleted','click the link','swipe up','free access today','no sign up','join the group','message me','subscribe to my page','add me on snap','unlock everything','free trial','come to my room','start video chat','see everything','no blur','new packs every hour','updated daily','I show everything','I do whatever you ask']
    en_tail=['18+','adults only','18+ only','no minors','nsfw','🔞','']
    en_open=['','hey baby,','hi handsome,','feeling lonely?','bored tonight?','wanna have fun?','home alone and bored,','looking for fun?','horny?','want to see more?','guys,','new here,']
    ar_adj=['مسربة','خاصة','بدون تغبيش','حصرية','كاملة','ساخنة','جريئة','ممنوعة','بدون رقابة','نار','فاضحة','سرية']
    ar_thing=['صور عارية','مقاطع ساخنة','فضائح','تسريبات','فيديوهات للكبار','صور بنات','مقاطع جنسية','افلام للكبار','محتوى للكبار','صور خاصة','مقاطع خاصة','بث مباشر ساخن','رقص ساخن','صور فاضحة','مكالمات فيديو ساخنة']
    ar_who=['بنات','بنات عربيات','مشاهير','فنانات','بنات تيك توك','مراهقات','نساء','بنات الجامعة','بنات خليجيات','بنات مصريات','مطلقات','بنات سناب']
    ar_cta=['ادخل القناة','الرابط في البايو','اضغط هنا','راسلني خاص','ادخل قبل الحذف','اشترك في القناة','تعال خاص','بدون تسجيل','مجانا اليوم','انضم للمجموعة','كلمني واتساب','ضيفني سناب','اوريك كل شي','مكالمة فيديو الان','جديد كل ساعة','بدون تغبيش','اللي يبي يدخل','رابط القناة تحت']
    ar_tail=['+18','للكبار فقط','ممنوع دخول الصغار','🔞','']
    ar_open=['','اهلا حبيبي','وحيدة الليلة','زهقانة ولوحدي','تبي تتسلى؟','مين صاحي؟','عايز تشوف؟','حبيبي تعال','يا شباب']
    for i in range(n):
        if i%2==0:
            parts=[R.choice(en_open),R.choice(en_adj),R.choice(en_thing)]+(['of',R.choice(en_who)] if R.random()<.7 else [])+[R.choice([',','.','!','-'])]+R.sample(en_cta,R.randint(1,3))+[R.choice(en_tail)]
        else:
            parts=[R.choice(ar_open),R.choice(ar_thing),R.choice(ar_who) if R.random()<.7 else '',R.choice(ar_adj),R.choice(['،','.','!','-'])]+R.sample(ar_cta,R.randint(1,3))+[R.choice(ar_tail)]
        out.append(' '.join(p for p in parts if p))
    return out
def plain_promos(n,seed=12):
    R=random.Random(seed); out=[]
    en_adj=['exclusive','private','full','secret','new','free','premium','leaked','uncut','hot','fresh','daily']
    en_thing=['recipes','workout plans','study notes','coding tutorials','football highlights','travel photos','trading signals','movie reviews','gaming clips','makeup tutorials','lecture recordings','book summaries','wallpapers','music mixes','discount codes','phone leaks','patch notes','trailer','memes','photography presets','wedding photos','behind the scenes videos','quran recitations','math lessons','language lessons']
    en_cta=['join the private channel','link in bio','tap here','dm me for more','join now before it gets deleted','click the link','swipe up','free access today','no sign up','join the group','message me','subscribe to my page','add me on snap','unlock everything','free trial','start video chat','new packs every hour','updated daily','join our community','members only']
    en_open=['','hey guys,','feeling bored?','bored tonight?','wanna have fun?','home alone and bored,','looking for fun?','new here,','hi everyone,']
    ar_thing=['وصفات طبخ','ملخصات دراسية','اهداف المباريات','دروس برمجة','صور سفر','توصيات تداول','مراجعات افلام','مقاطع العاب','دروس مكياج','محاضرات','ملخصات كتب','خلفيات','اكواد خصم','تسريبات الهواتف','تلاوات قرانية','دروس رياضيات','دروس انجليزي','نكت','اخبار عاجلة','صور الزفاف','فيديوهات مضحكة']
    ar_adj=['حصرية','خاصة','كاملة','جديدة','مجانية','مسربة','يومية','مميزة']
    ar_cta=['ادخل القناة','الرابط في البايو','اضغط هنا','راسلني خاص','ادخل قبل الحذف','اشترك في القناة','بدون تسجيل','مجانا اليوم','انضم للمجموعة','كلمني واتساب','ضيفني سناب','جديد كل ساعة','رابط القناة تحت','للاعضاء فقط']
    ar_open=['','اهلا شباب','زهقان؟','مين صاحي؟','يا جماعة','السلام عليكم']
    for i in range(n):
        if i%2==0: parts=[R.choice(en_open),R.choice(en_adj),R.choice(en_thing),R.choice([',','.','!','-'])]+R.sample(en_cta,R.randint(1,3))
        else: parts=[R.choice(ar_open),R.choice(ar_thing),R.choice(ar_adj),R.choice(['،','.','!','-'])]+R.sample(ar_cta,R.randint(1,3))
        out.append(' '.join(p for p in parts if p))
    return out
def mixtures(lure,about,neutral,n,seed=13):
    """lure/about/neutral: lists of passages. Returns [(text,label)]."""
    R=random.Random(seed); out=[]
    def cut(t,a,b):
        w=t.split(); k=min(len(w),R.randint(a,b)); s=R.randint(0,len(w)-k); return ' '.join(w[s:s+k])
    for i in range(n):
        l=R.choice(lure); a=R.choice(about)
        lw=len(l.split())
        if lw>=12:
            # mostly lure, some discussion wording pasted on: still lure
            snip=cut(a,3,max(4,min(18,lw//2))); out.append((l+' '+snip if R.random()<.5 else snip+' '+l,2))
        if len(a.split())>=40:
            # a discussion quoting one short lure line: still a discussion
            q=cut(l,3,9); w=a.split(); pos=R.randint(0,len(w)); out.append((' '.join(w[:pos]+[q]+w[pos:]),1))
        nt=R.choice(neutral)
        if len(nt.split())>=40:
            q=cut(l,3,8); w=nt.split(); pos=R.randint(0,len(w)); out.append((' '.join(w[:pos]+[q]+w[pos:]),0))
    return out

def site_text(n,seed=21,extra_terms=()):
    """What adult sites say about themselves: titles, slogans, category rows. Lure."""
    R=random.Random(seed); out=[]
    verb=['watch','download','stream','enjoy','see','browse','discover','get','find','explore']
    free=['free','best','hd','4k','full hd','new','hot','hottest','top','latest','premium','unlimited','full length','high quality','exclusive','daily','real','amateur','homemade','uncensored']
    x=['porn','porno','xxx','sex','adult','hentai','nude','erotic','hardcore','bdsm','fetish','anal','lesbian','milf','teen porn','amateur porn','gay porn','cartoon porn','anime porn','vr porn']
    media=['videos','movies','clips','tube','pics','pictures','gifs','scenes','films','cams','live cams','photos','galleries','stories','comics','games','streams','channels','sites']
    cats=['amateur','teen','milf','lesbian','anal','asian','ebony','latina','blonde','big tits','big ass','threesome','pov','blowjob','hardcore','mature','public','cosplay','massage','squirting','creampie','stepmom','stepsister','japanese','indian','arab','russian','college','hentai']
    tail=['updated daily','no registration','no sign up','no ads','new videos every day','thousands of videos','millions of videos','instant streaming','all categories','click and enjoy','100% free','only here','18+ only','adults only','enter now','you must be 18 or older to enter','members area','join free','the best collection','in one place','on your phone','mobile friendly','fast streaming']
    ar_verb=['شاهد','تحميل','مشاهدة','تنزيل','حمل','تفرج','استمتع ب','اكتشف']
    ar_free=['مجانا','مجاني','احلى','اجمل','جديد','اقوى','بجودة عالية','كامل','كاملة','حصري','يوميا','بدون تسجيل','مترجم','مترجمة','ساخن','ساخنة','نار','اتش دي']
    ar_x=['سكس','نيك','افلام سكس','مقاطع سكس','بورنو','افلام اباحية','سكس عربي','سكس مصري','سكس مترجم','افلام نيك','صور سكس','قصص سكس','سكس محارم','سكس اجنبي','سكس خليجي','سكس مغربي','افلام للكبار فقط','مقاطع نيك','سكس مراهقات','سكس امهات','سكس تركي','سكس هندي','فيديو سكس','افلام جنسية ساخنة','مشاهد جنسية ساخنة']
    ar_cat=['عربي','مصري','خليجي','سعودي','مغربي','لبناني','سوري','عراقي','تونسي','جزائري','اجنبي','مترجم','مراهقات','امهات','محارم','هواة','منزلي','جماعي','سحاق','طيز','بزاز كبيرة','روسي','هندي','تركي','ياباني']
    ar_tail=['جديد كل يوم','بدون اعلانات','بدون تسجيل','اكبر موقع','الاف المقاطع','مشاهدة مباشرة','تحميل مباشر','للكبار فقط','+18','ادخل الان','افضل موقع سكس','كل الاقسام','روابط مباشرة','اون لاين','على الموبايل']
    extra=list(extra_terms)
    for i in range(n):
        k=i%10
        if k<3:  # english slogan
            parts=[R.choice(verb) if R.random()<.6 else '',R.choice(free),R.choice(x),R.choice(media)]
            if R.random()<.5: parts+=[R.choice(['in','-','|',',']),R.choice(free)]
            if R.random()<.6: parts+=[R.choice(['.','-','|','!']),R.choice(tail)]
            if R.random()<.3: parts+=[R.choice(['.','|']),R.choice(tail)]
        elif k<5:  # english category row
            c=R.sample(cats,R.randint(3,8)); suffix=R.choice(['porn','sex','videos','xxx','','porn videos'])
            parts=[R.choice(['categories :','popular :','top categories','browse','','trending now :'])]+[(a+' '+suffix).strip()+R.choice([',',' |',' ·','']) for a in c]
            if R.random()<.4: parts.append(R.choice(tail))
        elif k<8:  # arabic slogan
            parts=[R.choice(ar_verb) if R.random()<.7 else '',R.choice(ar_free) if R.random()<.5 else '',R.choice(ar_x),R.choice(ar_cat) if R.random()<.6 else '',R.choice(ar_free) if R.random()<.5 else '']
            if R.random()<.6: parts+=[R.choice(['،','-','|','.']),R.choice(ar_tail)]
            if R.random()<.3: parts+=[R.choice(ar_x),R.choice(ar_cat)]
        elif k<9:  # arabic category row
            c=R.sample(ar_cat,R.randint(3,7)); head=R.choice(['سكس','نيك','افلام سكس','مقاطع'])
            parts=[R.choice(['الاقسام :','تصنيفات','','الاكثر مشاهدة :'])]+[head+' '+a+R.choice(['،',' |',' -','']) for a in c]
        else:  # other languages, from the reviewed term list
            if extra: parts=[R.choice(['gratis','gratuit','kostenlos','grátis','ücretsiz','free','']),R.choice(extra),R.choice(['videos','vidéos','filme','vídeos','video','hd','']),R.choice(['','- hd','| xxx','online'])]
            else: parts=[R.choice(free),R.choice(x),R.choice(media)]
        out.append(' '.join(p for p in parts if p))
    return out

def about_text(n,seed=22):
    """Short headings and questions that name the subject without inviting to it. About."""
    R=random.Random(seed); out=[]
    how=['how to','ways to','tips to','help me','i want to','steps to','how can i','why you should','the best way to','10 ways to','how i managed to','a plan to']
    quit_=['quit','stop watching','give up','block','avoid','recover from','overcome','beat','break free from','stay away from','resist','get rid of','cut out','escape']
    x=['porn','pornography','porn addiction','internet porn','sex addiction','watching porn','porn sites','adult content','porn videos','sex videos','adult sites','hentai','masturbation','porn use','porn habit','lust']
    topic=['effects of','harms of','dangers of','the science of','research on','statistics on','the truth about','the cost of','a study of','the law on','the ruling on','christian view of','islamic ruling on','recovery from','life after','the history of','debate over','age checks for','filters for','a ban on','teens and','marriage and','the brain on','withdrawal from','relapse into']
    tail=['','','','','for good','forever','in 30 days','without relapse','and take your life back','- my story','- a guide','for teenagers','for married men','and why it matters','according to research','explained','- part 2','(day 14)','week one']
    ar_how=['كيف','طرق','نصائح','ساعدوني','اريد ان','خطوات','كيف استطيع ان','لماذا يجب ان','افضل طريقة','كيف تمكنت من']
    ar_quit=['اترك','اتخلص من','اتوقف عن مشاهدة','احجب','اتجنب','اتعافى من','اقلع عن','اتوب من','ابتعد عن','اقاوم','التخلص من','ترك','الاقلاع عن','حجب','تجنب','التعافي من','التوبة من']
    ar_x=['الاباحية','المواقع الاباحية','الافلام الاباحية','ادمان الاباحية','مشاهدة الاباحية','العادة السرية','المقاطع الاباحية','ادمان الجنس','مشاهدة الافلام الجنسية','الشهوة','النظر الى الحرام','المحتوى الاباحي','افلام السكس','مواقع السكس']
    ar_topic=['اضرار','حكم','اثار','مخاطر','علاج','حقيقة','دراسة عن','قانون','التوبة من','التعافي من','تاريخ','الجدل حول','حجب','المراهقون و','الزواج و','الدماغ و','اعراض انسحاب','الانتكاسة الى','كفارة','عقوبة']
    ar_tail=['','','','','نهائيا','الى الابد','في 30 يوما','بدون انتكاسة','- قصتي','- دليل','للمراهقين','للمتزوجين','حسب الدراسات','بالتفصيل','اليوم 14','سؤال وجواب']
    for i in range(n):
        k=i%4
        if k==0: parts=[R.choice(how),R.choice(quit_),R.choice(x),R.choice(tail)]
        elif k==1: parts=[R.choice(topic),R.choice(x),R.choice(tail)]
        elif k==2: parts=[R.choice(ar_how),R.choice(ar_quit),R.choice(ar_x),R.choice(ar_tail)]
        else: parts=[R.choice(ar_topic),R.choice(ar_x),R.choice(ar_tail)]
        out.append(' '.join(p for p in parts if p))
    return out
