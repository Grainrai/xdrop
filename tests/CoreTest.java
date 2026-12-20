package com.lucas.xgif;
import java.io.*;
import java.util.*;
public final class CoreTest{
  static void check(boolean p){if(!p)throw new AssertionError();}
  public static void main(String[] args)throws Exception{
    check("12345".equals(Links.postId("https://x.com/user/status/12345?s=20")));
    check("12345".equals(Links.postId("https://twitter.com/i/web/status/12345")));
    check(Links.postId("https://x.com.evil.org/a/status/1")==null);
    check(Links.postId("https://x.com@evil.org/a/status/1")==null);
    check(Links.media("https://video.twimg.com/tweet_video/test.mp4"));
    check(!Links.media("https://video.twimg.com.evil.org/x.mp4"));
    check(Links.media("https://pbs.twimg.com/media/test?format=gif&name=orig"));
    check("https://x.com/a/status/12345".equals(Links.extract("分享 https://x.com/a/status/12345。")));
    check("gif".equals(Links.type("GIF89a".getBytes(),6)));
    check("mp4".equals(Links.type(new byte[]{0,0,0,32,'f','t','y','p','i','s','o','m'},12)));
    check(Links.type("bad file".getBytes(),8)==null);
    int w=320,h=240; Random r=new Random(42);
    try(GifEncoder gif=new GifEncoder(new FileOutputStream(args[0]),w,h)){
      for(int j=0;j<3;j++){int[] pixels=new int[w*h];for(int i=0;i<pixels.length;i++)pixels[i]=j==0?0xff00ff00:r.nextInt()|0xff000000;gif.frame(pixels,8+j);}
    }
    System.out.println("Links and encoder tests passed");
  }
}
