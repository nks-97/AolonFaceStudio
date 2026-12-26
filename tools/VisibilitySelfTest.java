package com.example.aolonfaces;
import java.util.*;

public final class VisibilitySelfTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args)throws Exception{
        int[] pixels=new int[466*466];Arrays.fill(pixels,0xff182020);
        AnalogDesign defaults=AnalogDesign.defaults();
        int cases=0;
        for(int mode=0;mode<3;mode++)for(int bits=0;bits<8;bits++){
            AnalogDesign d=defaults.mode(mode);
            for(int i=0;i<3;i++)d=d.handVisible(i,(bits&(1<<i))!=0);
            check(defaults.handMask==7&&d.handMask==bits,"immutable hand mask");
            check(d.mode(AnalogDesign.DIGITAL).mode(mode).handMask==bits,"mode preserves choices");
            // Exercise all 32 digit selections in hybrid; representative selections in other modes.
            for(int digits=0;digits<32;digits+=(mode==2?1:31)){
                ElementLayout.Element[] input=ElementLayout.defaults();
                for(int i=0;i<input.length;i++)input[i]=input[i].visibility((digits&(1<<i))==0);
                ElementLayout.Element[] effective=AnalogDial.layout(input,d);
                byte[][] masks=NativeDialSelfTest.masks(effective);
                byte[] a=AnalogDial.make(pixels,effective,masks,d);
                AnalogDial.validateExact(a,effective,d,NativeDial.digest(a));
                int n=mode==0?0:Integer.bitCount(bits);
                check(AnalogDialSelfTest.u16(a,70)==9+n,"entry count");
                int pos=8;
                for(int i=0;i<3;i++)if(mode!=0&&(bits&(1<<i))!=0){
                    check(AnalogDialSelfTest.u16(a,76+20*pos+4)==0x0501+256*i,"actual hand identity");
                    AnalogDialSelfTest.verifySprite(AnalogDial.right(d.hand(i)),Arrays.copyOfRange(a,AnalogDialSelfTest.at(a,pos),AnalogDialSelfTest.at(a,pos+1)));
                    pos++;
                }
                int[][] mapping={{1,5},{2,4},{3,0},{4,3},{5,1},{6,2}};
                for(int[] m:mapping){
                    int group=NativeDial.group(m[1]);
                    check(effective[group].hidden==((mode==1&&group<2)||(digits&(1<<group))==0),"effective visibility");
                    NativeDialSelfTest.verifyStrip(a,m[0],m[1],effective,masks[m[1]]);
                }
                cases++;
            }
        }
        System.out.println("PASS: "+cases+" compiled visibility combinations, every hand subset, every digital subset in Hybrid, actual descriptor identities and decoded glyph alpha");
        Set<String> signatures=new HashSet<>();
        for(int style=0;style<AnalogDesign.MARKERS.length;style++){
            Counter sink=new Counter();
            AnalogDesign d=defaults.markers(style);
            DialMarks.draw(d,sink);
            check((style==0)==(sink.operations==0),"none style");
            check(signatures.add(sink.signature.toString()),"distinct styles");
            Counter hidden=new Counter();DialMarks.draw(d.showMarkers(false),hidden);
            check(hidden.operations==0,"hidden marks");
            check(d.showMarkers(false).showMarkers(true).markers==style,"remembered mark style");
            for(int radius:new int[]{175,221})for(int size:new int[]{60,140}){
                Counter varied=new Counter();DialMarks.draw(d.markerRadius(radius).markerSize(size),varied);
                check(varied.operations==sink.operations,"marker count stable");
            }
        }
        System.out.println("PASS: "+AnalogDesign.MARKERS.length+" distinct marker choices, visibility and geometry bounds");
    }
    static final class Counter implements DialMarks.Sink {
        int operations;StringBuilder signature=new StringBuilder();
        void point(float x,float y){check(Float.isFinite(x)&&Float.isFinite(y)&&Math.hypot(x-233,y-233)<=226,"mark within dial");}
        void op(String s){operations++;signature.append(s).append(';');}
        public void line(float x,float y,float x2,float y2,float w){point(x,y);point(x2,y2);check(w>0&&Math.hypot(x2-233,y2-233)+w/2<=232,"line width");op("l"+x+","+y+","+x2+","+y2+","+w);}
        public void dot(float x,float y,float r){point(x,y);check(r>0&&Math.hypot(x-233,y-233)+r<=232,"dot radius");op("d"+x+","+y+","+r);}
        public void polygon(float[] xy){for(int i=0;i<xy.length;i+=2)point(xy[i],xy[i+1]);op("p"+Arrays.toString(xy));}
        public void ring(float r,float w){check(r>0&&r+w/2<=232,"ring");op("r"+r+","+w);}
        public void label(String t,float x,float y,float size,boolean serif){point(x,y);check(size>0,"text");op("t"+t+","+x+","+y+","+size+","+serif);}
    }
}
