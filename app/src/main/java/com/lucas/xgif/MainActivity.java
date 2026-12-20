package com.lucas.xgif;
import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebView;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    final int BG=0xfff5f5f2,WHITE=0xffffffff,INK=0xff172c29,MUTED=0xff62716b,GREEN=0xff165d50,LIGHT=0xffe0eee7;
    LinearLayout root;EditText link;Button paste,start,cancel,open,share;TextView state,filename;ProgressBar progress;
    RadioGroup format,quality;WebView tokenView;ExecutorService executor=Executors.newSingleThreadExecutor();Future<?> task;
    boolean busy=false;boolean tokenReady=false;Runnable pendingToken;int generation=0;Downloader.SavedMedia result;
    int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    GradientDrawable bg(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    void add(LinearLayout l,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);l.addView(v,p);}
    void weighted(LinearLayout l,View v,int left){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(52),1);p.leftMargin=dp(left);l.addView(v,p);}
    Button button(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(primary?WHITE:GREEN);b.setBackground(bg(primary?GREEN:LIGHT,14));b.setMinHeight(dp(48));return b;}
    RadioButton radio(String label,int id){RadioButton b=new RadioButton(this);b.setId(id);b.setText(label);b.setTextSize(14);b.setTextColor(INK);b.setPadding(dp(4),dp(3),dp(10),dp(3));return b;}
    LinearLayout card(){LinearLayout c=column();c.setBackground(bg(WHITE,22));c.setPadding(dp(18),dp(18),dp(18),dp(18));return c;}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        root=column();root.setPadding(dp(22),dp(24),dp(22),dp(22));scroll.addView(root);setContentView(scroll);
        if(android.os.Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime());
            scroll.setPadding(bars.left, bars.top,bars.right,bars.bottom);
            return i;
        });
        add(root,text("GIF Drop",34,INK,true),0);add(root,text("从 X 保存你喜欢的动图",15,MUTED,false),4);
        LinearLayout c=card();add(root,c,24);add(c,text("动图链接",19,INK,true),0);
        link=new EditText(this);link.setTextSize(15);link.setTextColor(INK);link.setHintTextColor(MUTED);link.setHint("https://x.com/…/status/…");link.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);link.setSingleLine(false);link.setMaxLines(3);link.setPadding(dp(13),dp(14),dp(13),dp(14));link.setBackground(bg(BG,12));add(c,link,14);
        paste=button("粘贴链接",false);add(c,paste,10);paste.setOnClickListener(v->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cm.hasPrimaryClip()){CharSequence s=cm.getPrimaryClip().getItemAt(0).coerceToText(this);link.setText(s);link.setSelection(link.length());}else Toast.makeText(this,"剪贴板为空",Toast.LENGTH_SHORT).show();});
        LinearLayout opts=card();add(root,opts,14);add(opts,text("保存格式",18,INK,true),0);
        format=new RadioGroup(this);format.setOrientation(RadioGroup.HORIZONTAL);format.addView(radio("GIF 动图",101));format.addView(radio("保留原始文件",102));format.check(101);add(opts,format,12);
        TextView qualityLabel=text("GIF 画质（最长边）",14,MUTED,false);add(opts,qualityLabel,13);
        quality=new RadioGroup(this);quality.setOrientation(RadioGroup.VERTICAL);quality.addView(radio("均衡 · 480px / 12fps",201));quality.addView(radio("高清 · 640px / 15fps",202));quality.addView(radio("省空间 · 320px / 10fps",203));quality.check(201);add(opts,quality,5);
        format.setOnCheckedChangeListener((g,id)->{qualityLabel.setVisibility(id==101?View.VISIBLE:View.GONE);quality.setVisibility(id==101?View.VISIBLE:View.GONE);});
        start=button("下载并保存",true);add(root,start,18);start.setOnClickListener(v->start());
        LinearLayout status=card();add(root,status,16);state=text("等待链接",17,INK,true);add(status,state,0);progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setVisibility(View.GONE);add(status,progress,12);
        filename=text("",13,MUTED,false);filename.setVisibility(View.GONE);add(status,filename,8);
        cancel=button("取消任务",false);cancel.setVisibility(View.GONE);add(status,cancel,12);cancel.setOnClickListener(v->cancel());
        LinearLayout resultRow=row();open=button("打开文件",false);share=button("分享文件",false);weighted(resultRow,open,0);weighted(resultRow,share,9);add(status,resultRow,14);
        open.setVisibility(View.GONE);share.setVisibility(View.GONE);open.setOnClickListener(v->openFile(false));share.setOnClickListener(v->openFile(true));
        add(root,text("也可以在 X 中点击分享 → GIF Drop。仅支持公开动图及媒体直链，无需登录。",13,MUTED,false),18);
        tokenView=new WebView(this);tokenView.getSettings().setJavaScriptEnabled(true);tokenView.getSettings().setAllowFileAccess(false);tokenView.getSettings().setAllowContentAccess(false);tokenView.getSettings().setBlockNetworkLoads(true);
        tokenView.setWebViewClient(new android.webkit.WebViewClient(){
            @Override public void onPageFinished(WebView v,String url){tokenReady=true;Runnable pending=pendingToken;pendingToken=null;if(pending!=null)pending.run();}
        });
        tokenView.loadDataWithBaseURL(null,"<html><body></body></html>","text/html","UTF-8",null);
        if(b!=null){link.setText(b.getString("link",""));format.check(b.getInt("format",101));quality.check(b.getInt("quality",201));}else receive(getIntent());
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("link",link.getText().toString());b.putInt("format",format.getCheckedRadioButtonId());b.putInt("quality",quality.getCheckedRadioButtonId());}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);receive(i);}
    void receive(Intent i){if(Intent.ACTION_SEND.equals(i.getAction())){if(busy){Toast.makeText(this,"请先完成或取消当前下载",Toast.LENGTH_SHORT).show();return;}String s=i.getStringExtra(Intent.EXTRA_TEXT);if(s!=null){link.setText(s);link.setSelection(link.length());}}}
    void setBusy(boolean b){busy=b;start.setEnabled(!b);paste.setEnabled(!b);link.setEnabled(!b);for(int i=0;i<format.getChildCount();i++)format.getChildAt(i).setEnabled(!b);for(int i=0;i<quality.getChildCount();i++)quality.getChildAt(i).setEnabled(!b);cancel.setVisibility(b?View.VISIBLE:View.GONE);progress.setVisibility(b?View.VISIBLE:View.GONE);}
    void start(){
        if(busy)return;String url;
        try{url=Links.extract(link.getText().toString());}catch(Exception e){state.setText(e.getMessage());return;}
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(link.getWindowToken(),0);link.clearFocus();
        result=null;open.setVisibility(View.GONE);share.setVisibility(View.GONE);filename.setVisibility(View.GONE);setBusy(true);state.setText("正在解析链接…");progress.setIndeterminate(true);
        int job=++generation;String id=Links.postId(url);boolean wantGif=format.getCheckedRadioButtonId()==101;int q=quality.getCheckedRadioButtonId(),side=q==202?640:q==203?320:480,fps=q==202?15:q==203?10:12;
        if(id==null){launch(job,url,null,null,wantGif,side,fps);return;}
        Runnable eval=()->tokenView.evaluateJavascript("((Number('"+id+"')/1e15)*Math.PI).toString(36).replace(/(0+|\\.)/g,'')",value->{
            if(!busy||job!=generation)return;
            String token=value==null?"":value.replace("\"","");
            if(!token.matches("[0-9a-z]+")){fail(job,"无法生成解析参数，请重试");return;}
            launch(job,url,id,token,wantGif,side,fps);
        });
        if(tokenReady)eval.run();else{pendingToken=eval;link.postDelayed(()->{if(job==generation&&busy&&!tokenReady){pendingToken=null;fail(job,"解析组件初始化超时，请重试");}},5000);}
    }
    void launch(int job,String url,String id,String token,boolean wantGif,int side,int fps){
        task=executor.submit(()->{
            File src=null,dst=null;
            try{
                String media=id==null?url:Downloader.resolve(id,token);
                Downloader.stopped();src=File.createTempFile("xgif-",".tmp",getCacheDir());
                Downloader.Progress cb=(s,p)->runOnUiThread(()->{if(job==generation&&busy){state.setText(s);progress.setIndeterminate(p<0);if(p>=0)progress.setProgress(Math.min(100,p));}});
                cb.update("开始下载…",-1);String ext=Downloader.download(media,src,cb);
                File output=src;
                if(wantGif&&"mp4".equals(ext)){dst=File.createTempFile("xgif-",".gif",getCacheDir());Downloader.convert(src,dst,side,fps,cb);output=dst;ext="gif";}
                cb.update("正在写入相册…",-1);Downloader.SavedMedia saved=Downloader.save(this,output,ext,id);
                runOnUiThread(()->{if(job!=generation)return;result=saved;setBusy(false);state.setText("已保存至相册");filename.setText(saved.name+"\n"+("gif".equals(saved.ext)?"Pictures":"Movies")+"/GIF Drop");filename.setVisibility(View.VISIBLE);open.setVisibility(View.VISIBLE);share.setVisibility(View.VISIBLE);});
            }catch(Exception e){String s=e instanceof java.net.UnknownHostException?"网络不可用，请检查连接":e instanceof java.net.SocketTimeoutException?"连接超时，请重试":e.getMessage();runOnUiThread(()->fail(job,s==null?"处理失败，请重试":s));}
            finally{if(src!=null)src.delete();if(dst!=null)dst.delete();}
        });
    }
    void fail(int job,String s){if(job!=generation)return;setBusy(false);state.setText(s);}
    void cancel(){pendingToken=null;generation++;if(task!=null)task.cancel(true);setBusy(false);state.setText("任务已取消（已保存的文件仍保留）");}
    void openFile(boolean send){if(result==null)return;Intent i=new Intent(send?Intent.ACTION_SEND:Intent.ACTION_VIEW);String mime="gif".equals(result.ext)?"image/gif":"video/mp4";if(send){i.setType(mime);i.putExtra(Intent.EXTRA_STREAM,result.uri);}else i.setDataAndType(result.uri,mime);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivity(Intent.createChooser(i,send?"分享动图":"打开动图"));}catch(ActivityNotFoundException e){Toast.makeText(this,"没有可用的查看应用",Toast.LENGTH_SHORT).show();}}
    @Override protected void onDestroy(){generation++;if(task!=null)task.cancel(true);executor.shutdownNow();if(tokenView!=null)tokenView.destroy();super.onDestroy();}
}
