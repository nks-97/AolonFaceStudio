package com.example.aolonfaces;
import java.nio.file.*;
import java.util.Arrays;
import java.util.zip.CRC32;

public final class ElementLayoutSelfTest {
    static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    static int entry(int i){return 76+20*i;}
    static int at(byte[] a,int i){return 24+i32(a,entry(i));}
    static byte[] resource(byte[] a,int i,int end){return Arrays.copyOfRange(a,at(a,i),end==9?a.length:at(a,end));}
    static int[][] decode(byte[] a,int i,int end){
        byte[] z=resource(a,i,end);int w=u16(z,4),h=u16(z,6),avg=u16(z,10),header=16+2*(h+1),p=header;
        int[][] pix=new int[h][w];
        for(int y=0;y<h;y++){
            check(p==header+y*avg+(short)u16(z,16+2*y),"row start");int begin=p;
            for(int x=0;x<w;){
                int op=z[p++]&255;
                if(op<128){pix[y][x++]=~op;continue;}
                int n=op&63,alpha=z[p++]&255,c=u16(z,p);p+=2;
                check(op<192&&n>0&&x+n<=w,"token");
                Arrays.fill(pix[y],x,x+n,(alpha<<16)|c);x+=n;
            }
            check(p-begin<=244,"row budget");
        }
        check(p==z.length&&p==header+h*avg+(short)u16(z,16+2*h),"resource end");
        return pix;
    }
    static void verify(byte[] base,byte[] result,ElementLayout.Element[] design){
        int[] group={-1,3,3,0,4,1,2,2,-1};
        check(at(result,6)==at(result,7),"shared date resource");
        for(int i=0;i<9;i++){
            int o=entry(i);check(u16(base,o+4)==u16(result,o+4)&&u16(base,o+6)==u16(result,o+6),"type and count");
            check(Arrays.equals(Arrays.copyOfRange(base,o+12,o+20),Arrays.copyOfRange(result,o+12,o+20)),"unknown metadata");
            if(group[i]<0)continue;
            ElementLayout.Element e=design[group[i]];
            int x=e.x+(i==6?-ElementLayout.scaled(22,e.scale):i==7?ElementLayout.scaled(22,e.scale):0);
            check(u16(result,o+8)==x&&u16(result,o+10)==e.y,"independent coordinate");
            if(i==7)continue;
            int end=i==6?8:i+1;
            int[][] in=decode(base,i,end),out=decode(result,i,end);
            int frames=group[i]==3?7:14,fh=in.length/frames;
            int nw=ElementLayout.scaled(in[0].length,e.scale),nf=ElementLayout.scaled(fh,e.scale);
            check(out.length==nf*frames&&out[0].length==nw,"frame dimensions");
            for(int y=0;y<out.length;y++)for(int xx=0;xx<nw;xx++){
                int v=in[y/nf*fh+(y%nf)*fh/nf][xx*in[0].length/nw];
                int expected=e.hidden?0:v<0||(v>>>16)==0||e.rgb==-1?v:(v&0xff0000)|e.rgb;
                check(out[y][xx]==expected,"glyph pixel");
            }
        }
        for(int[] pair:new int[][]{{0,1},{8,9}})
            check(Arrays.equals(resource(base,pair[0],pair[1]),resource(result,pair[0],pair[1])),"background/thumbnail changed");
        CRC32 crc=new CRC32();crc.update(result,24,result.length-24);
        check((int)crc.getValue()==i32(result,8)&&i32(result,4)==result.length-24&&i32(result,72)==result.length-24,"CRC/length");
    }
    public static void main(String[] args)throws Exception{
        byte[] original=Files.readAllBytes(Paths.get(args[0]));
        int[] pixels=new int[466*466];Arrays.fill(pixels,0xff111111);
        for(int y=100;y<370;y++)pixels[y*466+233]=0xffffffff;
        byte[] base=CustomDial.make(original,pixels);
        ElementLayout.Element[] d=ElementLayout.defaults();
        check(Arrays.equals(base,ElementLayout.make(original,base,d)),"default byte identity");
        // Position-only edits preserve every resource byte.
        for(int i=0;i<5;i++)d[i]=d[i].position(233,100+i*65);
        byte[] moved=ElementLayout.make(original,base,d);verify(base,moved,d);
        for(int[] pair:new int[][]{{0,1},{1,2},{2,3},{3,4},{4,5},{5,6},{6,8},{8,9}})
            check(Arrays.equals(resource(base,pair[0],pair[1]),resource(moved,pair[0],pair[1])),"move-only altered resource");
        System.out.println("PASS: default identity and independent move-only edits");
        for(int scale:new int[]{75,85,100,115,125}){
            d=ElementLayout.defaults();
            for(int i=0;i<5;i++)d[i]=d[i].position(233,90+i*65).size(scale).color(0x07e0+i);
            byte[] result=ElementLayout.make(original,base,d);verify(base,result,d);
            ElementLayout.validate(original,base,result,d);
            if(scale==125)new DialTransferSelfTest.Mock(result,false,false,false).run();
            System.out.println("PASS: five elements at "+scale+"% (including both weekday variants and shared date strip)");
        }
        d=ElementLayout.defaults();
        for(int i=0;i<5;i++)d[i]=d[i].visibility(true);
        byte[] hidden=ElementLayout.make(original,base,d);verify(base,hidden,d);
        ElementLayout.validate(original,base,hidden,d);
        new DialTransferSelfTest.Mock(hidden,true,false,true).run();
        byte[] corrupt=hidden.clone();corrupt[corrupt.length-1]^=1;
        try{ElementLayout.validate(original,base,corrupt,d);throw new AssertionError("corrupt layout accepted");}catch(java.io.IOException expected){}
        d[0]=d[0].position(0,0);
        try{ElementLayout.make(original,base,d);throw new AssertionError("out-of-bounds layout accepted");}catch(java.io.IOException expected){}
        System.out.println("PASS: visibility encoding, CRC, retained background, rejection and simulated transfer");
    }
}
