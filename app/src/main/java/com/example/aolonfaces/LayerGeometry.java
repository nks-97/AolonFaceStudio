package com.example.aolonfaces;

import java.util.Collections;
import java.util.List;

/** Device-independent 466px canvas geometry for static composition. */
final class LayerGeometry {
    static final int SIDE=466;
    static int clamp(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}
    static int color(String value){
        String s=value.trim();
        if(s.startsWith("#"))s=s.substring(1);
        if(!s.matches("[0-9a-fA-F]{6}"))throw new IllegalArgumentException("Use six HEX digits, e.g. #FFFFFF");
        return 0xff000000|Integer.parseInt(s,16);
    }
    // Pan is a percentage of the available crop, never exposes an empty edge.
    static float[] photo(int w,int h,int zoom,int panX,int panY){
        if(w<=0||h<=0)throw new IllegalArgumentException("Invalid photo");
        double scale=Math.max(SIDE/(double)w,SIDE/(double)h)*clamp(zoom,100,300)/100.0;
        double width=Math.max(SIDE,w*scale),height=Math.max(SIDE,h*scale);
        double left=(SIDE-width)/2+(width-SIDE)/2*clamp(panX,-100,100)/100.0;
        double top=(SIDE-height)/2+(height-SIDE)/2*clamp(panY,-100,100)/100.0;
        return new float[]{(float)left,(float)top,(float)(left+width),(float)(top+height)};
    }
    static <T> boolean move(List<T> list,int index,int delta){
        int to=index+delta;
        if(index<0||index>=list.size()||to<0||to>=list.size()||Math.abs(delta)!=1)return false;
        Collections.swap(list,index,to);return true;
    }
}
