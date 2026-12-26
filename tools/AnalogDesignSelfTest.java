package com.example.aolonfaces;

import java.util.Arrays;

public final class AnalogDesignSelfTest {
    private static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        AnalogDesign defaults=AnalogDesign.defaults();
        check(defaults.mode==AnalogDesign.DIGITAL&&!defaults.digitalMarkers,"Digital remains default");
        check(defaults.cx==233&&defaults.cy==233,"Default pivot");
        AnalogDesign edited=defaults.mode(AnalogDesign.ANALOG).center(273,273).markers(3).seconds(false);
        check(Math.hypot(edited.cx-233,edited.cy-233)<=40.01,"Pivot radial bound");
        check(defaults.mode==AnalogDesign.DIGITAL&&defaults.showSeconds,"Immutable snapshot");
        for(int hand=0;hand<3;hand++){
            for(int shape=0;shape<3;shape++){
                for(int length:new int[]{AnalogDesign.LENGTH_MIN[hand],AnalogDesign.LENGTH_MAX[hand]}){
                    for(int width:new int[]{2,AnalogDesign.WIDTH_MAX[hand]}){
                        AnalogDesign.Hand h=defaults.hand(hand).length(length).width(width).shape(shape).color(0xff76bfff);
                        AnalogDesign.Sprite p=AnalogDesign.rasterize(h);
                        check(p.width%2==0&&p.pivotX==p.width/2&&p.pivotY==length+4,"Local pivot");
                        check(p.height==length+h.tail+8&&p.pixels.length==p.width*p.height,"Dimensions");
                        int ink=0,antialias=0;
                        for(int y=0;y<p.height;y++)for(int x=0;x<p.width;x++){
                            int v=p.pixels[y*p.width+x],a=v>>>24;
                            if(a>0){
                                ink++;if(a<255)antialias++;
                                check((v&0xffffff)==0x76bfff,"Straight RGB");
                            }
                            if(x==0||y==0||x==p.width-1||y==p.height-1)check(a==0,"Transparent padding");
                        }
                        check(ink>0&&antialias>0,"Visible antialiased hand");
                        check((p.pixels[p.pivotY*p.width+p.pivotX]>>>24)>0,"Ink at pivot");
                        check(Arrays.equals(p.pixels,AnalogDesign.rasterize(h).pixels),"Deterministic sprite");
                        AnalogDesign copy=edited.hand(hand,h);
                        check(copy.hand(hand)==h&&edited.hand(hand)!=h,"Independent immutable edit");
                        for(int i=0;i<3;i++)if(i!=hand)check(copy.hand(i)==edited.hand(i),"Other hands retained");
                    }
                }
            }
        }
        check(AnalogDesign.angle(0,3,30,0)==105f,"Hour interpolation");
        check(AnalogDesign.angle(1,3,30,30)==183f,"Minute interpolation");
        check(AnalogDesign.angle(2,3,30,30)==180f,"Seconds");
        check(AnalogDesign.angle(0,12,0,0)==0f,"Noon");
        System.out.println("PASS: 36 hand variants, transparent padding, color, pivots, deterministic generation, immutable edits, angles");
    }
}
