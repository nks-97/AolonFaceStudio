package com.example.aolonfaces;

import java.nio.file.*;
import java.util.Arrays;
import java.util.zip.CRC32;

public final class DialLayoutSelfTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    static int at(byte[] a,int i){return 24+i32(a,76+20*i);}
    static byte[] resource(byte[] a,int i,int end){return Arrays.copyOfRange(a,at(a,i),end==9?a.length:at(a,end));}
    static int[][] decode(byte[] a,int i,int end){
        byte[] z=resource(a,i,end);int w=u16(z,4),h=u16(z,6),avg=u16(z,10),header=16+2*(h+1),p=header;
        int[][] pix=new int[h][w];
        for(int y=0;y<h;y++){
            check(p==header+y*avg+(short)u16(z,16+2*y),"row start");
            for(int x=0;x<w;){
                int op=z[p++]&255;
                if(op<128){pix[y][x++]=~op;continue;}
                int n=op&63,alpha=z[p++]&255,c=u16(z,p);p+=2;
                check(op<192&&n>0&&x+n<=w,"token");
                Arrays.fill(pix[y],x,x+n,(alpha<<16)|c);x+=n;
            }
        }
        check(p==z.length&&p==header+h*avg+(short)u16(z,16+2*h),"resource end");
        return pix;
    }
    public static void main(String[] args)throws Exception{
        byte[] original=Files.readAllBytes(Paths.get(args[0]));
        int[] bg=new int[466*466];Arrays.fill(bg,0xff111111);
        for(int y=140;y<320;y++)bg[y*466+233]=0xffffffff;
        byte[] base=CustomDial.make(original,bg);
        DialLayout.Settings identity=new DialLayout.Settings(96,194,100,-1);
        check(Arrays.equals(base,DialLayout.make(original,base,identity)),"default is byte identical");
        for(int scale:new int[]{75,85,100,115,125}){
            DialLayout.Settings settings=new DialLayout.Settings(233,170,scale,0xffff);
            byte[] result=DialLayout.make(original,base,settings);
            DialLayout.validate(original,base,result,settings);
            check(u16(result,76+3*20+8)==233&&u16(result,76+5*20+8)==233,"x positions");
            check(u16(result,76+3*20+10)==170-DialLayout.separation(settings),"hour y");
            check(u16(result,76+5*20+10)==170+DialLayout.separation(settings),"minute y");
            check(at(result,6)==at(result,7),"shared resource pointer");
            for(int[] pair:new int[][]{{0,1},{1,2},{2,3},{4,5},{6,8},{8,9}})
                check(Arrays.equals(resource(base,pair[0],pair[1]),resource(result,pair[0],pair[1])),"untouched resource "+pair[0]);
            for(int[] pair:new int[][]{{3,4},{5,6}}){
                int[][] in=decode(base,pair[0],pair[1]),out=decode(result,pair[0],pair[1]);
                int w=DialLayout.width(settings),h=DialLayout.height(settings);
                check(out.length==h*14&&out[0].length==w,"strip dimensions");
                for(int y=0;y<out.length;y++)for(int x=0;x<w;x++){
                    int v=in[y/h*72+(y%h)*72/h][x*48/w];
                    int expected=v<0||(v>>>16)==0?v:(v&0xff0000)|0xffff;
                    check(out[y][x]==expected,"glyph frame scaling or color");
                }
            }
            CRC32 crc=new CRC32();crc.update(result,24,result.length-24);
            check((int)crc.getValue()==i32(result,8)&&i32(result,4)==result.length-24&&i32(result,72)==result.length-24,"CRC/length");
            byte[] corrupt=result.clone();corrupt[at(result,8)+16]^=1;
            try{DialLayout.validate(original,base,corrupt,settings);throw new AssertionError("corrupt file accepted");}
            catch(java.io.IOException expected){}
            if(scale==125)new DialTransferSelfTest.Mock(result,false,false,false).run();
            System.out.println("PASS size "+scale+"%: "+result.length+" bytes");
        }
        try{DialLayout.make(original,base,new DialLayout.Settings(0,0,125,-1));throw new AssertionError("out-of-bounds layout accepted");}
        catch(java.io.IOException expected){}
        System.out.println("PASS: default identity, positions, scaled frames, color, retained resources, CRC, rejection, simulated transfer");
    }
}
