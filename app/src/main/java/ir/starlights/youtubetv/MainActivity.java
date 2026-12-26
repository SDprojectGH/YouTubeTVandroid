package ir.starlights.youtubetv;
import android.app.*;
import android.os.*;
import android.graphics.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.BitMatrix;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
    LinearLayout root, panel;
    WebView web;
    Handler handler = new Handler(Looper.getMainLooper());
    String video = "", deviceCode = "";
    boolean playing = false;
    int authGeneration = 0;
    volatile ServerSocket server;
    volatile String pairing = "";
    android.content.SharedPreferences prefs;
    public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        prefs = getSharedPreferences("account",0);
        home();
    }
    void base() {
        root = new LinearLayout(this); root.setOrientation(1);
        root.setBackgroundColor(0xff141414); root.setPadding(40,24,40,24); setContentView(root);
    }
    TextView label(String s, int size) {
        TextView t=new TextView(this); t.setText(s); t.setTextColor(-1); t.setTextSize(size); t.setPadding(8,8,8,8); return t;
    }
    Button button(String s, Runnable r) {
        Button b=new Button(this); b.setText(s); b.setFocusable(true); b.setOnClickListener(v->r.run()); return b;
    }
    void home() {
        stopPair(); if(web!=null){web.destroy(); web=null;} base();
        root.addView(label("YouTube TV",32));
        String name=prefs.getString("name","");
        root.addView(label(name.isEmpty()?"Not signed in":"Signed in: "+name,18));
        root.addView(button(name.isEmpty()?"Sign in with Google":"Sign out",()->{if(name.isEmpty()) login(); else {authGeneration++; prefs.edit().clear().apply(); home();}}));
        root.addView(button("Send video from phone (QR)",()->pair()));
        root.addView(button("Check for updates",()->new Updater(this).check()));
        root.addView(button("Enter YouTube link",()->{
            EditText e=new EditText(this); e.setSingleLine(); e.setHint("YouTube URL");
            new AlertDialog.Builder(this).setTitle("Video link").setView(e).setPositiveButton("Play",(d,w)->open(e.getText().toString())).setNegativeButton("Cancel",null).show();
        }));
    }
    static String id(String s) {
        try {
            URI u=new URI(s.trim()); String h=u.getHost(); if(h==null)return "";
            h=h.toLowerCase(Locale.US); String p=u.getPath(), id="";
            if(h.equals("youtu.be")) id=p.substring(1).split("/")[0];
            else if(h.equals("youtube.com")||h.endsWith(".youtube.com")||h.equals("youtube-nocookie.com")){
                if(p.equals("/watch") && u.getRawQuery()!=null) for(String q:u.getRawQuery().split("&")) if(q.startsWith("v=")) id=q.substring(2);
                if(p.startsWith("/shorts/")||p.startsWith("/embed/")||p.startsWith("/live/")) id=p.split("/")[2];
            }
            return id.matches("[A-Za-z0-9_-]{11}")?id:"";
        }catch(Exception e){return "";}
    }
    void open(String link) {
        String v=id(link); if(v.isEmpty()){toast("Invalid YouTube link"); return;}
        stopPair(); video=v; base(); root.setPadding(0,0,0,0);
        web=new WebView(this); root.addView(web,new LinearLayout.LayoutParams(-1,-1));
        WebSettings s=web.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW); s.setMediaPlaybackRequiresUserGesture(false);
        android.webkit.CookieManager.getInstance().setAcceptCookie(true);
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                if (m.message().startsWith("YouTube player error: "))
                    toast(m.message());
                return super.onConsoleMessage(m);
            }
        });
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return r.isForMainFrame();}
        });
        String html="<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>html,body,#p{margin:0;width:100%;height:100%;background:black;overflow:hidden}</style></head><body><div id='p'></div><script>var p;function onYouTubeIframeAPIReady(){p=new YT.Player('p',{videoId:'"+v+"',playerVars:{autoplay:1,controls:1,playsinline:1,origin:'https://ir.starlights.youtubetv'},events:{onError:function(e){console.log('YouTube player error: '+e.data);}}})}function cmd(c){if(!p||!p.getPlayerState)return;var t=p.getCurrentTime();if(c==0){if(p.getPlayerState()==1)p.pauseVideo();else p.playVideo()}else p.seekTo(Math.max(0,t+c),true)};</script><script src='https://www.youtube.com/iframe_api'></script></body></html>";
        web.loadDataWithBaseURL("https://ir.starlights.youtubetv/",html,"text/html","UTF-8",null);
    }
    public boolean dispatchKeyEvent(KeyEvent e){
        if(web!=null && e.getAction()==KeyEvent.ACTION_DOWN){
            int k=e.getKeyCode(), c=0;
            if(k==21)c=-10; else if(k==22)c=10; else if(k!=23&&k!=66&&k!=160)return super.dispatchKeyEvent(e);
            web.evaluateJavascript("cmd("+c+")",null); return true;
        }
        return super.dispatchKeyEvent(e);
    }
    public void onBackPressed(){if(web!=null||server!=null){home();return;}super.onBackPressed();}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    Bitmap qr(String text)throws Exception{
        BitMatrix m=new MultiFormatWriter().encode(text,BarcodeFormat.QR_CODE,320,320);
        Bitmap b=Bitmap.createBitmap(320,320,Bitmap.Config.ARGB_8888);
        for(int y=0;y<320;y++)for(int x=0;x<320;x++)b.setPixel(x,y,m.get(x,y)?0xff000000:0xffffffff);
        return b;
    }
    void showQr(String title,String url,String detail) {
        base(); root.addView(label(title,26)); root.addView(label(detail,18));
        try{ImageView im=new ImageView(this); im.setImageBitmap(qr(url)); root.addView(im,new LinearLayout.LayoutParams(320,320));}catch(Exception e){root.addView(label(url,16));}
        root.addView(button("Back",()->home()));
    }
    void login(){
        if(BuildConfig.OAUTH_ID.isEmpty()||BuildConfig.OAUTH_SECRET.isEmpty()){toast("Configure youtube.clientId and youtube.clientSecret in local.properties");return;}
        int gen=++authGeneration;
        base(); root.addView(label("Connecting to Google…",24)); root.addView(button("Cancel",()->{authGeneration++;home();}));
        new Thread(()->{
            try{
                JSONObject d=post("https://oauth2.googleapis.com/device/code","client_id="+enc(BuildConfig.OAUTH_ID)+"&scope="+enc("https://www.googleapis.com/auth/youtube.readonly"));
                String dc=d.getString("device_code"), uc=d.getString("user_code"), url=d.optString("verification_url",d.optString("verification_uri"));
                runOnUiThread(()->{if(gen==authGeneration)showQr("Sign in on your phone",url,"Open "+url+" and enter code: "+uc);});
                int interval=d.optInt("interval",5); long until=System.currentTimeMillis()+1000L*d.getInt("expires_in");
                while(gen==authGeneration&&System.currentTimeMillis()<until){
                    Thread.sleep(interval*1000L);
                    JSONObject t=post("https://oauth2.googleapis.com/token","client_id="+enc(BuildConfig.OAUTH_ID)+"&client_secret="+enc(BuildConfig.OAUTH_SECRET)+"&device_code="+enc(dc)+"&grant_type="+enc("urn:ietf:params:oauth:grant-type:device_code"));
                    if(t.has("access_token")){
                        JSONObject ch=get("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true",t.getString("access_token"));
                        String name=ch.getJSONArray("items").getJSONObject(0).getJSONObject("snippet").getString("title");
                        if(gen==authGeneration){prefs.edit().putString("name",name).putString("refresh",t.optString("refresh_token")).apply();runOnUiThread(()->{if(gen==authGeneration)home();});}return;
                    }
                    String err=t.optString("error"); if(err.equals("slow_down"))interval+=5; else if(!err.equals("authorization_pending"))throw new IOException(err);
                }
            }catch(Exception e){runOnUiThread(()->{if(gen==authGeneration){home();toast("Sign in failed: "+e.getMessage());}});}
        }).start();
    }
    static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
    static JSONObject post(String url,String data)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection(); c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
        try(OutputStream o=c.getOutputStream()){o.write(data.getBytes(StandardCharsets.UTF_8));}return read(c);
    }
    static JSONObject get(String url,String token)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setRequestProperty("Authorization","Bearer "+token);return read(c);
    }
    static JSONObject read(HttpURLConnection c)throws Exception{
        try{InputStream in=c.getResponseCode()<400?c.getInputStream():c.getErrorStream(); if(in==null)throw new IOException("HTTP "+c.getResponseCode()); ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)b.write(buf,0,n);in.close();return new JSONObject(b.toString("UTF-8"));}finally{c.disconnect();}
    }
    String lan(){
        try{for(NetworkInterface ni:Collections.list(NetworkInterface.getNetworkInterfaces()))if(ni.isUp()&&!ni.isLoopback())for(InetAddress a:Collections.list(ni.getInetAddresses()))if(a instanceof Inet4Address&&a.isSiteLocalAddress())return a.getHostAddress();}catch(Exception ignored){}return "";
    }
    void pair(){
        try{
            String ip=lan(); if(ip.isEmpty())throw new IOException("No local network");
            ServerSocket ss=new ServerSocket(0);server=ss;String key=UUID.randomUUID().toString();pairing=key;
            String url="http://"+ip+":"+ss.getLocalPort()+"/"+key;
            showQr("Send a video from your phone",url,"Same Wi-Fi required. Scan QR, paste YouTube link.");
            new Thread(()->{
                while(!ss.isClosed())try(Socket sock=ss.accept()){
                    sock.setSoTimeout(5000);
                    BufferedReader r=new BufferedReader(new InputStreamReader(sock.getInputStream(),StandardCharsets.UTF_8));
                    String line=r.readLine(); if(line==null)continue; String[] parts=line.split(" "); if(parts.length<2)continue;
                    String path=parts[1]; int len=0;String h;while((h=r.readLine())!=null&&!h.isEmpty())if(h.toLowerCase(Locale.US).startsWith("content-length:"))len=Integer.parseInt(h.substring(15).trim());
                    String body="";if(len>0&&len<4096){char[] b=new char[len];int pos=0,n;while(pos<len&&(n=r.read(b,pos,len-pos))>0)pos+=n;body=new String(b,0,pos);}
                    String page="<html><meta name='viewport' content='width=device-width,initial-scale=1'><h2>Send YouTube video</h2><form method='post'><input name='url' placeholder='YouTube link' required style='width:90%;padding:12px'><button>Play on TV</button></form></html>";
                    String link="";
                    if(!path.equals("/"+key))page="Not found";
                    else if(parts[0].equals("POST")&&body.startsWith("url=")){
                        link=URLDecoder.decode(body.substring(4),"UTF-8");page=id(link).isEmpty()?"Invalid link":"Sent to TV";
                    }
                    byte[] out=page.getBytes(StandardCharsets.UTF_8);OutputStream o=sock.getOutputStream();o.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: "+out.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));o.write(out);o.flush();
                    if(!id(link).isEmpty()){final String v=link;runOnUiThread(()->{if(server==ss)open(v);});break;}
                }catch(Exception ignored){}
            }).start();
        }catch(Exception e){toast("Pairing failed: "+e.getMessage());}
    }
    void stopPair(){ServerSocket s=server;server=null;pairing="";if(s!=null)try{s.close();}catch(Exception ignored){}}
    protected void onDestroy(){authGeneration++;stopPair();if(web!=null)web.destroy();super.onDestroy();}
}
