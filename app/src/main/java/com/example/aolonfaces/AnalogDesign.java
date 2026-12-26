package com.example.aolonfaces;

/** Standalone analog design and transparent hand rasterizer.
 * No wire-format assumptions or vendor assets. Screen coordinates are 466x466.
 * Each sprite points up at 12 o'clock, with a known local rotation pivot.
 */
final class AnalogDesign {
    static final int DIGITAL=0, ANALOG=1, HYBRID=2;
    static final String[] MODES={"Digital","Analog","Hybrid"};
    static final String[] HANDS={"Hour","Minute","Second"};
    static final String[] SHAPES={"Classic","Slim","Bold"};
    static final String[] MARKERS={"None","Classic ticks","Arabic + ticks","Roman + ticks","Hour batons","Hour dots","12 / 3 / 6 / 9","Arabic only","Roman only","Diamond indices","Railway track","Minute dots","Triangle indices","Minimal quarters","Double ring"};
    static final int MARKER_MIN_RADIUS=175, MARKER_MAX_RADIUS=221;
    static final int MARKER_MIN_SIZE=60, MARKER_MAX_SIZE=140;
    static final int[] LENGTH_MIN={45,65,80}, LENGTH_MAX={145,175,180};
    static final int[] WIDTH_MAX={30,24,12};
    static final int[] COLORS={0xffffffff,0xffe6d7b5,0xff79e2ca,0xffef8759,0xff76bfff,0xff191919,0xffe0e0e0,0xffff4444,0xffffbf00,0xffb58aff,0xff00d6cf,0xff90c95a};

    final int mode,cx,cy,markers,markerColor;
    final boolean showSeconds,showMarkers;
    final int handMask,markerRadius,markerSize;
    private final Hand[] hands;
    static final class Hand {
        final int length,width,color,shape,tail;
        Hand(int length,int width,int color,int shape,int tail){
            this.length=length;this.width=width;this.color=0xff000000|(color&0xffffff);
            this.shape=shape;this.tail=tail;
        }
        Hand length(int n){return new Hand(n,width,color,shape,tail);}
        Hand width(int n){return new Hand(length,n,color,shape,tail);}
        Hand color(int n){return new Hand(length,width,n,shape,tail);}
        Hand shape(int n){return new Hand(length,width,color,n,tail);}
    }
    static AnalogDesign defaults(){
        return new AnalogDesign(DIGITAL,233,233,1,0xffe6d7b5,7,true,221,100,
            new Hand[]{new Hand(100,14,0xffe6d7b5,0,17),
                       new Hand(150,10,0xffe6d7b5,0,20),
                       new Hand(172,3,0xffef8759,1,24)});
    }
    private AnalogDesign(int mode,int cx,int cy,int markers,int markerColor,int handMask,
                         boolean showMarkers,int markerRadius,int markerSize,Hand[] hands){
        if(mode<0||mode>2||cx<193||cx>273||cy<193||cy>273||
           Math.hypot(cx-233,cy-233)>40.01||markers<0||markers>=MARKERS.length||
           handMask<0||handMask>7||markerRadius<MARKER_MIN_RADIUS||markerRadius>MARKER_MAX_RADIUS||
           markerSize<MARKER_MIN_SIZE||markerSize>MARKER_MAX_SIZE||hands==null||hands.length!=3)throw new IllegalArgumentException("Invalid analog layout");
        for(int i=0;i<3;i++){
            Hand h=hands[i];
            if(h==null||h.length<LENGTH_MIN[i]||h.length>LENGTH_MAX[i]||
               h.width<2||h.width>WIDTH_MAX[i]||h.shape<0||h.shape>=SHAPES.length||
               h.tail<0||h.tail>30)throw new IllegalArgumentException("Invalid hand "+i);
        }
        this.mode=mode;this.cx=cx;this.cy=cy;this.markers=markers;
        this.markerColor=0xff000000|(markerColor&0xffffff);
        this.handMask=handMask;this.showSeconds=(handMask&4)!=0;this.showMarkers=showMarkers;
        this.markerRadius=markerRadius;this.markerSize=markerSize;this.hands=hands.clone();
    }
    Hand hand(int i){return hands[i];}
    AnalogDesign mode(int n){return new AnalogDesign(n,cx,cy,markers,markerColor,handMask,showMarkers,markerRadius,markerSize,hands);}
    AnalogDesign center(int x,int y){
        double dx=x-233,dy=y-233,d=Math.hypot(dx,dy);
        if(d>40){dx*=39/d;dy*=39/d;}
        return new AnalogDesign(mode,233+(int)Math.round(dx),233+(int)Math.round(dy),markers,markerColor,handMask,showMarkers,markerRadius,markerSize,hands);
    }
    AnalogDesign markers(int n){return new AnalogDesign(mode,cx,cy,n,markerColor,handMask,showMarkers,markerRadius,markerSize,hands);}
    AnalogDesign markerColor(int n){return new AnalogDesign(mode,cx,cy,markers,n,handMask,showMarkers,markerRadius,markerSize,hands);}
    boolean handSelected(int i){return (handMask&(1<<i))!=0;}
    boolean handVisible(int i){return mode!=DIGITAL&&handSelected(i);}
    boolean markersVisible(){return showMarkers&&markers!=0;}
    AnalogDesign handVisible(int i,boolean n){
        if(i<0||i>=3)throw new IllegalArgumentException("Unknown hand");
        return new AnalogDesign(mode,cx,cy,markers,markerColor,n?handMask|(1<<i):handMask&~(1<<i),showMarkers,markerRadius,markerSize,hands);
    }
    AnalogDesign seconds(boolean n){return handVisible(2,n);}
    AnalogDesign showMarkers(boolean n){return new AnalogDesign(mode,cx,cy,markers,markerColor,handMask,n,markerRadius,markerSize,hands);}
    AnalogDesign markerRadius(int n){return new AnalogDesign(mode,cx,cy,markers,markerColor,handMask,showMarkers,n,markerSize,hands);}
    AnalogDesign markerSize(int n){return new AnalogDesign(mode,cx,cy,markers,markerColor,handMask,showMarkers,markerRadius,n,hands);}
    AnalogDesign hand(int i,Hand h){Hand[] copy=hands.clone();copy[i]=h;return new AnalogDesign(mode,cx,cy,markers,markerColor,handMask,showMarkers,markerRadius,markerSize,copy);}

    // Sprite pixel centers are sampled on a 4x4 grid; color is straight ARGB.
    // Padding keeps all edges transparent and retains the tail below the pivot.
    static final class Sprite {
        final int width,height,pivotX,pivotY;
        final int[] pixels;
        Sprite(int w,int h,int px,int py,int[] pixels){
            width=w;height=h;pivotX=px;pivotY=py;this.pixels=pixels;
        }
    }
    static Sprite rasterize(Hand h){
        int w=h.width+8;if((w&1)!=0)w++;
        int height=h.length+h.tail+8,px=w/2,py=h.length+4;
        int[] pixels=new int[w*height];
        for(int y=0;y<height;y++)for(int x=0;x<w;x++){
            int hits=0;
            for(int sy=0;sy<4;sy++)for(int sx=0;sx<4;sx++){
                double xx=x+(sx+.5)/4-px,yy=y+(sy+.5)/4-py;
                if(inside(h,xx,yy))hits++;
            }
            if(hits!=0)pixels[y*w+x]=((hits*255+8)/16<<24)|(h.color&0xffffff);
        }
        return new Sprite(w,height,px,py,pixels);
    }
    private static boolean inside(Hand h,double x,double y){
        if(y< -h.length||y>h.tail)return false;
        double half=h.width/2.0;
        if(h.shape==1){
            // Slim baton, with round endcaps.
            double rad=half*.65;
            double cy=Math.max(-h.length+rad,Math.min(h.tail-rad,y));
            return x*x+(y-cy)*(y-cy)<=rad*rad;
        }
        if(h.shape==2){
            double width=y< -h.length+10?half*(y+h.length)/10:half;
            return Math.abs(x)<=width;
        }
        // Classic tapered arrow, with a narrower tail.
        double width=y< -h.length*.25?half*(y+h.length)/(h.length*.75):
            y<0?half*(1+y*.15/h.length):half*.65;
        return Math.abs(x)<=width;
    }
    static float angle(int hand,int hour,int minute,int second){
        if(hand==0)return (hour%12)*30f+minute*.5f+second/120f;
        if(hand==1)return minute*6f+second*.1f;
        if(hand==2)return second*6f;
        throw new IllegalArgumentException("Unknown hand");
    }
}
