package com.example.aolonfaces;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Experimental layout edits for the hash-verified 22308001 WF 0A04 template.
 * Position fields are inferred from the original dial and observed display.
 * Only the two existing live hour/minute digit strips are modified.
 */
final class DialLayout {
    static final int TABLE=76, ENTRY=20, SIDE=466, ORIGINAL_X=96, ORIGINAL_Y=194;
    static final int ORIGINAL_COLOR=-1;
    static final class Settings {
        final int x,y,scale,rgb;
        Settings(int x,int y,int scale,int rgb){this.x=x;this.y=y;this.scale=scale;this.rgb=rgb;}
    }
    private static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    private static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    private static void put16(byte[] a,int p,int v){a[p]=(byte)v;a[p+1]=(byte)(v>>>8);}
    private static void put32(byte[] a,int p,int v){put16(a,p,v);put16(a,p+2,v>>>16);}
    private static void require(boolean b,String msg)throws IOException{if(!b)throw new IOException(msg);}
    private static int entry(int i){return TABLE+i*ENTRY;}
    private static int start(byte[] a,int i){return 24+i32(a,entry(i));}
    static int scaled(int value,int scale){return (value*scale+50)/100;}
    static int width(Settings s){return scaled(48,s.scale);}
    static int height(Settings s){return scaled(72,s.scale);}
    static int separation(Settings s){return scaled(40,s.scale);}
    static boolean fits(Settings s){
        if(s.scale<75||s.scale>125||s.rgb< -1||s.rgb>65535)return false;
        int halfW=width(s),halfH=(height(s)+1)/2;
        return s.x>=halfW && s.x+halfW<=SIDE &&
            s.y-separation(s)>=halfH && s.y+separation(s)+halfH<=SIDE;
    }
    static int rgb565(int argb){return ((argb>>>19)&31)<<11|((argb>>>10)&63)<<5|((argb>>>3)&31);}
    static byte[] make(byte[] original,byte[] background,Settings settings)throws Exception{
        CustomDial.validateGenerated(original,background);
        return transform(background,settings);
    }
    static void validate(byte[] original,byte[] background,byte[] actual,Settings settings)throws Exception{
        require(background!=null&&settings!=null,"Generate the dial again");
        require(Arrays.equals(make(original,background,settings),actual),"Layout file differs from validated generation");
    }
    private static byte[] transform(byte[] a,Settings s)throws IOException{
        require(fits(s),"Clock is outside the 466 x 466 canvas. Move it inward or reduce its size.");
        require(u16(a,70)==9&&a[entry(3)+4]==4&&a[entry(3)+5]==5&&
            a[entry(5)+4]==4&&a[entry(5)+5]==6&&u16(a,entry(3)+6)==14&&
            u16(a,entry(5)+6)==14&&u16(a,entry(3)+8)==96&&u16(a,entry(5)+8)==96&&
            u16(a,entry(3)+10)==154&&u16(a,entry(5)+10)==234,"Unexpected clock template");
        int hStart=start(a,3),hEnd=start(a,4),mStart=start(a,5),mEnd=start(a,6);
        require(hStart<hEnd&&hEnd<=mStart&&mStart<mEnd&&mEnd<=a.length,"Invalid digit offsets");
        byte[] hours=editStrip(Arrays.copyOfRange(a,hStart,hEnd),s);
        byte[] minutes=editStrip(Arrays.copyOfRange(a,mStart,mEnd),s);
        int dh=hours.length-(hEnd-hStart),dm=minutes.length-(mEnd-mStart);
        ByteArrayOutputStream out=new ByteArrayOutputStream(a.length+dh+dm);
        out.write(a,0,hStart);out.write(hours,0,hours.length);
        out.write(a,hEnd,mStart-hEnd);out.write(minutes,0,minutes.length);
        out.write(a,mEnd,a.length-mEnd);
        byte[] result=out.toByteArray();
        require(result.length<=1572864,"Dial exceeds capacity");
        for(int i=0;i<9;i++){
            int old=start(a,i),delta=(old>=hEnd?dh:0)+(old>=mEnd?dm:0);
            put32(result,entry(i),old-24+delta);
        }
        put16(result,entry(3)+8,s.x);put16(result,entry(3)+10,s.y-separation(s));
        put16(result,entry(5)+8,s.x);put16(result,entry(5)+10,s.y+separation(s));
        put32(result,4,result.length-24);put32(result,72,result.length-24);
        CRC32 crc=new CRC32();crc.update(result,24,result.length-24);
        put32(result,8,(int)crc.getValue());
        return result;
    }
    // Existing short tokens are retained verbatim; their full semantics are not known.
    // No new token kinds or values are introduced.
    private static byte[] editStrip(byte[] a,Settings s)throws IOException{
        int w=u16(a,4),h=u16(a,6);
        require(a[0]==0x50&&a[1]==0x41&&a[2]==0&&a[3]==1&&w==48&&h==1008&&
            a[8]==0&&a[9]==2,"Unsupported hour/minute digit resource");
        int oldHeader=16+2*(h+1),avg=u16(a,10),p=oldHeader;
        int[][] pixels=new int[h][w];
        for(int y=0;y<h;y++){
            require(p==oldHeader+y*avg+(short)u16(a,16+2*y),"Original digit row offset mismatch");
            for(int x=0;x<w;){
                require(p<a.length,"Truncated digit row");
                int op=a[p++]&255;
                if(op<128){pixels[y][x++]=~op;continue;}
                int n=op&63;
                require(op<192&&n>0&&x+n<=w&&p+3<=a.length,"Unsupported digit token");
                int alpha=a[p++]&255,c=u16(a,p);p+=2;
                if(alpha!=0&&s.rgb!=ORIGINAL_COLOR)c=s.rgb;
                Arrays.fill(pixels[y],x,x+n,(alpha<<16)|c);x+=n;
            }
        }
        require(p==a.length&&p==oldHeader+h*avg+(short)u16(a,16+2*h),"Original digit strip end mismatch");
        if(s.scale==100&&s.rgb==ORIGINAL_COLOR)return a;
        // If size is unchanged, retain the exact original framing, changing only color bytes.
        if(s.scale==100){
            byte[] result=a.clone();p=oldHeader;
            for(int y=0;y<h;y++)for(int x=0;x<w;){
                int op=result[p++]&255;
                if(op<128){x++;continue;}
                int n=op&63,alpha=result[p++]&255;
                if(alpha!=0)put16(result,p,s.rgb);
                p+=2;x+=n;
            }
            return result;
        }
        // Each strip contains 14 equal-height frames; resize within each frame
        // independently so the watch's frame indexing remains intact.
        int nw=width(s),fh=height(s),nh=14*fh,newHeader=16+2*(nh+1);
        ByteArrayOutputStream rows=new ByteArrayOutputStream();
        int[] offsets=new int[nh+1];
        for(int y=0;y<nh;y++){
            offsets[y]=rows.size();
            int sy=(y/fh)*72+(y%fh)*72/fh;
            for(int x=0;x<nw;){
                int v=pixels[sy][x*w/nw];
                if(v<0){rows.write(~v);x++;continue;}
                int n=1;
                while(n<63&&x+n<nw&&pixels[sy][(x+n)*w/nw]==v)n++;
                rows.write(0x80|n);rows.write(v>>>16);rows.write(v&255);rows.write((v>>>8)&255);
                x+=n;
            }
            require(rows.size()-offsets[y]<=244,"Digit row exceeds tested limit");
        }
        offsets[nh]=rows.size();
        byte[] result=new byte[newHeader+rows.size()];
        System.arraycopy(a,0,result,0,16);
        put16(result,4,nw);put16(result,6,nh);
        int newAvg=rows.size()/nh;put16(result,10,newAvg);
        for(int y=0;y<=nh;y++){
            int correction=offsets[y]-y*newAvg;
            require(correction>=Short.MIN_VALUE&&correction<=Short.MAX_VALUE,"Digit row correction overflow");
            put16(result,16+2*y,correction);
        }
        byte[] data=rows.toByteArray();System.arraycopy(data,0,result,newHeader,data.length);
        return result;
    }
}
