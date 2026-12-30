package dev.mysoft.quiet;

import java.io.*;
import java.net.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;

/** Only the build number and version label come from the network. */
final class Release {
    static final String BASE="https://raw.githubusercontent.com/TokensIntoSpace/ControlSilent/main/release/";
    private static final Pattern FORMAT=Pattern.compile("([1-9][0-9]{0,8}) ([0-9]{1,4}\\.[0-9]{1,4}(?:\\.[0-9]{1,4})?)");
    final int code;
    final String version;
    private Release(int code,String version){this.code=code;this.version=version;}

    boolean newerThan(long installed){return code>installed;}
    String url(){return BASE+"ControlSilent-"+version+".apk";}

    static Release parse(InputStream input) throws IOException {
        byte[] bytes=new byte[64];
        int n=0;
        while(n<bytes.length){
            int read=input.read(bytes,n,bytes.length-n);
            if(read<0)break;
            n+=read;
        }
        if(n==bytes.length)throw new IOException("Oversized metadata");
        String text=new String(bytes,0,n,java.nio.charset.StandardCharsets.US_ASCII);
        Matcher m=FORMAT.matcher(text.replaceFirst("\\r?\\n\\z",""));
        if(!m.matches())throw new IOException("Invalid release metadata");
        return new Release(Integer.parseInt(m.group(1)),m.group(2));
    }

    static Release latest() throws IOException {
        HttpsURLConnection connection=(HttpsURLConnection)new URL(BASE+"version.txt").openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setRequestProperty("User-Agent","ControlSilent");
        try{
            if(connection.getResponseCode()!=200)throw new IOException("Release not available");
            try(InputStream input=connection.getInputStream()){return parse(input);}
        }finally{connection.disconnect();}
    }
}
