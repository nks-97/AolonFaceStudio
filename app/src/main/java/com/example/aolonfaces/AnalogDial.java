package com.example.aolonfaces;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Experimental WF 0A04 analog extension. No source BIN is read at runtime.
 * Hand metadata observed in 25515001 (0A04) and three 0C04 references.
 * PA mode 0x1e: 30-pixel stride, overlapping 31x31 tiles in row-major order.
 * Only the previously observed alpha/RGB565 repeat token is emitted.
 */
final class AnalogDial {
    private static final int TABLE=76, ENTRY=20, BASE=9, TILE=30, GRID=31;
    private static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    private static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    private static void p16(byte[] a,int p,int v){a[p]=(byte)v;a[p+1]=(byte)(v>>>8);}
    private static void p32(byte[] a,int p,int v){p16(a,p,v);p16(a,p+2,v>>>16);}
    private static int entry(int i){return TABLE+ENTRY*i;}
    private static int at(byte[] a,int i){return 24+i32(a,entry(i));}
    private static void require(boolean ok,String msg)throws IOException{if(!ok)throw new IOException(msg);}
    private static void finish(byte[] a,int count){
        p16(a,70,count);p32(a,4,a.length-24);p32(a,72,a.length-24);
        CRC32 crc=new CRC32();crc.update(a,24,a.length-24);p32(a,8,(int)crc.getValue());
    }
    static ElementLayout.Element[] layout(ElementLayout.Element[] d,AnalogDesign design){
        ElementLayout.Element[] copy=d.clone();
        if(design.mode==AnalogDesign.ANALOG){
            copy[0]=copy[0].visibility(true);copy[1]=copy[1].visibility(true);
        }
        return copy;
    }
    static int[] visibleHands(AnalogDesign d){
        int[] result=new int[d.mode==AnalogDesign.DIGITAL?0:Integer.bitCount(d.handMask)];
        int p=0;
        for(int i=0;i<3;i++)if(d.handVisible(i))result[p++]=i;
        return result;
    }
    static int count(AnalogDesign d){return visibleHands(d).length;}
    // Observed hand assets point right and have a local pivot near the left.
    // Rotate the editor's upward-facing sprite clockwise by 90 degrees.
    static AnalogDesign.Sprite right(AnalogDesign.Hand h){
        AnalogDesign.Sprite s=AnalogDesign.rasterize(h);
        int w=s.height,ht=s.width;int[] pixels=new int[w*ht];
        for(int y=0;y<s.height;y++)for(int x=0;x<s.width;x++)
            pixels[x*w+s.height-1-y]=s.pixels[y*s.width+x];
        return new AnalogDesign.Sprite(w,ht,s.height-s.pivotY,s.pivotX,pixels);
    }
    private static int tilePixel(AnalogDesign.Sprite s,int x,int y){
        if(x>=s.width||y>=s.height)return 0;
        int p=s.pixels[y*s.width+x],alpha=((p>>>24)+8)/17*17;
        return alpha==0?0:(alpha<<16)|ElementLayout.rgb565(p);
    }
    static byte[] encode(AnalogDesign.Sprite s)throws IOException{
        int cols=(s.width+TILE-1)/TILE,rows=(s.height+TILE-1)/TILE,n=cols*rows;
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        int[] offsets=new int[n+1];
        for(int i=0;i<n;i++){
            offsets[i]=data.size();
            int x0=i%cols*TILE,y0=i/cols*TILE;
            for(int k=0;k<GRID*GRID;){
                int v=tilePixel(s,x0+k%GRID,y0+k/GRID),run=1;
                while(run<63&&k+run<GRID*GRID&&tilePixel(s,x0+(k+run)%GRID,y0+(k+run)/GRID)==v)run++;
                data.write(0x80|run);data.write(v>>>16);data.write(v&255);data.write((v>>>8)&255);k+=run;
            }
        }
        offsets[n]=data.size();
        int header=16+2*(n+1),avg=data.size()/(n+1);
        byte[] result=new byte[header+data.size()];
        result[0]=0x50;result[1]=0x41;result[3]=1;result[8]=0x1e;result[9]=2;
        p16(result,4,s.width);p16(result,6,s.height);p16(result,10,avg);
        for(int i=0;i<=n;i++){
            int correction=offsets[i]-i*avg;
            require(correction>=Short.MIN_VALUE&&correction<=Short.MAX_VALUE,"Analog tile offset overflow");
            p16(result,16+2*i,correction);
        }
        System.arraycopy(data.toByteArray(),0,result,header,data.size());
        return result;
    }
    static byte[] make(int[] pixels,ElementLayout.Element[] effective,byte[][] masks,AnalogDesign design)throws Exception{
        byte[] base=NativeDial.make(pixels,effective,masks);
        int[] ids=visibleHands(design);int n=ids.length;
        if(n==0){validate(base,effective,design);return base;}
        byte[][] resources=new byte[n][];
        AnalogDesign.Sprite[] sprites=new AnalogDesign.Sprite[n];
        int total=0,shift=ENTRY*n,thumb=at(base,8);
        for(int i=0;i<n;i++){
            sprites[i]=right(design.hand(ids[i]));resources[i]=encode(sprites[i]);total+=resources[i].length;
        }
        require(base.length+shift+total<=NativeDial.LIMIT,"Analog dial exceeds device capacity");
        byte[] a=new byte[base.length+shift+total];
        System.arraycopy(base,0,a,0,entry(8));
        System.arraycopy(base,entry(8),a,entry(8+n),ENTRY);
        int oldData=entry(BASE),newData=entry(BASE+n);
        System.arraycopy(base,oldData,a,newData,thumb-oldData);
        for(int i=0;i<8;i++)p32(a,entry(i),i32(base,entry(i))+shift);
        int p=thumb+shift;
        for(int i=0;i<n;i++){
            int e=entry(8+i);
            p32(a,e,p-24);p16(a,e+4,0x0501+(ids[i]<<8));p16(a,e+6,1);
            p16(a,e+8,design.cx);p16(a,e+10,design.cy);
            p16(a,e+12,sprites[i].pivotX);p16(a,e+14,sprites[i].pivotY);p16(a,e+16,900);
            System.arraycopy(resources[i],0,a,p,resources[i].length);p+=resources[i].length;
        }
        p32(a,entry(8+n),p-24);
        System.arraycopy(base,thumb,a,p,base.length-thumb);
        finish(a,BASE+n);validate(a,effective,design);
        return a;
    }
    static void validateExact(byte[] a,ElementLayout.Element[] effective,AnalogDesign design,byte[] digest)throws Exception{
        validate(a,effective,design);
        require(digest!=null&&MessageDigest.isEqual(NativeDial.digest(a),digest),"Generated file changed; regenerate");
    }
    static void validate(byte[] a,ElementLayout.Element[] effective,AnalogDesign design)throws Exception{
        int[] ids=visibleHands(design);int n=ids.length;
        if(design.mode==AnalogDesign.ANALOG)
            require(effective[0].hidden&&effective[1].hidden,"Analog-only digits must be hidden");
        if(n==0){NativeDial.validate(a,effective);return;}
        require(a!=null&&a.length>entry(BASE+n)&&a.length<=NativeDial.LIMIT,"Invalid analog file size");
        require(i32(a,4)==a.length-24&&i32(a,72)==a.length-24&&u16(a,70)==BASE+n,"Invalid analog header");
        CRC32 crc=new CRC32();crc.update(a,24,a.length-24);
        require((int)crc.getValue()==i32(a,8),"Analog CRC mismatch");
        int first=at(a,8),last=at(a,8+n);
        require(first>entry(BASE+n)&&last>first&&last<a.length,"Invalid analog resource range");
        for(int i=0;i<n;i++){
            int e=entry(8+i),from=at(a,8+i),end=at(a,9+i);
            AnalogDesign.Sprite sprite=right(design.hand(ids[i]));
            require(u16(a,e+4)==0x0501+(ids[i]<<8)&&u16(a,e+6)==1&&u16(a,e+8)==design.cx&&
                u16(a,e+10)==design.cy&&u16(a,e+12)==sprite.pivotX&&u16(a,e+14)==sprite.pivotY&&
                u16(a,e+16)==900&&u16(a,e+18)==0,"Invalid analog hand metadata");
            require(from>=first&&end>from&&end<=last,"Invalid hand pointer");
            require(Arrays.equals(Arrays.copyOfRange(a,from,end),encode(sprite)),"Invalid hand resource");
        }
        // Reconstruct the known nine-entry digital core and run its independent
        // structural validator. Do not change the actual uploaded bytes.
        int shift=n*ENTRY,removed=last-first;
        byte[] base=new byte[a.length-shift-removed];
        System.arraycopy(a,0,base,0,entry(8));
        System.arraycopy(a,entry(8+n),base,entry(8),ENTRY);
        System.arraycopy(a,entry(BASE+n),base,entry(BASE),first-entry(BASE+n));
        for(int i=0;i<8;i++)p32(base,entry(i),i32(a,entry(i))-shift);
        p32(base,entry(8),first-shift-24);
        System.arraycopy(a,last,base,first-shift,a.length-last);
        finish(base,BASE);NativeDial.validate(base,effective);
    }
}
