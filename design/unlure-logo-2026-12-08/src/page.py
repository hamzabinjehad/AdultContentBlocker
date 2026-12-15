import json
D='/Users/x/Desktop/GitHub/AdultContentBlocker/design/unlure-logo-2026-12-08'
b=json.load(open('board_data.json')); F=b['flats']; SF=b['sflats']; w=b['word']
def word(fill,h=64): return f'<svg class="wm" viewBox="0 {w["top"]} {w["w"]} {w["h"]}" style="height:{h}px" aria-label="unlure"><path d="{w["d"]}" fill="{fill}"/></svg>'
def sizes(name):
    return ''.join(f'<figure><img src="img/{name}.webp" style="width:{s}px;height:{s}px;border-radius:{s*0.225:.1f}px" alt=""><figcaption>{s}</figcaption></figure>' for s in (120,87,60,40,29,20))
html=f'''<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Unlure logo: the u that grows</title>
<meta name="claude:search" content="A logo proposal board for the Unlure app. It shows one recommended app icon, a gold fishing hook shaped like the letter u, with a ring eye on top and a leaf where the point would be, on deep green and on black, next to rival screen time app icons on a phone home screen, at small sizes, in four colour versions, with a before and after of the hook, two more literal icons, a gold shield with a leaf and a gold phone outline with a leaf, and colour-shifting pearl gem versions on black, with a wordmark, flat one-colour versions and one alternative serif letter icon.">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link href="https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600&family=Fraunces:opsz,wght@9..144,600&display=swap" rel="stylesheet">
<style>
:root{{--bg:#f3ede1;--ink:#16130e;--mute:#6f675a;--line:#ddd3c1;--onyx:#12100c;--forest:#0a4030;--gold:#e3b55a}}
*{{box-sizing:border-box}}
body{{margin:0;background:var(--bg);color:var(--ink);font:16px/1.5 "DM Sans",system-ui,sans-serif;-webkit-font-smoothing:antialiased}}
main{{max-width:1080px;margin:0 auto;padding:56px 24px 96px}}
h1{{font:600 clamp(34px,5vw,54px)/1.05 Fraunces,Georgia,serif;margin:0 0 12px;letter-spacing:-.01em}}
h2{{font:600 26px/1.2 Fraunces,Georgia,serif;margin:0 0 6px}}
p{{margin:0;color:var(--mute);max-width:62ch}}
.eyebrow{{font-size:13px;font-weight:600;letter-spacing:.08em;text-transform:uppercase;color:var(--mute);margin-bottom:14px}}
section{{margin-top:72px}}
.hero{{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:24px;margin-top:36px}}
.card{{border-radius:28px;padding:40px 24px 24px;text-align:center}}
.card img{{width:min(100%,300px);aspect-ratio:1;border-radius:22.5%;box-shadow:0 30px 60px -20px rgba(0,0,0,.55)}}
.card b{{display:block;margin-top:22px;font-weight:600}}
.card span{{font-size:14px;opacity:.7}}
.dark{{background:#201c16;color:#f4ecdb}} .light{{background:#fffaf0;border:1px solid var(--line)}}
.pick{{display:inline-block;font-size:12px;font-weight:600;letter-spacing:.06em;text-transform:uppercase;background:var(--gold);color:#16130e;border-radius:99px;padding:3px 10px;margin-bottom:18px}}
.nopick{{visibility:hidden}}
.row{{display:flex;flex-wrap:wrap;gap:22px;align-items:flex-end;margin-top:24px}}
figure{{margin:0;text-align:center}} figcaption{{font-size:12px;color:var(--mute);margin-top:8px}}
.homes{{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:18px;margin-top:24px}}
.homes img{{width:100%;border-radius:26px;display:block;border:1px solid var(--line)}}
.ba{{display:grid;grid-template-columns:repeat(2,minmax(0,260px));gap:24px;margin-top:24px}}.ba img{{width:100%;border-radius:22.5%;display:block}}
.ways{{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:16px;margin-top:24px}}
.ways img{{width:100%;aspect-ratio:1;border-radius:22.5%;display:block}}
.lock{{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:18px;margin-top:24px}}
.lock>div{{border-radius:24px;padding:44px 24px;display:flex;align-items:center;justify-content:center;gap:18px;min-height:190px}}
.lock img{{height:92px;width:auto}} .wm{{width:auto;display:block}}
.flats{{display:flex;flex-wrap:wrap;gap:16px;margin-top:24px}}
.flats svg{{width:112px;height:112px;border-radius:25px;display:block}}
.flats .bare{{background:#fffaf0;border:1px solid var(--line)}} .flats .bare.d{{background:#201c16;border:0}}
.tiny{{display:flex;gap:14px;align-items:center;margin-top:18px}} .tiny svg{{border-radius:22%}}
ul{{margin:18px 0 0;padding-left:20px;color:var(--ink);max-width:66ch}} li{{margin:6px 0}}
.riv{{width:100%;border-radius:20px;border:1px solid var(--line);margin-top:24px;display:block}}
.alt{{display:grid;grid-template-columns:240px minmax(0,1fr);gap:28px;align-items:center;margin-top:24px}}
.alt img{{width:100%;border-radius:22.5%}}
@media(max-width:720px){{.hero,.lock{{grid-template-columns:1fr}}.homes{{grid-template-columns:1fr 1fr}}.ways{{grid-template-columns:repeat(2,minmax(0,1fr))}}.alt{{grid-template-columns:1fr}}.alt img{{max-width:220px}}}}
</style></head><body><main>
<div class="eyebrow">Unlure · logo proposal · 8 Dec 2026</div>
<h1>The hook that grows.</h1>
<p>One object: a gold fishing hook that reads as a u. Where the sharp point would be, a leaf grows. The lure is undone. It is a real 3D render in satin gold, not a flat drawing.</p>

<div class="hero">
  <div class="card dark"><div class="pick">My pick</div><br><img src="img/forest.webp" alt="Gold hook with a leaf on deep green"><b>Forest</b><span>Gold on deep green</span></div>
  <div class="card dark"><div class="pick nopick">.</div><br><img src="img/onyx.webp" alt="Gold hook with a leaf on black"><b>Onyx</b><span>Gold on black, matches the app</span></div>
</div>

<section id="gem"><h2>Round 4: Opal's way, our shapes</h2>
<p>You asked to look at Opal and do the same. Opal's icon is one gem that shifts colour, on pure black. I took that material and that black, and kept our own shapes, because the same stone would read as a copy on the same shelf.</p>
<div class="hero">
  <div class="card dark" style="background:#0b0b0c"><div class="pick">My pick here</div><br><img src="img/gem-hook.webp" alt="Hook with a leaf in colour-shifting pearl glass on black"><b>Gem hook</b><span>Our own shape, Opal's finish</span></div>
  <div class="card dark" style="background:#0b0b0c"><div class="pick nopick">.</div><br><img src="img/gem-shield.webp" alt="Shield in colour-shifting pearl with a gold leaf on black"><b>Gem shield</b><span>Explains itself, gold leaf kept</span></div>
</div>
<div class="ways"><figure><img src="img/gem-seed.webp" alt=""><figcaption>Gem seed (closest to Opal, too close)</figcaption></figure><figure><img src="img/home-gem-hook.webp" alt="Home screen with the gem hook icon" style="aspect-ratio:auto;border-radius:18px"><figcaption>Gem hook on a home screen</figcaption></figure><figure><img src="img/home-gem-shield.webp" alt="Home screen with the gem shield icon" style="aspect-ratio:auto;border-radius:18px"><figcaption>Gem shield on a home screen</figcaption></figure></div>
<div class="row">{sizes('gem-hook')}</div><div class="row">{sizes('gem-shield')}</div>
<p style="margin-top:20px">The cost: on black with a shifting gem we sit right next to Opal and look like its relative. The gold versions below look like nobody else.</p>
</section>

<section id="explain"><h2>Round 3: marks that explain what we do</h2>
<p>You asked for something that explains us. These two say it without a story: a shield means protection, a phone means your screen, and the leaf means something good grows there.</p>
<div class="hero">
  <div class="card dark"><div class="pick">Clearest</div><br><img src="img/shield-forest.webp" alt="Gold shield with a veined gold leaf and engraved green enamel on deep green"><b>Shield and leaf</b><span>Protection that grows</span></div>
  <div class="card dark"><div class="pick nopick">.</div><br><img src="img/phone-forest.webp" alt="Gold phone outline with a gold leaf inside on deep green"><b>Phone and leaf</b><span>A better use of your screen</span></div>
</div>
<div class="ways"><figure><img src="img/shield-onyx.webp" alt=""><figcaption>Shield, dark panel</figcaption></figure><figure><img src="img/shield-green-onyx.webp" alt=""><figcaption>Shield, green on onyx</figcaption></figure><figure><img src="img/phone-green-leaf.webp" alt=""><figcaption>Phone, green leaf</figcaption></figure><figure><img src="img/home-shield.webp" alt="Home screen with the shield icon" style="aspect-ratio:auto;border-radius:18px"><figcaption>Shield on a home screen</figcaption></figure><figure><img src="img/home-phone.webp" alt="Home screen with the phone icon" style="aspect-ratio:auto;border-radius:18px"><figcaption>Phone on a home screen</figcaption></figure></div>
<div class="row">{sizes('shield-forest')}</div><div class="row">{sizes('phone-forest')}</div>
<h2 style="margin-top:44px;font-size:21px">Shield and leaf, three passes</h2>
<p>Pass 3 adds fine rays engraved under the green enamel, leaving from the stem like light, and a thin gold bead inside the rim. The leaf keeps its midrib, veins and stem.</p>
<div class="ba" style="grid-template-columns:repeat(3,minmax(0,240px))"><figure><img src="img/v1-shield.webp" alt="Shield, first pass"><figcaption>Pass 1</figcaption></figure><figure><img src="img/v2-shield.webp" alt="Shield, second pass"><figcaption>Pass 2</figcaption></figure><figure><img src="img/shield-forest.webp" alt="Shield, third pass"><figcaption>Pass 3, now</figcaption></figure></div>
<h2 style="margin-top:44px;font-size:21px">Shield with the name, and flat</h2>
<div class="lock">
  <div style="background:#12100c"><img src="img/shield-mark.webp" alt="">{word('#f4ecdb')}</div>
  <div style="background:#0a4030"><img src="img/shield-mark.webp" alt="">{word('#f4ecdb')}</div>
  <div style="background:#fffaf0;border:1px solid var(--line)">{SF['ink'].replace('<svg ','<svg style="height:84px;width:84px" ')}{word('#16130e')}</div>
  <div style="background:#201c16">{SF['gold'].replace('<svg ','<svg style="height:84px;width:84px" ')}{word('#e3b55a')}</div>
</div>
<div class="flats">{SF['gold-on-forest']}{SF['gold-on-onyx']}{SF['ink-on-cream']}</div>
<div class="tiny">{SF['gold-on-forest'].replace('<svg ','<svg width="48" height="48" ')}{SF['gold-on-forest'].replace('<svg ','<svg width="32" height="32" ')}{SF['gold-on-forest'].replace('<svg ','<svg width="16" height="16" ')}{SF['ink-on-cream'].replace('<svg ','<svg width="32" height="32" ')}{SF['ink-on-cream'].replace('<svg ','<svg width="16" height="16" ')}</div>
<p style="margin-top:20px">The cost: shields are common on security apps, and a phone outline is close to Jomo's icon. The hook below is more our own, but it needs explaining.</p>
</section>

<section><h2>What changed in round 2</h2>
<p>You asked for a better lure and hook. The u is now a real hook: a ring eye on top of the shank, and a body that thins towards the point. The leaf is slimmer and grows out of the thin tip instead of sitting behind a blunt end.</p>
<div class="ba"><figure><img src="img/v1-forest.webp" alt="Round 1 icon"><figcaption>Before</figcaption></figure><figure><img src="img/forest.webp" alt="Round 2 icon"><figcaption>Now</figcaption></figure></div>
</section>

<section><h2>On a home screen, next to rivals</h2>
<p>Ours is in the second row, second place. Seven of these rivals are black or near black, so green is easier to find.</p>
<div class="homes"><img src="img/home-forest.webp" alt="Home screen with the Forest icon"><img src="img/home-onyx.webp" alt="Home screen with the Onyx icon"><img src="img/home-forest-light.webp" alt="Light home screen with the Forest icon"></div>
</section>

<section><h2>Small sizes</h2>
<div class="row">{sizes('forest')}</div><div class="row">{sizes('onyx')}</div>
</section>

<section><h2>Colour versions</h2>
<div class="ways">
<figure><img src="img/forest.webp" alt=""><figcaption>Forest</figcaption></figure>
<figure><img src="img/onyx.webp" alt=""><figcaption>Onyx</figcaption></figure>
<figure><img src="img/green-leaf.webp" alt=""><figcaption>Green leaf</figcaption></figure>
<figure><img src="img/cream.webp" alt=""><figcaption>Cream</figcaption></figure>
</div></section>

<section><h2>With the name</h2>
<div class="lock">
  <div style="background:#12100c"><img src="img/mark.webp" alt="">{word('#f4ecdb')}</div>
  <div style="background:#0a4030"><img src="img/mark.webp" alt="">{word('#f4ecdb')}</div>
  <div style="background:#fffaf0;border:1px solid var(--line)">{F['ink'].replace('<svg ','<svg style="height:84px;width:84px" ')}{word('#16130e')}</div>
  <div style="background:#201c16">{F['gold'].replace('<svg ','<svg style="height:84px;width:84px" ')}{word('#e3b55a')}</div>
</div></section>

<section><h2>Flat version</h2>
<p>For places a render cannot go: the Android themed icon, the browser tab, print, one colour.</p>
<div class="flats">{F['gold-on-forest']}{F['gold-on-onyx']}{F['ink-on-cream']}{F['gold'].replace('<svg ','<svg class="bare d" ')}{F['ink'].replace('<svg ','<svg class="bare" ')}</div>
<div class="tiny">{F['gold-on-forest'].replace('<svg ','<svg width="48" height="48" ')}{F['gold-on-forest'].replace('<svg ','<svg width="32" height="32" ')}{F['gold-on-forest'].replace('<svg ','<svg width="16" height="16" ')}{F['ink-on-cream'].replace('<svg ','<svg width="32" height="32" ')}{F['ink-on-cream'].replace('<svg ','<svg width="16" height="16" ')}</div>
</section>

<section><h2>What the best rival icons do</h2>
<ul>
<li><b>One object.</b> Opal's stone, one sec's ring, Refocus's moon. No scene, no words.</li>
<li><b>Real depth.</b> Light, shadow and material. The flat ones look cheaper beside them.</li>
<li><b>The sprout is taken.</b> Forest and Flora own it. Our earlier dome and sprout marks read as a Forest copy. A hook is ours alone.</li>
<li><b>Nobody uses gold.</b> Gold on deep green is free on this shelf.</li>
</ul>
<img class="riv" src="img/rivals.webp" alt="25 rival app icons">
</section>

<section><h2>Other route: the serif u</h2>
<div class="alt"><img src="img/serif-u.webp" alt="Sculpted gold serif u on black"><p>The wordmark's own letter, sculpted in gold. Stronger at tiny sizes, but it tells no story and any app starting with u could wear it.</p></div>
</section>
</main></body></html>'''
html=html.replace('<svg xmlns="http://www.w3.org/2000/svg" viewBox','<svg xmlns="http://www.w3.org/2000/svg" role="img" viewBox')
# unique mask ids
out='';i=0
parts=html.split('id="m"')
for k,p in enumerate(parts[:-1]): out+=p+f'id="m{k}"'
out+=parts[-1]
parts=out.split('url(#m)'); out2=''
for k,p in enumerate(parts[:-1]): out2+=p+f'url(#m{k})'
out2+=parts[-1]
open(D+'/index.html','w').write(out2); print(len(out2), out2.count('id="m'), out2.count('url(#m'))
