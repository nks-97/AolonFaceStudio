package com.example.aolonfaces;
import java.io.IOException;
import java.nio.file.*;
import java.util.zip.CRC32;
public final class PreparedDialSelfTest {
    private static void reject(byte[] a)throws Exception{
        try{PreparedDial.validate(a);throw new AssertionError("Unexpected file accepted");}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        byte[] b=Files.readAllBytes(Path.of(args[0]));
        if(PreparedDial.validate(b)!=NativeDial.ID)throw new AssertionError("ID");
        reject(new byte[0]);reject(null);
        byte[] changed=b.clone();changed[changed.length-1]^=1;reject(changed);
        CRC32 crc=new CRC32();crc.update(changed,24,changed.length-24);
        for(int i=0;i<4;i++)changed[8+i]=(byte)(crc.getValue()>>>(8*i));
        reject(changed); // CRC alone cannot authorize a different file.
        for(boolean early:new boolean[]{false,true}){
            new DialTransferSelfTest.Mock(b,early,false,false).run();
            new DialTransferSelfTest.Mock(b,early,false,true).run();
        }
        new DialTransferSelfTest.Mock(b,false,true,false).run();
        System.out.println("PASS: exact BIN admission, corrupt/CRC-repaired rejection, packet reconstruction, ACKs, resume, timeout");
    }
}
