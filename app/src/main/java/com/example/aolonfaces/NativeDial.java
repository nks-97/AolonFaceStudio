package com.example.aolonfaces;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Standalone WF 0A04 writer for the verified GTR 3 digital schema.
 * All image and glyph resources are generated, never read from a vendor BIN.
 * The known slot ID and entry semantics are retained as protocol constants.
 */
final class NativeDial {
    static final int ID=22308001, SIDE=466, TABLE=76, ENTRY=20, LIMIT=1572864;
    static final int HOUR=0, MINUTE=1, DATE=2, STEPS=3, WEEK_EN=4, WEEK_ZH=5, MASKS=6;
    static final String[] NUMERIC={"-",".","/","0","1","2","3","4","5","6","7","8","9",":"};
    static final String[] EN={"SUN","MON","TUE","WED","THU","FRI","SAT"};
    static final String[] ZH={"周日","周一","周二","周三","周四","周五","周六"};
    private static final int[] GROUP={0,1,2,4,3,3};
    private static final int[] W={48,48,18,18,66,66}, H={72,72,26,26,26,26};
    private static final int[] COLORS={56197,7451,58820,54369,58820,58820};
    private static final int[] TYPES={0x1002,0x2502,0x2502,0x0504,0x4004,0x0604,0x0204,0x0304,0x1102};
    private static final int[] COUNTS={1,0x107,7,14,0x20e,14,14,14,1};
    private static final int[] RESOURCE={-1,WEEK_ZH,WEEK_EN,HOUR,STEPS,MINUTE,DATE,DATE,-1};
    static int previewClockColor(int i,ElementLayout.Element[] d){
        if(i!=HOUR&&i!=MINUTE)throw new IllegalArgumentException("Clock group required");
        int c=d[GROUP[i]].rgb<0?COLORS[i]:d[GROUP[i]].rgb;
        return 0xff000000|(((c>>>11)&31)*255/31<<16)|(((c>>>5)&63)*255/63<<8)|((c&31)*255/31);
    }
    static int group(int i){return GROUP[i];}
    static String[] frames(int i){return i==WEEK_EN?EN.clone():i==WEEK_ZH?ZH.clone():NUMERIC.clone();}
    static int width(int i,ElementLayout.Element[] d){return ElementLayout.scaled(W[i],d[GROUP[i]].scale);}
    static int height(int i,ElementLayout.Element[] d){return ElementLayout.scaled(H[i],d[GROUP[i]].scale);}
    private static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    private static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    private static void put16(byte[] a,int p,int v){a[p]=(byte)v;a[p+1]=(byte)(v>>>8);}
    private static void put32(byte[] a,int p,int v){put16(a,p,v);put16(a,p+2,v>>>16);}
    private static void require(boolean ok,String msg)throws IOException{if(!ok)throw new IOException(msg);}
    private static int entry(int i){return TABLE+ENTRY*i;}
    private static int offset(byte[] a,int i){return 24+i32(a,entry(i));}
    private static void designCheck(ElementLayout.Element[] d)throws IOException{
        require(d!=null&&d.length==ElementLayout.COUNT,"Invalid design");
        for(int i=0;i<d.length;i++)require(ElementLayout.fits(i,d[i]),ElementLayout.NAMES[i]+" outside canvas");
    }
    private static int x(int i,ElementLayout.Element[] d){
        if(RESOURCE[i]<0)return 233;
        ElementLayout.Element e=d[GROUP[RESOURCE[i]]];
        return e.x+(i==6?-ElementLayout.scaled(22,e.scale):i==7?ElementLayout.scaled(22,e.scale):0);
    }
    private static int y(int i,ElementLayout.Element[] d){return RESOURCE[i]<0?233:d[GROUP[RESOURCE[i]]].y;}
    static byte[] make(int[] pixels,ElementLayout.Element[] d,byte[][] masks)throws Exception{
        designCheck(d);
        require(masks!=null&&masks.length==MASKS,"Invalid glyph masks");
        byte[] bg=CustomDial.generateBackground(pixels);
        byte[][] strips=new byte[MASKS][];
        for(int i=0;i<MASKS;i++){
            ElementLayout.Element e=d[GROUP[i]];
            int color=e.rgb<0?COLORS[i]:e.rgb;
            strips[i]=encodeStrip(width(i,d),height(i,d),frames(i).length,masks[i],color,e.hidden);
        }
        byte[] header=new byte[TABLE+ENTRY*9];
        put32(header,0,ID);put16(header,12,SIDE);put16(header,14,SIDE);
        header[17]=1;header[18]=1;header[19]=1;
        header[24]=0x57;header[25]=0x46;header[26]=0x0a;header[27]=4;
        // BCD representation of the known dial slot ID (22308001).
        header[28]=1;header[29]=(byte)0x80;header[30]=0x30;header[31]=0x22;
        put16(header,66,SIDE);put16(header,68,SIDE);put16(header,70,9);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(header,0,header.length);
        int[] pointers=new int[9];
        for(int i=0;i<9;i++){
            if(i==7){pointers[i]=pointers[6];continue;}
            pointers[i]=out.size()-24;
            // Thumbnail uses a separately emitted standard PA background.
            // Firmware acceptance of this thumbnail variant is experimental.
            byte[] resource=RESOURCE[i]<0?bg:strips[RESOURCE[i]];
            out.write(resource,0,resource.length);
        }
        byte[] result=out.toByteArray();
        require(result.length<=LIMIT,"Dial exceeds device capacity");
        for(int i=0;i<9;i++){
            int p=entry(i);put32(result,p,pointers[i]);put16(result,p+4,TYPES[i]);
            put16(result,p+6,COUNTS[i]);put16(result,p+8,x(i,d));put16(result,p+10,y(i,d));
            if(TYPES[i]%256==4)put16(result,p+12,1);
        }
        put32(result,4,result.length-24);put32(result,72,result.length-24);
        CRC32 crc=new CRC32();crc.update(result,24,result.length-24);put32(result,8,(int)crc.getValue());
        validate(result,d);
        return result;
    }
    private static int alpha(byte[] mask,int p,boolean hidden){return hidden?0:((mask[p]&255)+8)/17*17;}
    private static byte[] encodeStrip(int w,int fh,int count,byte[] mask,int color,boolean hidden)throws IOException{
        int h=fh*count,header=16+2*(h+1);
        require(mask!=null&&mask.length==w*h,"Wrong glyph mask dimensions");
        if(!hidden)for(int k=0;k<count;k++){
            boolean ink=false;
            for(int i=k*w*fh;i<(k+1)*w*fh;i++)if((mask[i]&255)>127){ink=true;break;}
            require(ink,"Empty glyph frame "+k);
        }
        ByteArrayOutputStream rows=new ByteArrayOutputStream();
        int[] off=new int[h+1];
        for(int y=0;y<h;y++){
            off[y]=rows.size();
            for(int x=0;x<w;){
                int a=alpha(mask,y*w+x,hidden),n=1;
                while(n<63&&x+n<w&&alpha(mask,y*w+x+n,hidden)==a)n++;
                int c=a==0?0:color;
                rows.write(0x80|n);rows.write(a);rows.write(c&255);rows.write(c>>>8);x+=n;
            }
            require(rows.size()-off[y]<=244,"Glyph row exceeds tested limit");
        }
        off[h]=rows.size();
        byte[] result=new byte[header+rows.size()];
        result[0]=0x50;result[1]=0x41;result[3]=1;result[9]=2;
        put16(result,4,w);put16(result,6,h);
        int avg=rows.size()/h;put16(result,10,avg);
        for(int y=0;y<=h;y++){
            int correction=off[y]-y*avg;
            require(correction>=Short.MIN_VALUE&&correction<=Short.MAX_VALUE,"Glyph row offset overflow");
            put16(result,16+2*y,correction);
        }
        byte[] data=rows.toByteArray();System.arraycopy(data,0,result,header,data.length);
        return result;
    }
    static byte[] digest(byte[] a)throws Exception{return MessageDigest.getInstance("SHA-256").digest(a);}
    static void validateExact(byte[] a,ElementLayout.Element[] design,byte[] expected)throws Exception{
        validate(a,design);
        require(expected!=null&&MessageDigest.isEqual(digest(a),expected),"Generated file changed; regenerate");
    }
    static void validate(byte[] a,ElementLayout.Element[] d)throws IOException{
        designCheck(d);
        require(a!=null&&a.length>TABLE+ENTRY*9&&a.length<=LIMIT,"Invalid dial size");
        require(i32(a,0)==ID&&i32(a,4)==a.length-24&&i32(a,72)==a.length-24&&
            u16(a,12)==SIDE&&u16(a,14)==SIDE&&u16(a,66)==SIDE&&u16(a,68)==SIDE&&u16(a,70)==9&&
            a[24]==0x57&&a[25]==0x46&&a[26]==0x0a&&a[27]==4,"Invalid WF header");
        CRC32 crc=new CRC32();crc.update(a,24,a.length-24);
        require((int)crc.getValue()==i32(a,8),"CRC mismatch");
        require(offset(a,0)==TABLE+ENTRY*9&&offset(a,6)==offset(a,7),"Invalid initial/shared pointer");
        for(int i=0;i<9;i++){
            int at=entry(i);
            require(u16(a,at+4)==TYPES[i]&&u16(a,at+6)==COUNTS[i]&&u16(a,at+8)==x(i,d)&&u16(a,at+10)==y(i,d)&&
                u16(a,at+12)==(TYPES[i]%256==4?1:0),"Unexpected element metadata");
            if(i==7)continue;
            int from=offset(a,i),end=i==8?a.length:offset(a,i==6?8:i+1);
            require(from>=TABLE+ENTRY*9&&end>from&&end<=a.length,"Invalid resource range");
            int id=RESOURCE[i],w=id<0?SIDE:width(id,d),h=id<0?SIDE:height(id,d)*frames(id).length;
            int header=16+2*(h+1),data=from+header;
            require(data<end&&a[from]==0x50&&a[from+1]==0x41&&a[from+2]==0&&a[from+3]==1&&
                u16(a,from+4)==w&&u16(a,from+6)==h&&a[from+8]==0&&a[from+9]==2,"Invalid PA header");
            int avg=u16(a,from+10),p=data;
            require(avg==(end-data)/h,"Invalid average row length");
            for(int row=0;row<h;row++){
                require(p==data+row*avg+(short)u16(a,from+16+2*row),"Invalid PA row offset");
                int rowStart=p;
                for(int col=0;col<w;){
                    require(p+4<=end,"Truncated PA token");
                    int op=a[p++]&255,n=op&63,alpha=a[p++]&255,c=u16(a,p);p+=2;
                    require(op>=128&&op<192&&n>0&&col+n<=w,"Invalid PA run");
                    require(alpha!=0||c==0,"Invalid transparent color");
                    if(id<0){
                        for(int k=0;k<n;k++){
                            int dx=2*(col+k)+1-SIDE,dy=2*row+1-SIDE;
                            require(alpha==(dx*dx+dy*dy<=SIDE*SIDE?255:0),"Invalid circle alpha");
                        }
                    }else {
                        ElementLayout.Element e=d[GROUP[id]];
                        require(alpha%17==0&&(!e.hidden||alpha==0),"Invalid glyph alpha");
                        require(alpha==0||c==(e.rgb<0?COLORS[id]:e.rgb),"Invalid glyph color");
                    }
                    col+=n;
                }
                require(p-rowStart<=244,"PA row exceeds limit");
            }
            require(p==end&&p==data+h*avg+(short)u16(a,from+16+2*h),"Invalid PA resource end");
        }
    }
}
