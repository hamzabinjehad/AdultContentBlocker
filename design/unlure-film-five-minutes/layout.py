"""Typeset the film's transparent subtitle and title layers and prepare the exposure sheet."""
from cut import *
import subprocess
from PIL import Image,ImageFont,ImageDraw
from functools import lru_cache

W,H=1280,720
cream='#fff9ee'
amber='#ffce7e'
@lru_cache(None)
def font(size,f='sans_bold'):
    if f=='jp':
        return ImageFont.truetype(str(next(Path('/System/Library/Fonts').glob('*明朝 ProN.ttc'))),size)
    return ImageFont.truetype(str(FONT/('unrot_'+f+'.ttf')),size)

def word(p,txt,size,f='sans_bold',fill=cream,anchor='mm',edge=0):
    d.text(p,txt,font=font(size,f),fill=fill,anchor=anchor,stroke_width=edge,stroke_fill='#0a0e17')
def track(x,y,string,size,gap,color,face='sans_bold'):
    ft=font(size,face)
    lens=[d.textlength(c,font=ft) for c in string]
    x-=(sum(lens)+gap*(len(lens)-1))/2
    for ch,l in zip(string,lens):
        word((round(x),y),ch,size,face,color,'lm')
        x+=l+gap
def ff(*opts):
    subprocess.run([str(FF),'-nostdin','-v','error','-y',*map(str,opts)],check=True)
def subtitle(s):
    if s.startswith('Some nights'):return ['Some nights I was already sad.', 'I watched to feel less alone.']
    if s.startswith('That little'):return ['That little click could make me','want to watch.']
    if s.startswith('“You’ve been'):return ['“You’ve been trying hard.', 'Give yourself the right tool.”']
    if s.startswith('“I keep'):return ['“I keep going back to porn.', 'How do I stop?”']
    if s.startswith('“Emi,'):return ['“Emi, I left you to do it all.', 'I’m sorry.”']
    return wrap(s,43)
def text_layer(c):
    global d
    layer=Image.new('RGBA',(W,H))
    d=ImageDraw.Draw(layer)
    if c.plate=='town':
        word((641,329),'Five Minutes',118,'display_semibold',cream,edge=1)
        track(640,440,'五分だけ',32,11,amber,'jp')
    elif c.plate=='end':
        word((640,370),'Unlure',79,'display_semibold',cream)
        track(640,463,'UNLURE.APP',21,5,amber)
    elif c.plate=='phone':
        word((890,323),'Unlure',47,'display_semibold',cream)
        d.rounded_rectangle((812,367,969,374),3,fill='#453a2e')
    elif c.plate=='search':
        d.rounded_rectangle((318,504,961,609),radius=52,fill='#0a111ef5',outline='#e3bd78e9',width=2)
        d.ellipse((355,537,384,566),outline=amber,width=4)
        d.line((381,562,395,577),fill=amber,width=4)
        word((425,555),'adult content blocker',40,'sans_medium',cream,'lm')
    if c.id in (1,3):
        x=1070
        word((x,114),('12:07' if c.id==1 else '4:48'),77,'display_semibold',cream,edge=1)
        track(x,180,'A M',18,4,amber)
    if c.line:
        ls=subtitle(c.line)
        for i,line in enumerate(ls):
            y=642-48*(len(ls)-1-i)
            word((641,y+3),line,38,'sans_bold','#080e1a',edge=2)
            word((640,y),line,38,'sans_bold',cream,edge=1)
    target=WORK/f'{c.id}.txtlayer'
    if layer.getbbox():
        target.write_bytes(layer.tobytes())
    else:
        target.unlink(missing_ok=True)
def plates():
    for s in sorted(set(c.plate for c in cuts)-{'end','block','guide','bridge'} | {s+str(i) for s in ('tap','curl','smile','grief','master') for i in range(1,5)}):
        ff('-i',FRAMES/(s+'.png'),'-vf','scale=816:459','-pix_fmt','rgb24','-f','rawvideo',WORK/(s+'.rgb'))
    for s in ['river','run']:
        ff('-i',FRAMES/(s+'.png'),'-pix_fmt','rgb24','-f','rawvideo',WORK/(s+'.rgb'))
    for s,p in [('block','block'),('guide','breathe')]:
        ff('-i',PROJECT/f'website-unlure/public/shots/{p}.webp','-vf','scale=450:1000','-pix_fmt','rgb24','-f','rawvideo',WORK/(s+'.rgb'))
    ff('-i',PROJECT/'website-unlure/public/assets/logo.webp','-vf','scale=90:90','-pix_fmt','rgba','-f','rawvideo',WORK/'leaf.rgba')
if __name__=='__main__':
    for c in cuts: text_layer(c)
    (WORK/'shots').write_text(''.join(f'{c.id} {round(c.start*FPS)} {round(c.end*FPS)} {c.plate} {int(bool(c.line))}\n' for c in cuts))
    plates()
