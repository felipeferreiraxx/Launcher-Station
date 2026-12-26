package app.launcherstation.mobile;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;

/** Follow the author's public download button. Stop on redirects, login, interstitials or file changes. */
final class ItchSource {
    interface Request { void active(HttpsURLConnection connection)throws IOException; }
    interface Decode { String url(String body)throws IOException; }
    private final Request callback;
    private static final Pattern META=Pattern.compile("<meta\\s+[^>]{0,2048}>",Pattern.CASE_INSENSITIVE);
    private static final Pattern VALUE=Pattern.compile("\\bvalue=[\"']([^\"']{1,1024})[\"']");
    ItchSource(Request cb){callback=cb;}
    private HttpsURLConnection open(String url)throws IOException{
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(18000);c.setReadTimeout(35000);
        c.setRequestProperty("User-Agent","LauncherStation/0.17 (Android)");
        c.setRequestProperty("Accept-Encoding","identity");callback.active(c);return c;
    }
    static String token(String html,int upload)throws IOException{
        if(!html.contains("data-upload_id=\""+upload+"\""))throw new IOException();
        Matcher m=META.matcher(html);
        while(m.find()){
            String meta=m.group();
            if(!meta.contains("name=\"csrf_token\""))continue;
            Matcher v=VALUE.matcher(meta);
            if(v.find())return v.group(1);
        }
        throw new IOException();
    }
    private String read(HttpsURLConnection c,int cap)throws IOException{
        if(c.getResponseCode()!=200||c.getContentLengthLong()>cap)throw new IOException();
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];
            for(int n;(n=in.read(buf))!=-1;){
                if(n==0||out.size()+n>cap)throw new IOException();
                out.write(buf,0,n);
            }
            return out.toString("UTF-8");
        }
    }
    HttpsURLConnection resolve(DiscCatalog g,Decode decoder)throws IOException{
        if(g.upload==0)throw new IOException();
        URI page=URI.create(g.page);
        CookieManager session=new CookieManager(null,CookiePolicy.ACCEPT_ORIGINAL_SERVER);
        HttpsURLConnection c=open(g.page);
        String csrf;
        try{
            csrf=token(read(c,524288),g.upload);
            session.put(page,c.getHeaderFields());
        }finally{c.disconnect();}
        URI button=URI.create(g.page+"/file/"+g.upload+"?source=view_game&as_props=1");
        c=open(button.toString());
        String link;
        try{
            c.setRequestMethod("POST");c.setDoOutput(true);
            for(Map.Entry<String,List<String>> e:session.get(button,Collections.emptyMap()).entrySet())
                for(String value:e.getValue())c.addRequestProperty(e.getKey(),value);
            c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
            c.setRequestProperty("Referer",g.page);c.setRequestProperty("Origin","https://"+page.getHost());
            c.setRequestProperty("X-Requested-With","XMLHttpRequest");c.setRequestProperty("Accept","application/json");
            byte[] data=("csrf_token="+URLEncoder.encode(csrf,"UTF-8")).getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(data.length);
            try(OutputStream out=c.getOutputStream()){out.write(data);}
            link=decoder.url(read(c,32768));
        }finally{c.disconnect();}
        try{if(link==null||!g.accepts(URI.create(link)))throw new IOException();}
        catch(IllegalArgumentException e){throw new IOException();}
        // Never forward page cookies or referer to object storage.
        return open(link);
    }
}
