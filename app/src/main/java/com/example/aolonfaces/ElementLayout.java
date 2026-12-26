package com.example.aolonfaces;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Independent edits of the known 22308001 template. No new dynamic types. */
final class ElementLayout {
    static final int HOUR=0, MINUTE=1, DATE=2, WEEKDAY=3, COUNTER=4, COUNT=5;
    static final String[] NAMES={"Hour","Minute","Date","Weekday","Steps"};
    private static final int[] X={96,96,84,173,103}, Y={154,234,300,300,346};
    private static final int[] HALF_W={48,48,40,33,54}, HALF_H={36,36,13,13,13};
    private static final int TABLE=76, ENTRY=20, SIDE=466;
    static final int ORIGINAL=-1;
    static final class Element {
        final int x,y,scale,rgb; final boolean hidden;
        Element(int x,int y,int scale,int rgb,boolean hidden){
            this.x=x;this.y=y;this.scale=scale;this.rgb=rgb;this.hidden=hidden;
        }
        Element position(int x,int y){return new Element(x,y,scale,rgb,hidden);}
        Element size(int scale){return new Element(x,y,scale,rgb,hidden);}
        Element color(int rgb){return new Element(x,y,scale,rgb,hidden);}
        Element visibility(boolean hidden){return new Element(x,y,scale,rgb,hidden);}
    }
    static Element[] defaults(){
        Element[] e=new Element[COUNT];
        for(int i=0;i<COUNT;i++)e[i]=new Element(X[i],Y[i],100,ORIGINAL,false);
        return e;
    }
    static int scaled(int v,int scale){return (v*scale+50)/100;}
    static int halfWidth(int i,Element e){return scaled(HALF_W[i],e.scale);}
    static int halfHeight(int i,Element e){return scaled(HALF_H[i],e.scale);}
    static Element clamp(int i,Element e){
        int w=halfWidth(i,e),h=halfHeight(i,e);
        return e.position(Math.max(w,Math.min(SIDE-w,e.x)),Math.max(h,Math.min(SIDE-h,e.y)));
    }
    static boolean fits(int i,Element e){
        if(e==null||e.scale<75||e.scale>125||e.rgb< -1||e.rgb>65535)return false;
        return e.x>=halfWidth(i,e)&&e.x<=SIDE-halfWidth(i,e)
            &&e.y>=halfHeight(i,e)&&e.y<=SIDE-halfHeight(i,e);
    }
    static boolean fitsCircle(int i,Element e){
        int dx=Math.abs(e.x-233)+halfWidth(i,e),dy=Math.abs(e.y-233)+halfHeight(i,e);
        return dx*dx+dy*dy<=231*231;
    }
    static int rgb565(int argb){return DialLayout.rgb565(argb);}
    private static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    private static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    private static void put16(byte[] a,int p,int v){a[p]=(byte)v;a[p+1]=(byte)(v>>>8);}
    private static void put32(byte[] a,int p,int v){put16(a,p,v);put16(a,p+2,v>>>16);}
    private static void require(boolean b,String msg)throws IOException{if(!b)throw new IOException(msg);}
    private static int entry(int i){return TABLE+i*ENTRY;}
    private static int start(byte[] a,int i){return 24+i32(a,entry(i));}
    // Each resource retains its original type and frame count. Entries 6 and 7
    // share the same digit strip; entries 1 and 2 are alternate weekday strips.
    private static final int[] GROUP={-1,WEEKDAY,WEEKDAY,HOUR,COUNTER,MINUTE,DATE,DATE,-1};
    private static final int[] TYPES={0x1002,0x2502,0x2502,0x0504,0x4004,0x0604,0x0204,0x0304,0x1102};
    private static final int[] COUNTS={1,0x107,7,14,0x20e,14,14,14,1};
    private static final int[] EX={233,173,173,96,103,96,62,106,233};
    private static final int[] EY={233,300,300,154,346,234,300,300,233};
    static byte[] make(byte[] original,byte[] background,Element[] design)throws Exception{
        CustomDial.validateGenerated(original,background);
        require(design!=null&&design.length==COUNT,"Invalid element count");
        for(int i=0;i<COUNT;i++)require(fits(i,design[i]),NAMES[i]+" is outside the canvas");
        byte[] a=background;
        require(u16(a,70)==9,"Unexpected resource count");
        for(int i=0;i<9;i++){
            int at=entry(i);
            require(u16(a,at+4)==TYPES[i]&&u16(a,at+6)==COUNTS[i]&&
                u16(a,at+8)==EX[i]&&u16(a,at+10)==EY[i],"Unexpected template entry "+i);
        }
        require(start(a,6)==start(a,7),"Expected shared date strip");
        ByteArrayOutputStream out=new ByteArrayOutputStream(a.length);
        out.write(a,0,start(a,0));
        int[] pointers=new int[9];
        for(int i=0;i<9;i++){
            if(i==7){pointers[i]=pointers[6];continue;}
            int end=i==8?a.length:start(a,i==6?8:i+1);
            int from=start(a,i);
            require(from>=start(a,0)&&end>from&&end<=a.length,"Invalid resource boundaries");
            pointers[i]=out.size()-24;
            byte[] resource=Arrays.copyOfRange(a,from,end);
            int g=GROUP[i];
            if(g>=0){
                int w=(g==HOUR||g==MINUTE)?48:g==WEEKDAY?66:18;
                int fh=(g==HOUR||g==MINUTE)?72:26;
                int frames=g==WEEKDAY?7:14;
                resource=editStrip(resource,design[g],w,fh,frames);
            }
            out.write(resource,0,resource.length);
        }
        byte[] result=out.toByteArray();
        require(result.length<=1572864,"Dial exceeds capacity");
        for(int i=0;i<9;i++){
            int at=entry(i);put32(result,at,pointers[i]);
            int g=GROUP[i];if(g<0)continue;
            Element e=design[g];
            int x=e.x;
            if(i==6)x-=scaled(22,e.scale);
            if(i==7)x+=scaled(22,e.scale);
            put16(result,at+8,x);put16(result,at+10,e.y);
        }
        put32(result,4,result.length-24);put32(result,72,result.length-24);
        CRC32 crc=new CRC32();crc.update(result,24,result.length-24);
        put32(result,8,(int)crc.getValue());
        return result;
    }
    static void validate(byte[] original,byte[] background,byte[] actual,Element[] design)throws Exception{
        require(background!=null&&actual!=null&&design!=null,"Generate the dial again");
        require(Arrays.equals(make(original,background,design),actual),"Layout file differs from validated generation");
    }
    private static byte[] editStrip(byte[] a,Element e,int w,int fh,int frames)throws IOException{
        int h=fh*frames;
        require(a.length>=16+2*(h+1)&&a[0]==0x50&&a[1]==0x41&&a[2]==0&&a[3]==1&&
            u16(a,4)==w&&u16(a,6)==h&&a[8]==0&&a[9]==2,"Unsupported element strip");
        // Identity or move-only preserves the exact original resource.
        if(e.scale==100&&e.rgb==ORIGINAL&&!e.hidden)return a;
        int header=16+2*(h+1),avg=u16(a,10),p=header;
        int[][] pixels=new int[h][w];
        for(int y=0;y<h;y++){
            require(p==header+y*avg+(short)u16(a,16+2*y),"Original strip row offset");
            for(int x=0;x<w;){
                require(p<a.length,"Truncated row");
                int op=a[p++]&255;
                if(op<128){pixels[y][x++]=~op;continue;}
                int n=op&63;
                require(op<192&&n>0&&x+n<=w&&p+3<=a.length,"Unsupported strip token");
                int alpha=a[p++]&255,c=u16(a,p);p+=2;
                if(alpha!=0&&e.rgb!=ORIGINAL)c=e.rgb;
                Arrays.fill(pixels[y],x,x+n,(alpha<<16)|c);x+=n;
            }
        }
        require(p==a.length&&p==header+h*avg+(short)u16(a,16+2*h),"Original strip end");
        if(e.scale==100&&!e.hidden){
            byte[] result=a.clone();p=header;
            for(int y=0;y<h;y++)for(int x=0;x<w;){
                int op=result[p++]&255;
                if(op<128){x++;continue;}
                int n=op&63,alpha=result[p++]&255;
                if(alpha!=0)put16(result,p,e.rgb);
                p+=2;x+=n;
            }
            return result;
        }
        int nw=scaled(w,e.scale),nf=scaled(fh,e.scale),nh=frames*nf;
        int newHeader=16+2*(nh+1);int[] offsets=new int[nh+1];
        ByteArrayOutputStream rows=new ByteArrayOutputStream();
        for(int y=0;y<nh;y++){
            offsets[y]=rows.size();
            int sy=y/nf*fh+(y%nf)*fh/nf;
            for(int x=0;x<nw;){
                // Hidden strips remain correctly sized with all pixels transparent.
                int v=e.hidden?0:pixels[sy][x*w/nw];
                if(v<0){rows.write(~v);x++;continue;}
                int n=1;
                while(n<63&&x+n<nw&&(e.hidden||pixels[sy][(x+n)*w/nw]==v))n++;
                rows.write(0x80|n);rows.write(v>>>16);rows.write(v&255);rows.write((v>>>8)&255);
                x+=n;
            }
            require(rows.size()-offsets[y]<=244,"Element row exceeds tested limit");
        }
        offsets[nh]=rows.size();
        byte[] result=new byte[newHeader+rows.size()];
        System.arraycopy(a,0,result,0,16);put16(result,4,nw);put16(result,6,nh);
        int newAvg=rows.size()/nh;put16(result,10,newAvg);
        for(int y=0;y<=nh;y++){
            int correction=offsets[y]-y*newAvg;
            require(correction>=Short.MIN_VALUE&&correction<=Short.MAX_VALUE,"Element row correction overflow");
            put16(result,16+2*y,correction);
        }
        byte[] data=rows.toByteArray();System.arraycopy(data,0,result,newHeader,data.length);
        return result;
    }
}
