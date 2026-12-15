import json,re
v1=open('src/v1-src.html').read()
css=v1[v1.index('<style>')+7:v1.index('</style>')].split('\n')
keep=[l for i,l in enumerate(css,1) if i<=26 or i>=86]   # page + phone chrome, then say/zone/tray/week/panel/cards
keep=[l for l in keep if not l.startswith('.jar') and '@media(prefers-reduced-motion' not in l]
T=json.load(open('j/t.json'))
JAR_CSS=r'''
/* the one jar: base, plant, glass. Sizes are all in % of the jar, so it is the same at any size */
.jw{position:relative;width:100%;aspect-ratio:1/1.09;--tx:0;--ty:0}
.jar{position:absolute;left:0;right:0;bottom:0;aspect-ratio:1}
.jar>*{position:absolute;pointer-events:none}
.cone{left:50%;top:-12%;width:86%;height:96%;translate:-50% 0;background:radial-gradient(50% 60% at 50% 12%,var(--cone,rgba(255,206,120,.20)),transparent 72%)}
.floor{left:50%;top:90%;width:92%;height:16%;translate:-50% -50%;border-radius:50%;background:radial-gradient(closest-side,var(--fl,rgba(255,200,110,.20)),transparent)}
.foot{left:50%;top:90.4%;width:54%;height:5%;translate:-50% -50%;border-radius:50%;background:radial-gradient(closest-side,rgba(0,0,0,.8),transparent)}
.base{inset:0;width:100%;height:100%;filter:brightness(calc(var(--br,1)*1.12)) saturate(1.05)}
.shade{left:50%;top:67.5%;width:20%;height:4.5%;translate:-50% -40%;border-radius:50%;background:radial-gradient(closest-side,rgba(8,5,2,.55),transparent);transition:width 1s}
.plant{max-width:none;opacity:0;filter:brightness(var(--br,1));transition:opacity .6s ease,transform 1.3s cubic-bezier(.2,.9,.25,1.12),rotate .9s cubic-bezier(.3,1.4,.5,1),filter .9s;will-change:transform,opacity;translate:calc(var(--tx)*-.08%) 0}
.plant.on{opacity:1}
.plant.on.live{animation:sway 7s ease-in-out infinite}
.plant.on.droop{animation:none;rotate:8deg;filter:saturate(.5) brightness(.7)}
@keyframes sway{0%,100%{rotate:-.8deg}50%{rotate:.8deg}}
.seedl{left:50%;top:38%;width:5.4%;aspect-ratio:.74;translate:-50% -50%;border-radius:50% 50% 50% 50%/62% 62% 38% 38%;background:radial-gradient(circle at 38% 28%,#fffbe6,#f2d48a 42%,#b0802c 100%);box-shadow:0 0 calc(10px + var(--g,0)*30px) calc(2px + var(--g,0)*9px) rgba(255,220,140,calc(.4 + var(--g,0)*.55));opacity:0;transition:opacity .4s,top .7s cubic-bezier(.3,1.5,.5,1),scale .7s}
.seedl.hover{opacity:1;animation:bob 2.6s ease-in-out infinite}
.seedl.sink{opacity:0;top:66%;scale:.4;animation:none;transition:opacity .5s .35s,top .6s cubic-bezier(.5,0,.8,.4),scale .6s}
@keyframes bob{0%,100%{translate:-50% -50%}50%{translate:-50% -64%}}
.ring{left:50%;top:38%;width:24%;aspect-ratio:1;translate:-50% -50%;opacity:0;transition:opacity .25s}
.ring.on{opacity:1}
.ring circle{fill:none;stroke-width:3}.ring .tr{stroke:rgba(245,227,179,.16)}
.ring .pr{stroke:var(--goldp);stroke-linecap:round;stroke-dasharray:289;stroke-dashoffset:289;transform:rotate(-90deg);transform-origin:50% 50%;filter:drop-shadow(0 0 4px rgba(245,227,179,.7))}
.fx{inset:-10% 0 0 0;overflow:hidden}.fx i{position:absolute}
.glass{left:28.15%;top:-5.1%;width:43.7%;aspect-ratio:470/889;transition:translate 1.15s cubic-bezier(.3,.1,.2,1),opacity 1.1s;transform-origin:50% 95%}
.glass.up{translate:0 -42%;opacity:.5}
.glass.thump{animation:thump .55s cubic-bezier(.3,1.6,.5,1)}
@keyframes thump{0%{scale:1 1}35%{scale:1.025 .975}65%{scale:.99 1.012}100%{scale:1 1}}
.glass.shake{animation:shake .45s linear}
@keyframes shake{0%,100%{translate:0 0}20%{translate:-2.5% 0}40%{translate:2% .3%}60%{translate:-1.4% 0}80%{translate:.8% 0}}
.glass>*{position:absolute;inset:0;width:100%;height:100%}
.dome{filter:brightness(var(--gb,1))}
.m{-webkit-mask:linear-gradient(#000,#000) center/86% 90% no-repeat;mask:linear-gradient(#000,#000) center/86% 90% no-repeat;border-radius:50% 50% 4% 4%/27% 27% 2% 2%;overflow:hidden}
.spec{background:linear-gradient(100deg,transparent 30%,var(--sp,rgba(255,244,214,.16)) 43%,rgba(255,255,255,.02) 50%,transparent 58%) no-repeat;background-size:260% 100%;background-position:calc(50% + var(--tx)*2.4%) 0;mix-blend-mode:screen;transition:background-position .5s ease-out}
.sheen{background:linear-gradient(105deg,transparent 42%,rgba(255,250,230,var(--sa,.5)) 50%,transparent 58%) no-repeat;background-size:320% 100%;background-position:130% 0;mix-blend-mode:screen}
.sheen.go{animation:sheen 1.25s ease-in-out}
@keyframes sheen{from{background-position:130% 0}to{background-position:-30% 0}}
.fog{background:radial-gradient(34% 20% at var(--fx,50%) var(--fy,45%),rgba(235,240,245,.36),rgba(235,240,245,.1) 60%,transparent 100%);opacity:0;transition:opacity 3.2s ease;filter:blur(3px)}
.fog.on{opacity:1;transition:opacity .9s ease}
.drop{position:absolute;width:3.6%;aspect-ratio:.8;border-radius:50%/42% 42% 58% 58%;background:radial-gradient(circle at 35% 30%,rgba(255,255,255,.95),rgba(255,236,190,.28) 38%,rgba(255,255,255,.05) 70%);box-shadow:inset 0 -1px 1px rgba(255,255,255,.35),0 1px 2px rgba(0,0,0,.4);opacity:0}
.drop.on{animation:pop .7s cubic-bezier(.3,1.6,.5,1) forwards var(--pd,0s),run var(--rt,16s) linear infinite var(--rd,3s)}
@keyframes pop{from{opacity:0;scale:.3}to{opacity:1;scale:1}}
@keyframes run{0%,84%{translate:0 0;opacity:1}96%{translate:0 700%;opacity:.5}97%,100%{translate:0 700%;opacity:0}}
.cr{overflow:visible}
.cr path{fill:none;stroke:rgba(255,255,255,.92);stroke-width:.8;stroke-linecap:round;stroke-linejoin:round;stroke-dasharray:60;stroke-dashoffset:60;filter:drop-shadow(0 0 1px #fff);transition:stroke 1.4s,filter 1.4s,stroke-width 1.4s}
.cr path.on{stroke-dashoffset:0;transition:stroke-dashoffset .28s ease-out,stroke 1.4s,filter 1.4s,stroke-width 1.4s}
.cr path.gold{stroke:#f2d48a;stroke-width:1.1;filter:drop-shadow(0 0 2px rgba(255,214,120,.95))}
.wash,.nightv{inset:-10% 0 0 0;-webkit-mask-image:radial-gradient(closest-side,#000 55%,transparent 100%);mask-image:radial-gradient(closest-side,#000 55%,transparent 100%)}
.wash{background:var(--wash,transparent);mix-blend-mode:soft-light}
.nightv{background:radial-gradient(circle at 50% 42%,rgba(20,30,80,0),rgba(4,8,30,.7));opacity:var(--nt,0)}
.fly{width:1.3%;aspect-ratio:1;border-radius:50%;background:radial-gradient(circle,#fff3c4,#e3c27a 50%,transparent 72%);opacity:0;visibility:hidden;animation:drift var(--d) ease-in-out infinite alternate,tw 3.2s ease-in-out infinite}
.night .fly{visibility:visible}
@keyframes drift{to{translate:var(--dx) var(--dy)}}
@keyframes tw{0%,100%{opacity:.1}50%{opacity:.95}}
.seal{left:50%;top:73%;width:45%;height:9.5%;translate:-50% -50%;border-radius:50%;opacity:0}
.seal.go{animation:seal 1.3s ease-out}
@keyframes seal{0%{opacity:1;box-shadow:0 0 14px 3px rgba(255,226,150,.95),inset 0 0 10px 2px rgba(255,226,150,.8)}100%{opacity:0;box-shadow:0 0 60px 26px rgba(255,226,150,0),inset 0 0 0 0 rgba(255,226,150,0)}}
.leaf{width:1.8%;aspect-ratio:1.5;border-radius:70% 0 70% 0;background:var(--c);opacity:0;animation:fall var(--t) ease-in forwards}
@keyframes fall{0%{opacity:0;translate:0 0;rotate:0deg}12%{opacity:.95}85%{opacity:.9}100%{opacity:0;translate:var(--x) var(--y);rotate:var(--r)}}
.wd{width:.9%;aspect-ratio:.55;border-radius:50%/30% 30% 70% 70%;background:linear-gradient(rgba(255,255,255,.2),rgba(200,230,255,.95));animation:rain .55s ease-in forwards}
@keyframes rain{0%{opacity:0;translate:0 0}15%{opacity:1}100%{opacity:.9;translate:0 var(--y)}}
.puff{width:1.6%;aspect-ratio:1;border-radius:50%;background:#5a3d22;animation:puff .7s ease-out forwards}
@keyframes puff{0%{opacity:.9;translate:0 0}100%{opacity:0;translate:var(--x) var(--y);scale:.4}}
.spark{width:1.8%;aspect-ratio:1;border-radius:50%;background:radial-gradient(circle,#fff6d6,#e3c27a 55%,transparent 70%);left:50%;top:48%;opacity:0;animation:spk 1.4s ease-out forwards}
@keyframes spk{0%{opacity:0;translate:0 0;scale:.4}15%{opacity:1}100%{opacity:0;translate:var(--x) var(--y);scale:1.2}}
.rip{width:4%;aspect-ratio:1;border-radius:50%;border:1px solid rgba(255,240,200,.8);translate:-50% -50%;animation:rip .7s ease-out forwards}
@keyframes rip{from{scale:.3;opacity:.9}to{scale:4;opacity:0}}
.swell{left:50%;top:60%;width:40%;aspect-ratio:1;translate:-50% -50%;border-radius:50%;background:radial-gradient(circle,rgba(255,232,160,.6),rgba(255,232,160,0) 66%);animation:swell 1.6s ease-out forwards}
@keyframes swell{0%{scale:.3;opacity:0}30%{opacity:1}100%{scale:1.5;opacity:0}}
.mote{width:1.1%;aspect-ratio:1;border-radius:50%;background:#ffe9a8;box-shadow:0 0 6px 1px rgba(255,226,150,.9);animation:mote var(--t) ease-out forwards}
@keyframes mote{0%{opacity:0;translate:0 0}20%{opacity:1}100%{opacity:0;translate:var(--x) var(--y)}}
.breath{left:50%;top:44%;width:26%;aspect-ratio:1;translate:-50% -50%;border-radius:50%;border:1.5px solid rgba(255,232,170,.9);box-shadow:0 0 18px rgba(255,226,150,.5),inset 0 0 18px rgba(255,226,150,.25);animation:breath 2.6s ease-in-out forwards}
@keyframes breath{0%{scale:.4;opacity:0}20%{opacity:1}70%{scale:2.2;opacity:.9}100%{scale:2.5;opacity:0}}
.jw.m-ground .base,.jw.m-ground .glass,.jw.m-ground .seal,.jw.m-ground .shade{display:none}
.jw.m-ground .foot{top:84.5%;width:52%;height:7%}
.jw.m-ground .floor{top:83%;width:100%;height:24%}
.jw.m-ground .seedl.sink{top:76%}
.grove{inset:0}.grove img{position:absolute;max-width:none;filter:brightness(calc(var(--br,1)*.6)) saturate(.85);transition:opacity .9s;opacity:0}.grove img.on{opacity:1}
.jw:not(.m-ground) .grove,.jw:not(.m-ground) .pring,.jw:not(.m-ground) .plot{display:none}
.plot{left:50%;top:80.6%;width:26%;height:6.5%;translate:-50% -50%;border-radius:50%;background:radial-gradient(closest-side,#4a3320,#2c1d12 62%,transparent);opacity:0;transition:opacity .6s}
.jw.empty .plot{opacity:1}
.pring{left:50%;top:80.6%;width:58%;height:15.6%;translate:-50% -50%;overflow:visible;transition:opacity .8s}
.pring ellipse{fill:none;stroke:#f2d48a;stroke-width:1.5;stroke-linecap:round;opacity:.5;stroke-dasharray:18.4 81.6;filter:drop-shadow(0 0 3px rgba(255,214,120,.85));transition:opacity .5s,stroke .6s,stroke-width .6s;animation:ringb 4s ease-in-out infinite}
@keyframes ringb{50%{opacity:.72}}
.pring ellipse.off{opacity:.07;animation:none}
.pring ellipse.cut{opacity:.07;animation:flick .5s steps(2) 3}
@keyframes flick{50%{opacity:.5}}
.pring ellipse.hot{stroke:#fff3c8;stroke-width:2.8;opacity:1;animation:none}
.pring circle{fill:#fff6d6;opacity:0;filter:drop-shadow(0 0 4px #ffd978);transition:opacity .6s}
.pring.knot circle{opacity:1}
.snow{width:1%;aspect-ratio:1;border-radius:50%;background:#fff;opacity:0;animation:snow var(--t) linear forwards}
@keyframes snow{0%{opacity:0;translate:0 0}10%{opacity:.9}90%{opacity:.8}100%{opacity:0;translate:var(--x) var(--y)}}
.grovec{position:absolute;left:0;right:0;bottom:26px;text-align:center;font-size:13.5px;color:var(--dim)}.grovec b{color:var(--goldp);font-weight:500}
.phone .say{top:64%}.phone .zone{top:74%;height:14%}
.gband{display:none;left:50%;top:80.6%;width:50%;height:13.5%;translate:-50% -50%;border-radius:50%;border:2px solid #f2d48a;box-shadow:0 0 12px rgba(255,214,120,.8),inset 0 0 10px rgba(255,214,120,.35);opacity:0;scale:.6;transition:opacity .8s,scale .9s cubic-bezier(.3,1.5,.5,1)}
.gband.on{opacity:1;scale:1}
/* phone */
.phone .jw{position:absolute;left:3%;width:94%;top:6.5%}
.dimmer{position:absolute;inset:0;background:#000;opacity:0;pointer-events:none;transition:opacity .25s;z-index:3}
.dimmer.on{opacity:.45}
.say{top:63%}.zone{top:72.5%;height:14%}
.tray button img{height:38px;width:38px}
.flyer{transition:left 1.35s cubic-bezier(.45,0,.55,1),top 1.35s cubic-bezier(.5,-.9,.75,1),width 1.35s,height 1.35s,opacity .5s;filter:drop-shadow(0 0 10px rgba(255,226,150,.6))}
.trail{position:absolute;z-index:8;width:5px;height:5px;border-radius:50%;background:#ffe9a8;box-shadow:0 0 8px 2px rgba(255,226,150,.8);pointer-events:none;animation:trail .9s ease-out forwards}
@keyframes trail{to{opacity:0;scale:.2;translate:0 10px}}
.week img{transform-origin:50% 100%;animation:sway 6s ease-in-out infinite;filter:none}
.week div:nth-child(2n) img{animation-delay:-2s}.week div:nth-child(3n) img{animation-delay:-4s}
/* the same jar on other pages */
.pages{display:grid;grid-template-columns:repeat(auto-fit,minmax(210px,1fr));gap:14px;margin-top:22px}
.pg{background:#060405;border:1px solid var(--line);border-radius:24px;padding:16px 16px 18px;display:flex;flex-direction:column;align-items:center;min-height:300px}
.pg small{align-self:flex-start;font-size:11px;letter-spacing:.14em;text-transform:uppercase;color:var(--gold)}
.pg b{font:600 19px Fraunces,Georgia,serif;margin-top:auto;text-align:center}
.pg span{color:var(--dim);font-size:13.5px;text-align:center}
.pg .jw{margin:8px 0 6px}
.row3{display:flex;align-items:center;gap:12px;width:100%;margin-top:auto;border:1px solid var(--line);border-radius:18px;padding:8px 14px 8px 6px}
.row3 .jw{width:64px;margin:0;flex:none}.row3 b{margin:0;font-size:16px;text-align:left}.row3 span{text-align:left;display:block}
.wid{width:150px;aspect-ratio:1;border-radius:30px;background:linear-gradient(#1a1610,#0c0a07);border:1px solid #2c261c;margin:auto 0 0;padding:8px 12px 10px;display:flex;flex-direction:column;align-items:center}
.wid .jw{width:84px;margin:0}.wid b{margin:0;font-size:17px}
.parts{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px;margin-top:22px;max-width:640px}
.parts figure{margin:0;background:#060405;border:1px solid var(--line);border-radius:20px;padding:12px;text-align:center}
.parts img{height:130px;width:100%;object-fit:contain}
.parts figcaption{font-size:13.5px;color:var(--dim);margin-top:6px}.parts figcaption b{display:block;color:var(--ink);font:600 17px Fraunces,Georgia,serif}
@media(prefers-reduced-motion:reduce){.plant.on.live,.fly,.seedl.hover,.drop.on,.week img,.sheen.go{animation:none}.drop.on{opacity:1}.plant,.glass{transition-duration:.2s}}
'''
JAR_HTML='''<div class="jar"><div class="cone"></div><div class="floor"></div><div class="foot"></div>
<img class="base" src="j/base.webp" alt=""><div class="shade"></div><div class="grove"></div><div class="plot"></div>
<svg class="pring" viewBox="0 0 200 54"><ellipse cx="100" cy="27" rx="98" ry="25" pathLength="100" stroke-dashoffset="-0.8"/><ellipse cx="100" cy="27" rx="98" ry="25" pathLength="100" stroke-dashoffset="-20.8"/><ellipse cx="100" cy="27" rx="98" ry="25" pathLength="100" stroke-dashoffset="-40.8"/><ellipse cx="100" cy="27" rx="98" ry="25" pathLength="100" stroke-dashoffset="-60.8"/><ellipse cx="100" cy="27" rx="98" ry="25" pathLength="100" stroke-dashoffset="-80.8"/><circle cx="69.7" cy="50.8" r="3.4"/></svg>
<img class="plant pa" alt=""><img class="plant pb" alt=""><i class="seedl"></i>
<svg class="ring" viewBox="0 0 100 100"><circle class="tr" cx="50" cy="50" r="46"/><circle class="pr" cx="50" cy="50" r="46"/></svg>
<div class="fx fxa"></div>
<div class="glass"><img class="dome" src="j/dome.webp" alt=""><div class="spec m"></div><div class="fog m"></div><div class="sheen m"></div><div class="dew"></div>
<svg class="cr" viewBox="0 0 100 189"><g data-c="0"><path d="M84 70l-8 9 5 8-11 10 4 10-7 8"/><path d="M81 87l8 5"/><path d="M70 97l-9-1"/></g><g data-c="1"><path d="M17 56l7 11-5 8 10 9-3 10"/><path d="M19 75l-8 3"/><path d="M29 84l8-2"/></g><g data-c="2"><path d="M66 30l-7 9 6 7-8 10"/><path d="M65 46l9 2"/></g></svg></div>
<div class="wash"></div><div class="nightv"></div>
<i class="fly" style="left:16%;top:38%;--d:7s;--dx:18px;--dy:-22px"></i><i class="fly" style="left:84%;top:30%;--d:9s;--dx:-20px;--dy:16px;animation-delay:-2s,-1s"></i><i class="fly" style="left:80%;top:60%;--d:8s;--dx:14px;--dy:-18px;animation-delay:-4s,-2s"></i><i class="fly" style="left:14%;top:64%;--d:10s;--dx:22px;--dy:-10px;animation-delay:-1s,-.5s"></i>
<div class="seal"></div><div class="fx fxb"></div></div>'''
body=open('tools/body6.html').read().replace('<!--JAR-->',JAR_HTML)
js=open('tools/app6.js').read().replace('/*T*/',json.dumps(T)).replace('/*JARHTML*/',json.dumps(JAR_HTML))
head=v1[:v1.index('<style>')]
head=head.replace('A design mockup for the Unlure app: the bell jar, the trees and the planting, shown as a working phone prototype.','A design mockup for the Unlure app: one bell jar built in layers (stone base, growing tree, glass dome) and shown at every size the app uses.')
out=head+'<style>\n'+'\n'.join(keep)+JAR_CSS+'</style>\n</head>\n<body>\n'+body+'\n<script>\n'+js+'\n</script>\n</body>\n</html>\n'
open('index.html','w').write(out);open('src.html','w').write(out)
print(len(out))
