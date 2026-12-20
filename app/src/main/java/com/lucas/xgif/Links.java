package com.lucas.xgif;
import java.net.URI;
import java.util.Locale;
import java.util.regex.*;
final class Links {
    static final Pattern URL=Pattern.compile("https?://[^\\s<>\\\"']+",Pattern.CASE_INSENSITIVE);
    static final Pattern POST=Pattern.compile("^/(?:[A-Za-z0-9_]+/status|i/web/status|i/status)/([0-9]{1,20})(?:/.*)?$");
    static String extract(String source) {
        Matcher m=URL.matcher(source==null?"":source);
        while(m.find()){
            String s=m.group().replaceAll("[),.;，。]+$","");
            if(postId(s)!=null || media(s)) return s;
        }
        throw new IllegalArgumentException("请粘贴 X / Twitter 帖子链接或 twimg 动图直链");
    }
    static URI uri(String value){
        try { URI u=URI.create(value); if(!"https".equalsIgnoreCase(u.getScheme())||u.getUserInfo()!=null||u.getPort()!=-1||u.getHost()==null)return null;return u;}
        catch(Exception e){return null;}
    }
    static String postId(String value){
        URI u=uri(value); if(u==null)return null;
        String h=u.getHost().toLowerCase(Locale.ROOT);
        if(!h.equals("x.com")&&!h.equals("www.x.com")&&!h.equals("twitter.com")&&!h.equals("www.twitter.com")&&!h.equals("mobile.twitter.com"))return null;
        Matcher m=POST.matcher(u.getPath());return m.matches()?m.group(1):null;
    }
    static boolean media(String value){
        URI u=uri(value);if(u==null)return false;
        String h=u.getHost().toLowerCase(Locale.ROOT),p=u.getPath().toLowerCase(Locale.ROOT);
        return (h.equals("video.twimg.com")&&p.endsWith(".mp4"))||(h.equals("pbs.twimg.com")&&(p.endsWith(".gif")|| "format=gif".equals(u.getQuery())||(u.getQuery()!=null && Pattern.compile("(^|&)format=gif(&|$)").matcher(u.getQuery()).find())));
    }
    static String type(byte[] b, int n){
        if(n>=6 && b[0]=='G'&&b[1]=='I'&&b[2]=='F'&&b[3]=='8'&&(b[4]=='7'||b[4]=='9')&&b[5]=='a')return "gif";
        if(n>=12 && b[4]=='f'&&b[5]=='t'&&b[6]=='y'&&b[7]=='p')return "mp4";
        return null;
    }
}
