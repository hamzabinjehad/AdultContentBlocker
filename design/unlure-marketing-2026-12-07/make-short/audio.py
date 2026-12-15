import subprocess, wave, json
L=["One A M.","Alone.","Phone in your hand.","The urge feels like an order.","It isn't. It's a wave.","It rises, it peaks, and it falls.","Three moves.","Stand up.","Put the phone face down, in another room.","Breathe out longer than you breathe in. Ten times.","You never had to obey it.","Unlure blocks it when you can't. It's free."]
gap=[.25,.25,.55,.45,.35,.6,.3,.35,.35,.6,.9,1.2]
R=44100; out=wave.open('voice.wav','wb'); out.setnchannels(1); out.setsampwidth(2); out.setframerate(R)
t=0.4; out.writeframes(b'\0\0'*int(R*t)); T=[]
for i,s in enumerate(L):
    f=f'a/{i}.wav'
    subprocess.run(['say','-v','Daniel','-r','160','-o',f,'--data-format=LEI16@44100',s],check=True)
    w=wave.open(f); d=w.readframes(w.getnframes()); n=w.getnframes()/R
    out.writeframes(d); T.append((round(t,3),round(t+n,3))); t+=n
    out.writeframes(b'\0\0'*int(R*gap[i])); t+=gap[i]
out.close(); json.dump({'T':T,'total':round(t,3)},open('t.json','w')); print(t)
