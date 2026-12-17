"""Run in a scratch directory with Piper's en_US-ljspeech-medium files as voice.onnx and voice.onnx.json."""
import wave
from piper import PiperVoice
voice=PiperVoice.load('voice.onnx')
lines=[
'Meet Editime. A first look at video editing on Android.',
'Here, a five second test clip is already on the timeline.',
'Choose an offline command. Trim the first second, and mute the sound.',
'Tap apply. The timeline now runs four seconds, with the clip muted.',
'Open project settings to undo the change, or choose an output height before exporting.',
'Switch between English and Hebrew. Your footage. Your edit.'
]
for i,line in enumerate(lines):
    with wave.open(f'line{i}.wav','wb') as out:
        voice.synthesize_wav(line,out)
        print(i,out.getnframes()/out.getframerate())
