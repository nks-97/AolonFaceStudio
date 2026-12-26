package com.example.aolonfaces;
import java.nio.file.*;
import java.util.*;
import java.util.zip.CRC32;
public final class CustomDialSelfTest {
    static void check(boolean c,String m){if(!c)throw new AssertionError(m);}
    static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    static void verify(byte[] a,int[] pixels){
        int p=256+950;
        for(int y=0;y<466;y++)for(int x=0;x<466;){
            int n=a[p++]&63;
            for(int k=0;k<n;k++,x++){
                int c=pixels[y*466+x];
                int expected=((c>>>19)&31)<<11|((c>>>10)&63)<<5|((c>>>3)&31);
                check(u16(a,p)==expected,"RGB565 mismatch");p+=2;
            }
        }
        check(p==256+950+466*940,"Image length");
    }
    public static void main(String[] args)throws Exception{
        byte[] original=Files.readAllBytes(Paths.get(args[0]));
        int[] pixels=new int[466*466]; Random random=new Random(42);
        for(int i=0;i<pixels.length;i++)pixels[i]=random.nextInt()|0xff000000;
        byte[] generated=CustomDial.make(original,pixels);
        CustomDial.validateGenerated(original,generated);
        verify(generated,pixels);
        check(Arrays.equals(generated,CustomDial.make(original,pixels)),"Deterministic");
        // Reuse the v0.5 transfer simulator for the larger generated payload.
        new DialTransferSelfTest.Mock(generated,false,false,false).run();
        new DialTransferSelfTest.Mock(generated,true,false,true).run();
        byte[] corrupt=generated.clone();corrupt[1000]^=1;
        try{CustomDial.validateGenerated(original,corrupt);throw new AssertionError("CRC accepted");}catch(java.io.IOException expected){}
        // Even a recomputed CRC must not authorize modifications to retained dynamic assets.
        corrupt=generated.clone();corrupt[corrupt.length-1]^=1;
        CRC32 crc=new CRC32();crc.update(corrupt,24,corrupt.length-24);
        long v=crc.getValue();for(int i=0;i<4;i++)corrupt[8+i]=(byte)(v>>>(8*i));
        try{CustomDial.validateGenerated(original,corrupt);throw new AssertionError("Modified assets accepted");}catch(java.io.IOException expected){}
        System.out.println("PASS: RGB565 pixels, row framing, offsets, CRC, retained assets, corruption rejection and simulated upload. Generated size: "+generated.length);
    }
}
