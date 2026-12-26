package com.example.aolonfaces;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.zip.CRC32;

/**
 * Experimental classic 26/27 online dial transfer. Derived from observed GTR 3
 * capability replies and independent analysis of Aolon 1.0.9.5 SDK bytecode.
 * No firmware, factory reset, or arbitrary command path exists here.
 * All calls are serialized on the host's main thread.
 */
final class DialTransfer {
    interface Host {
        boolean write(boolean bulk, byte[] value);
        void armTimeout(long millis);
        void clearTimeout();
        void later(Runnable task, long millis);
        void log(String line);
        void progress(int percent, String message);
        void result(boolean success, String message);
    }

    private static final int PREPARE=1, DATA=2, BLOCK=3, FINISH=4, DONE=5;
    private final byte[] file;
    private final int stride, count;
    private final Host host;
    private int state=0, next=0, block=0, rewinds=0;
    private boolean pending=false, ready=false, earlyBlock=false, boundary=false, finalReply=false;
    private int requestedResume=-1;

    DialTransfer(byte[] file,int mtu,Host host){
        if(mtu!=247)throw new IllegalArgumentException("Only tested MTU 247 is enabled");
        this.file=file.clone();this.host=host;
        // ATT removes 3 bytes; the dial section header consumes another 3.
        stride=mtu-6; count=(file.length+stride-1)/stride;
        if(count<1||count>65536)throw new IllegalArgumentException("Section count");
    }
    static long validateOriginal(byte[] bytes)throws Exception{
        if(bytes.length<26||bytes.length>1572864)throw new IOException("Invalid file length");
        ByteBuffer h=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        long id=Integer.toUnsignedLong(h.getInt()),len=Integer.toUnsignedLong(h.getInt());
        long crc=Integer.toUnsignedLong(h.getInt());
        CRC32 actual=new CRC32();actual.update(bytes,24,bytes.length-24);
        if(len!=bytes.length-24||actual.getValue()!=crc||
                Short.toUnsignedInt(h.getShort())!=466||Short.toUnsignedInt(h.getShort())!=466||
                bytes[24]!=0x57||bytes[25]!=0x46)throw new IOException("Invalid dial header or CRC");
        String digest=hex(MessageDigest.getInstance("SHA-256").digest(bytes)).replace(" ","").toLowerCase(Locale.US);
        boolean known=(id==22308001L&&digest.equals("1719254cf37122ed8147064bab26cec0d00a680944b5510861d96349c3ced035"))||
                      (id==25519001L&&digest.equals("0cafd7c5c908d01d22deac65f5aa1f1109ceb3bc7b841a5653e3194b46a2c862"));
        if(!known)throw new IOException("Not one of the two original GTR 3 samples");
        return id;
    }
    static String hex(byte[] bytes){
        StringBuilder b=new StringBuilder();
        for(byte x:bytes){if(b.length()>0)b.append(' ');b.append(String.format(Locale.US,"%02X",x&255));}
        return b.toString();
    }
    boolean active(){return state>=PREPARE&&state<=FINISH;}
    void abandon(){state=DONE;pending=false;host.clearTimeout();}
    void timeout(){if(active())fail("Timed out in "+stage()+". No automatic retry.");}
    private String stage(){
        return state==PREPARE?"prepare":state==DATA?"packet write":state==BLOCK?"block acknowledgement":"final acknowledgement";
    }
    void start(){
        if(state!=0)return;
        state=PREPARE;
        host.log("TX 33F1: 26 02 (prepare; may erase downloadable dial)");
        host.log("File bytes="+file.length+", section payload="+stride+", sections="+count);
        host.progress(0,"Waiting for the watch to prepare its dial slot...");
        send(false,new byte[]{0x26,0x02},45000);
    }
    private void send(boolean bulk,byte[] packet,long timeout){
        if(!active()||pending)return;
        pending=true;host.armTimeout(timeout);
        if(!host.write(bulk,packet))fail("Android rejected "+stage()+" write.");
    }
    void written(boolean bulk,boolean ok){
        if(!active()||!pending)return;
        if(bulk!=(state==DATA))return;
        if(!ok){fail("GATT write failed in "+stage());return;}
        pending=false;
        if(state==PREPARE){
            if(ready)beginData();
            else host.armTimeout(45000);
        }else if(state==DATA){
            next++;
            host.progress(Math.min(99,(int)(100L*Math.min(file.length,next*stride)/file.length)),
                "Sending section "+next+" / "+count+" (local writes)");
            if(next==count){
                // The SDK does not wait for a final erase-block acknowledgement.
                state=FINISH;
                host.armTimeout(15000);
                host.later(this::finish,250);
            }else if(boundary){
                block=(next*stride)/4096;
                state=BLOCK;
                host.log("Waiting for block "+block+" ACK, next section "+next);
                if(earlyBlock)continueBlock();
                else host.armTimeout(15000);
            }else{
                host.armTimeout(10000);
                host.later(this::sendNext,15);
            }
        }else if(state==FINISH){
            if(finalReply)succeed();
            else host.armTimeout(45000);
        }
    }
    private void beginData(){
        if(state!=PREPARE||pending||!ready)return;
        state=DATA;host.armTimeout(10000);
        host.later(this::sendNext,30);
    }
    private void sendNext(){
        if(state!=DATA||pending)return;
        if(next<0||next>=count){fail("Invalid section index.");return;}
        int offset=next*stride,n=Math.min(stride,file.length-offset);
        byte[] packet=new byte[n+3];packet[0]=0x27;packet[1]=(byte)(next>>>8);packet[2]=(byte)next;
        System.arraycopy(file,offset,packet,3,n);
        boundary=next+1<count&&((next+1)*stride)/4096!=block;
        earlyBlock=false;
        if(next==0||boundary||next+1==count)host.log("TX 34F1: section "+next+", "+n+" file bytes");
        send(true,packet,10000);
    }
    private void continueBlock(){
        if(state!=BLOCK||pending)return;
        if(requestedResume>=0){
            if(requestedResume>=count||requestedResume>next||++rewinds>2){
                fail("Unsupported resume index or repeated resume; stopped.");return;
            }
            next=requestedResume;requestedResume=-1;block=(next*stride)/4096;
            host.log("Resuming at requested section "+next);
        }
        state=DATA;earlyBlock=false;
        host.armTimeout(10000);host.later(this::sendNext,30);
    }
    private void finish(){
        if(state!=FINISH||pending)return;
        host.log("TX 33F1: 26 03 00 (finish)");
        host.progress(99,"All sections written. Waiting for watch verification...");
        finishSent=true;
        send(false,new byte[]{0x26,0x03,0x00},45000);
    }
    private boolean finishSent=false;
    void notified(byte[] bytes){
        if(!active()||bytes.length<2||(bytes[0]&255)!=0x26)return;
        host.log("RX dial: "+hex(bytes));
        int sub=bytes[1]&255;
        if(sub==2&&state==PREPARE){
            // Aolon SDK treats the 26 02 reply as ready.
            ready=true;
            if(!pending)beginData();
            return;
        }
        if(sub!=3||bytes.length<3)return;
        int status=bytes[2]&255;
        if(status==1||status==2){fail("Watch rejected transfer (status "+status+").");return;}
        if(status==3){
            if(bytes.length<5||!(state==BLOCK||(state==DATA&&pending&&boundary))){
                fail("Unexpected resume request; stopped.");return;
            }
            int index=((bytes[3]&255)<<8)|(bytes[4]&255);
            if(index>=count||index>next+1){fail("Invalid resume index.");return;}
            requestedResume=index;host.log("Watch requested section "+index+"; waiting for block ACK.");
            return;
        }
        if(status==4){
            if(state==BLOCK)continueBlock();
            else if(state==DATA&&pending&&boundary)earlyBlock=true;
            return;
        }
        if(status==0){
            if(state!=FINISH||!finishSent){fail("Unexpected early completion; stopped.");return;}
            finalReply=true;if(!pending)succeed();
            return;
        }
        fail("Unrecognized dial status "+status+".");
    }
    private void succeed(){
        if(!active())return;
        abandon();host.progress(100,"Watch reported successful transfer.");
        host.result(true,"Transfer acknowledged by watch. Check the new dial on the watch.");
    }
    private void fail(String reason){
        if(!active())return;
        abandon();host.result(false,reason+" Restore using official Aolon if the dial is blank.");
    }
}
