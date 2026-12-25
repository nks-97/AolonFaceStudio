package com.example.aolonfaces;

import android.Manifest;
import android.app.*;
import android.os.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.Uri;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    private final int BG=0xff10151d, PANEL=0xff202b39, WHITE=0xffedf5ff, MUTED=0xffb4c2d2, MINT=0xff79e2ca;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final LinkedHashMap<String,BluetoothDevice> devices=new LinkedHashMap<>();
    private final ArrayList<String> names=new ArrayList<>();
    private final StringBuilder report=new StringBuilder();
    private BluetoothAdapter adapter; private BluetoothLeScanner scanner; private BluetoothGatt gatt;
    private boolean scanning=false; private FaceView face; private Bitmap background; private TextView status, reportView;
    private ArrayAdapter<String> deviceRows; private int preset=0; private boolean sample=true;
    private static final int PHOTO=10, SAVE=11, BT_PERMS=12, BT_ON=13, BIN=14;
    private final Runnable scanTimeout=()->stopScan("Scan finished. Select your watch below.");
    private final Runnable gattTimeout=()->{ closeGatt(); setStatus("Connection timed out. Try closing the companion app first."); };
    @Override public void onCreate(Bundle saved){super.onCreate(saved); getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(0,i.getSystemWindowInsetTop(),0,i.getSystemWindowInsetBottom());return i;});
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(20),dp(18),dp(20),dp(28)); scroll.addView(root); setContentView(scroll);
        root.addView(text("AOLON / GTR 3",13,MINT)); root.addView(text("Face Studio",34,WHITE)); root.addView(text("466 × 466 background editor · Bluetooth explorer",15,MUTED));
        face=new FaceView(); LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,dp(275)); fp.topMargin=dp(12); root.addView(face,fp);
        root.addView(text("Preview only • time is not included in exported PNG",13,MUTED));
        LinearLayout palette=new LinearLayout(this); palette.setOrientation(0); root.addView(palette);
        for(String title:new String[]{"Midnight","Ocean","Ember"}){ final int index=palette.getChildCount(); Button b=button(title,()->{preset=index;background=null;face.invalidate();}); palette.addView(b,new LinearLayout.LayoutParams(0,-2,1)); }
        root.addView(button("Choose a photo",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PHOTO);}));
        CheckBox check=new CheckBox(this); check.setText("Show sample clock in preview"); check.setTextColor(WHITE); check.setChecked(true); check.setOnCheckedChangeListener((v,b)->{sample=b;face.invalidate();}); root.addView(check);
        root.addView(button("Save 466 × 466 PNG",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("image/png");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"aolon-face.png");startActivityForResult(i,SAVE);}));
        root.addView(button("Open official Aolon app",this::openCompanion));
        root.addView(text("The PNG is a background, not a watch-face binary. Import it manually if your companion app offers photo dials. Direct installation is not implemented.",14,MUTED));
        root.addView(text("Watch face file inspector",25,WHITE));
        root.addView(text("Checks the 24-byte header, payload length, 466 × 466 dimensions and CRC32. A passing file is not proof that installation is safe.",14,MUTED));
        root.addView(button("Inspect .bin watch face",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,BIN);}));
        root.addView(text("Bluetooth explorer",25,WHITE)); root.addView(text("Discover services on your own watch. This tool does not send watch-face or firmware commands.",14,MUTED));
        root.addView(button("Scan nearby BLE devices",this::startScan)); root.addView(button("Stop scan / disconnect",()->{stopScan("Stopped.");closeGatt();}));
        status=text("Not connected.",14,MINT); root.addView(status);
        LinearLayout list=new LinearLayout(this); list.setOrientation(1); root.addView(list);
        deviceRows=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,names){@Override public void notifyDataSetChanged(){super.notifyDataSetChanged();list.removeAllViews();for(int i=0;i<names.size();i++){final int n=i;list.addView(button(names.get(i),()->connect(n)));}}};
        reportView=text("No service report yet.",12,MUTED); reportView.setTextIsSelectable(true);root.addView(reportView);
        root.addView(button("Copy service report",()->{if(report.length()==0){setStatus("No report to copy.");return;} ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("BLE service report",report.toString()));setStatus("Service report copied.");}));
        BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE); adapter=manager==null?null:manager.getAdapter();
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(5),0,dp(5));return t;}
    private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PANEL));b.setOnClickListener(v->r.run());return b;}
    private void setStatus(String s){status.setText(s);}
    private void openCompanion(){Intent i=getPackageManager().getLaunchIntentForPackage("com.yc.aolon");if(i==null)i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.yc.aolon"));try{startActivity(i);}catch(ActivityNotFoundException e){Toast.makeText(this,"Open Aolon manually.",Toast.LENGTH_LONG).show();}}
    private void paintBackground(Canvas c){Paint p=new Paint(3); if(background!=null){float scale=Math.max(466f/background.getWidth(),466f/background.getHeight());float w=background.getWidth()*scale,h=background.getHeight()*scale;c.drawBitmap(background,null,new RectF((466-w)/2,(466-h)/2,(466+w)/2,(466+h)/2),p);return;}
        int[][] colors={{0xff090d14,0xff273445},{0xff061b2c,0xff087c88},{0xff200b1d,0xffa43b32}};p.setShader(new RadialGradient(233,165,340,colors[preset][1],colors[preset][0],Shader.TileMode.CLAMP));c.drawRect(0,0,466,466,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0x6679e2ca);for(int i=0;i<60;i++){double a=i*Math.PI/30;float r=i%5==0?192:207;c.drawLine(233+(float)Math.sin(a)*r,233+(float)Math.cos(a)*r,233+(float)Math.sin(a)*218,233+(float)Math.cos(a)*218,p);} }
    private Bitmap render(){Bitmap b=Bitmap.createBitmap(466,466,Bitmap.Config.ARGB_8888);paintBackground(new Canvas(b));return b;}
    private class FaceView extends View{Paint p=new Paint(3);FaceView(){super(MainActivity.this);}@Override protected void onDraw(Canvas c){super.onDraw(c);float size=Math.min(getWidth(),getHeight())-dp(12); if(size<=0)return;c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/466,size/466);Path clip=new Path();clip.addCircle(233,233,231,Path.Direction.CW);c.clipPath(clip);paintBackground(c);if(sample){p.setColor(0xffffffff);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextSize(94);p.setShadowLayer(6,1,2,0xff000000);c.drawText("10:08",233,250,p);p.setTextSize(23);c.drawText("FRI 25",233,293,p);p.clearShadowLayer();}c.restore();}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==BT_ON){if(result==RESULT_OK)startScan();return;}if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();try{if(req==BIN){inspectBin(uri);return;}if(req==PHOTO){BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Unsupported image");o.inJustDecodeBounds=false;o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1800)o.inSampleSize*=2;try(InputStream in=getContentResolver().openInputStream(uri)){Bitmap b=BitmapFactory.decodeStream(in,null,o);if(b==null)throw new IOException("Unsupported image");background=b;face.invalidate();}}else if(req==SAVE){try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null||!render().compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Unable to save");}Toast.makeText(this,"Background saved",Toast.LENGTH_LONG).show();}}catch(Exception e){Toast.makeText(this,"Image error: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
    private void inspectBin(Uri uri){
        String result;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Cannot open file");
            byte[] header=new byte[24]; new DataInputStream(in).readFully(header);
            java.nio.ByteBuffer h=java.nio.ByteBuffer.wrap(header).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            long id=Integer.toUnsignedLong(h.getInt()), declared=Integer.toUnsignedLong(h.getInt()), expected=Integer.toUnsignedLong(h.getInt());
            int width=Short.toUnsignedInt(h.getShort()),height=Short.toUnsignedInt(h.getShort());
            java.util.zip.CRC32 crc=new java.util.zip.CRC32();
            byte[] buf=new byte[8192]; long length=0; int count; int first=-1,second=-1;
            while((count=in.read(buf))!=-1){
                if(count==0)continue;
                if(length==0)first=buf[0]&255;
                if(length==0&&count>1)second=buf[1]&255;
                else if(length==1)second=buf[0]&255;
                length+=count; if(length>32L*1024*1024)throw new IOException("File exceeds 32 MiB inspection limit");
                crc.update(buf,0,count);
            }
            boolean sizeOk=length==declared, crcOk=crc.getValue()==expected, dimensionsOk=width==466&&height==466, signatureOk=first==0x57&&second==0x46;
            result="ID: "+id+"\nResolution: "+width+" × "+height+"\nPayload: "+length+" bytes\nLength: "+(sizeOk?"PASS":"FAIL")+"\nCRC32: "+(crcOk?"PASS":"FAIL")+"\nWF signature: "+(signatureOk?"PASS":"FAIL")+"\nGTR 3 resolution: "+(dimensionsOk?"PASS":"FAIL")+"\n\n"+(sizeOk&&crcOk&&signatureOk&&dimensionsOk?"Matches the structural checks for the two supplied samples.":"Does not match all structural checks.")+"\nNo data was sent to the watch.";
        }catch(Exception e){result="Unable to inspect file: "+e.getMessage();}
        new AlertDialog.Builder(this).setTitle("Watch face inspection").setMessage(result).setPositiveButton("OK",null).show();
    }
    private boolean permitted(){return Build.VERSION.SDK_INT>=31?checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED:checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    private void startScan(){if(adapter==null){setStatus("Bluetooth is unavailable.");return;}if(!permitted()){requestPermissions(Build.VERSION.SDK_INT>=31?new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT}:new String[]{Manifest.permission.ACCESS_FINE_LOCATION},BT_PERMS);return;}try{if(!adapter.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),BT_ON);return;}stopScan("");closeGatt();devices.clear();names.clear();deviceRows.notifyDataSetChanged();scanner=adapter.getBluetoothLeScanner();if(scanner==null){setStatus("BLE scanner unavailable.");return;}scanner.startScan(callback);scanning=true;setStatus("Scanning for 12 seconds…");handler.postDelayed(scanTimeout,12000);}catch(Exception e){setStatus("Scan error: "+e.getMessage());}}
    private final ScanCallback callback=new ScanCallback(){@Override public void onScanResult(int t,ScanResult result){runOnUiThread(()->{if(!scanning)return;BluetoothDevice d=result.getDevice();String key=d.getAddress();if(devices.containsKey(key))return;String name=result.getScanRecord()==null?null:result.getScanRecord().getDeviceName();if(name==null)name=d.getName();devices.put(key,d);names.add((name==null?"Unnamed BLE device":name)+" • "+key);deviceRows.notifyDataSetChanged();});}@Override public void onScanFailed(int error){runOnUiThread(()->stopScan("Scan failed: "+error));}};
    private void stopScan(String message){handler.removeCallbacks(scanTimeout);if(scanning&&scanner!=null){try{scanner.stopScan(callback);}catch(Exception ignored){}}scanning=false;if(!message.isEmpty()&&status!=null)setStatus(message);}
    private void connect(int index){if(!permitted())return;stopScan("");closeGatt();BluetoothDevice d=new ArrayList<>(devices.values()).get(index);setStatus("Connecting for service discovery…");try{gatt=d.connectGatt(this,false,gattCallback,BluetoothDevice.TRANSPORT_LE);if(gatt==null){setStatus("Could not connect.");return;}handler.postDelayed(gattTimeout,20000);}catch(Exception e){setStatus("Connection error: "+e.getMessage());}}
    private final BluetoothGattCallback gattCallback=new BluetoothGattCallback(){@Override public void onConnectionStateChange(BluetoothGatt g,int code,int state){runOnUiThread(()->{if(g!=gatt)return;if(code==BluetoothGatt.GATT_SUCCESS&&state==BluetoothProfile.STATE_CONNECTED){setStatus("Connected. Discovering services…");try{if(!g.discoverServices()){closeGatt();setStatus("Service discovery could not start.");}}catch(Exception e){closeGatt();setStatus("Discovery failed.");}}else{closeGatt();setStatus("Disconnected (status "+code+").");}});}@Override public void onServicesDiscovered(BluetoothGatt g,int code){runOnUiThread(()->{if(g!=gatt)return;handler.removeCallbacks(gattTimeout);if(code!=BluetoothGatt.GATT_SUCCESS){closeGatt();setStatus("Service discovery failed: "+code);return;}report.setLength(0);report.append("BLE GATT service report (device address omitted)\n");for(BluetoothGattService service:g.getServices()){report.append("Service ").append(service.getUuid()).append('\n');for(BluetoothGattCharacteristic ch:service.getCharacteristics()){report.append("  Characteristic ").append(ch.getUuid()).append(" properties=0x").append(Integer.toHexString(ch.getProperties())).append('\n');for(BluetoothGattDescriptor desc:ch.getDescriptors())report.append("    Descriptor ").append(desc.getUuid()).append('\n');}}reportView.setText(report.toString());closeGatt();setStatus("Service report ready. Disconnected automatically.");});}};
    private void closeGatt(){handler.removeCallbacks(gattTimeout);BluetoothGatt old=gatt;gatt=null;if(old!=null){try{old.disconnect();}catch(Exception ignored){}try{old.close();}catch(Exception ignored){}}}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);if(request==BT_PERMS){if(permitted())startScan();else setStatus("Bluetooth permission is required to scan.");}}
    @Override protected void onDestroy(){stopScan("");closeGatt();handler.removeCallbacksAndMessages(null);super.onDestroy();}
}
