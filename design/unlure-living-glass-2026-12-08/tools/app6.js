const T=/*T*/,JH=/*JARHTML*/;
const KINDS=[["oak","Oak"],["pine","Pine"],["cherry","Cherry"],["olive","Olive"],["maple","Maple"],["lemon","Lemon"],["willow","Willow"]];
const ST=["seed","sprout","seedling","sapling","tree"],HOURS=[0,9,11,13,18],NEXT=["sprouts at 9","seedling at 11","sapling at 1","full tree at 6","full grown"];
const LEAF={cherry:["#f6b8cc","#fbd3df"],maple:["#d9742c","#e8a13a"],lemon:["#8fae4a"],oak:["#7f9a45"],olive:["#8a9a6a"],willow:["#9fb85a"],pine:[]};
const COPY={ground:{h1:"One day, one tree, <em>in your ground</em>.",lead:"You plant it, a ring of light keeps it, and at night it joins the trees of the days before. <b>Try it on the phone.</b>",
  sc:{plant:["Plant","Three touches: choose, press the seed into the earth, water."],day:["The day","The tree grows with the clock, in the light of the hour."],hard:["A hard moment","One arc of the ring goes dark and the tree droops. Breathe, and it closes with a gold knot."],night:["Evening","The tree walks back into your grove, and the ground waits for tomorrow."]}},
 glass:{h1:"One jar, <em>built in layers</em>.",lead:"Your stone base, the app's own trees growing inside, and the clear glass from your setup prototype in front. One jar for every page. <b>Try it on the phone.</b>",
  sc:{plant:["Plant","The glass lifts, you press the seed in and water, and the glass closes over it."],day:["The day","The tree grows with the clock, and the glass takes the light of the hour."],hard:["A hard moment","The glass cracks and the tree droops. Breathe, and the crack fills with gold."],night:["Evening","The glass lifts, the tree goes to your week, and the jar waits for tomorrow."]}}};
const $=id=>document.getElementById(id),M=$("main"),q=s=>M.querySelector(s),reduce=matchMedia("(prefers-reduced-motion: reduce)").matches;
const jar=q(".jar"),glass=q(".glass");
let mode="ground",kind="oak",shown="",front=q(".pa"),back=q(".pb"),scene="",step=0,last=360,raf=0,seams=0,cracked=-1,kept=false,pauses=3,sound=false,AC=null,curGrow=1;

/* sound (off unless switched on) */
function ac(){if(!sound)return null;try{AC=AC||new (window.AudioContext||window.webkitAudioContext)();if(AC.state==="suspended")AC.resume();return AC}catch(e){return null}}
function tone(f,f2,d,v,type,delay){const a=ac();if(!a)return;const t=a.currentTime+(delay||0),o=a.createOscillator(),g=a.createGain();o.type=type||"sine";o.frequency.setValueAtTime(f,t);if(f2)o.frequency.exponentialRampToValueAtTime(f2,t+d);g.gain.setValueAtTime(v,t);g.gain.exponentialRampToValueAtTime(.0001,t+d);o.connect(g).connect(a.destination);o.start(t);o.stop(t+d+.02)}
const S={ting(){tone(1568,0,1.4,.07);tone(2349,0,1.1,.03)},thud(){tone(120,55,.22,.2)},drip(){for(let i=0;i<5;i++)tone(900+Math.random()*500,1700,.07,.04,"sine",i*.11)},crack(){tone(2100,900,.09,.04,"square")},lift(){tone(620,930,.5,.03)},grow(){tone(784,0,.5,.04);tone(1175,0,.6,.03,"sine",.09)},pick(){tone(660,0,.12,.04)},tick(){tone(1400,0,.05,.03)},tap(){tone(2093,0,.6,.03)}};
const buzz=n=>{try{navigator.vibrate&&navigator.vibrate(n)}catch(e){}};

/* one way to draw the tree, at any size, in either version */
const GEO={ground:{W:.60,ay:.80,pre:"g_"},glass:{W:.40,ay:.668,pre:"t_"}};
function placeIn(box,img,name,grow,m){const g=GEO[m||mode],[w,h,isl,cx,yw]=T[name],Sz=box.clientWidth;let k=g.W*Sz/w;if(name==="soil")k*=.68;
  img.style.width=w*k+"px";img.style.left=(Sz/2-cx*k)+"px";img.style.top=(g.ay*Sz-yw*k)+"px";img.style.transformOrigin=`${cx/w*100}% ${yw/h*100}%`;img.style.transform=`scale(${grow})`;return isl*k/Sz}
function mini(el){const name=el.dataset.mini;el.className="jw m-"+mode;el.innerHTML=JH;const j=el.querySelector(".jar"),p=j.querySelector(".pa");p.src=`j/${GEO[mode].pre}${name}.webp`;p.classList.add("on");
  const go=()=>placeIn(j,p,name,name==="sapling"?.8:1);go();requestAnimationFrame(go)}
function minis(){document.querySelectorAll("[data-mini]").forEach(mini)}
function show(name,grow,celebrate){curGrow=grow;M.classList.remove("empty");
  if(name!==shown){const sw=()=>{[front,back]=[back,front];front.classList.remove("live","droop");front.src=`j/${GEO[mode].pre}${name}.webp`;placeIn(jar,front,name,reduce?grow:grow*.82);
      requestAnimationFrame(()=>requestAnimationFrame(()=>{if(shown!==name)return;front.classList.add("on","live");back.classList.remove("on","live","droop");const w=placeIn(jar,front,name,grow);q(".shade").style.width=Math.max(10,w*100*grow*.8)+"%"}))};
    if(celebrate&&!reduce){grown();S.grow();setTimeout(sw,350)}else sw();shown=name}
  else placeIn(jar,front,name,grow)}
function hidePlant(){front.classList.remove("on","live");back.classList.remove("on","live");shown="";M.classList.add("empty")}
function fx(cls,style,life,layer){const e=document.createElement("i");e.className=cls;e.style.cssText=style;q(layer||".fxa").appendChild(e);setTimeout(()=>e.remove(),life)}
function burst(n){if(reduce)return;for(let i=0;i<n;i++){const a=i/n*6.283,r=40+Math.random()*60;fx("spark",`--x:${Math.cos(a)*r}px;--y:${Math.sin(a)*r-30}px;animation-delay:${Math.random()*.18}s`,1700,".fxb")}}
function grown(){if(reduce)return;fx("swell","",1700);for(let i=0;i<12;i++)fx("mote",`left:${40+Math.random()*20}%;top:${62+Math.random()*6}%;--x:${Math.random()*30-15}px;--y:${-40-Math.random()*70}px;--t:${1.2+Math.random()}s;animation-delay:${Math.random()*.4}s`,2800)}
function sheen(a){if(mode!=="glass")return;const e=q(".sheen");e.style.setProperty("--sa",a);e.classList.remove("go");void e.offsetWidth;e.classList.add("go")}

/* light of the hour */
const KEY=[[360,[255,150,130],.34,0],[540,[255,214,170],.16,0],[780,[255,244,220],.08,0],[1020,[255,176,90],.26,0],[1170,[255,120,60],.36,.25],[1290,[70,100,210],.42,.85],[1440,[60,90,200],.44,.9]];
function light(min){let a=KEY[0],b=KEY[KEY.length-1];for(let i=0;i<KEY.length-1;i++)if(min>=KEY[i][0]&&min<=KEY[i+1][0]){a=KEY[i];b=KEY[i+1]}
  const f=b[0]===a[0]?0:(Math.min(Math.max(min,a[0]),b[0])-a[0])/(b[0]-a[0]),L=(x,y)=>x+(y-x)*f,c=a[1].map((v,i)=>Math.round(L(v,b[1][i]))),s=L(a[2],b[2]),n=L(a[3],b[3]),P=(k,v)=>M.style.setProperty(k,v);
  P("--wash",`radial-gradient(circle at 50% 30%,rgba(${c},${s*1.6}),rgba(${c},${s*.5}) 70%)`);P("--nt",n);P("--br",1-n*.34);P("--cone",`rgba(${c},${.14+s*.3})`);P("--fl",`rgba(${c},${.12+s*.25})`);P("--sp",n>.5?"rgba(190,210,255,.2)":`rgba(${c},.16)`);
  M.classList.toggle("night",n>.5)}
const stageAt=min=>{let s=0;HOURS.forEach((h,i)=>{if(min>=h*60)s=i});return s};
const clock=min=>{const h=Math.floor(min/60),m=Math.round(min%60);return `${h%12||12}:${String(m).padStart(2,"0")} ${h<12?"am":"pm"}`};
const given=min=>{const m=Math.round(Math.max(0,min-360)/1020*190);return `${Math.floor(m/60)} h ${String(m%60).padStart(2,"0")}`};
function say(a,b){$("l1").textContent=a;$("l2").textContent=b||""}
function zone(id){["tray","cta","stats"].forEach(z=>$(z).classList.toggle("off",z!==id))}
function picAt(min){if(min>=1080&&snowing&&kind==="pine")return["winter",.8+.2*Math.min(1,(min-1080)/180)];if(min<540)return["soil",.82+.18*(min-360)/180];if(min<1080)return["sapling",.42+.58*(min-540)/540];return[kind,.8+.2*Math.min(1,(min-1080)/180)]}
const ORDER=n=>n==="soil"?0:n==="sapling"?1:2;
function drawDay(min,quiet){const s=stageAt(min),K=KINDS.find(k=>k[0]===kind)[1],[pic,grow]=picAt(min),was=shown;
  light(min);$("clock").textContent=clock(min);say(`${K} ${ST[s]}`,NEXT[s]);$("s1").textContent=given(min);
  show(pic,grow,!quiet&&was&&ORDER(was)<ORDER(pic));return s}

/* pauses: dew on the glass, or on the grass */
const DEW={glass:[[70,52],[22,60],[62,68],[30,38],[74,40],[20,46],[52,26]],ground:[[38,80.5],[60,82],[47,84],[66,79.5],[33,82.5],[54,79.5],[43,81.5]]};
function dew(n){const d=q(".dew");d.innerHTML="";q(".fxa").querySelectorAll(".gd").forEach(e=>e.remove());
  DEW[mode].slice(0,n).forEach(([x,y],i)=>{const e=document.createElement("i");e.className="drop on"+(mode==="ground"?" gd":"");e.style.cssText=`left:${x}%;top:${y}%;--pd:${i*.12}s;--rt:${13+i*3.7}s;--rd:${3+i*2.3}s`+(mode==="ground"?";width:1.5%;animation:pop .7s forwards "+i*.12+"s":"");(mode==="ground"?q(".fxa"):d).appendChild(e)});$("s2").textContent=n}

const GROVE=[[.17,.50,.19,"oak"],[.83,.50,.19,"pine"],[.06,.64,.25,"gold"],[.94,.64,.25,"cherry"],[.31,.41,.15,"olive"],[.69,.41,.15,"maple"]],HOME=[.5,.38,.14];
function placeAt(img,name,ax,ay,W){const[w,h,isl,cx,yw]=T[name],Sz=jar.clientWidth,k=W*Sz/w;img.style.width=w*k+"px";img.style.left=(ax*Sz-cx*k)+"px";img.style.top=(ay*Sz-yw*k)+"px"}
function grove(){const g=q(".grove");g.innerHTML="";GROVE.concat(kept?[[...HOME,seams&&kind==="oak"?"gold":kind]]:[]).forEach(([x,y,W,n],i)=>{const im=document.createElement("img");im.alt="";im.src=`j/g_${n}.webp`;g.appendChild(im);placeAt(im,n,x,y,W);im.classList.add("on")});
  $("grovec").innerHTML=`<b>${11+(kept?1:0)} trees</b> in your grove`}
const arcs=()=>[...q(".pring").querySelectorAll("ellipse")];
function ringSet(st){const a=arcs();a.forEach(e=>e.classList.remove("cut","hot"));q(".pring").classList.toggle("knot",st==="mended");if(st==="broken")a[1].classList.add("cut");if(st==="mended")a[1].classList.add("hot")}
let snowing=false;setInterval(()=>{if(!snowing||reduce||document.hidden)return;for(let i=0;i<2;i++)fx("snow",`left:${Math.random()*100}%;top:${-4+Math.random()*10}%;--x:${Math.random()*30-15}px;--y:${jar.clientWidth*(.7+Math.random()*.25)}px;--t:${4+Math.random()*3}s;width:${.6+Math.random()*.8}%`,7200,".fxb")},180);
const WK=[["W","oak"],["T","pine"],["F","oak","g"],["S","cherry"],["S","olive"],["M","maple"]];
function week(){grove();return;$("week").innerHTML=WK.map(([d,k,g])=>`<div><span><img src="j/g_${g?"gold":k}.webp" alt="${k}"></span>${d}</div>`).join("")+`<div class="now${kept?" kept":""}" id="slot"><span>${kept?`<img src="j/g_${seams&&kind==="oak"?"gold":kind}.webp" alt="">`:""}</span>Today</div>`}

setInterval(()=>{if(reduce||scene==="plant"||kept||cracked>=0||document.hidden||+$("t").value<1080)return;const c=LEAF[kind];if(!c.length)return;
  if(Math.random()>(kind==="cherry"||kind==="maple"?.75:.22))return;
  fx("leaf",`left:${40+Math.random()*20}%;top:${36+Math.random()*14}%;--c:${c[Math.random()*c.length|0]};--x:${(Math.random()*40-20)}px;--y:${60+Math.random()*30}px;--r:${Math.random()*500-250}deg;--t:${2.6+Math.random()*1.6}s`,4400)},700);

/* 1 planting */
const seed=q(".seedl"),ring=q(".ring"),pr=q(".pr");
function startPlant(){step=0;kept=false;week();cancelAnimationFrame(raf);light(400);hidePlant();glass.classList.remove("up");seed.className="seedl";seed.style.top="";ring.classList.remove("on");dew(0);say("Pick today's tree","");zone("tray")}
function chooseSeed(k){if(scene!=="plant"||step>1)return;kind=k;press();step=1;S.pick();S.lift();buzz(8);glass.classList.add("up");setTimeout(()=>{seed.className="seedl hover";ring.classList.add("on")},350);
  say("Hold to plant",KINDS.find(x=>x[0]===k)[1]);$("ctat").textContent="Hold to plant";$("ctaf").style.scale="0 1";setTimeout(()=>zone("cta"),250)}
let h0=0,hr=0,lt=0;
function holdStart(e){if(scene!=="plant"||step!==1)return;e.preventDefault();ac();h0=performance.now();lt=0;const tick=()=>{const p=Math.min(1,(performance.now()-h0)/1100);pr.style.strokeDashoffset=289*(1-p);$("ctaf").style.scale=p+" 1";seed.style.top=(38+p*7)+"%";seed.style.setProperty("--g",p);
  if(Math.floor(p*4)>lt){lt=Math.floor(p*4);S.tick();buzz(5)}if(p>=1){h0=0;planted();return}hr=requestAnimationFrame(tick)};hr=requestAnimationFrame(tick)}
function holdEnd(){if(!h0)return;h0=0;cancelAnimationFrame(hr);pr.style.strokeDashoffset=289;$("ctaf").style.scale="0 1";seed.style.top="";seed.style.setProperty("--g",0)}
function planted(){step=2;buzz([12,40,18]);S.thud();seed.style.top="";seed.style.setProperty("--g",0);seed.className="seedl sink";ring.classList.remove("on");pr.style.strokeDashoffset=289;
  const gy=mode==="ground"?74:66;for(let i=0;i<9;i++)fx("puff",`left:${47+Math.random()*6}%;top:${gy}%;--x:${Math.random()*46-23}px;--y:${-8-Math.random()*22}px`,800);
  setTimeout(()=>show("soil",.82),450);say("Water it","");$("ctat").textContent="Water";$("ctaf").style.scale="0 1"}
function water(){step=3;S.drip();buzz(6);zone("");for(let i=0;i<12;i++)setTimeout(()=>fx("wd",`left:${44+Math.random()*12}%;top:${34+Math.random()*8}%;--y:${jar.clientWidth*.32}px`,600),i*70);
  setTimeout(()=>{glass.classList.remove("up");S.lift()},1000);
  setTimeout(()=>{if(mode==="glass"){glass.classList.add("thump");const s=q(".seal");s.classList.remove("go");void s.offsetWidth;s.classList.add("go");sheen(.6);setTimeout(()=>glass.classList.remove("thump"),600)}else grown();S.ting();buzz(20);burst(10);say("Planted","See you at 9")},mode==="glass"?2050:1150);
  setTimeout(()=>{$("ctat").textContent="See it grow";zone("cta");step=4},mode==="glass"?3000:2100)}

/* 2 the day */
function startDay(){kept=false;week();glass.classList.remove("up");seed.className="seedl";zone("stats");dew(pauses);shown="";drawDay(+$("t").value,true);last=+$("t").value}
function animTo(from,to,ms){cancelAnimationFrame(raf);const t0=performance.now();shown="";drawDay(from,true);const f=()=>{const p=Math.min(1,(performance.now()-t0)/ms),e=p<.5?2*p*p:1-Math.pow(-2*p+2,2)/2,m=from+(to-from)*e;$("t").value=m;drawDay(m);if(p<1)raf=requestAnimationFrame(f)};raf=requestAnimationFrame(f)}

/* 3 a hard moment */
function gold(on){ringSet(on?"mended":"ok");let g=q(".gband");if(!g){g=document.createElement("div");g.className="gband";jar.insertBefore(g,front)}g.classList.toggle("on",on&&mode==="ground")}
function startHard(){kept=false;week();glass.classList.remove("up");seed.className="seedl";$("t").value=840;shown="";drawDay(840,true);dew(0);zone("stats")}
function tryIt(){if(cracked>=0)return;cracked=seams%3;if(mode==="glass"){q(`.cr [data-c="${cracked}"]`).querySelectorAll("path").forEach((p,i)=>{p.classList.remove("gold");setTimeout(()=>p.classList.add("on"),i*120)});glass.classList.add("shake");setTimeout(()=>glass.classList.remove("shake"),500)}
  S.crack();buzz([30,30,30]);if(mode==="ground")ringSet("broken");$("dimmer").classList.add("on");front.classList.add("droop");say(mode==="glass"?"The glass cracked":"The ring broke","Stopped in time");$("ctat").textContent="Breathe";$("ctaf").style.scale="0 1";zone("cta")}
function mend(){zone("");say("Breathe in","");S.lift();fx("breath","",2700);
  setTimeout(()=>{if(mode==="glass")q(`.cr [data-c="${cracked}"]`).querySelectorAll("path").forEach(p=>p.classList.add("gold"));else gold(true);front.classList.remove("droop");front.classList.add("live");$("dimmer").classList.remove("on");S.ting();buzz(15);burst(8);sheen(.5);seams++;cracked=-1;$("s3").textContent=seams;
    say(mode==="glass"?"Mended with gold":"The ring is whole",mode==="glass"?"The seam stays today":"The gold knot stays today");setTimeout(()=>zone("stats"),700)},2300)}
function clearSeams(){seams=0;cracked=-1;$("s3").textContent=0;q(".cr").querySelectorAll("path").forEach(p=>p.classList.remove("on","gold"));gold(false);front.classList.remove("droop");if(scene==="hard")startHard()}

/* 4 evening */
function startNight(){kept=false;week();glass.classList.remove("up");seed.className="seedl";dew(0);$("t").value=1290;shown="";drawDay(1290,true);zone("stats")}
function endDay(){if(kept)return;S.lift();glass.classList.add("up");say("Kept","Day 12 is in your grove");const ph=$("phone");
  setTimeout(()=>{const r=front.getBoundingClientRect(),pb=ph.getBoundingClientRect(),sl=(()=>{const g=document.createElement("img");g.src=front.src;g.style.position="absolute";q(".grove").appendChild(g);placeAt(g,shown,...HOME);const b=g.getBoundingClientRect();g.remove();return b})(),f=front.cloneNode();f.className="flyer";f.style.cssText=`left:${r.left-pb.left}px;top:${r.top-pb.top}px;width:${r.width}px;height:${r.height}px`;ph.appendChild(f);hidePlant();gold(false);
    let tr=0;requestAnimationFrame(()=>requestAnimationFrame(()=>{f.style.transform="none";f.style.left=(sl.left-pb.left)+"px";f.style.top=(sl.top-pb.top)+"px";f.style.width=sl.width+"px";f.style.height=sl.height+"px";f.style.filter="brightness(.6) saturate(.85)";
      if(!reduce)tr=setInterval(()=>{const c=f.getBoundingClientRect(),e=document.createElement("i");e.className="trail";e.style.left=(c.left-pb.left+c.width/2+Math.random()*10-5)+"px";e.style.top=(c.top-pb.top+c.height*.6)+"px";ph.appendChild(e);setTimeout(()=>e.remove(),900)},55)}));
    setTimeout(()=>{clearInterval(tr);kept=true;week();f.remove();S.ting();buzz(12)},1400)},mode==="glass"?900:150);
  setTimeout(()=>glass.classList.remove("up"),2800);setTimeout(()=>{if(mode==="glass"){glass.classList.add("thump");sheen(.45);setTimeout(()=>glass.classList.remove("thump"),600)}say("Rest now","A new seed in the morning")},mode==="glass"?3850:2000)}

function press(){[...$("kinds").children].forEach(b=>b.setAttribute("aria-pressed",b.dataset.k===kind));[...$("pz").children].forEach(b=>b.setAttribute("aria-pressed",+b.dataset.n===pauses));[...$("tabs").children].forEach(b=>b.setAttribute("aria-pressed",b.dataset.s===scene));[...$("mode").children].forEach(b=>b.setAttribute("aria-pressed",b.dataset.m===mode))}
function go(s){scene=s;cancelAnimationFrame(raf);cracked=-1;$("dimmer").classList.remove("on");q(".cr").querySelectorAll("path:not(.gold)").forEach(p=>p.classList.remove("on"));
  const c=COPY[mode];$("sh").textContent=c.sc[s][0];$("sp").textContent=c.sc[s][1];document.querySelectorAll(".ctl").forEach(x=>x.classList.toggle("on",x.dataset.for===s));press();({plant:startPlant,day:startDay,hard:startHard,night:startNight})[s]()}
function setMode(m){mode=m;M.className="jw m-"+m;$("h1").innerHTML=COPY[m].h1;$("lead").innerHTML=COPY[m].lead;seams=0;$("s3").textContent=0;gold(false);q(".cr").querySelectorAll("path").forEach(p=>p.classList.remove("on","gold"));
  $("s3").nextSibling.textContent=m==="glass"?"gold seams":"gold knots";$("clear").textContent=m==="glass"?"Clear the seams":"Clear the knot";minis();go(scene||"day")}

/* wiring */
$("tray").innerHTML=KINDS.slice(0,5).map(([k,n],i)=>`<button data-k="${k}"${i>2?" disabled":""} aria-label="${n}${i>2?", still to earn":""}"><img src="j/g_${k}.webp" alt="">${n}</button>`).join("");
$("kinds").innerHTML=KINDS.map(([k,n])=>`<button data-k="${k}"><img src="j/g_${k}.webp" alt="">${n}</button>`).join("");
$("tray").addEventListener("click",e=>{const b=e.target.closest("button");if(b&&!b.disabled)chooseSeed(b.dataset.k)});
$("kinds").addEventListener("click",e=>{const b=e.target.closest("button");if(!b)return;kind=b.dataset.k;press();shown="";drawDay(+$("t").value,true)});
$("pz").addEventListener("click",e=>{const b=e.target.closest("button");if(!b)return;pauses=+b.dataset.n;press();dew(pauses)});
$("tabs").addEventListener("click",e=>{const b=e.target.closest("button");if(b){ac();go(b.dataset.s)}});
$("mode").addEventListener("click",e=>{const b=e.target.closest("button");if(b)setMode(b.dataset.m)});
const cta=$("cta");cta.addEventListener("pointerdown",holdStart);["pointerup","pointerleave","pointercancel"].forEach(ev=>cta.addEventListener(ev,holdEnd));
cta.addEventListener("keydown",e=>{if((e.key==="Enter"||e.key===" ")&&scene==="plant"&&step===1){e.preventDefault();planted()}});
cta.addEventListener("click",()=>{if(scene==="plant"){if(step===2)water();else if(step===4){$("t").value=840;go("day");animTo(400,840,2600)}}else if(scene==="hard"&&cracked>=0)mend()});
$("again").onclick=()=>go("plant");$("try").onclick=tryIt;$("clear").onclick=clearSeams;$("end").onclick=endDay;
$("t").addEventListener("input",()=>{cancelAnimationFrame(raf);drawDay(+$("t").value)});
$("open").onclick=()=>{const now=+$("t").value,from=last<now?last:360;animTo(from,now,Math.max(900,Math.min(2600,(now-from)*4)));last=now};
$("playday").onclick=()=>{animTo(360,1380,9000);last=1380};
$("gap").onclick=()=>{const on=arcs()[3].classList.toggle("off");$("gap").setAttribute("aria-pressed",on)};
$("snow").onclick=()=>{snowing=!snowing;$("snow").setAttribute("aria-pressed",snowing);shown="";if(scene==="day")drawDay(+$("t").value,true)};
$("snd").onclick=()=>{sound=!sound;$("snd").setAttribute("aria-pressed",sound);$("snd").textContent=sound?"Sound on":"Sound off"};
let ft=0;
$("phone").addEventListener("pointermove",e=>{const r=jar.getBoundingClientRect(),x=(e.clientX-r.left)/r.width,y=(e.clientY-r.top)/r.height;M.style.setProperty("--tx",((x-.5)*16).toFixed(2));if(ft){const g=glass.getBoundingClientRect();q(".fog").style.setProperty("--fx",(e.clientX-g.left)/g.width*100+"%");q(".fog").style.setProperty("--fy",(e.clientY-g.top)/g.height*100+"%")}});
M.style.pointerEvents="auto";
M.addEventListener("pointerdown",e=>{if(scene==="plant")return;const r=jar.getBoundingClientRect(),g=glass.getBoundingClientRect();S.tap();fx("rip",`left:${(e.clientX-r.left)/r.width*100}%;top:${(e.clientY-r.top)/r.height*100+9}%`,750);
  if(mode==="glass"){q(".fog").style.setProperty("--fx",(e.clientX-g.left)/g.width*100+"%");q(".fog").style.setProperty("--fy",(e.clientY-g.top)/g.height*100+"%");ft=1;q(".fog").classList.add("on")}
  else if(!reduce&&front.animate)front.animate([{rotate:"0deg"},{rotate:"2.2deg"},{rotate:"-1.6deg"},{rotate:".8deg"},{rotate:"0deg"}],{duration:700,easing:"ease-out"})});
["pointerup","pointerleave","pointercancel"].forEach(ev=>M.addEventListener(ev,()=>{ft=0;q(".fog").classList.remove("on")}));
if(!reduce){let t=0;setInterval(()=>{if($("phone").matches(":hover"))return;t+=.05;M.style.setProperty("--tx",(Math.sin(t)*5).toFixed(2))},500);setInterval(()=>{if(scene!=="plant"&&!document.hidden)sheen(.22)},9000)}
addEventListener("resize",()=>{if(shown)placeIn(jar,front,shown,curGrow);grove();minis()});
scene="plant";setMode("ground");
