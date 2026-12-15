"""One edit list for the animatic, cue sheet, captions and camera book."""
from pathlib import Path
from dataclasses import dataclass

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[1]
WORK = Path('/tmp/two-coffees-work')
WORK.mkdir(exist_ok=True)
FF = next((PROJECT/'german_tiktok/vendor/imageio_ffmpeg/binaries').glob('ffmpeg-macos-*'))
FONT = PROJECT/'design/unlure-premium-screens-2026-12-09/f'
FRAMES = HERE/'frames'
FPS = 24
@dataclass
class Cut:
    id: int
    start: float
    end: float
    plate: str
    line: str
    role: str
    action: str
    sound: str
    @property
    def length(self):
        return self.end - self.start

cuts = []
def shot(out,plate,line,action,sound,role='Ren · narration'):
    cuts.append(Cut(len(cuts)+1, cuts[-1].end if cuts else 0, out, plate,line,role if line else 'Hold',action,sound))

shot(3,'tap','“Five minutes. Then I’ll finish the bridge.”',
     'Open mid-reach. A finger stops a millimetre above the phone. Start the clock before contact.', 'A pencil rolls somewhere off screen.')
shot(6.5,'room','I opened a porn site.',
     'Cut wide through the door. Ren opens the page. Only the light touches his face. Keep the screen turned away.', 'One tap. The room recedes.')
shot(10,'ache','When I looked up, it was nearly five.',
     'Hold on his exhausted eye above the pillow. The time changes. Let the cool glow drain.', 'An alarm cuts across the silence.')
shot(12,'broken','','Hard cut to a snapped seam on a miniature wooden bridge. A loose strut settles.', 'Tiny wooden crack.')
shot(14.5,'desk','I slept through our project review.',
     'Pull wide. His classmates have already started presenting. He is asleep at his table.', 'Chairs scrape, paper unrolls.')
shot(19,'town','','Match the miniature bridge to its real counterpart over the canal. Let the title settle over the rooftops.', 'Two notes and distant water.')
shot(23,'emi','“Ren? We waited for you.”',
     'Emi, his project partner, holds their plans. She waits for his eyes before speaking.', 'A breath, then room tone.', 'Emi')
shot(27.5,'empty','I couldn’t even look at her.',
     'A new angle on the studio after everyone leaves. Ren sits in the last strip of daylight.', 'The door shuts out of frame.')
shot(31.5,'gymdoor','I’d pack my gym bag and walk right past.',
     'At the entrance he stops. A class continues behind the glass. His shoulder drops.', 'Muffled footfalls fade.')
shot(36.5,'window','Some nights I was already sad. I watched to feel less alone.',
     'Stay behind Ren. One raindrop travels past his fingertip. A window across the water goes dark.', 'Rain and a train passing far away.')
shot(40,'lamp','Then even on a good night,',
     'Rest a finger on the lamp switch. Delay the click until the last frame.', 'Switch clicks on the picture cut.')
shot(42.5,'off','I’d turn out the light…',
     'Hold the same lamp in darkness. Only a narrow cold reflection remains on the wood.', 'Drain away the room tone.')
shot(45,'iris','and there it was.',
     'Match the edge of the reflection to a glint inside his eye. One gold pinprick catches.', 'One high harmonic, slightly early.')
shot(49,'mind','My brain had learned what came next.',
     'The glint becomes a road inside his profile. Let a pulse pass from his eye to the first bend.', 'Give the harmonic a soft echo.')
shot(54,'loop','That little click could make me want to watch.',
     'Follow a golden light over the bridges. Return to the same corner. Repeat slightly faster.', 'Repeat the two piano notes too soon.')
shot(59,'door','Even when I barely enjoyed it anymore.',
     'Pull back. Ren stands small in the reflection. The door grows brighter but stays shut.', 'Keep the tremolo. Leave out the bass.')
shot(61.5,'calendar','I counted the days.',
     'The pen digs into the paper. Keep the calendar markings soft.', 'Pen against paper.')
shot(64,'drawer','I hid my phone.',
     'A hand feels for the phone behind the notebooks. The drawer opens an inch.', 'Wood scrapes over wood.')
shot(66,'tap','“Last time.”',
     'Repeat the opening composition. No clock. The fingertip pauses.', 'A dry touch.')
shot(70.5,'tear','I hated waking up to another broken promise.',
     'Stay close. One tear, the hand over his mouth, the first hint of day. Give him time.', 'Remove the piano for one beat.')
shot(74.5,'broken','I finally took the bridge to Mr. Ito.',
     'A broken joint sits in the same position as before. Let afternoon light creep across it.', 'A little wood on the workbench.')
shot(80,'mentor','“I keep going back to porn. How do I stop?”',
     'Two adults, one workbench. Ren looks down at the seam when he asks. Ito turns toward him.', 'Ren speaks quietly. No advice yet.', 'Ren')
shot(83,'pinch','“My hand’s cramping.”',
     'Ren pinches two strips of wood as the glue sets. Show a tremor in his thumb.', 'Let the workshop go quiet.', 'Ren')
shot(86.5,'ito','“Were you going to hold it all night?”',
     'Hold on the old craftsman. A small lift of his eyebrow. He reaches below frame.', 'A soft clink from the drawer.', 'Mr. Ito')
shot(89,'clamp','','The red-handled clamp takes the weight. Ren lets go. Do not cut until the joint holds.', 'Metal seats with one soft click.')
shot(94,'ito','“You’ve been trying hard. Give yourself the right tool.”',
     'Keep the line private. Ito looks at the clamp, then up at Ren. Let the image carry the comparison.', 'Warm low strings come back.', 'Mr. Ito')

shot(97,'look','I knew what to search for.',
     'Turn back to Ren. His eyes drop to the clamp. He exhales and looks back at Ito.', 'A tiny breath and a chair creak.')
shot(100,'search','','At his desk, Ren searches for an adult content blocker. Keep his eyes and the edge of the phone in focus.', 'A few quiet taps. Set the search words in post.')
shot(103,'phone','I downloaded Unlure.',
     'Over Ren’s shoulder. Hold a steady phone. The install indicator fills on the last beat.', 'A restrained confirmation tone.')
shot(105,'tap','That night, I tried again.',
     'Repeat the opening finger insert, exactly the same framing and speed.', 'The old lamp click, then a tap.')
shot(107.5,'block','','Use the real block screen detail. Hold long enough to read the headline.', 'Use the sound of the clamp seating.')
shot(109,'guide','','Insert the real breathing screen. Match its gold circle to the iris.', 'One warm harmonic.')
shot(110.5,'eyes','I still wanted to.',
     'The blue catches in his eyes. Hold the jaw tight, shoulders raised.', 'Let the breath catch.')
shot(114,'breathe','But I had a second to decide.',
     'Ren closes both eyes. He lets one whole breath out through his nose. Shoulders soften.', 'An exhale without a musical accent.')
shot(118,'charging','I charged my phone out in the hall.',
     'Track away from the charging cable, just outside the bedroom door. Leave it there.', 'Cable seats, then the soft sound of bedding.')
shot(122,'sorry','“Emi, I left you to do it all. I’m sorry.”',
     'Back at university. He faces Emi and keeps his head bowed until the last word.', 'Studio sound. No score accent.', 'Ren')
shot(125,'glue','“Good. You’re doing the railings.”',
     'Let her sit with the apology before she offers the glue. She means it.', 'A tiny plastic rattle.', 'Emi')
shot(129,'build','We stayed late for three weeks.',
     'Emi checks the spacing as he places a post. The miniature catches the sun.', 'Small wood and paper sounds return.')
shot(133,'present','This time, we passed.',
     'Move past shoulders to reveal them presenting together and the completed arch between them.', 'A couple of chairs shift. Applause stays distant.')
shot(136,'gym','My first workout lasted ten minutes.',
     'He finishes one controlled curl and lowers the weight carefully. A drop of sweat falls.', 'Rubber foot on the mat.')
shot(138.5,'gymdoor','I went back on Tuesday.',
     'Reuse the gym entrance from earlier. This time move across the threshold.', 'Now the gym sounds come closer.')
shot(141,'dawn','Then most Tuesdays.',
     'Weeks pass. Light finds the bridge between the rooftops. Open the frame toward the sun.', 'The two opening notes find a third.')
shot(143,'laces','','Kneeling in the entryway, he pulls one lace tight.', 'Cotton on cotton.')
shot(144.5,'step','','Cut low to one black shoe leaving the wet paving.', 'Let the first footfall land dead centre.')
shot(148,'bridge','','In profile, Ren runs across the actual bridge. Keep the shot wide and the low sun still.', 'Steps travel from left to right.')
shot(152,'invite','“Ren? Got five minutes for coffee?”',
     'Months later, Emi, in her spring coat, glances up at him. Her breath turns into a little laugh.', 'Lose the footsteps. Keep the water.', 'Emi')
shot(155.5,'reply','“I’ve got all afternoon.”',
     'Reverse on Ren against falling petals. Let the smile arrive a beat after the line.', 'He almost laughs at his own answer.', 'Ren')
shot(159,'hands','That was our first date.',
     'Two hands meet. Let one little finger hook the other before they lace together.', 'Rustling cuffs and water below.')
shot(162,'couple','','Stay with them walking, hand in hand. Let their laughter drift out over the river.', 'The melody resolves. No spoken tag.')
shot(166,'end','','Cut to the Unlure mark on deep night blue. Place the URL last.', 'Let the piano decay into the distance.')
DURATION=cuts[-1].end

def tc(t):
    return f'{int(t//60):02d}:{int(t%60):02d}'+('.5' if t%1 else '')
def srt_stamp(t):
    n=round(t*1000)
    return f'{n//3600000:02d}:{n//60000%60:02d}:{n//1000%60:02d},{n%1000:03d}'
def wrap(s,cap=40):
    if len(s)<=cap: return [s]
    pivot=min([i for i,c in enumerate(s) if c==' '],key=lambda i:abs(i-len(s)/2))
    return [s[:pivot],s[pivot+1:]]
def cue(c):
    return c.start+(.22 if c.length>2.6 else .08),c.end-.15
if __name__=='__main__':
    captions=[]
    for c in cuts:
        if c.line:
            start,end=cue(c)
            captions.append(str(len(captions)+1)+'\n'+srt_stamp(start)+' --> '+srt_stamp(end)+'\n'+'\n'.join(wrap(c.line.strip('“”'))))
    (HERE/'Five-Minutes.en.srt').write_text('\n\n'.join(captions)+'\n')
