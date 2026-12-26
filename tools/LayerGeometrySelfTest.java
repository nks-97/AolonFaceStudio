package com.example.aolonfaces;

import java.util.ArrayList;
import java.util.Arrays;

final class LayerGeometrySelfTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        int count=0;
        for(int w:new int[]{1,466,1024,300})for(int h:new int[]{1,466,1024,300})
            for(int z:new int[]{100,150,300})for(int x:new int[]{-100,0,100})for(int y:new int[]{-100,0,100}){
                float[] r=LayerGeometry.photo(w,h,z,x,y);
                check(r[0]<=.01&&r[1]<=.01&&r[2]>=465.99&&r[3]>=465.99);
                check(Math.abs((r[2]-r[0])/(r[3]-r[1])-w/(float)h)<.001*Math.max(1,w/(float)h));
                count++;
            }
        check(LayerGeometry.color("#0123aB")==0xff0123ab);
        check(LayerGeometry.color("ffffff")==0xffffffff);
        try{LayerGeometry.color("123");throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{LayerGeometry.color("#xyz123");throw new AssertionError();}catch(IllegalArgumentException expected){}
        ArrayList<String> layers=new ArrayList<>(Arrays.asList("A","B","C"));
        check(LayerGeometry.move(layers,0,1)&&layers.equals(Arrays.asList("B","A","C")));
        check(!LayerGeometry.move(layers,0,-1)&&!LayerGeometry.move(layers,2,1)&&!LayerGeometry.move(layers,0,2));
        check(LayerGeometry.move(layers,1,-1)&&layers.equals(Arrays.asList("A","B","C")));
        System.out.println("PASS "+count+" photo crop combinations, aspect ratio, HEX validation and layer ordering");
    }
}
