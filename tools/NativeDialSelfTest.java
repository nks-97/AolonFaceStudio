package com.example.aolonfaces;
import java.util.Arrays;
import java.util.zip.CRC32;

public final class NativeDialSelfTest {
    static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    static int at(byte[] a,int i){return 24+i32(a,76+20*i);}
    static byte[][] masks(ElementLayout.Element[] d){
        byte[][] result=new byte[NativeDial.MASKS][];
        for(int i=0;i<result.length;i++){
            int w=NativeDial.width(i,d),h=NativeDial.height(i,d),n=NativeDial.frames(i).length;
            byte[] mask=new byte[w*h*n];
            // Generated test pattern per frame: different shape, known alpha values.
            for(int f=0;f<n;f++)for(int y=2;y<h-2;y++)for(int x=2;x<w-2;x++){
                if(x==(f%Math.max(1,w-4))+2||y==h/2)mask[(f*h+y)*w+x]=(byte)255;
                else if(x==3&&y==3)mask[(f*h+y)*w+x]=(byte)85;
            }
            result[i]=mask;
        }
        return result;
    }
    static void verifyStrip(byte[] a,int entry,int id,ElementLayout.Element[] d,byte[] mask){
        int from=at(a,entry),w=NativeDial.width(id,d),h=NativeDial.height(id,d)*NativeDial.frames(id).length;
        int avg=u16(a,from+10),data=from+16+2*(h+1),p=data;
        boolean hidden=d[NativeDial.group(id)].hidden;
        for(int y=0;y<h;y++){
            check(p==data+y*avg+(short)u16(a,from+16+2*y),"row offset");
            for(int x=0;x<w;){
                int op=a[p++]&255,n=op&63,alpha=a[p++]&255;p+=2;
                check(op>=128&&op<192&&n>0&&x+n<=w,"run");
                for(int j=0;j<n;j++)check(alpha==(hidden?0:((mask[y*w+x+j]&255)+8)/17*17),"glyph pixel");
                x+=n;
            }
        }
    }
    static void recalc(byte[] a){
        CRC32 crc=new CRC32();crc.update(a,24,a.length-24);long c=crc.getValue();
        for(int i=0;i<4;i++)a[8+i]=(byte)(c>>>(8*i));
    }
    public static void main(String[] args)throws Exception{
        // No file input, no original template. Everything is synthesized.
        int[] pixels=new int[466*466];Arrays.fill(pixels,0xff0c0f0c);
        for(int y=100;y<366;y++)pixels[y*466+233]=0xffffffff;
        int[][] mapping={{1,5},{2,4},{3,0},{4,3},{5,1},{6,2}};
        for(int scale:new int[]{75,100,125}){
            ElementLayout.Element[] d=ElementLayout.defaults();
            for(int i=0;i<d.length;i++)d[i]=ElementLayout.clamp(i,d[i].size(scale).color(0xffff));
            d[0]=ElementLayout.clamp(0,d[0].position(220,110));d[4]=d[4].visibility(true);
            byte[][] masks=masks(d);
            byte[] a=NativeDial.make(pixels,d,masks);
            NativeDial.validateExact(a,d,NativeDial.digest(a));
            check(i32(a,0)==NativeDial.ID,"dial ID");
            check(at(a,6)==at(a,7),"shared date");
            check(u16(a,76+3*20+8)==220,"hour position");
            for(int[] m:mapping)verifyStrip(a,m[0],m[1],d,masks[m[1]]);
            CustomDialSelfTest.verify(a,pixels,true);
            check(Arrays.equals(Arrays.copyOfRange(a,at(a,0),at(a,1)),Arrays.copyOfRange(a,at(a,8),a.length)),"generated thumbnail");
            check(Arrays.equals(a,NativeDial.make(pixels,d,masks)),"deterministic");
            byte[] broken=a.clone();broken[8]^=1;
            try{NativeDial.validate(broken,d);throw new AssertionError("CRC accepted");}catch(java.io.IOException expected){}
            broken=a.clone();broken[at(a,3)+16]^=1;recalc(broken);
            try{NativeDial.validate(broken,d);throw new AssertionError("row offset accepted");}catch(java.io.IOException expected){}
            broken=a.clone();broken[32]^=1;recalc(broken);
            try{NativeDial.validateExact(broken,d,NativeDial.digest(a));throw new AssertionError("changed output accepted");}catch(java.io.IOException expected){}
            if(scale==100)new DialTransferSelfTest.Mock(a,false,false,false).run();
            System.out.println("PASS native generation at "+scale+"%, "+a.length+" bytes");
        }
        System.out.println("PASS: no template input, generated backgrounds and glyphs, positions, hidden elements, CRC, deterministic output, corruption rejection and simulated upload");
    }
}
