package com.example.aolonfaces;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.io.IOException;

public final class AnalogDialSelfTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    static int at(byte[] a,int i){return 24+i32(a,76+20*i);}
    static void recalc(byte[] a){CRC32 crc=new CRC32();crc.update(a,24,a.length-24);long c=crc.getValue();for(int i=0;i<4;i++)a[8+i]=(byte)(c>>>(8*i));}
    static void verifySprite(AnalogDesign.Sprite s,byte[] a){
        int cols=(s.width+29)/30,n=cols*((s.height+29)/30),avg=u16(a,10),start=16+2*(n+1);
        check(u16(a,4)==s.width&&u16(a,6)==s.height&&(a[8]&255)==30&&a[9]==2,"PA header");
        check(avg==(a.length-start)/(n+1),"observed tile average");
        int p=start;
        for(int tile=0;tile<n;tile++){
            check(p==start+tile*avg+(short)u16(a,16+2*tile),"tile offset");
            int x0=tile%cols*30,y0=tile/cols*30;
            for(int k=0;k<961;){
                int op=a[p++]&255,run=op&63,alpha=a[p++]&255,color=u16(a,p);p+=2;
                check(op>=128&&op<192&&run>0&&k+run<=961,"repeat token");
                for(int l=0;l<run;l++,k++){
                    int x=x0+k%31,y=y0+k/31;
                    int pix=x<s.width&&y<s.height?s.pixels[y*s.width+x]:0;
                    int expected=((pix>>>24)+8)/17*17;
                    check(alpha==expected&&color==(expected==0?0:ElementLayout.rgb565(pix)),"tile pixel");
                }
            }
        }
        check(p==a.length&&p==start+n*avg+(short)u16(a,16+2*n),"tile end");
    }
    public static void main(String[] args)throws Exception{
        int[] bg=new int[466*466];Arrays.fill(bg,0xff203030);
        AnalogDesign d=AnalogDesign.defaults();
        for(int i=0;i<3;i++)for(int shape=0;shape<3;shape++)for(int length:new int[]{AnalogDesign.LENGTH_MIN[i],AnalogDesign.LENGTH_MAX[i]}){
            AnalogDesign.Hand h=d.hand(i).shape(shape).length(length).width(AnalogDesign.WIDTH_MAX[i]);
            AnalogDesign.Sprite up=AnalogDesign.rasterize(h),right=AnalogDial.right(h);
            check(right.width==up.height&&right.height==up.width,"rotated dimensions");
            check(right.pivotX==up.height-up.pivotY&&right.pivotY==up.pivotX,"rotated pivot");
            for(int y=0;y<up.height;y++)for(int x=0;x<up.width;x++)
                check(up.pixels[y*up.width+x]==right.pixels[x*right.width+up.height-1-y],"rotated pixels");
            verifySprite(right,AnalogDial.encode(right));
        }
        for(int mode=0;mode<=2;mode++)for(boolean seconds:new boolean[]{false,true}){
            AnalogDesign design=d.mode(mode).seconds(seconds).center(251,241);
            ElementLayout.Element[] effective=AnalogDial.layout(ElementLayout.defaults(),design);
            byte[][] masks=NativeDialSelfTest.masks(effective);
            byte[] a=AnalogDial.make(bg,effective,masks,design);
            AnalogDial.validateExact(a,effective,design,NativeDial.digest(a));
            int n=AnalogDial.count(design);
            check(u16(a,70)==9+n,"entry count");
            check(at(a,6)==at(a,7),"shared dates");
            if(mode==0)check(Arrays.equals(a,NativeDial.make(bg,effective,masks)),"unchanged digital bytes");
            else{
                check(effective[0].hidden==(mode==1)&&effective[1].hidden==(mode==1),"analog-only digits hidden");
                for(int i=0;i<n;i++){
                    check(u16(a,76+20*(8+i)+4)==0x0501+256*i,"hand type");
                    check(u16(a,76+20*(8+i)+16)==900,"angle constant");
                    verifySprite(AnalogDial.right(design.hand(i)),Arrays.copyOfRange(a,at(a,8+i),at(a,9+i)));
                }
                byte[] bad=a.clone();bad[at(a,8)+8]^=1;recalc(bad);
                try{AnalogDial.validate(bad,effective,design);throw new AssertionError("bad hand accepted");}catch(IOException expected){}
                bad=a.clone();bad[76+20*8+12]^=1;recalc(bad);
                try{AnalogDial.validate(bad,effective,design);throw new AssertionError("bad pivot accepted");}catch(IOException expected){}
                if(mode==1&&seconds)new DialTransferSelfTest.Mock(a,false,false,false).run();
            }
            System.out.println("PASS "+AnalogDesign.MODES[mode]+" seconds="+seconds+" bytes="+a.length);
        }
        System.out.println("PASS: 18 hand variants, rotated pixels, tiled PA, entry metadata, CRC, shared resources, unchanged digital output, corruption rejection and simulated transfer");
    }
}
