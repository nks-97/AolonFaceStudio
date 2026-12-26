package com.example.aolonfaces;

/** Height-only resize geometry for the existing bottom-sheet grip. */
final class ToolGripResize {
    private ToolGripResize(){}
    static boolean hits(float x,float y,float cx,float cy,int halfWidth,int halfHeight){
        return Math.abs(x-cx)<=halfWidth&&Math.abs(y-cy)<=halfHeight;
    }
    static int maximum(int initial,int available){
        return Math.max(initial,(int)((long)Math.max(1,available)*95/100));
    }
    static int height(int initial,int maximum,int start,int delta){
        return (int)Math.max(initial,Math.min((long)maximum,(long)start+delta));
    }
}
