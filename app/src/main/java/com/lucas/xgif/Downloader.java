package com.lucas.xgif;

import android.content.*;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import org.json.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class Downloader {
    interface Progress {void update(String text,int percent);}
    static final long LIMIT=64L*1024*1024;
    static void stopped() throws InterruptedIOException {if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("已取消");}
    static HttpURLConnection connect(String url,boolean metadata)throws IOException{
        for(int redirects=0;redirects<4;redirects++){
            stopped();
            boolean trusted=metadata ? url.startsWith("https://cdn.syndication.twimg.com/tweet-result?") : Links.media(url);
            if(!trusted)throw new IOException("媒体地址无效或跳转不受支持");
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
            c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent","Mozilla/5.0 (Android) GIF Drop/1.0");
            c.setRequestProperty("Accept",metadata?"application/json":"*/*");
            try{
                int status=c.getResponseCode();
                if(status>=300&&status<400){String loc=c.getHeaderField("Location");c.disconnect();if(loc==null)throw new IOException("无效跳转");url=new URL(new URL(url),loc).toString();continue;}
                if(status==429)throw new IOException("X 请求过于频繁，请稍后重试");
                if(status==401||status==403||status==404)throw new IOException("帖子或媒体不可公开访问（HTTP "+status+"）");
                if(status!=200)throw new IOException("服务器返回 HTTP "+status);
                return c;
            }catch(IOException e){c.disconnect();throw e;}
        }
        throw new IOException("跳转次数过多");
    }
    static String resolve(String id,String token)throws Exception{
        HttpURLConnection c=connect("https://cdn.syndication.twimg.com/tweet-result?id="+id+"&lang=en&token="+token,true);
        try(InputStream in=c.getInputStream()){
            ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){stopped();if(b.size()+n>2*1024*1024)throw new IOException("帖子数据过大");b.write(buf,0,n);}
            JSONObject root=new JSONObject(b.toString("UTF-8"));
            String returnedId=root.optString("id_str","");
            if(!returnedId.isEmpty()&&!id.equals(returnedId))throw new IOException("帖子标识不匹配");
            JSONArray details=root.optJSONArray("mediaDetails");
            if(details==null){JSONObject ext=root.optJSONObject("extended_entities");if(ext!=null)details=ext.optJSONArray("media");}
            if(details==null)throw new IOException("未找到公开动图；请尝试媒体直链");
            String best=null;long bestRate=-1;
            for(int i=0;i<details.length();i++){
                JSONObject m=details.optJSONObject(i);
                if(m==null||!"animated_gif".equals(m.optString("type")))continue;
                JSONObject info=m.optJSONObject("video_info"); JSONArray variants=info==null?null:info.optJSONArray("variants");
                if(variants!=null)for(int j=0;j<variants.length();j++){
                    JSONObject v=variants.optJSONObject(j);if(v==null)continue;
                    String u=v.optString("url");long rate=v.optLong("bitrate",0);
                    if(Links.media(u)&&"video/mp4".equals(v.optString("content_type"))&&rate>bestRate){best=u;bestRate=rate;}
                }
                if(best!=null)return best;
                String direct=m.optString("media_url_https");
                if(Links.media(direct))return direct;
            }
            throw new IOException("该帖子没有可下载的 GIF（普通视频不自动识别为动图）");
        }finally{c.disconnect();}
    }
    static String download(String url,File file,Progress progress)throws Exception{
        HttpURLConnection c=connect(url,false);
        try{
            long total=c.getContentLengthLong();
            if(total>LIMIT)throw new IOException("媒体超过 64 MB 上限");
            try(InputStream in=c.getInputStream();OutputStream out=new BufferedOutputStream(new FileOutputStream(file))){
                byte[] header=new byte[12];int count=0,n;
                while(count<header.length&&(n=in.read(header,count,header.length-count))>0)count+=n;
                String format=Links.type(header,count);if(format==null)throw new IOException("返回的文件不是 GIF 或 MP4");
                out.write(header,0,count);long done=count;byte[] buf=new byte[32768];int previous=-2;
                while((n=in.read(buf))!=-1){stopped();done+=n;if(done>LIMIT)throw new IOException("媒体超过 64 MB 上限");out.write(buf,0,n);
                    int p=total>0?(int)(done*100/total):-1;
                    if(p!=previous){progress.update("正在下载 · "+(done/1024)+" KB",p);previous=p;}
                }
                if(total>0&&total!=done)throw new IOException("下载不完整");
                return format;
            }
        }finally{c.disconnect();}
    }
    static void convert(File source,File target,int maxSide,int fps,Progress progress)throws Exception{
        MediaMetadataRetriever r=new MediaMetadataRetriever();
        try{
            r.setDataSource(source.getAbsolutePath());long duration=Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            if(duration<=0||duration>20000)throw new IOException("动图时长超过 20 秒或无法读取，请保存原始 MP4");
            Bitmap first=r.getFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST);
            if(first==null)throw new IOException("无法解码动图");
            int ow=first.getWidth(),oh=first.getHeight();first.recycle();
            double scale=Math.min(1.0,maxSide/(double)Math.max(ow,oh));
            int w=Math.max(1,(int)Math.round(ow*scale)),h=Math.max(1,(int)Math.round(oh*scale));
            int frames=(int)Math.ceil(duration*fps/1000.0),prevDelay=0;
            try(GifEncoder encoder=new GifEncoder(new BufferedOutputStream(new FileOutputStream(target)),w,h)){
                for(int i=0;i<frames;i++){
                    stopped();
                    long us=Math.min(duration*1000-1,Math.round(i*1000000.0/fps));
                    Bitmap frame=r.getScaledFrameAtTime(us,MediaMetadataRetriever.OPTION_CLOSEST,w,h);
                    if(frame==null)throw new IOException("无法读取第 "+(i+1)+" 帧");
                    Bitmap resized=frame;
                    try {
                        if(frame.getWidth()!=w||frame.getHeight()!=h)resized=Bitmap.createScaledBitmap(frame,w,h,true);
                        int[] pixels=new int[w*h];resized.getPixels(pixels,0,w,0,0,w,h);
                        int end=(int)Math.round(Math.min(duration,(i+1)*1000.0/fps)/10.0);
                        encoder.frame(pixels,Math.max(1,end-prevDelay));prevDelay=end;
                    }finally{if(resized!=frame)resized.recycle();frame.recycle();}
                    if(target.length()>LIMIT)throw new IOException("转换结果超过 64 MB，请降低画质");
                    progress.update("正在转换 GIF · "+(i+1)+"/"+frames,(i+1)*100/frames);
                }
            }
        }finally{r.release();}
    }
    static SavedMedia save(Context context,File file,String ext,String id)throws Exception{
        boolean gif="gif".equals(ext);
        String name="XGIF_"+(id==null?"media":id)+"_"+new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date())+"."+ext;
        ContentValues values=new ContentValues(); values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
        values.put(MediaStore.MediaColumns.MIME_TYPE,gif?"image/gif":"video/mp4");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH,(gif?Environment.DIRECTORY_PICTURES:Environment.DIRECTORY_MOVIES)+"/GIF Drop");
        values.put(MediaStore.MediaColumns.IS_PENDING,1);
        ContentResolver cr=context.getContentResolver();
        Uri uri=cr.insert(gif?MediaStore.Images.Media.EXTERNAL_CONTENT_URI:MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values);
        if(uri==null)throw new IOException("无法创建相册文件");
        try{
            try(InputStream in=new FileInputStream(file);OutputStream out=cr.openOutputStream(uri)){
                if(out==null)throw new IOException("无法写入相册");byte[] buf=new byte[32768];int n;
                while((n=in.read(buf))!=-1){stopped();out.write(buf,0,n);}
            }
            stopped();values.clear();values.put(MediaStore.MediaColumns.IS_PENDING,0);if(cr.update(uri,values,null,null)<=0)throw new IOException("无法完成相册保存");
            return new SavedMedia(uri,name,ext);
        }catch(Exception e){cr.delete(uri,null,null);throw e;}
    }
    static class SavedMedia{
        final Uri uri;final String name,ext;
        SavedMedia(Uri u,String n,String e){uri=u;name=n;ext=e;}
    }
}
