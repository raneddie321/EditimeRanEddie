package com.raneddie.editime;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.nio.ByteOrder;

final class AudioScan {
    static Pauses analyze(Context context,Project.Clip clip)throws Exception{
        var extractor=new MediaExtractor();
        MediaCodec codec=null;
        try{
            extractor.setDataSource(context,Uri.parse(clip.uri),null);
            for(int track=0;track<extractor.getTrackCount();track++){
                var format=extractor.getTrackFormat(track);
                String mime=format.getString(MediaFormat.KEY_MIME);
                if(!mime.startsWith("audio/"))continue;
                extractor.selectTrack(track);
                extractor.seekTo(clip.start*1000,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                codec=MediaCodec.createDecoderByType(mime);
                codec.configure(format,null,null,0);
                codec.start();
                var info=new MediaCodec.BufferInfo();
                var detector=new Pauses();
                boolean draining=false;
                long last=-1;
                while(!Thread.interrupted()){
                    if(!draining){
                        int input=codec.dequeueInputBuffer(10000);
                        if(input>=0){
                            long time=extractor.getSampleTime();
                            int size=time<0||time>=clip.end*1000?-1:extractor.readSampleData(codec.getInputBuffer(input),0);
                            draining=size<0;
                            codec.queueInputBuffer(input,0,Math.max(size,0),Math.max(time,0),draining?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
                            if(!draining)extractor.advance();
                        }
                    }
                    int output=codec.dequeueOutputBuffer(info,10000);
                    if(output<0)continue;
                    if(info.size>0){
                        var fmt=codec.getOutputFormat(output);
                        if(fmt.getInteger(MediaFormat.KEY_PCM_ENCODING,2)!=2)throw new IllegalArgumentException();
                        long hz=(long)fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)*fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                        var samples=codec.getOutputBuffer(output).order(ByteOrder.nativeOrder()).asShortBuffer();
                        for(int i=0;i<samples.limit();i++){
                            long ms=info.presentationTimeUs/1000+i*1000L/hz;
                            if(ms>=clip.start&&ms<clip.end){detector.sample(ms,samples.get(i));last=ms;}
                        }
                    }
                    codec.releaseOutputBuffer(output,false);
                    if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0){
                        if(last<0)throw new IllegalArgumentException();
                        detector.finish(last);
                        return detector;
                    }
                }
                throw new InterruptedException();
            }
            throw new IllegalArgumentException();
        }finally{
            if(codec!=null)codec.release();
            extractor.release();
        }
    }
}
