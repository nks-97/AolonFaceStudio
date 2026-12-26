package com.example.aolonfaces;

import java.io.IOException;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Template-preserving WF 0A04 / PA 0001 background replacement.
 * Only a hash-verified 22308001 original is accepted. No arbitrary BIN import.
 * Fixed-length opaque RGB565 literal rows avoid signed row-offset overflow.
 */
final class CustomDial {
    static final int SIDE=466, ROW=940, PA_HEADER=16+2*(SIDE+1);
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
        byte[] pa=new byte[PA_HEADER+SIDE*ROW];
        System.arraycopy(original,start,pa,0,16);
        put16(pa,10,ROW);
        // All 467 signed row corrections are zero because rows have equal length.
        int p=PA_HEADER;
        for(int y=0;y<SIDE;y++){
            for(int x=0;x<SIDE;){
                int n=Math.min(63,SIDE-x);
                pa[p++]=(byte)(0xc0|n);
                for(int k=0;k<n;k++,x++){put16(pa,p,color(pixels[y*SIDE+x]));p+=2;}
            }
        }
        require(p==pa.length,"Encoder size mismatch");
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
        int n=PA_HEADER+SIDE*ROW,delta=n-(end-start);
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
        byte[] hdr=Arrays.copyOfRange(original,start,start+16);put16(hdr,10,ROW);
        require(Arrays.equals(hdr,Arrays.copyOfRange(a,start,start+16)),"PA header mismatch");
        for(int i=start+16;i<start+PA_HEADER;i++)require(a[i]==0,"Unexpected row correction");
        int p=start+PA_HEADER;
        for(int y=0;y<SIDE;y++){
            for(int x=0;x<SIDE;){
                int k=Math.min(63,SIDE-x);
                require((a[p++]&255)==(0xc0|k),"Unexpected literal run");
                p+=2*k;x+=k;
            }
        }
        require(p==start+n,"Generated image end mismatch");
    }
}
