package com.example.aolonfaces;

public final class ToolGripResizeSelfTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        int cases=0;
        for(int screen:new int[]{1,240,480,800,1080,1920,2560})
            for(int minimum:new int[]{120,240,480,720})
                for(int below:new int[]{-100,0,100,300,1000,3000}){
                    int initial=Math.max(1,Math.min(screen*55/100,Math.max(minimum,below)));
                    int max=ToolGripResize.maximum(initial,screen);
                    for(int start:new int[]{initial,(initial+max)/2,max})
                        for(int delta:new int[]{Integer.MIN_VALUE,-500,-20,0,20,500,Integer.MAX_VALUE}){
                            int actual=ToolGripResize.height(initial,max,start,delta);
                            check(actual>=initial&&actual<=max,"bounds");
                            check(actual==Math.max(initial,Math.min((long)max,(long)start+delta)),"delta");
                            if(delta==0)check(actual==start,"no movement");
                            cases++;
                        }
                }
        for(int density:new int[]{1,2,3,4}){
            int hw=32*density,hh=14*density;
            float cx=380,cy=1000;
            check(ToolGripResize.hits(cx,cy,cx,cy,hw,hh),"center");
            check(ToolGripResize.hits(cx+hw,cy+hh,cx,cy,hw,hh),"edge");
            check(!ToolGripResize.hits(cx+hw+1,cy,cx,cy,hw,hh),"outside horizontally");
            check(!ToolGripResize.hits(cx,cy+hh+1,cx,cy,hw,hh),"outside vertically");
            // Moving the window must not change the screen-coordinate delta.
            check(ToolGripResize.height(300,900,300,Math.round(cy-(cy-180)))==480,"up");
            check(ToolGripResize.height(300,900,480,Math.round(cy-(cy+180)))==300,"down");
            cases+=6;
        }
        System.out.println("PASS: "+cases+" grip geometry cases");
    }
}
