package com.example.aolonfaces;
import java.util.Arrays;
import java.io.IOException;

public final class ExtraDialSelfTest {
    static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    static int u16(byte[] a,int p){return NativeDialSelfTest.u16(a,p);}
    static int at(byte[] a,int i){return NativeDialSelfTest.at(a,i);}
    static byte[][] masks(ExtraData.Item[] d){
        byte[][] result=new byte[d.length][];
        for(int id:ExtraData.selected(d)){
            int w=ExtraData.width(d[id]),h=ExtraData.height(d[id]);byte[] a=new byte[w*h*14];
            for(int f=0;f<14;f++)for(int y=1;y<h-1;y++)a[(f*h+y)*w+1+f%(w-2)]=(byte)255;
            result[id]=a;
        }
        return result;
    }
    public static void main(String[] args)throws Exception{
        int[] bg=new int[466*466];Arrays.fill(bg,0xff172831);
        int cases=0;
        for(int mode=0;mode<3;mode++)for(int mask=0;mask<16;mask++){
            AnalogDesign analog=AnalogDesign.defaults().mode(mode);
            ElementLayout.Element[] effective=AnalogDial.layout(ElementLayout.defaults(),analog);
            byte[][] core=NativeDialSelfTest.masks(effective);
            ExtraData.Item[] d=ExtraData.defaults();
            for(int i=0;i<d.length;i++)d[i]=ExtraData.clamp(i,d[i].show((mask&(1<<i))!=0).size(75+25*((i+mask)%3)));
            byte[] a=ExtraDial.make(bg,effective,core,analog,d,masks(d));
            ExtraDial.validateExact(a,effective,analog,d,NativeDial.digest(a));
            check(u16(a,70)==9+AnalogDial.count(analog)+Integer.bitCount(mask),"entry count");
            check(u16(a,76+20*4+4)==0x4104,"corrected steps descriptor");
            check(at(a,6)==at(a,7),"shared date");
            if(mask==0)check(Arrays.equals(a,AnalogDial.make(bg,effective,core,analog)),"no optional resources");
            int n=8;
            for(int id:ExtraData.selected(d)){
                int e=76+20*n;check(u16(a,e+4)==ExtraData.TYPES[id]&&u16(a,e+6)==ExtraData.COUNTS[id],"type and flags");
                check(u16(a,e+8)==d[id].x&&u16(a,e+10)==d[id].y,"position");
                check(Arrays.equals(Arrays.copyOfRange(a,at(a,n),at(a,n+1)),NativeDial.encodeStrip(ExtraData.width(d[id]),ExtraData.height(d[id]),14,masks(d)[id],d[id].rgb,false)),"resource pixels");
                n++;
            }
            if(mask!=0){
                byte[] bad=a.clone();bad[76+8*20+4]^=1;NativeDialSelfTest.recalc(bad);
                try{ExtraDial.validate(bad,effective,analog,d);throw new AssertionError("invalid type accepted");}catch(IOException expected){}
                bad=a.clone();bad[at(a,8)+16]^=1;NativeDialSelfTest.recalc(bad);
                try{ExtraDial.validate(bad,effective,analog,d);throw new AssertionError("invalid PA accepted");}catch(IOException expected){}
            }
            if(mask==15&&mode==2)new DialTransferSelfTest.Mock(a,false,false,false).run();
            cases++;
        }
        // The color picker updates just the chosen field, including custom HEX
        // converted to RGB565. Check independent strips after recoloring.
        AnalogDesign analog=AnalogDesign.defaults().mode(AnalogDesign.HYBRID);
        ElementLayout.Element[] effective=AnalogDial.layout(ElementLayout.defaults(),analog);
        byte[][] core=NativeDialSelfTest.masks(effective);
        ExtraData.Item[] base=ExtraData.defaults();
        for(int i=0;i<base.length;i++)base[i]=base[i].show(true);
        byte[][] glyphs=masks(base);
        byte[] original=ExtraDial.make(bg,effective,core,analog,base,glyphs);
        int recolors=0;
        for(int id=0;id<base.length;id++)for(int argb:new int[]{0xffffffff,0xff1234ab,0xff000000}){
            ExtraData.Item[] d=base.clone();
            d[id]=d[id].color(ElementLayout.rgb565(argb));
            byte[] changed=ExtraDial.make(bg,effective,core,analog,d,glyphs);
            ExtraDial.validateExact(changed,effective,analog,d,NativeDial.digest(changed));
            for(int i=0;i<d.length;i++){
                int n=8+i;
                byte[] actual=Arrays.copyOfRange(changed,at(changed,n),at(changed,n+1));
                byte[] expected=i==id?NativeDial.encodeStrip(ExtraData.width(d[i]),ExtraData.height(d[i]),14,glyphs[i],d[i].rgb,false):
                    Arrays.copyOfRange(original,at(original,n),at(original,n+1));
                check(Arrays.equals(actual,expected),"independent recolor");
            }
            recolors++;
        }
        System.out.println("PASS "+recolors+" independent RGB565 recolors, including black and custom HEX");
        System.out.println("PASS "+cases+" mode/visibility combinations; positions, glyphs, pointers, CRC, malformed metadata/PA rejection, corrected steps, simulated upload");
    }
}
