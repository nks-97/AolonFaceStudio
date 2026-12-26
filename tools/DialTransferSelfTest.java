package com.example.aolonfaces;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class DialTransferSelfTest {
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static class Mock implements DialTransfer.Host {
        final byte[] original;
        final Queue<Runnable> tasks=new ArrayDeque<>();
        final ByteArrayOutputStream received=new ByteArrayOutputStream();
        final boolean early,failMode,resumeMode;
        DialTransfer transfer;
        boolean ended,success,ready,finish,rewound;
        int expectedIndex=0,lastBlock=0,acks=0,percent=0;
        Mock(byte[] file,boolean early,boolean failMode,boolean resumeMode){
            original=file;this.early=early;this.failMode=failMode;this.resumeMode=resumeMode;
        }
        public boolean write(boolean bulk,byte[] packet){
            byte[] p=packet.clone();
            tasks.add(()->{
                if(!bulk){
                    check(p[0]==0x26,"command header");
                    if(p[1]==2){
                        check(!ready&&p.length==2,"prepare");
                        ready=true;
                        if(failMode){transfer.written(false,true);transfer.timeout();return;}
                        if(early)transfer.notified(new byte[]{0x26,2});
                        transfer.written(false,true);
                        if(!early)transfer.notified(new byte[]{0x26,2});
                    }else{
                        check(p.length==3&&p[1]==3&&p[2]==0,"finish");
                        check(Arrays.equals(original,received.toByteArray()),"file reconstruction");
                        finish=true;
                        if(early)transfer.notified(new byte[]{0x26,3,0});
                        transfer.written(false,true);
                        if(!early)transfer.notified(new byte[]{0x26,3,0});
                    }
                }else{
                    check(ready&&!finish,"data state");
                    check(p[0]==0x27&&p.length<=244,"packet size and opcode");
                    int i=((p[1]&255)<<8)|(p[2]&255);
                    check(i==expectedIndex++,"section index");
                    int start=i*241,n=Math.min(241,original.length-start);
                    check(p.length==n+3,"packet length");
                    for(int j=0;j<n;j++)check(p[j+3]==original[start+j],"payload");
                    received.write(p,3,n);
                    int newBlock=(i+1)*241/4096;
                    boolean ack=newBlock!=lastBlock&&received.size()<original.length;
                    if(ack){
                        acks++;lastBlock=newBlock;
                        if(resumeMode&&!rewound){
                            // request previous packet at first boundary and then ACK.
                            rewound=true;
                            expectedIndex=i;
                            byte[] old=received.toByteArray();
                            received.reset();received.write(old,0,start);
                            lastBlock=start/4096;
                            transfer.notified(new byte[]{0x26,3,3,(byte)(i>>>8),(byte)i});
                        }
                    }
                    if(early&&ack)transfer.notified(new byte[]{0x26,3,4});
                    transfer.written(true,true);
                    if(!early&&ack)transfer.notified(new byte[]{0x26,3,4});
                }
            });
            return true;
        }
        public void armTimeout(long ms){}
        public void clearTimeout(){}
        public void later(Runnable r,long ms){tasks.add(r);}
        public void log(String s){}
        public void progress(int p,String msg){percent=p;}
        public void result(boolean ok,String msg){check(!ended,"one result");ended=true;success=ok;}
        void run(){
            transfer=new DialTransfer(original,247,this);transfer.start();
            int limit=20000;
            while(!tasks.isEmpty()&&limit-->0)tasks.remove().run();
            check(limit>0&&ended,"terminal state");
            check(!transfer.active(),"inactive");
            if(failMode)check(!success&&!finish&&received.size()==0,"failure closes before data");
            else check(success&&finish&&percent==100&&acks>0,"success/ACKs");
            if(resumeMode)check(rewound,"resume exercised");
        }
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=2)throw new IllegalArgumentException("Provide the two original BIN files");
        for(String path:args){
            byte[] file=Files.readAllBytes(Paths.get(path));
            System.out.println("Validating "+DialTransfer.validateOriginal(file));
            for(boolean early:new boolean[]{false,true}){
                new Mock(file,early,false,false).run();
                new Mock(file,early,false,true).run();
            }
            new Mock(file,false,true,false).run();
            byte[] altered=file.clone();altered[altered.length-1]^=1;
            try{DialTransfer.validateOriginal(altered);throw new AssertionError("Corrupt file accepted");}catch(IOException expected){}
            System.out.println("PASS: packet size, reconstruction, early/late ACK, resume, timeout, corrupted-file rejection");
        }
    }
}
