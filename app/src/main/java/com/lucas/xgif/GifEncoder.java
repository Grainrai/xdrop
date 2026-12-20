package com.lucas.xgif;
import java.io.*;
import java.util.*;
/** GIF89a, global RGB332 color table, per-frame LZW and infinite looping. */
final class GifEncoder implements Closeable {
    private final OutputStream out;
    private final int w,h;
    private boolean closed;
    GifEncoder(OutputStream out,int w,int h)throws IOException{
        if(w<1||h<1||w>65535||h>65535)throw new IllegalArgumentException();
        this.out=out;this.w=w;this.h=h;
        out.write("GIF89a".getBytes("US-ASCII"));word(w);word(h);out.write(0xF7);out.write(0);out.write(0);
        for(int i=0;i<256;i++){out.write(((i>>5)&7)*255/7);out.write(((i>>2)&7)*255/7);out.write((i&3)*255/3);}
        out.write(new byte[]{0x21,(byte)0xFF,11});out.write("NETSCAPE2.0".getBytes("US-ASCII"));
        out.write(new byte[]{3,1,0,0,0});
    }
    private void word(int n)throws IOException{out.write(n&255);out.write((n>>8)&255);}
    void frame(int[] argb,int delayCs)throws IOException{
        if(closed||argb.length!=w*h)throw new IllegalArgumentException();
        out.write(new byte[]{0x21,(byte)0xF9,4,4});word(Math.max(1,Math.min(65535,delayCs)));out.write(0);out.write(0);
        out.write(0x2C);word(0);word(0);word(w);word(h);out.write(0);out.write(8);
        byte[] indices=new byte[argb.length];
        for(int i=0;i<argb.length;i++){
          int p=argb[i];int r=(p>>16)&255,g=(p>>8)&255,b=p&255;
          indices[i]=(byte)(((r*7+127)/255<<5)|((g*7+127)/255<<2)|((b*3+127)/255));
        }
        ByteArrayOutputStream raw=new ByteArrayOutputStream();Bits bits=new Bits(raw);
        HashMap<Integer,Integer> dict=new HashMap<>();int next=258,width=9;bits.put(256,width);
        int prefix=indices[0]&255;
        for(int i=1;i<indices.length;i++){
            int c=indices[i]&255,key=(prefix<<8)|c;Integer found=dict.get(key);
            if(found!=null){prefix=found;continue;}
            bits.put(prefix,width);
            if(next<4096){
                if(next==(1<<width)&&width<12)width++;
                dict.put(key,next++);
            }else{bits.put(256,width);dict.clear();next=258;width=9;}
            prefix=c;
        }
        bits.put(prefix,width);
        if(next==(1<<width)&&width<12)width++;
        bits.put(257,width);bits.finish();
        byte[] data=raw.toByteArray();
        for(int i=0;i<data.length;i+=255){int n=Math.min(255,data.length-i);out.write(n);out.write(data,i,n);}out.write(0);
    }
    public void close()throws IOException{if(!closed){closed=true;out.write(0x3B);out.flush();out.close();}}
    private static final class Bits{
       final OutputStream out;int buf,count;
       Bits(OutputStream o){out=o;}
       void put(int code,int n)throws IOException{buf|=code<<count;count+=n;while(count>=8){out.write(buf&255);buf>>>=8;count-=8;}}
       void finish()throws IOException{if(count>0)out.write(buf&255);}
    }
}
