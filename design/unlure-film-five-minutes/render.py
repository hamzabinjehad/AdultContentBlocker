"""Rebuild the editorial cut from its PNG keys, score, and timeline."""
from cut import *
import subprocess,sys

def call(*args):
    subprocess.run(args,cwd=HERE,check=True)
if not (WORK/'mix.wav').exists() or '--score' in sys.argv:
    call(sys.executable,'music.py')
call(sys.executable,'cut.py')
call(sys.executable,'layout.py')
call('clang++','-O3','-ffast-math','-std=c++17','camera.cpp','-o',WORK/'camera')
ar='--arabic' in sys.argv
if ar:call(sys.executable,'arabic.py')
vf='scale=out_color_matrix=bt709'
if ar:vf+=",subtitles=Five-Minutes.ar.srt:force_style='Encoding=-1,FontName=Geeza Pro,FontSize=21,Bold=1,Outline=0.9,Shadow=1,MarginV=20,PrimaryColour=&H00F3F8FF,OutlineColour=&H00150F07,BackColour=&H780F0906'"
with subprocess.Popen([WORK/'camera']+(['ar'] if ar else []),cwd=WORK,stdout=subprocess.PIPE) as camera:
    cmd=[FF,'-nostdin','-v','error','-y','-f','rawvideo','-pixel_format','rgb24','-video_size','1280x720','-framerate','24','-i','pipe:0','-i',WORK/'mix.wav','-c:v','libx264','-preset','veryfast','-crf','17','-pix_fmt','yuv420p','-vf',vf,'-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709','-c:a','aac','-af','loudnorm=I=-16:TP=-1.5:LRA=11','-ar','48000','-b:a','192k','-movflags','+faststart','-metadata','title=Five Minutes | An Unlure animatic',HERE/('Five-Minutes-AR.mp4' if ar else 'Five-Minutes.mp4')]
    subprocess.run(cmd,stdin=camera.stdout,check=True)
    if camera.wait(): raise RuntimeError('Picture stream incomplete.')

