package com.example.aolonfaces;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Insert optional numeric descriptors before the native analog hands/thumbnail.
 * No template or sample resource is copied. AnalogDial validates the preserved core.
 */
final class ExtraDial {
    static final int INSERT=8, TABLE=76, ENTRY=20;
    private static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    private static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    private static void p16(byte[] a,int p,int v){a[p]=(byte)v;a[p+1]=(byte)(v>>>8);}
    private static void p32(byte[] a,int p,int v){p16(a,p,v);p16(a,p+2,v>>>16);}
    private static int entry(int i){return TABLE+ENTRY*i;}
    private static int at(byte[] a,int i){return 24+i32(a,entry(i));}
    private static void require(boolean b,String m)throws IOException{if(!b)throw new IOException(m);}
    private static void finish(byte[] a,int n){
        p16(a,70,n);p32(a,4,a.length-24);p32(a,72,a.length-24);
        CRC32 c=new CRC32();c.update(a,24,a.length-24);p32(a,8,(int)c.getValue());
    }
    static byte[] make(int[] pixels,ElementLayout.Element[] effective,byte[][] masks,
                       AnalogDesign analog,ExtraData.Item[] extras,byte[][] extraMasks)throws Exception{
        byte[] base=AnalogDial.make(pixels,effective,masks,analog);
        int[] ids=ExtraData.selected(extras);int n=ids.length;
        if(n==0)return base;
        require(extraMasks!=null&&extraMasks.length==ExtraData.COUNT,"Invalid extra glyph masks");
        byte[][] resources=new byte[n][];int total=0;
        for(int i=0;i<n;i++){
            ExtraData.Item e=extras[ids[i]];
            resources[i]=NativeDial.encodeStrip(ExtraData.width(e),ExtraData.height(e),14,extraMasks[ids[i]],e.rgb,false);
            total+=resources[i].length;
        }
        int oldCount=u16(base,70),shift=ENTRY*n,oldData=entry(oldCount),pivot=at(base,INSERT);
        require(base.length+shift+total<=NativeDial.LIMIT,"Live elements exceed capacity");
        byte[] a=new byte[base.length+shift+total];
        System.arraycopy(base,0,a,0,entry(INSERT));
        System.arraycopy(base,entry(INSERT),a,entry(INSERT+n),(oldCount-INSERT)*ENTRY);
        System.arraycopy(base,oldData,a,oldData+shift,pivot-oldData);
        for(int i=0;i<INSERT;i++)p32(a,entry(i),i32(base,entry(i))+shift);
        int p=pivot+shift;
        for(int i=0;i<n;i++){
            int id=ids[i],e=entry(INSERT+i);ExtraData.Item d=extras[id];
            p32(a,e,p-24);p16(a,e+4,ExtraData.TYPES[id]);p16(a,e+6,ExtraData.COUNTS[id]);
            p16(a,e+8,d.x);p16(a,e+10,d.y);p16(a,e+12,1);
            System.arraycopy(resources[i],0,a,p,resources[i].length);p+=resources[i].length;
        }
        for(int i=INSERT;i<oldCount;i++)p32(a,entry(i+n),i32(base,entry(i))+shift+total);
        System.arraycopy(base,pivot,a,p,base.length-pivot);
        finish(a,oldCount+n);validate(a,effective,analog,extras);return a;
    }
    static void validateExact(byte[] a,ElementLayout.Element[] effective,AnalogDesign analog,
                              ExtraData.Item[] extras,byte[] digest)throws Exception{
        validate(a,effective,analog,extras);
        require(digest!=null&&MessageDigest.isEqual(NativeDial.digest(a),digest),"Generated file changed; regenerate");
    }
    static void validate(byte[] a,ElementLayout.Element[] effective,AnalogDesign analog,ExtraData.Item[] extras)throws Exception{
        int[] ids=ExtraData.selected(extras);int n=ids.length;
        if(n==0){AnalogDial.validate(a,effective,analog);return;}
        int oldCount=9+AnalogDial.count(analog),count=oldCount+n,shift=n*ENTRY;
        require(a!=null&&a.length>entry(count)&&a.length<=NativeDial.LIMIT,"Invalid live dial size");
        require(u16(a,70)==count&&i32(a,4)==a.length-24&&i32(a,72)==a.length-24,"Invalid live dial header");
        CRC32 crc=new CRC32();crc.update(a,24,a.length-24);require((int)crc.getValue()==i32(a,8),"Live dial CRC mismatch");
        int first=at(a,INSERT),last=at(a,INSERT+n);
        require(first>entry(count)&&last>first&&last<a.length,"Invalid live resource range");
        for(int i=0;i<n;i++){
            int id=ids[i],e=entry(INSERT+i),from=at(a,INSERT+i),end=at(a,INSERT+i+1);ExtraData.Item d=extras[id];
            require(u16(a,e+4)==ExtraData.TYPES[id]&&u16(a,e+6)==ExtraData.COUNTS[id]&&u16(a,e+8)==d.x&&u16(a,e+10)==d.y&&
                u16(a,e+12)==1&&u16(a,e+14)==0&&u16(a,e+16)==0&&u16(a,e+18)==0,"Invalid live metadata");
            require(from>=first&&end>from&&end<=last,"Invalid live resource pointer");
            verifyStrip(a,from,end,d);
        }
        int removed=last-first;
        byte[] base=new byte[a.length-shift-removed];
        System.arraycopy(a,0,base,0,entry(INSERT));
        System.arraycopy(a,entry(INSERT+n),base,entry(INSERT),(oldCount-INSERT)*ENTRY);
        System.arraycopy(a,entry(count),base,entry(oldCount),first-entry(count));
        for(int i=0;i<oldCount;i++)p32(base,entry(i),i32(a,entry(i<INSERT?i:i+n))-shift-(i<INSERT?0:removed));
        System.arraycopy(a,last,base,first-shift,a.length-last);
        finish(base,oldCount);AnalogDial.validate(base,effective,analog);
    }
    private static void verifyStrip(byte[] a,int from,int end,ExtraData.Item d)throws IOException{
        int w=ExtraData.width(d),fh=ExtraData.height(d),h=14*fh,data=from+16+2*(h+1);
        require(data<end&&a[from]==0x50&&a[from+1]==0x41&&a[from+2]==0&&a[from+3]==1&&
            u16(a,from+4)==w&&u16(a,from+6)==h&&a[from+8]==0&&a[from+9]==2,"Invalid live PA header");
        int avg=u16(a,from+10),p=data;require(avg==(end-data)/h,"Invalid live PA average");
        boolean ink=false;
        for(int y=0;y<h;y++){
            require(p==data+y*avg+(short)u16(a,from+16+2*y),"Invalid live PA row offset");
            int start=p;
            for(int x=0;x<w;){
                require(p+4<=end,"Truncated live PA");
                int op=a[p++]&255,n=op&63,alpha=a[p++]&255,color=u16(a,p);p+=2;
                require(op>=128&&op<192&&n>0&&x+n<=w&&alpha%17==0&&color==(alpha==0?0:d.rgb),"Invalid live PA token");
                ink|=alpha>127;x+=n;
            }
            require(p-start<=244,"Live PA row too wide");
            if(y%fh==fh-1){require(ink,"Empty live frame");ink=false;}
        }
        require(p==end&&p==data+h*avg+(short)u16(a,from+16+2*h),"Invalid live PA end");
    }
}
