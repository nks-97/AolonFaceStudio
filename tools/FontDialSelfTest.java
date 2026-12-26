package com.example.aolonfaces;

import java.nio.file.*;
import java.util.Arrays;
import java.util.zip.CRC32;

public final class FontDialSelfTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static int u(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    static int i32(byte[] a,int p){return u(a,p)|(u(a,p+2)<<16);}
    static int at(byte[] a,int i){return 24+i32(a,76+20*i);}
    static byte[] resource(byte[] a,int i,int end){return Arrays.copyOfRange(a,at(a,i),end==9?a.length:at(a,end));}
    static int row(byte[] a,int y){return 16+2*(u(a,6)+1)+y*u(a,10)+(short)u(a,16+2*y);}
    static byte[] masks(ElementLayout.Element e){
        int w=FontDial.width(e),h=FontDial.height(e);
        byte[] mask=new byte[10*w*h];
        for(int d=0;d<10;d++)for(int y=0;y<h;y++)for(int x=0;x<w;x++)
            if(x>=3+d&&x<w-3&&y>5&&y<h-5)
                mask[(d*h+y)*w+x]=(byte)(x==3+d?119:255);
        return mask;
    }
    static void verify(byte[] before,byte[] after,byte[] mask,int color){
        int w=u(after,4),h=u(after,6),fh=h/14;
        check(u(before,4)==w&&u(before,6)==h,"dimensions");
        for(int y=0;y<h;y++){
            int p=row(after,y),end=row(after,y+1);
            check(end>p&&end<=after.length,"row range");
            if(y/fh<3||y/fh==13){
                check(Arrays.equals(Arrays.copyOfRange(before,row(before,y),row(before,y+1)),
                    Arrays.copyOfRange(after,p,end)),"symbol frame changed");
                continue;
            }
            int x=0;
            while(p<end){
                int op=after[p++]&255,n=op&63,alpha=after[p++]&255,c=u(after,p);p+=2;
                check(op>=128&&op<192&&n>0&&x+n<=w,"token");
                for(int j=0;j<n;j++){
                    int expected=FontDial.quantize(mask[(y-3*fh)*w+x+j]&255);
                    check(alpha==expected&&c==(expected==0?0:color),"glyph pixel");
                }
                x+=n;
            }
            check(p==end&&x==w&&end-row(after,y)<=244,"row framing");
        }
        check(row(after,h)==after.length,"final offset");
    }
    public static void main(String[] args)throws Exception{
        byte[] original=Files.readAllBytes(Paths.get(args[0]));
        int[] pix=new int[466*466];Arrays.fill(pix,0xff111111);
        byte[] background=CustomDial.make(original,pix);
        for(int scale:new int[]{75,100,125}){
            ElementLayout.Element[] e=ElementLayout.defaults();
            e[0]=e[0].position(176,154).size(scale).color(65535);
            e[1]=e[1].position(290,154).size(scale);
            byte[] base=ElementLayout.make(original,background,e);
            check(Arrays.equals(base,FontDial.make(original,background,e,null)),"original font identity");
            byte[][] m={masks(e[0]),masks(e[1])};
            byte[] a=FontDial.make(original,background,e,m);
            FontDial.validate(original,background,a,e,m);
            verify(resource(base,3,4),resource(a,3,4),m[0],65535);
            verify(resource(base,5,6),resource(a,5,6),m[1],7451);
            for(int[] pair:new int[][]{{0,1},{1,2},{2,3},{4,5},{6,8},{8,9}})
                check(Arrays.equals(resource(base,pair[0],pair[1]),resource(a,pair[0],pair[1])),"other resource changed");
            check(at(a,6)==at(a,7),"shared pointer");
            check(i32(a,4)==a.length-24&&i32(a,72)==a.length-24,"length");
            CRC32 crc=new CRC32();crc.update(a,24,a.length-24);
            check(i32(a,8)==(int)crc.getValue(),"CRC");
            check(u(a,76+3*20+8)==176&&u(a,76+5*20+8)==290,"positions");
            if(scale==100)new DialTransferSelfTest.Mock(a,false,false,false).run();
            byte[] bad=a.clone();bad[bad.length-1]^=1;
            try{FontDial.validate(original,background,bad,e,m);throw new AssertionError("Corruption accepted");}
            catch(java.io.IOException expected){}
            e[0]=e[0].visibility(true);
            byte[] hidden=FontDial.make(original,background,e,m);
            check(Arrays.equals(resource(ElementLayout.make(original,background,e),3,4),resource(hidden,3,4)),"hidden strip changed");
            try{FontDial.make(original,background,ElementLayout.defaults(),new byte[][]{new byte[10*48*72],new byte[10*48*72]});throw new AssertionError("empty digits accepted");}
            catch(java.io.IOException expected){}
            System.out.println("PASS font at "+scale+"%: "+a.length+" bytes");
        }
    }
}
