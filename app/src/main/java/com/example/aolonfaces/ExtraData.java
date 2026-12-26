package com.example.aolonfaces;

/** Optional live numeric fields. Type/flag pairs are from reference descriptors. */
final class ExtraData {
    static final int CALORIES=0, HEART=1, BATTERY=2, SECONDS=3, COUNT=4, TARGET=100;
    static final String[] NAMES={"Calories","Heart rate","Battery","Digital seconds"};
    static final String[] EXAMPLES={"324","78","85","42"};
    static final int[] TYPES={0x4004,0x4204,0x4b04,0x0704};
    static final int[] COUNTS={0x30e,0x10e,0x00e,0x10e};
    // Conservative box reserves six glyphs for calories, three for heart/battery,
    // and two for seconds. Actual digit count is selected by firmware.
    static final int[] DIGITS={6,3,3,2};
    static final class Item {
        final int x,y,scale,rgb; final boolean visible,locked;
        Item(int x,int y,int scale,int rgb,boolean visible,boolean locked){
            this.x=x;this.y=y;this.scale=scale;this.rgb=rgb;this.visible=visible;this.locked=locked;
        }
        Item position(int x,int y){return new Item(x,y,scale,rgb,visible,locked);}
        Item size(int s){return new Item(x,y,s,rgb,visible,locked);}
        Item color(int c){return new Item(x,y,scale,c,visible,locked);}
        Item show(boolean v){return new Item(x,y,scale,rgb,v,locked);}
        Item lock(boolean v){return new Item(x,y,scale,rgb,visible,v);}
    }
    static Item[] defaults(){
        return new Item[]{new Item(320,286,100,0xfd20,false,false),
            new Item(320,326,100,0xf800,false,false),new Item(320,366,100,0x07e0,false,false),
            new Item(320,200,100,0xffff,false,false)};
    }
    static int width(Item e){return ElementLayout.scaled(18,e.scale);}
    static int height(Item e){return ElementLayout.scaled(26,e.scale);}
    static int halfWidth(int id,Item e){return (width(e)*DIGITS[id]+1)/2;}
    static int halfHeight(Item e){return (height(e)+1)/2;}
    static Item clamp(int id,Item e){
        int w=halfWidth(id,e),h=halfHeight(e);
        return e.position(Math.max(w,Math.min(466-w,e.x)),Math.max(h,Math.min(466-h,e.y)));
    }
    static boolean valid(int id,Item e){
        if(e==null||e.scale<75||e.scale>125||e.rgb<0||e.rgb>65535)return false;
        return e.x>=halfWidth(id,e)&&e.x<=466-halfWidth(id,e)&&e.y>=halfHeight(e)&&e.y<=466-halfHeight(e);
    }
    static boolean circle(int id,Item e){
        int x=Math.abs(e.x-233)+halfWidth(id,e),y=Math.abs(e.y-233)+halfHeight(e);
        return x*x+y*y<=231*231;
    }
    static int color(Item e){int c=e.rgb;return 0xff000000|(((c>>>11)&31)*255/31<<16)|(((c>>>5)&63)*255/63<<8)|((c&31)*255/31);}
    static int[] selected(Item[] d){
        if(d==null||d.length!=COUNT)throw new IllegalArgumentException("Invalid live element settings");
        int n=0;for(int i=0;i<COUNT;i++){if(!valid(i,d[i]))throw new IllegalArgumentException(NAMES[i]+" outside canvas");if(d[i].visible)n++;}
        int[] ids=new int[n];n=0;for(int i=0;i<COUNT;i++)if(d[i].visible)ids[n++]=i;return ids;
    }
}
