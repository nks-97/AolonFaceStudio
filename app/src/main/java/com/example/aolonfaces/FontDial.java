package com.example.aolonfaces;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Numeric glyph replacement on the verified 22308001 template only.
 * Frames 0..2 and 13 retain their existing symbol rows verbatim.
 * Frames 3..12 are digits 0..9, as observed in both original strips.
 */
final class FontDial {
    private static final int TABLE=76, ENTRY=20, LIMIT=1572864;
    private static final int[] CLOCK={3,5};
    private static final int[] ORIGINAL_RGB={56197,7451};
    private static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    private static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    private static void put16(byte[] a,int p,int v){a[p]=(byte)v;a[p+1]=(byte)(v>>>8);}
    private static void put32(byte[] a,int p,int v){put16(a,p,v);put16(a,p+2,v>>>16);}
    private static int at(byte[] a,int i){return 24+i32(a,TABLE+i*ENTRY);}
    private static void require(boolean b,String s)throws IOException{if(!b)throw new IOException(s);}
    static int width(ElementLayout.Element e){return ElementLayout.scaled(48,e.scale);}
    static int height(ElementLayout.Element e){return ElementLayout.scaled(72,e.scale);}
    static byte[] make(byte[] original,byte[] background,ElementLayout.Element[] design,byte[][] masks)throws Exception{
        byte[] base=ElementLayout.make(original,background,design);
        if(masks==null)return base;
        require(masks.length==2,"Expected hour and minute font masks");
        ByteArrayOutputStream out=new ByteArrayOutputStream(base.length);
        out.write(base,0,at(base,0));
        int[] ptr=new int[9];
        for(int i=0;i<9;i++){
            if(i==7){ptr[i]=ptr[6];continue;}
            int from=at(base,i),end=i==8?base.length:at(base,i==6?8:i+1);
            require(end>from&&end<=base.length,"Invalid resource");
            ptr[i]=out.size()-24;
            byte[] r=Arrays.copyOfRange(base,from,end);
            for(int k=0;k<2;k++)if(i==CLOCK[k]){
                ElementLayout.Element e=design[k];
                if(!e.hidden)r=replace(r,width(e),height(e),e.rgb<0?ORIGINAL_RGB[k]:e.rgb,masks[k]);
            }
            out.write(r,0,r.length);
        }
        byte[] result=out.toByteArray();
        require(result.length<=LIMIT,"Font dial exceeds capacity");
        for(int i=0;i<9;i++)put32(result,TABLE+i*ENTRY,ptr[i]);
        put32(result,4,result.length-24);put32(result,72,result.length-24);
        CRC32 crc=new CRC32();crc.update(result,24,result.length-24);put32(result,8,(int)crc.getValue());
        return result;
    }
    static void validate(byte[] original,byte[] background,byte[] actual,ElementLayout.Element[] design,byte[][] masks)throws Exception{
        require(background!=null&&actual!=null&&design!=null,"Generate again");
        require(Arrays.equals(make(original,background,design,masks),actual),"Font dial differs from generated data");
    }
    private static byte[] replace(byte[] a,int w,int fh,int color,byte[] mask)throws IOException{
        int h=14*fh,header=16+2*(h+1),avg=u16(a,10);
        require(w>0&&w<=60&&fh>0&&a.length>=header&&a[0]==0x50&&a[1]==0x41&&a[2]==0&&a[3]==1&&
            u16(a,4)==w&&u16(a,6)==h&&a[8]==0&&a[9]==2,"Unexpected font strip");
        require(mask!=null&&mask.length==10*w*fh,"Wrong font mask dimensions");
        for(int d=0;d<10;d++){
            boolean ink=false;
            for(int p=d*w*fh;p<(d+1)*w*fh;p++)if((mask[p]&255)>127){ink=true;break;}
            require(ink,"Font has empty digit "+d);
        }
        ByteArrayOutputStream rows=new ByteArrayOutputStream();
        int[] offsets=new int[h+1];
        for(int y=0;y<h;y++){
            offsets[y]=rows.size();
            int p=header+y*avg+(short)u16(a,16+2*y),end=header+(y+1)*avg+(short)u16(a,18+2*y);
            require(p>=header&&end>p&&end<=a.length,"Bad source row");
            int frame=y/fh;
            if(frame<3||frame==13){rows.write(a,p,end-p);continue;}
            int base=(y-3*fh)*w;
            for(int x=0;x<w;){
                // Keep 16-level antialiasing plus full opacity. This bounds
                // run diversity and retains the known repeat-token format.
                int alpha=quantize(mask[base+x]&255),n=1;
                while(n<63&&x+n<w&&quantize(mask[base+x+n]&255)==alpha)n++;
                int c=alpha==0?0:color;
                rows.write(0x80|n);rows.write(alpha);rows.write(c&255);rows.write(c>>>8);
                x+=n;
            }
            require(rows.size()-offsets[y]<=244,"Font row exceeds tested limit");
        }
        offsets[h]=rows.size();
        byte[] result=new byte[header+rows.size()];
        System.arraycopy(a,0,result,0,16);
        int newAvg=rows.size()/h;put16(result,10,newAvg);
        for(int y=0;y<=h;y++){
            int correction=offsets[y]-y*newAvg;
            require(correction>=Short.MIN_VALUE&&correction<=Short.MAX_VALUE,"Font row offset overflow");
            put16(result,16+2*y,correction);
        }
        byte[] data=rows.toByteArray();System.arraycopy(data,0,result,header,data.length);
        return result;
    }
    static int quantize(int a){return ((a+8)/17)*17;}
}
