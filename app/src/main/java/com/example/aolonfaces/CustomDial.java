package com.example.aolonfaces;

import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Template-preserving WF 0A04 / PA 0001 background replacement.
 * Only a hash-verified 22308001 original is accepted. No arbitrary BIN import.
 * Use alpha + RGB565 repeated-color tokens, observed in the vendor sample.
 * Preserve exact RGB565 runs where possible; merge only low-contrast adjacent runs
 * to keep the hardware-tested row budget. Rendering is experimental.
 */
final class CustomDial {
    static final int SIDE=466, PA_HEADER=16+2*(SIDE+1), MAX_ROW=244;
    private static final int TABLE=76, ENTRY=20, LIMIT=1572864;
    private static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    private static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    private static void put16(byte[] a,int p,int v){a[p]=(byte)v;a[p+1]=(byte)(v>>>8);}
    private static void put32(byte[] a,int p,int v){put16(a,p,v);put16(a,p+2,v>>>16);}
    private static void require(boolean ok,String msg)throws IOException{if(!ok)throw new IOException(msg);}
    private static int color(int c){return ((c>>>19)&31)<<11|((c>>>10)&63)<<5|((c>>>3)&31);}
    static byte[] make(byte[] original,int[] pixels)throws Exception {
        require(DialTransfer.validateOriginal(original)==22308001L,"Select original 22308001.bin first");
        require(pixels.length==SIDE*SIDE,"Expected 466 x 466 pixels");
        int count=u16(original,70),start=24+i32(original,TABLE),end=24+i32(original,TABLE+ENTRY);
        require(count==9&&start==TABLE+ENTRY*count&&end>start&&end<=original.length
            &&original[24]==0x57&&original[25]==0x46&&original[26]==0x0a&&original[27]==4
            &&original[80]==2&&original[81]==0x10,"Unexpected WF template layout");
        checkOriginalRows(original,start,end);
        byte[] pa=encodeBackground(original,start,pixels);
        int delta=pa.length-(end-start);
        byte[] result=new byte[original.length+delta];
        require(result.length<=LIMIT,"Generated dial exceeds 1.5 MiB");
        System.arraycopy(original,0,result,0,start);
        System.arraycopy(pa,0,result,start,pa.length);
        System.arraycopy(original,end,result,start+pa.length,original.length-end);
        // Resource pointers are relative to the start of the WF payload.
        for(int i=1;i<count;i++){
            int at=TABLE+i*ENTRY,old=i32(original,at);
            require(old>=end-24&&old<original.length-24,"Unexpected resource pointer");
            put32(result,at,old+delta);
        }
        put32(result,4,result.length-24);
        put32(result,72,result.length-24);
        CRC32 crc=new CRC32();crc.update(result,24,result.length-24);
        put32(result,8,(int)crc.getValue());
        validateGenerated(original,result);
        return result;
    }
    // Circle mask in pixel-center coordinates. Retain transparent corners.
    private static boolean inside(int x,int y){
        int dx=2*x+1-SIDE,dy=2*y+1-SIDE;
        return dx*dx+dy*dy<=SIDE*SIDE;
    }
    // Each token encodes a contiguous span of at most 63 pixels.
    private static final class Run {
        final boolean visible;
        int n, r, g, b;
        Run(boolean visible,int n,int c){
            this.visible=visible;this.n=n;
            r=((c>>>11)&31)*n;g=((c>>>5)&63)*n;b=(c&31)*n;
        }
        int rgb(){return ((r+n/2)/n)<<11|((g+n/2)/n)<<5|(b+n/2)/n;}
        boolean canMerge(Run next){return visible==next.visible&&n+next.n<=63;}
        double mergeCost(Run next){
            double dr=2.0*(r/(double)n-next.r/(double)next.n);
            double dg=g/(double)n-next.g/(double)next.n;
            double db=2.0*(b/(double)n-next.b/(double)next.n);
            return (dr*dr+dg*dg+db*db)*n*next.n/(n+next.n);
        }
        void merge(Run next){n+=next.n;r+=next.r;g+=next.g;b+=next.b;}
    }
    // Standalone PA header: write the observed fields, not a vendor resource.
    static byte[] generateBackground(int[] pixels)throws IOException{
        require(pixels!=null&&pixels.length==SIDE*SIDE,"Expected 466 x 466 pixels");
        byte[] header=new byte[16];
        header[0]=0x50;header[1]=0x41;header[3]=1;
        put16(header,4,SIDE);put16(header,6,SIDE);header[9]=2;
        return encodeBackground(header,0,pixels);
    }
    private static byte[] encodeBackground(byte[] original,int start,int[] pixels)throws IOException{
        ByteArrayOutputStream rows=new ByteArrayOutputStream(SIDE*MAX_ROW);
        int[] offsets=new int[SIDE+1];
        for(int y=0;y<SIDE;y++){
            offsets[y]=rows.size();
            java.util.ArrayList<Run> runs=new java.util.ArrayList<>();
            // Start from exact pixel colors, not fixed-width samples.
            for(int x=0;x<SIDE;){
                boolean visible=inside(x,y);
                int c=visible?color(pixels[y*SIDE+x]):0;
                int n=1;
                while(n<63&&x+n<SIDE&&inside(x+n,y)==visible
                        &&(!visible||color(pixels[y*SIDE+x+n])==c))n++;
                runs.add(new Run(visible,n,c));x+=n;
            }
            // Prefer merging similar neighboring colors. Preserve sharp edges
            // whenever the row budget permits, and never merge across the mask.
            while(runs.size()>MAX_ROW/4){
                int best=-1;double cost=Double.POSITIVE_INFINITY;
                for(int j=0;j+1<runs.size();j++){
                    Run a=runs.get(j),b=runs.get(j+1);
                    if(!a.canMerge(b))continue;
                    double d=a.mergeCost(b);
                    if(d<cost){cost=d;best=j;}
                }
                require(best>=0,"Cannot fit image row");
                runs.get(best).merge(runs.remove(best+1));
            }
            // Pad short rows to at least 26 tokens by splitting identical runs.
            // The 104..244 byte range bounds signed row corrections, with no
            // color or alpha changes. Do not alter the observed token format.
            for(int j=0;runs.size()<26;){
                Run a=runs.get(j);
                if(a.n<=1){j++;continue;}
                int c=a.rgb(),n=a.n/2;
                runs.set(j,new Run(a.visible,n,c));
                runs.add(j+1,new Run(a.visible,a.n-n,c));
            }
            for(Run a:runs){
                int c=a.rgb();
                rows.write(0x80|a.n);rows.write(a.visible?255:0);
                rows.write(c&255);rows.write((c>>>8)&255);
            }
            require(rows.size()-offsets[y]<=MAX_ROW,"Encoded row too large");
        }
        offsets[SIDE]=rows.size();
        int avg=rows.size()/SIDE;
        byte[] pa=new byte[PA_HEADER+rows.size()];
        System.arraycopy(original,start,pa,0,16);
        put16(pa,10,avg);
        for(int y=0;y<=SIDE;y++){
            int correction=offsets[y]-y*avg;
            require(correction>=Short.MIN_VALUE&&correction<=Short.MAX_VALUE,"PA row correction overflow");
            put16(pa,16+2*y,correction);
        }
        byte[] data=rows.toByteArray();
        System.arraycopy(data,0,pa,PA_HEADER,data.length);
        return pa;
    }
    // Checks inferred PA row framing against the known vendor original.
    static void checkOriginalRows(byte[] a,int start,int end)throws IOException{
        require(end-start>=PA_HEADER&&a[start]==0x50&&a[start+1]==0x41
            &&a[start+2]==0&&a[start+3]==1&&u16(a,start+4)==SIDE
            &&u16(a,start+6)==SIDE&&a[start+8]==0&&a[start+9]==2,"Unsupported PA layout");
        int avg=u16(a,start+10),data=start+PA_HEADER,p=data;
        for(int y=0;y<SIDE;y++){
            require(p==data+y*avg+(short)u16(a,start+16+2*y),"Original row offset mismatch");
            int n=0;
            while(n<SIDE){
                require(p<end,"Truncated original row");
                int op=a[p++]&255;
                if(op<128)n++;
                else {
                    int k=op&63;require(k>0,"Invalid PA run");
                    n+=k;p+=op<192?3:2*k;
                }
                require(p<=end&&n<=SIDE,"Invalid original row");
            }
        }
        require(p==end&&p==data+SIDE*avg+(short)u16(a,start+16+2*SIDE),"Original image end mismatch");
    }
    static void validateGenerated(byte[] original,byte[] a)throws Exception {
        require(DialTransfer.validateOriginal(original)==22308001L,"Invalid base");
        int start=24+i32(original,TABLE),end=24+i32(original,TABLE+ENTRY);
        require(a.length>=start+PA_HEADER&&a.length<=LIMIT,"Invalid generated size");
        int n=a.length-original.length+(end-start),delta=n-(end-start);
        require(n>PA_HEADER&&n<=PA_HEADER+SIDE*MAX_ROW,"Invalid background size");
        require(a.length==original.length+delta&&a.length<=LIMIT
            &&i32(a,4)==a.length-24&&i32(a,72)==a.length-24,"Generated length mismatch");
        CRC32 crc=new CRC32();crc.update(a,24,a.length-24);
        require((int)crc.getValue()==i32(a,8),"Generated CRC mismatch");
        byte[] expected=Arrays.copyOf(original,start);
        put32(expected,4,a.length-24);put32(expected,72,a.length-24);put32(expected,8,i32(a,8));
        for(int i=1;i<u16(original,70);i++){
            int at=TABLE+i*ENTRY;put32(expected,at,i32(original,at)+delta);
        }
        require(Arrays.equals(expected,Arrays.copyOf(a,start)),"Unexpected header changes");
        require(Arrays.equals(Arrays.copyOfRange(original,end,original.length),
            Arrays.copyOfRange(a,start+n,a.length)),"Dynamic assets changed");
        int avg=u16(a,start+10);
        require(avg==(n-PA_HEADER)/SIDE,"PA average row size mismatch");
        byte[] hdr=Arrays.copyOfRange(original,start,start+16);put16(hdr,10,avg);
        require(Arrays.equals(hdr,Arrays.copyOfRange(a,start,start+16)),"PA header mismatch");
        int data=start+PA_HEADER,p=data,stop=start+n;
        for(int y=0;y<SIDE;y++){
            require(p==data+y*avg+(short)u16(a,start+16+2*y),"PA row start mismatch");
            int rowStart=p;
            for(int x=0;x<SIDE;){
                require(p+4<=stop,"Truncated repeat token");
                int op=a[p++]&255,alpha=a[p++]&255,k=op&63;
                int c=u16(a,p);p+=2;
                require(op>=128&&op<192&&k>0&&x+k<=SIDE,"Invalid repeat token");
                require(alpha==0||alpha==255,"Unexpected alpha");
                require(alpha!=0||c==0,"Transparent color must be zero");
                for(int i=0;i<k;i++)require(inside(x+i,y)==(alpha==255),"Circle mask mismatch");
                x+=k;
            }
            require(p-rowStart<=MAX_ROW,"Row exceeds limit");
        }
        require(p==stop&&p==data+SIDE*avg+(short)u16(a,start+16+2*SIDE),"Generated image end mismatch");
    }
}
