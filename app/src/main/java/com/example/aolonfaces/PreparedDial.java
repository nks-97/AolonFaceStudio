package com.example.aolonfaces;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.zip.CRC32;

/** Admission gate for the independently generated Charcoal Analog BIN.
 * This is deliberately not an arbitrary third-party BIN loader. */
final class PreparedDial {
    static final String NAME="Charcoal Analog";
    static final String SHA256="49b0f117a272d3cd0fbd69bcf6258123430694bbe679907c4d53a726d09a3f9b";
    static final int LENGTH=166626;
    private static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    private static int i32(byte[] a,int p){return u16(a,p)|(u16(a,p+2)<<16);}
    static long validate(byte[] a)throws Exception{
        if(a==null||a.length!=LENGTH||a.length>NativeDial.LIMIT)
            throw new IOException("Not the supplied Charcoal Analog BIN");
        if(i32(a,0)!=NativeDial.ID||i32(a,4)!=a.length-24||i32(a,72)!=a.length-24||
            u16(a,12)!=466||u16(a,14)!=466||u16(a,66)!=466||u16(a,68)!=466||
            a[24]!=0x57||a[25]!=0x46||a[26]!=0x0a||a[27]!=4||u16(a,70)!=12)
            throw new IOException("Unexpected prepared dial header");
        CRC32 crc=new CRC32();crc.update(a,24,a.length-24);
        if((int)crc.getValue()!=i32(a,8))throw new IOException("Prepared dial CRC mismatch");
        byte[] expected=new byte[32];
        for(int i=0;i<32;i++)expected[i]=(byte)Integer.parseInt(SHA256.substring(i*2,i*2+2),16);
        if(!MessageDigest.isEqual(expected,NativeDial.digest(a)))
            throw new IOException("Only the exact supplied Charcoal Analog BIN is accepted");
        return NativeDial.ID;
    }
}
