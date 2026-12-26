package ir.starlights.youtubetv;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class Updater {
    private final MainActivity a;
    private static final String API="https://api.github.com/repos/SDprojectGH/YouTubeTVandroid/releases/latest";
    private File apk;
    public Updater(MainActivity a){this.a=a;}
    public void check(){
        EditText token=new EditText(a);
        token.setSingleLine(true); token.setInputType(129);
        token.setHint("GitHub fine-grained token (Contents: read)");
        new AlertDialog.Builder(a).setTitle("Check for updates")
          .setMessage("This repository is private. Enter a GitHub token with read-only access to this repository. It is not saved.")
          .setView(token).setNegativeButton("Cancel",null)
          .setPositiveButton("Check",(d,w)->{
              String t=token.getText().toString().trim();
              if(t.isEmpty()){a.toast("Token required");return;}
              ProgressDialog p=new ProgressDialog(a);p.setMessage("Checking GitHub…");p.setCancelable(false);p.show();
              new Thread(()->{
                try{
                  JSONObject release=json(API,t);
                  String tag=release.getString("tag_name");
                  if(!tag.matches("v1\\.0\\.[0-9]+"))throw new IOException("Unexpected release tag");
                  int code=Integer.parseInt(tag.substring(5))+1;
                  int installed=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionCode;
                  if(code<=installed){a.runOnUiThread(()->{p.dismiss();a.toast("Already up to date");});return;}
                  JSONArray assets=release.getJSONArray("assets");String asset="";
                  for(int i=0;i<assets.length();i++){JSONObject x=assets.getJSONObject(i);if(x.optString("name").equals("YouTubeTV.apk"))asset=x.getString("url");}
                  if(asset.isEmpty())throw new IOException("APK missing");
                  final String url=asset;
                  a.runOnUiThread(()->{p.dismiss();new AlertDialog.Builder(a).setTitle("Update available")
                    .setMessage(tag+" — download and install?").setNegativeButton("Cancel",null)
                    .setPositiveButton("Update",(dd,ww)->download(url,t,code)).show();});
                }catch(Exception e){a.runOnUiThread(()->{p.dismiss();a.toast("Update check failed: "+e.getMessage());});}
              }).start();
          }).show();
    }
    private static HttpURLConnection connect(String url,String token,String accept)throws Exception{
        URL u=new URL(url);
        if(!u.getProtocol().equals("https"))throw new IOException("HTTPS required");
        HttpURLConnection c=(HttpURLConnection)u.openConnection();
        c.setConnectTimeout(20000);c.setReadTimeout(60000);c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Accept",accept);c.setRequestProperty("User-Agent","YouTubeTV-Android");
        if(u.getHost().equals("api.github.com")&&!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
        int status=c.getResponseCode();
        if(status>=300&&status<400){String loc=c.getHeaderField("Location");c.disconnect();if(loc==null)throw new IOException("Missing redirect");return connect(loc,"",accept);}
        if(status!=200){c.disconnect();throw new IOException("GitHub HTTP "+status);}
        return c;
    }
    private static JSONObject json(String url,String token)throws Exception{
        HttpURLConnection c=connect(url,token,"application/vnd.github+json");
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
            return new JSONObject(out.toString("UTF-8"));
        }finally{c.disconnect();}
    }
    private void download(String url,String token,int code){
        if(!url.startsWith("https://api.github.com/repos/SDprojectGH/YouTubeTVandroid/releases/assets/")){a.toast("Invalid asset URL");return;}
        ProgressDialog p=new ProgressDialog(a);p.setMessage("Downloading update…");p.setCancelable(false);p.show();
        new Thread(()->{
          try{
            apk=new File(a.getCacheDir(),"update.apk");
            HttpURLConnection c=connect(url,token,"application/octet-stream");
            try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(apk)){
              byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
            }finally{c.disconnect();}
            PackageManager pm=a.getPackageManager();
            PackageInfo incoming=pm.getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_SIGNATURES);
            PackageInfo current=pm.getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNATURES);
            if(incoming==null||!a.getPackageName().equals(incoming.packageName)||incoming.versionCode!=code||incoming.versionCode<=current.versionCode||!Arrays.equals(incoming.signatures,current.signatures))
                throw new IOException("Package, version or signing certificate mismatch");
            a.runOnUiThread(()->{p.dismiss();install();});
          }catch(Exception e){if(apk!=null)apk.delete();a.runOnUiThread(()->{p.dismiss();a.toast("Update failed: "+e.getMessage());});}
        }).start();
    }
    private void install(){
        if(Build.VERSION.SDK_INT>=26&&!a.getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(a).setTitle("Allow installation")
              .setMessage("Enable installation from this app, then check for updates again.")
              .setNegativeButton("Cancel",null).setPositiveButton("Settings",(d,w)->a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())))).show();return;
        }
        try{
            Intent i=new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse("content://"+a.getPackageName()+".update/update.apk"),"application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivity(i);
        }catch(Exception e){a.toast("Installer unavailable");}
    }
}
