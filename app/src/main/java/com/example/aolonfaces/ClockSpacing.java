package com.example.aolonfaces;

/** Digital groups use two equal-width cells centred on their stored X/Y.
 * This editor helper does not modify the wire format or silently move layers.
 */
final class ClockSpacing {
    static final int GAP=8;
    private ClockSpacing(){}
    static boolean needsSpace(ElementLayout.Element a,ElementLayout.Element b){
        if(a.hidden||b.hidden)return false;
        int aw=ElementLayout.halfWidth(0,a),bw=ElementLayout.halfWidth(1,b);
        int ah=ElementLayout.halfHeight(0,a),bh=ElementLayout.halfHeight(1,b);
        return Math.abs(a.y-b.y)<ah+bh && Math.abs(a.x-b.x)<aw+bw+GAP;
    }
    private static int span(int i,ElementLayout.Element e){
        int dy=Math.abs(e.y-233)+ElementLayout.halfHeight(i,e);
        if(dy>231)return -1;
        return (int)Math.floor(Math.sqrt(231L*231-dy*dy))-ElementLayout.halfWidth(i,e);
    }
    /** Preserve Y, scale, color, visibility and the left/right order.
     * Returns null if both full digit rectangles cannot fit the circular canvas.
     */
    static ElementLayout.Element[] separate(ElementLayout.Element a,ElementLayout.Element b){
        if(!needsSpace(a,b))return new ElementLayout.Element[]{a,b};
        boolean aLeft=a.x<=b.x;
        ElementLayout.Element left=aLeft?a:b,right=aLeft?b:a;
        int li=aLeft?0:1,ri=aLeft?1:0;
        int d=ElementLayout.halfWidth(li,left)+ElementLayout.halfWidth(ri,right)+GAP;
        int lspan=span(li,left),rspan=span(ri,right);
        if(lspan<0||rspan<0)return null;
        int lo=Math.max(233-lspan,233-rspan-d);
        int hi=Math.min(233+lspan,233+rspan-d);
        if(lo>hi)return null;
        int x=Math.max(lo,Math.min(hi,Math.round((left.x+right.x-d)/2f)));
        ElementLayout.Element l=left.position(x,left.y),r=right.position(x+d,right.y);
        return aLeft?new ElementLayout.Element[]{l,r}:new ElementLayout.Element[]{r,l};
    }
}
