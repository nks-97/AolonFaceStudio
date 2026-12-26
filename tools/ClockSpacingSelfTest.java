package com.example.aolonfaces;

public final class ClockSpacingSelfTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        int moved=0,impossible=0;
        for(int a:new int[]{75,90,100,115,125})for(int b:new int[]{75,90,100,115,125})
        for(int y:new int[]{70,120,180,233,300,346,400})
        for(int x:new int[]{65,120,180,233,300,360,400})
        for(int dx:new int[]{-100,-70,-30,0,30,70,100}){
            ElementLayout.Element h=ElementLayout.clamp(0,new ElementLayout.Element(x,y,a,0x1234,false));
            ElementLayout.Element m=ElementLayout.clamp(1,new ElementLayout.Element(x+dx,y,b,0xabcd,false));
            check(NativeDial.width(0,new ElementLayout.Element[]{h,m,h,m,h})==ElementLayout.halfWidth(0,h),"cell width");
            boolean need=ClockSpacing.needsSpace(h,m);
            ElementLayout.Element[] p=ClockSpacing.separate(h,m);
            if(!need){check(p[0]==h&&p[1]==m,"unchanged");continue;}
            if(p==null){impossible++;continue;}
            check(!ClockSpacing.needsSpace(p[0],p[1]),"gap");
            check(ElementLayout.fitsCircle(0,p[0])&&ElementLayout.fitsCircle(1,p[1]),"round bounds");
            check(p[0].y==h.y&&p[1].y==m.y&&p[0].scale==a&&p[1].scale==b&&p[0].rgb==h.rgb&&p[1].rgb==m.rgb,"properties");
            check(h.x<=m.x?p[0].x<p[1].x:p[0].x>p[1].x,"order");
            moved++;
        }
        ElementLayout.Element a=new ElementLayout.Element(300,233,75,0xffff,false);
        ElementLayout.Element b=new ElementLayout.Element(365,233,75,0,false);
        check(ClockSpacing.needsSpace(a,b),"near overlap");
        check(!ClockSpacing.needsSpace(a,b.visibility(true)),"hidden");
        check(!ClockSpacing.needsSpace(a,b.position(300,350)),"different rows");
        check(ClockSpacing.separate(a,b)!=null,"example");
        ElementLayout.Element[] layout=ElementLayout.defaults();
        layout[0]=layout[0].color(0xf800);layout[1]=layout[1].color(0x07e0);
        check(NativeDial.previewClockColor(0,layout)==0xffff0000,"red");
        check(NativeDial.previewClockColor(1,layout)==0xff00ff00,"green");
        System.out.println("PASS clock spacing: "+moved+" repaired, "+impossible+" insufficient space; color and bounds");
    }
}
