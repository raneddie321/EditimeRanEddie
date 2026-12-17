"""From repo root, pass the scratch directory used by narrate.py. Requires ffmpeg, numpy and Robolectric captures."""
import ast, sys, subprocess, wave
from pathlib import Path
import numpy as np

scratch=Path(sys.argv[1])
lines=ast.literal_eval(next(x.value for x in ast.parse(Path('tools/narrate.py').read_text()).body if isinstance(x,ast.Assign) and x.targets[0].id=='lines'))
names=['welcome','before','prompt','chat','settings','rtl']
headings=['Meet Editime.','Five seconds.','Ask for a cut.','Four seconds.','Your settings.','Your edit.']
sub=['Android development preview','Start with a clip on the timeline','Choose a local command','Trimmed and muted','Review or undo your changes','English and Hebrew']
times=[5,5,6,6,8,5]
sr=22050
audio=np.zeros(sr*sum(times))
cues=['WEBVTT','']
offset=0
playlist=[]
for i,sec in enumerate(times):
    with wave.open(str(scratch/f'line{i}.wav')) as f:
        speech=np.frombuffer(f.readframes(f.getnframes()),dtype='<i2').astype(float)
        start=offset*sr+sr//3
        audio[start:start+len(speech)]+=speech*0.85
    cues.extend([f'00:00:{offset:02d}.300 --> 00:00:{offset+sec:02d}.000',lines[i],''])
    shot=Path('android/build/screens')/f'phone-{names[i]}.png'
    dest=scratch/f'shot{i}.mp4'
    layout='scale=-2:640,pad=iw+18:ih+18:9:9:0x282C37,pad=1280:720:828:30:0x0A0D14'
    for label,y,size,col in [(f'EDITIME    /    0{i+1}',178,22,'0x85A8FF'),(headings[i],277,73,'white'),(sub[i],390,29,'0xC1C6D2')]:
        layout+=f",drawtext=fontfile=/usr/share/fonts/truetype/dejavu/DejaVuSans{'-Bold' if size==73 else ''}.ttf:text='{label}':x=90:y={y}:fontsize={size}:fontcolor={col}"
    layout+=f",fade=t=in:d=0.22,fade=t=out:st={sec-.22}:d=0.22"
    subprocess.run(['ffmpeg','-y','-loglevel','error','-loop','1','-framerate','24','-i',str(shot),'-t',str(sec),'-vf',layout,'-c:v','libx264','-preset','veryfast','-crf','17','-pix_fmt','yuv420p',str(dest)],check=True)
    playlist.append("file '"+str(dest.resolve())+"'")
    offset+=sec
# Original synthesized score with a short percussive attack and a decaying bell.
for beat in range(2*sum(times)):
    begin=beat*sr//2
    t=np.arange(min(sr*2,len(audio)-begin))/sr
    chord=[[50,57,64,66],[45,52,59,61],[47,54,61,62],[43,50,57,59]][(beat//8)%4]
    f=440*2**((chord[[0,2,1,3,0,1,2,3][beat%8]]-69)/12)
    env=(1-np.exp(-90*t))*np.exp(-3*t)
    audio[begin:begin+len(t)]+=1150*env*(np.sin(2*np.pi*f*t)+.23*np.sin(4*np.pi*f*t))
audio[-sr:]*=np.linspace(1,0,sr)
with wave.open(str(scratch/'mix.wav'),'wb') as f:
    f.setparams((1,2,sr,0,'NONE','NONE'))
    f.writeframes(np.clip(audio,-32000,32000).astype('<i2').tobytes())
(scratch/'list').write_text('\n'.join(playlist))
Path('public/guide.vtt').write_text('\n'.join(cues))
subprocess.run(['ffmpeg','-y','-loglevel','error','-f','concat','-safe','0','-i',str(scratch/'list'),'-i',str(scratch/'mix.wav'),'-c:v','copy','-c:a','aac','-b:a','96k','-movflags','+faststart','public/guide.mp4'],check=True)
