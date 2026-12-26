package com.example.aolonfaces;

/** Dial decoration geometry; all positions in 466px canvas coordinates.
 * Both preview and generated background use the same drawing operations.
 */
final class DialMarks {
    interface Sink {
        void line(float x1,float y1,float x2,float y2,float width);
        void dot(float x,float y,float radius);
        void polygon(float[] xy);
        void ring(float radius,float width);
        void label(String text,float x,float y,float size,boolean serif);
    }
    private static final String[] ROMAN={"XII","I","II","III","IV","V","VI","VII","VIII","IX","X","XI"};
    private static float x(double a,float r){return 233+(float)Math.sin(a)*r;}
    private static float y(double a,float r){return 233-(float)Math.cos(a)*r;}
    private static void tick(Sink s,double a,float r,float length,float width){
        s.line(x(a,r-length),y(a,r-length),x(a,r),y(a,r),width);
    }
    private static void poly(Sink s,double a,float r,float half,float depth,boolean triangle){
        float cx=x(a,r-depth),cy=y(a,r-depth),dx=(float)Math.cos(a)*half,dy=(float)Math.sin(a)*half;
        if(triangle)s.polygon(new float[]{x(a,r),y(a,r),cx+dx,cy+dy,cx-dx,cy-dy});
        else s.polygon(new float[]{x(a,r),y(a,r),cx+dx,cy+dy,x(a,r-2*depth),y(a,r-2*depth),cx-dx,cy-dy});
    }
    static void draw(AnalogDesign d,Sink s){
        if(!d.markersVisible())return;
        int style=d.markers;
        float r=d.markerRadius,k=d.markerSize/100f;
        if(style==10){s.ring(r,1.5f*k);s.ring(r-15*k,1.5f*k);}
        if(style==14){s.ring(r,2*k);s.ring(r-12*k,1*k);}
        for(int i=0;i<60;i++){
            boolean hour=i%5==0,quarter=i%15==0;
            double a=i*Math.PI/30;
            switch(style){
                case 1:case 2:case 3: tick(s,a,r,(hour?22:8)*k,(hour?4:1.5f)*k);break;
                case 4: if(hour)tick(s,a,r,(quarter?28:21)*k,(quarter?9:6)*k);break;
                case 5: if(hour)s.dot(x(a,r-7*k),y(a,r-7*k),(quarter?7:4.5f)*k);break;
                case 6: if(!quarter&&hour)tick(s,a,r,16*k,3*k);break;
                case 9: if(hour)poly(s,a,r,(quarter?8:6)*k,9*k,false);break;
                case 10: tick(s,a,r,15*k,(hour?3:1)*k);break;
                case 11: s.dot(x(a,r-5*k),y(a,r-5*k),(hour?4.5f:1.8f)*k);break;
                case 12: if(hour)poly(s,a,r,(quarter?9:6)*k,17*k,true);break;
                case 13: if(quarter)tick(s,a,r,24*k,5*k);break;
                case 14: if(hour)tick(s,a,r-14*k,13*k,4*k);break;
                default: break;
            }
            if(hour&&(style==2||style==3||style==7||style==8||(style==6&&quarter))){
                int n=i/5;boolean roman=style==3||style==8;
                float radius=r-(style==2||style==3?51:style==6?29:36)*k;
                s.label(roman?ROMAN[n]:Integer.toString(n==0?12:n),x(a,radius),y(a,radius),(roman?24:31)*k,roman);
            }
        }
    }
}
