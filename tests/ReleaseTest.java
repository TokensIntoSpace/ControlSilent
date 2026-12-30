package dev.mysoft.quiet;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class ReleaseTest {
    static Release read(String s) throws IOException {
        return Release.parse(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));
    }
    public static void main(String[] args) throws IOException {
        Release r=read("10 0.10\r\n");
        if(!r.newerThan(9)||r.newerThan(10)||r.newerThan(11))throw new AssertionError("versionCode");
        if(!r.url().equals("https://raw.githubusercontent.com/TokensIntoSpace/ControlSilent/main/release/ControlSilent-0.10.apk"))
            throw new AssertionError(r.url());
        if(!read("11 1.0.1").newerThan(10))throw new AssertionError("patch");
        for(String bad:new String[]{"","404: Not Found","<html>","8","-1 0.9","9 1.x","8 0.8\n9 0.9",
                "9 https://example.com/","9 0.8/../../","1 0.2?redirect","0 0.1","2147483648 0.9",
                "9 0.9\n\n","9 0.9\u0000",new String(new char[65])}){
            try{read(bad);throw new AssertionError("accepted "+bad);}catch(IOException ok){}
        }
        System.out.println("Release metadata OK");
    }
}
