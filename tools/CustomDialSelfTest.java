package com.example.aolonfaces;
import java.nio.file.*;
import java.util.*;
import java.util.zip.CRC32;
public final class CustomDialSelfTest {
    static void check(boolean c,String m){if(!c)throw new AssertionError(m);}
    static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    static boolean inside(int x,int y){int dx=2*x-465,dy=2*y-465;return dx*dx+dy*dy<=466*466;}
    static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    static int rgb565(int c){return ((c>>>19)&31)<<11|((c>>>10)&63)<<5|((c>>>3)&31);}
    static long verify(byte[] a,int[] pixels,boolean exact){
        int base=24+i32(a,76),end=24+i32(a,96);
        int data=base+950,p=data,avg=u16(a,base+10);
        long error=0;
        for(int y=0;y<466;y++){
            check(p==data+y*avg+(short)u16(a,base+16+y*2),"Row offset");
            int rowStart=p;
            for(int x=0;x<466;){
                int op=a[p++]&255,n=op&63,alpha=a[p++]&255;
                int actual=u16(a,p);p+=2;
                check(op>=128&&op<192&&n>0&&n<=466-x,"Repeat token");
                for(int k=0;k<n;k++){
                    check(alpha==(inside(x+k,y)?255:0),"Alpha mask");
                    int expected=alpha==255?rgb565(pixels[y*466+x+k]):0;
                    if(exact)check(actual==expected,"Exact RGB565 pixel mismatch at "+(x+k)+","+y);
                    int dr=((actual>>>11)-(expected>>>11))*2;
                    int dg=((actual>>>5)&63)-((expected>>>5)&63);
                    int db=((actual&31)-(expected&31))*2;
                    error+=dr*dr+dg*dg+db*db;
                }
                x+=n;
            }
            check(p-rowStart<=244,"Row too long");
        }
        check(p==end,"Image length");
        check(p==data+466*avg+(short)u16(a,base+16+466*2),"Final offset");
        return error;
    }
    public static void main(String[] args)throws Exception{
        byte[] original=Files.readAllBytes(Paths.get(args[0]));
        int[] pixels=new int[466*466]; Random random=new Random(42);
        for(int i=0;i<pixels.length;i++)pixels[i]=random.nextInt()|0xff000000;
        byte[] generated=CustomDial.make(original,pixels);
        CustomDial.validateGenerated(original,generated);
        long error=verify(generated,pixels,false);
        System.out.println("Random image squared RGB565 error: "+error);
        int[] logo=new int[466*466];Arrays.fill(logo,0xff0c0f0c);
        for(int y=30;y<436;y++){
            logo[y*466+230]=0xffffffff; // one-pixel vertical line
            logo[y*466+231]=0xffffffff;
            if(y%2==0)logo[y*466+240]=0xff00ff00;
        }
        byte[] logoDial=CustomDial.make(original,logo);
        verify(logoDial,logo,true);
        System.out.println("Exact RGB565 logo test, including 1-pixel detail: PASS");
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
        System.out.println("PASS: adaptive RGB565, alpha mask, row bounds, offsets, CRC, retained assets, corruption rejection and simulated upload. Generated size: "+generated.length);
    }
}
