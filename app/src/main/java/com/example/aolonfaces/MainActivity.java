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
    private boolean gattReady=false;
    // Quick upload is opt-in, per tap. No BLE writes on launch or in background.
    private boolean quickPending=false, quickResetting=false, firmwareReply=false, firmwareMatches=false;
    private Button quickButton;
    private LinearLayout watchRows;
    private TextView setupInfo;
    private final Runnable quickTimeout=()->{if(quickPending)cancelQuick("Setup timed out. Tap Upload to watch to try again.");};
    private int probeStage=0;
    private BluetoothGattCharacteristic probeTx;
    // v0.5 experimental, restricted to this tested GTR 3 and original dial files.
    private int negotiatedMtu=23;
    private long dialCapacity=0;
    private boolean dialCompatible=false, dialQueryWritten=false;
    private byte[] selectedDial, customBase, generatedBackground;
    private ElementLayout.Element[] generatedLayout;
    private byte[][] generatedFontMasks;
    private Typeface clockTypeface=null;
    private String clockFontName="Original";
    private TextView fontInfo;
    private ElementLayout.Element[] elements=ElementLayout.defaults();
    private int selectedElement=ElementLayout.HOUR;
    private SeekBar elementXBar,elementYBar,elementScaleBar;
    private CheckBox elementHidden;
    private TextView elementInfo;
    private Button[] elementButtons=new Button[ElementLayout.COUNT];
    private boolean syncingControls=false;
    private boolean generatedSelected=false;
    private long selectedDialId;
    private TextView selectedDialView, transferView;
    private ProgressBar transferProgress;
    private Button installDialButton;
    private DialTransfer uploader;
    private final Runnable transferTimeout=()->{
        if(uploader!=null) uploader.timeout();
    };
    private final Runnable probeTimeout=()->{
        if((probeStage>0 && probeStage<6)||probeStage==7||(probeStage==8&&!dialQueryWritten)){
            probeLog("Probe timed out; disconnecting to clear pending operations.");
            closeGatt();
            setStatus("Protocol test timed out. Reconnect before trying again.");
        }
    };
    private boolean scanning=false; private FaceView face; private Bitmap background; private TextView status, reportView;
    private ArrayAdapter<String> deviceRows; private int preset=0; private boolean sample=true;
    private static final int PHOTO=10, SAVE=11, BT_PERMS=12, BT_ON=13, BIN=14, SELECT_DIAL=15, SAVE_CUSTOM=16, PICK_FONT=17;
    private final Runnable scanTimeout=()->stopScan(quickPending?"Select your GTR 3 below, or cancel and retry.":"Scan finished. Select your watch below.");
    private final Runnable gattTimeout=()->{ closeGatt(); setStatus("Connection timed out. Try closing the companion app first."); };
    @Override public void onCreate(Bundle saved){super.onCreate(saved); getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(0,i.getSystemWindowInsetTop(),0,i.getSystemWindowInsetBottom());return i;});
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(20),dp(18),dp(20),dp(28)); scroll.addView(root); setContentView(scroll);
        root.addView(text("AOLON / GTR 3",13,MINT)); root.addView(text("Face Studio",34,WHITE)); root.addView(text("Design your face. Upload directly to your GTR 3.",15,MUTED));
        face=new FaceView(); LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,dp(275)); fp.topMargin=dp(12); root.addView(face,fp);
        root.addView(text("Tap an element to select it, then drag. Live elements are not baked into the background.",13,MUTED));
        LinearLayout palette=new LinearLayout(this); palette.setOrientation(0); root.addView(palette);
        for(String title:new String[]{"Midnight","Ocean","Ember"}){ final int index=palette.getChildCount(); Button b=button(title,()->{if(transferBusy())return;preset=index;background=null;face.invalidate();invalidateGeneratedDesign();}); palette.addView(b,new LinearLayout.LayoutParams(0,-2,1)); }
        root.addView(button("Choose a photo",()->{if(transferBusy())return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PHOTO);}));
        CheckBox check=new CheckBox(this); check.setText("Show live-element preview"); check.setTextColor(WHITE); check.setChecked(true); check.setOnCheckedChangeListener((v,b)->{sample=b;face.invalidate();}); root.addView(check);
        setupInfo=text("",13,MUTED);root.addView(setupInfo);
        quickButton=button("Upload to watch",this::requestQuickUpload);
        quickButton.setTextColor(BG);
        quickButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(MINT));
        root.addView(quickButton);
        root.addView(button("Cancel / disconnect",this::requestDisconnect));
        status=text("Ready to design.",14,MINT);root.addView(status);
        transferProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        transferProgress.setMax(100);root.addView(transferProgress,new LinearLayout.LayoutParams(-1,dp(12)));
        transferView=text("First use: select your template and watch. Later uploads need only one tap.",14,MUTED);
        root.addView(transferView);
        watchRows=new LinearLayout(this);watchRows.setOrientation(1);root.addView(watchRows);
        watchRows.setVisibility(View.GONE);
        addElementControls(root);
        LinearLayout stylePanel=new LinearLayout(this);stylePanel.setOrientation(1);stylePanel.setVisibility(View.GONE);
        root.addView(button("Fonts and clock styles",()->stylePanel.setVisibility(stylePanel.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE)));
        root.addView(stylePanel);addFontControls(stylePanel);
        LinearLayout advanced=new LinearLayout(this);advanced.setOrientation(1);advanced.setVisibility(View.GONE);
        Button advancedToggle=button("Advanced / setup",()->advanced.setVisibility(advanced.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        root.addView(advancedToggle);root.addView(advanced);
        advanced.addView(button("Save 466 × 466 PNG",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("image/png");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"aolon-face.png");startActivityForResult(i,SAVE);}));
        advanced.addView(button("Open official Aolon app",this::openCompanion));
        advanced.addView(text("The PNG is a background, not a watch-face binary. Import it manually if your companion app offers photo dials. Use the original verified template to generate a custom dial below.",14,MUTED));
        advanced.addView(text("Watch face file inspector",25,WHITE));
        advanced.addView(text("Checks the 24-byte header, payload length, 466 × 466 dimensions and CRC32. A passing file is not proof that installation is safe.",14,MUTED));
        advanced.addView(button("Inspect .bin watch face",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,BIN);}));
        advanced.addView(text("Bluetooth explorer",25,WHITE)); advanced.addView(text("Discover services and run the firmware/dial queries before installing. Experimental watch face transfer only; never firmware.",14,MUTED));
        advanced.addView(button("Scan nearby BLE devices",()->{if(!quickPending)startScan();})); advanced.addView(button("Stop scan / disconnect",this::requestDisconnect));
        advanced.addView(button("Test GTR 3 protocol",()->{if(!quickPending)startProbe();}));
        advanced.addView(button("Query watch face capabilities",()->{if(!quickPending)queryDial();}));
        advanced.addView(text("Manual watch face installer",25,WHITE));
        advanced.addView(text("Only the two original GTR 3 samples are accepted. Installing may erase the current downloadable dial; use the official Aolon app to restore it if needed.",14,MUTED));
        advanced.addView(button("Select original .bin watch face",()->{if(!quickPending)pickDial();}));
        advanced.addView(text("Custom background: select original 22308001.bin, choose a photo or preset above, then generate. Drag and edit hour, minute, date, weekday and steps above. The original thumbnail remains unchanged. Generate again after every design change.",14,MUTED));
        advanced.addView(button("Generate custom watch face",()->{if(!quickPending)generateCustomDial();}));
        advanced.addView(button("Export generated .bin",this::exportCustomDial));
        selectedDialView=text("No file selected.",14,MUTED);advanced.addView(selectedDialView);
        installDialButton=button("Install Watch Face (experimental)",this::confirmDialInstall);
        advanced.addView(installDialButton);installDialButton.setEnabled(false);
        deviceRows=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,names){@Override public void notifyDataSetChanged(){super.notifyDataSetChanged();watchRows.removeAllViews();watchRows.setVisibility(names.isEmpty()?View.GONE:View.VISIBLE);for(int i=0;i<names.size();i++){final int n=i;watchRows.addView(button(names.get(i),()->connect(n)));}}};
        advanced.addView(button("Forget saved watch",()->{
            if(transferBusy()||quickPending)return;
            prefs().edit().remove("verifiedWatch").apply();updateSetupInfo();
            setStatus("Saved watch cleared. Next upload will ask you to select a watch.");
        }));
        reportView=text("No service report yet.",12,MUTED); reportView.setTextIsSelectable(true);advanced.addView(reportView);
        advanced.addView(button("Copy service report",()->{if(report.length()==0){setStatus("No report to copy.");return;} ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("BLE service report",report.toString()));setStatus("Service report copied.");}));
        BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE); adapter=manager==null?null:manager.getAdapter();restoreTemplate();updateSetupInfo();
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(5),0,dp(5));return t;}
    private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PANEL));b.setOnClickListener(v->r.run());return b;}
    private void setStatus(String s){status.setText(s);}
    private void openCompanion(){if(transferBusy()||quickPending){setStatus("Upload active. Do not open Aolon until it finishes.");return;}Intent i=getPackageManager().getLaunchIntentForPackage("com.yc.aolon");if(i==null)i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.yc.aolon"));try{startActivity(i);}catch(ActivityNotFoundException e){Toast.makeText(this,"Open Aolon manually.",Toast.LENGTH_LONG).show();}}
    private void paintBackground(Canvas c){Paint p=new Paint(3); if(background!=null){float scale=Math.max(466f/background.getWidth(),466f/background.getHeight());float w=background.getWidth()*scale,h=background.getHeight()*scale;c.drawBitmap(background,null,new RectF((466-w)/2,(466-h)/2,(466+w)/2,(466+h)/2),p);return;}
        int[][] colors={{0xff090d14,0xff273445},{0xff061b2c,0xff087c88},{0xff200b1d,0xffa43b32}};p.setShader(new RadialGradient(233,165,340,colors[preset][1],colors[preset][0],Shader.TileMode.CLAMP));c.drawRect(0,0,466,466,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0x6679e2ca);for(int i=0;i<60;i++){double a=i*Math.PI/30;float r=i%5==0?192:207;c.drawLine(233+(float)Math.sin(a)*r,233+(float)Math.cos(a)*r,233+(float)Math.sin(a)*218,233+(float)Math.cos(a)*218,p);} }
    private Bitmap render(){Bitmap b=Bitmap.createBitmap(466,466,Bitmap.Config.ARGB_8888);paintBackground(new Canvas(b));return b;}
    private class FaceView extends View {
        final Paint p=new Paint(3);
        boolean dragging=false;
        float dragDx,dragDy;
        FaceView(){super(MainActivity.this);setContentDescription("Watch face preview. Select an element and drag it, or use the sliders.");setClickable(true);}
        private float displaySize(){return Math.min(getWidth(),getHeight())-dp(12);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            float size=displaySize();if(size<=0)return;
            c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/466,size/466);
            Path clip=new Path();clip.addCircle(233,233,231,Path.Direction.CW);c.clipPath(clip);
            paintBackground(c);
            if(sample){
                p.setTypeface(Typeface.create("sans-serif-bold",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);
                for(int i=0;i<ElementLayout.COUNT;i++){
                    ElementLayout.Element e=elements[i];
                    if(e.hidden)continue;
                    p.setTypeface(i<2&&clockTypeface!=null?clockTypeface:Typeface.create("sans-serif-bold",Typeface.NORMAL));
                    p.setColor(elementPreviewColor(i,e));
                    p.setTextSize((i==ElementLayout.HOUR||i==ElementLayout.MINUTE?66f:24f)*e.scale/100f);
                    if(i==ElementLayout.DATE){
                        int sep=ElementLayout.scaled(22,e.scale);
                        drawCentered(c,"12",e.x-sep,e.y,p);drawCentered(c,"26",e.x+sep,e.y,p);
                    }else{
                        String[] values={"10","08","","SAT","0"};
                        drawCentered(c,values[i],e.x,e.y,p);
                    }
                }
                ElementLayout.Element e=elements[selectedElement];
                int hw=ElementLayout.halfWidth(selectedElement,e),hh=ElementLayout.halfHeight(selectedElement,e);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);
                p.setColor(0x5579e2ca);c.drawLine(233,0,233,466,p);c.drawLine(0,233,466,233,p);
                p.setColor(MINT);p.setStrokeWidth(2f);
                p.setPathEffect(new DashPathEffect(new float[]{6,4},0));
                c.drawRect(e.x-hw,e.y-hh,e.x+hw,e.y+hh,p);
                p.setPathEffect(null);p.setStyle(Paint.Style.FILL);
            }
            c.restore();
        }
        private void drawCentered(Canvas c,String value,float x,float y,Paint paint){
            c.drawText(value,x,y-(paint.ascent()+paint.descent())/2,paint);
        }
        @Override public boolean performClick(){super.performClick();return true;}
        @Override public boolean onTouchEvent(MotionEvent event){
            float size=displaySize();
            if(size<=0||!sample)return false;
            float x=(event.getX()-(getWidth()-size)/2)*466/size;
            float y=(event.getY()-(getHeight()-size)/2)*466/size;
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(transferBusy())return false;
                    if((x-233)*(x-233)+(y-233)*(y-233)>233*233)return false;
                    int best=-1;double distance=Double.POSITIVE_INFINITY;
                    for(int i=0;i<ElementLayout.COUNT;i++){
                        ElementLayout.Element e=elements[i];
                        if(e.hidden&&i!=selectedElement)continue;
                        if(Math.abs(x-e.x)>ElementLayout.halfWidth(i,e)+10||
                            Math.abs(y-e.y)>ElementLayout.halfHeight(i,e)+10)continue;
                        double d=Math.hypot(x-e.x,y-e.y);
                        if(d<distance){distance=d;best=i;}
                    }
                    if(best<0)return false;
                    selectElement(best);
                    dragDx=elements[best].x-x;dragDy=elements[best].y-y;
                    dragging=true;getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if(!dragging)return false;
                    if(transferBusy())return true;
                    int nx=Math.round(x+dragDx),ny=Math.round(y+dragDy);
                    if(Math.abs(nx-233)<=6)nx=233;if(Math.abs(ny-233)<=6)ny=233;
                    changeElement(elements[selectedElement].position(nx,ny));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if(!dragging)return false;
                    dragging=false;getParent().requestDisallowInterceptTouchEvent(false);
                    if(event.getActionMasked()==MotionEvent.ACTION_UP)performClick();
                    return true;
                default:return dragging;
            }
        }
    }
    private int elementPreviewColor(int i,ElementLayout.Element e){
        if(e.rgb==ElementLayout.ORIGINAL)
            return i==ElementLayout.HOUR?0xffff9900:i==ElementLayout.MINUTE?0xff00bfff:0xffffc000;
        int r=(e.rgb>>>11)&31,g=(e.rgb>>>5)&63,b=e.rgb&31;
        return 0xff000000|((r*255/31)<<16)|((g*255/63)<<8)|(b*255/31);
    }
    private ElementLayout.Element[] currentLayout(){return elements.clone();}
    private void validateCurrentDesign()throws Exception{
        FontDial.validate(customBase,generatedBackground,selectedDial,generatedLayout,generatedFontMasks);
    }
    private void invalidateGeneratedDesign(){
        if(quickPending)cancelQuick("Design changed. Tap Upload to watch again.");
        if(generatedSelected){
            generatedSelected=false;selectedDial=null;selectedDialId=0;
            generatedBackground=null;generatedLayout=null;generatedFontMasks=null;
            if(selectedDialView!=null)selectedDialView.setText("Design changed. Generate custom watch face again.");
            if(transferView!=null&&!transferBusy())transferView.setText("Regenerate before installing.");
            refreshInstall();
        }
    }
    private void selectElement(int i){selectedElement=i;syncElementControls();}
    private void changeElement(ElementLayout.Element e){
        if(transferBusy()){syncElementControls();return;}
        e=ElementLayout.clamp(selectedElement,e);
        ElementLayout.Element old=elements[selectedElement];
        if(old.x!=e.x||old.y!=e.y||old.scale!=e.scale||old.rgb!=e.rgb||old.hidden!=e.hidden){
            elements[selectedElement]=e;invalidateGeneratedDesign();
        }
        syncElementControls();
    }
    private void syncElementControls(){
        face.invalidate();
        if(elementInfo==null||elementXBar==null||elementYBar==null||elementScaleBar==null||elementHidden==null)return;
        syncingControls=true;
        ElementLayout.Element e=elements[selectedElement];
        elementXBar.setProgress(e.x);elementYBar.setProgress(e.y);elementScaleBar.setProgress(e.scale-75);
        elementHidden.setChecked(e.hidden);
        for(int i=0;i<elementButtons.length;i++)if(elementButtons[i]!=null)
            elementButtons[i].setTextColor(i==selectedElement?MINT:WHITE);
        boolean fits=ElementLayout.fitsCircle(selectedElement,e);
        elementInfo.setText(ElementLayout.NAMES[selectedElement]+" • X "+e.x+", Y "+e.y+" • "+e.scale+"% • "+(e.rgb==ElementLayout.ORIGINAL?"Original color":String.format(Locale.US,"#%06X",elementPreviewColor(selectedElement,e)&0xffffff))+
            (e.hidden?" • Hidden":"")+(fits||e.hidden?"":"\nMay be clipped by the circular display."));
        elementInfo.setTextColor(fits||e.hidden?MUTED:0xffffa060);
        syncingControls=false;
    }
    private SeekBar elementSlider(LinearLayout root,String title,int max,java.util.function.IntConsumer action){
        root.addView(text(title,14,WHITE));SeekBar bar=new SeekBar(this);bar.setMax(max);root.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onProgressChanged(SeekBar b,int progress,boolean user){
                if(user&&!syncingControls)action.accept(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar b){}
            @Override public void onStopTrackingTouch(SeekBar b){}
        });return bar;
    }
    private void addElementControls(LinearLayout root){
        root.addView(text("Element designer (v0.9)",23,WHITE));
        root.addView(text("Choose or tap an element, drag it in the preview, or use the sliders. Date moves month and day together. Weekday and steps are separate. Center snapping and guides are shown in the preview only.",14,MUTED));
        for(int start=0;start<ElementLayout.COUNT;start+=3){
            LinearLayout line=new LinearLayout(this);root.addView(line);
            for(int i=start;i<Math.min(start+3,ElementLayout.COUNT);i++){
                final int n=i;Button b=button(ElementLayout.NAMES[i],()->selectElement(n));elementButtons[i]=b;
                line.addView(b,new LinearLayout.LayoutParams(0,-2,1));
            }
        }
        elementInfo=text("",14,MUTED);root.addView(elementInfo);
        elementXBar=elementSlider(root,"Horizontal position (X)",466,v->changeElement(elements[selectedElement].position(v,elements[selectedElement].y)));
        elementYBar=elementSlider(root,"Vertical position (Y)",466,v->changeElement(elements[selectedElement].position(elements[selectedElement].x,v)));
        elementScaleBar=elementSlider(root,"Element size (75–125%)",50,v->changeElement(elements[selectedElement].size(v+75)));
        root.addView(text("Element color",14,WHITE));
        String[] labels={"Original","White","Amber","Cyan","Mint","Red","Yellow"};
        int[] colors={-1,0xffffffff,0xffff9900,0xff00bfff,0xff79e2ca,0xffff4040,0xffffe044};
        for(int start=0;start<labels.length;start+=3){
            LinearLayout line=new LinearLayout(this);root.addView(line);
            for(int i=start;i<Math.min(start+3,labels.length);i++){
                final int n=i;Button b=button(labels[i],()->changeElement(elements[selectedElement].color(n==0?ElementLayout.ORIGINAL:ElementLayout.rgb565(colors[n]))));
                if(n!=0)b.setTextColor(colors[n]);
                line.addView(b,new LinearLayout.LayoutParams(0,-2,1));
            }
        }
        elementHidden=new CheckBox(this);elementHidden.setText("Hide selected element (experimental)");
        elementHidden.setTextColor(WHITE);root.addView(elementHidden);
        elementHidden.setOnCheckedChangeListener((v,b)->{if(!syncingControls)changeElement(elements[selectedElement].visibility(b));});
        root.addView(button("Reset selected element",()->changeElement(ElementLayout.defaults()[selectedElement])));
        root.addView(button("Reset all elements",()->{
            if(transferBusy())return;
            elements=ElementLayout.defaults();invalidateGeneratedDesign();syncElementControls();
        }));
        syncElementControls();
    }

    private void chooseClockFont(Typeface font,String name){
        if(transferBusy())return;
        clockTypeface=font;clockFontName=name;
        fontInfo.setText("Clock font: "+clockFontName);
        invalidateGeneratedDesign();face.invalidate();
    }
    private void clockPreset(boolean horizontal,int scale){
        if(transferBusy())return;
        elements[0]=ElementLayout.clamp(0,elements[0].size(scale).position(horizontal?176:233,horizontal?154:150).visibility(false));
        elements[1]=ElementLayout.clamp(1,elements[1].size(scale).position(horizontal?290:233,horizontal?154:230).visibility(false));
        invalidateGeneratedDesign();syncElementControls();
    }
    private void addFontControls(LinearLayout root){
        root.addView(text("Clock fonts and styles (experimental)",23,WHITE));
        root.addView(text("Replaces the ten live hour/minute digit frames. Other symbols, date, weekday and steps remain as designed. Horizontal style places two live digit groups side by side (no added colon).",14,MUTED));
        fontInfo=text("Clock font: Original",14,MINT);root.addView(fontInfo);
        String[] names={"Original","Thin","Regular","Bold","Serif","Mono"};
        Typeface[] fonts={null,Typeface.create("sans-serif-thin",Typeface.NORMAL),
            Typeface.create("sans-serif",Typeface.NORMAL),Typeface.create("sans-serif",Typeface.BOLD),
            Typeface.SERIF,Typeface.MONOSPACE};
        for(int start=0;start<names.length;start+=3){
            LinearLayout line=new LinearLayout(this);root.addView(line);
            for(int i=start;i<Math.min(start+3,names.length);i++){
                final int n=i;
                line.addView(button(names[i],()->chooseClockFont(fonts[n],names[n])),new LinearLayout.LayoutParams(0,-2,1));
            }
        }
        root.addView(button("Import .ttf / .otf clock font",()->{
            if(transferBusy())return;
            Intent in=new Intent(Intent.ACTION_OPEN_DOCUMENT);in.setType("*/*");
            in.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(in,PICK_FONT);
        }));
        LinearLayout styles=new LinearLayout(this);root.addView(styles);
        styles.addView(button("Horizontal",()->clockPreset(true,100)),new LinearLayout.LayoutParams(0,-2,1));
        styles.addView(button("Stacked",()->clockPreset(false,100)),new LinearLayout.LayoutParams(0,-2,1));
        styles.addView(button("Minimal",()->clockPreset(true,75)),new LinearLayout.LayoutParams(0,-2,1));
        root.addView(text("Analog hands and 12/24-hour switching are not supported by this template editor.",13,MUTED));
    }
    private void importClockFont(Uri uri)throws Exception{
        File temp=File.createTempFile("clock-font-",".font",getCacheDir());
        try{
            try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
                if(in==null)throw new IOException("Cannot read font");
                byte[] buf=new byte[8192];int count=0,n;
                while((n=in.read(buf))!=-1){
                    if(n==0)continue;
                    count+=n;if(count>8*1024*1024)throw new IOException("Font exceeds 8 MB");
                    out.write(buf,0,n);
                }
                if(count<12)throw new IOException("Font is too short");
            }
            try(DataInputStream in=new DataInputStream(new FileInputStream(temp))){
                int magic=in.readInt();
                if(magic!=0x00010000&&magic!=0x4f54544f&&magic!=0x74727565)
                    throw new IOException("Select a valid TTF or OTF file");
            }
            Typeface tf=Typeface.createFromFile(temp);
            // Check the actual render path before changing the selected font.
            renderDigits(tf,elements[0]);renderDigits(tf,elements[1]);
            chooseClockFont(tf,"Imported font");
        }finally{temp.delete();}
    }
    private byte[] renderDigits(Typeface typeface,ElementLayout.Element element)throws IOException{
        int w=FontDial.width(element),h=FontDial.height(element);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(typeface);paint.setColor(0xffffffff);paint.setTextSize(100f);
        Rect bounds=new Rect();
        int maxW=1,maxH=1;
        for(int d=0;d<10;d++){
            String digit=String.valueOf(d);
            if(!paint.hasGlyph(digit))throw new IOException("Font missing digit "+d);
            paint.getTextBounds(digit,0,1,bounds);
            maxW=Math.max(maxW,bounds.width());maxH=Math.max(maxH,bounds.height());
        }
        paint.setTextSize(100f*Math.min((w-4f)/maxW,(h-8f)/maxH));
        byte[] mask=new byte[10*w*h];
        Bitmap bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        try{
            Canvas canvas=new Canvas(bmp);int[] pixels=new int[w*h];
            for(int d=0;d<10;d++){
                String digit=String.valueOf(d);
                bmp.eraseColor(Color.TRANSPARENT);
                paint.getTextBounds(digit,0,1,bounds);
                canvas.drawText(digit,(w-bounds.width())/2f-bounds.left,(h-bounds.height())/2f-bounds.top,paint);
                bmp.getPixels(pixels,0,w,0,0,w,h);
                boolean ink=false;
                for(int i=0;i<pixels.length;i++){int a=pixels[i]>>>24;mask[d*w*h+i]=(byte)a;if(a>127)ink=true;}
                if(!ink)throw new IOException("Font digit is empty or too thin: "+d);
            }
        }finally{bmp.recycle();}
        return mask;
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==BT_ON){if(result==RESULT_OK){if(quickPending)quickConnectOrScan();else startScan();}else if(quickPending)cancelQuick("Bluetooth was not enabled.");return;}if(result!=RESULT_OK||data==null||data.getData()==null){if(req==SELECT_DIAL&&quickPending)cancelQuick("Template selection cancelled.");return;}Uri uri=data.getData();try{if(req==SAVE_CUSTOM){if(!generatedSelected||selectedDial==null||customBase==null)throw new IOException("Generate a custom dial first");validateCurrentDesign();try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Cannot save");out.write(selectedDial);}Toast.makeText(this,"Custom BIN saved",Toast.LENGTH_LONG).show();return;}if(req==PICK_FONT){if(!transferBusy())importClockFont(uri);return;}if(req==SELECT_DIAL){loadDial(uri);if(quickPending){if(customBase==null)cancelQuick("Choose the verified original 22308001.bin.");else quickGenerateAndConnect();}return;}if(req==BIN){inspectBin(uri);return;}if(req==PHOTO){if(transferBusy())return;BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Unsupported image");o.inJustDecodeBounds=false;o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1800)o.inSampleSize*=2;try(InputStream in=getContentResolver().openInputStream(uri)){Bitmap b=BitmapFactory.decodeStream(in,null,o);if(b==null)throw new IOException("Unsupported image");background=b;face.invalidate();invalidateGeneratedDesign();}}else if(req==SAVE){try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null||!render().compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Unable to save");}Toast.makeText(this,"Background saved",Toast.LENGTH_LONG).show();}}catch(Exception e){Toast.makeText(this,"Image error: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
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
    private void startScan(){if(transferBusy()){setStatus("Transfer active. Do not scan until it finishes.");return;}if(adapter==null){setStatus("Bluetooth is unavailable.");return;}if(!permitted()){requestPermissions(Build.VERSION.SDK_INT>=31?new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT}:new String[]{Manifest.permission.ACCESS_FINE_LOCATION},BT_PERMS);return;}try{if(!adapter.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),BT_ON);return;}stopScan("");resetGattForQuick();devices.clear();names.clear();deviceRows.notifyDataSetChanged();scanner=adapter.getBluetoothLeScanner();if(scanner==null){if(quickPending)cancelQuick("BLE scanner unavailable.");else setStatus("BLE scanner unavailable.");return;}scanner.startScan(callback);scanning=true;setStatus("Scanning for 12 seconds…");handler.postDelayed(scanTimeout,12000);}catch(Exception e){if(quickPending)cancelQuick("Scan error: "+e.getMessage());else setStatus("Scan error: "+e.getMessage());}}
    private final ScanCallback callback=new ScanCallback(){@Override public void onScanResult(int t,ScanResult result){runOnUiThread(()->{if(!scanning)return;BluetoothDevice d=result.getDevice();String key=d.getAddress();if(devices.containsKey(key))return;String name=result.getScanRecord()==null?null:result.getScanRecord().getDeviceName();if(name==null)name=d.getName();if(quickPending&&!isGtrName(name))return;devices.put(key,d);names.add((name==null?"Unnamed BLE device":name)+" • "+key);deviceRows.notifyDataSetChanged();});}@Override public void onScanFailed(int error){runOnUiThread(()->{if(quickPending)cancelQuick("Scan failed: "+error);else stopScan("Scan failed: "+error);});}};
    private void stopScan(String message){handler.removeCallbacks(scanTimeout);if(scanning&&scanner!=null){try{scanner.stopScan(callback);}catch(Exception ignored){}}scanning=false;if(!message.isEmpty()&&status!=null)setStatus(message);}
    private void connect(int index){
        if(transferBusy()||!permitted())return;
        if(index<0||index>=devices.size())return;
        BluetoothDevice d=new ArrayList<>(devices.values()).get(index);
        if(quickPending){
            String label=names.get(index);
            if(!isGtrName(label)){setStatus("Select your named Aolon GTR 3.");return;}
        }
        connectDevice(d);
    }
    private void connectDevice(BluetoothDevice d){
        stopScan("");if(watchRows!=null)watchRows.setVisibility(View.GONE);
        resetGattForQuick();
        setStatus("Connecting to watch…");
        try{
            gatt=d.connectGatt(this,false,gattCallback,BluetoothDevice.TRANSPORT_LE);
            if(gatt==null){if(quickPending)cancelQuick("Could not connect.");else setStatus("Could not connect.");return;}
            handler.postDelayed(gattTimeout,20000);
        }catch(Exception e){if(quickPending)cancelQuick("Connection error: "+e.getMessage());else setStatus("Connection error: "+e.getMessage());}
    }
    private final BluetoothGattCallback gattCallback=new BluetoothGattCallback(){@Override public void onConnectionStateChange(BluetoothGatt g,int code,int state){runOnUiThread(()->{if(g!=gatt)return;if(code==BluetoothGatt.GATT_SUCCESS&&state==BluetoothProfile.STATE_CONNECTED){setStatus("Connected. Discovering services…");try{if(!g.discoverServices()){closeGatt();setStatus("Service discovery could not start.");}}catch(Exception e){closeGatt();setStatus("Discovery failed.");}}else{closeGatt();setStatus("Disconnected (status "+code+").");}});}@Override public void onServicesDiscovered(BluetoothGatt g,int code){runOnUiThread(()->{if(g!=gatt)return;handler.removeCallbacks(gattTimeout);if(code!=BluetoothGatt.GATT_SUCCESS){closeGatt();setStatus("Service discovery failed: "+code);return;}report.setLength(0);report.append("BLE GATT service report (device address omitted)\n");for(BluetoothGattService service:g.getServices()){report.append("Service ").append(service.getUuid()).append('\n');for(BluetoothGattCharacteristic ch:service.getCharacteristics()){report.append("  Characteristic ").append(ch.getUuid()).append(" properties=0x").append(Integer.toHexString(ch.getProperties())).append('\n');for(BluetoothGattDescriptor desc:ch.getDescriptors())report.append("    Descriptor ").append(desc.getUuid()).append('\n');}}reportView.setText(report.toString());gattReady=true;setStatus("Connected to watch. Services discovered successfully.");if(quickPending)startProbe();});}
        @Override public void onMtuChanged(BluetoothGatt g,int mtu,int code){
            runOnUiThread(()->{if(g!=gatt||probeStage!=1)return;
                negotiatedMtu=code==BluetoothGatt.GATT_SUCCESS?mtu:23;
                probeLog("MTU: "+mtu+" (status "+code+")");
                subscribeProbe(g,2);
            });
        }
        @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int code){
            final UUID id=d.getCharacteristic().getUuid();
            runOnUiThread(()->{
                if(g!=gatt||(probeStage!=2&&probeStage!=3))return;
                if(!id.equals(shortUuid(probeStage==2?0x33f2:0x34f2)))return;
                if(code!=BluetoothGatt.GATT_SUCCESS){failProbe("CCCD write failed: "+code);return;}
                probeLog("Notifications enabled: "+id);
                if(probeStage==2)subscribeProbe(g,3);else sendVersionProbe(g);
            });
        }
        @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int code){
            final UUID id=c.getUuid();
            runOnUiThread(()->{
                if(g!=gatt)return;
                if(uploader!=null&&uploader.active()){
                    if(id.equals(shortUuid(0x33f1)))uploader.written(false,code==BluetoothGatt.GATT_SUCCESS);
                    else if(id.equals(shortUuid(0x34f1)))uploader.written(true,code==BluetoothGatt.GATT_SUCCESS);
                    return;
                }
                if(!id.equals(shortUuid(0x33f1)))return;
                if(probeStage==7||probeStage==8&&!dialQueryWritten){
                    if(code!=BluetoothGatt.GATT_SUCCESS){failProbe("Dial query write failed: "+code);return;}
                    dialQueryWritten=true;if(probeStage==8)handler.removeCallbacks(probeTimeout);probeLog("26 01 write acknowledged.");refreshInstall();onCapabilitiesReady();
                    return;
                }
                if(probeStage!=4)return;
                if(code!=BluetoothGatt.GATT_SUCCESS){failProbe("A1 write failed: "+code);return;}
                probeStage=5;probeLog("A1 write acknowledged; waiting for firmware reply.");finishFirmwareProbe();
            });
        }
        @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){
            byte[] value=c.getValue();if(value!=null)receiveVersionProbe(g,c.getUuid(),value.clone());
        }
        @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){
            if(value!=null)receiveVersionProbe(g,c.getUuid(),value.clone());
        }
    };
    private static UUID shortUuid(int value){
        return UUID.fromString(String.format(Locale.US,"0000%04x-0000-1000-8000-00805f9b34fb",value));
    }
    private BluetoothGattCharacteristic probeChar(BluetoothGatt g,int service,int characteristic){
        BluetoothGattService s=g.getService(shortUuid(service));
        return s==null?null:s.getCharacteristic(shortUuid(characteristic));
    }
    private void probeLog(String line){
        report.append(line).append('\n');reportView.setText(report.toString());
    }
    private void failProbe(String reason){
        probeLog(reason);closeGatt();setStatus("Protocol test failed. Reconnect to try again.");
    }
    private void startProbe(){
        if(!permitted()||gatt==null||!gattReady){setStatus("Connect to GTR 3 first.");return;}
        if(probeStage!=0){setStatus("Test already started. Reconnect to repeat it.");return;}
        try{
            String name=gatt.getDevice().getName();
            String normalized=name==null?"":name.toUpperCase(Locale.US).replace(" ","");
            if(!normalized.contains("AOLON")||!normalized.contains("GTR3")){
                if(quickPending)cancelQuick("Select the named Aolon GTR 3. Nothing uploaded.");
                else setStatus("Select the named Aolon GTR 3 device first.");return;
            }
            probeTx=probeChar(gatt,0x55ff,0x33f1);
            BluetoothGattCharacteristic rx=probeChar(gatt,0x55ff,0x33f2);
            BluetoothGattCharacteristic dataRx=probeChar(gatt,0x56ff,0x34f2);
            if(probeTx==null||rx==null||dataRx==null||
                    (probeTx.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE)==0){
                if(quickPending)cancelQuick("Required GTR 3 command channels missing. Nothing uploaded.");
                else setStatus("Required GTR 3 command channels are missing.");return;
            }
            probeLog("\nProtocol test: firmware query only; no watch face or firmware files.");
            probeStage=1;setStatus("Testing Bluetooth protocol...");
            handler.postDelayed(probeTimeout,20000);
            if(!gatt.requestMtu(247)){
                probeLog("MTU request not started; using existing MTU.");
                subscribeProbe(gatt,2);
            }
        }catch(Exception e){failProbe("Probe error: "+e.getMessage());}
    }
    @SuppressWarnings("deprecation")
    private void subscribeProbe(BluetoothGatt g,int stage){
        probeStage=stage;
        try{
            BluetoothGattCharacteristic c=stage==2?probeChar(g,0x55ff,0x33f2):probeChar(g,0x56ff,0x34f2);
            BluetoothGattDescriptor d=c==null?null:c.getDescriptor(shortUuid(0x2902));
            if(d==null||(c.getProperties()&BluetoothGattCharacteristic.PROPERTY_NOTIFY)==0||
                    !g.setCharacteristicNotification(c,true)){
                failProbe("Cannot enable notifications.");return;
            }
            d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
            if(!g.writeDescriptor(d))failProbe("CCCD write could not start.");
        }catch(Exception e){failProbe("Notification setup error: "+e.getMessage());}
    }
    @SuppressWarnings("deprecation")
    private void sendVersionProbe(BluetoothGatt g){
        probeStage=4;
        try{
            probeTx.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            probeTx.setValue(new byte[]{(byte)0xa1});
            probeLog("TX 33F1: A1 (firmware-version query)");
            if(!g.writeCharacteristic(probeTx))failProbe("A1 write could not start.");
        }catch(Exception e){failProbe("A1 error: "+e.getMessage());}
    }
    private void receiveVersionProbe(BluetoothGatt g,UUID id,byte[] value){
        runOnUiThread(()->{
            if(g!=gatt)return;
            if(uploader!=null&&uploader.active()){
                if(id.equals(shortUuid(0x33f2))||id.equals(shortUuid(0x34f2)))uploader.notified(value);
                return;
            }
            if(probeStage==7&&(id.equals(shortUuid(0x33f2))||id.equals(shortUuid(0x34f2)))){
                receiveDial(id,value);
                return;
            }
            if((probeStage!=4&&probeStage!=5)||!id.equals(shortUuid(0x33f2))||
                    value.length<2||(value[0]&255)!=0xa1)return;
            StringBuilder hex=new StringBuilder(),ascii=new StringBuilder();
            for(int i=0;i<value.length;i++){
                int n=value[i]&255;hex.append(String.format(Locale.US,"%02X ",n));
                if(i>0&&n>=32&&n<=126)ascii.append((char)n);
            }
            probeLog("RX 33F2: "+hex.toString().trim());
            probeLog("Firmware text: "+ascii);
            boolean matches="AB503AV001161".contentEquals(ascii);
            firmwareReply=true;firmwareMatches=matches;finishFirmwareProbe();
        });
    }
    private void finishFirmwareProbe(){
        if(probeStage!=5||!firmwareReply)return;
        probeStage=firmwareMatches?6:9;handler.removeCallbacks(probeTimeout);
        if(!firmwareMatches){
            if(quickPending)cancelQuick("Firmware differs from the tested GTR 3. Nothing uploaded.");
            else setStatus("Firmware differs from tested GTR 3. Dial query disabled.");
            return;
        }
        setStatus("Firmware verified.");
        if(quickPending)queryDial();
        else setStatus("Firmware verified. Tap Query watch face capabilities.");
    }
    @SuppressWarnings("deprecation")
    private void queryDial(){
        if(!permitted()||gatt==null||!gattReady||probeStage!=6){
            setStatus("Connect and pass the firmware test first. Reconnect to repeat a dial query.");return;
        }
        try{
            probeStage=7;dialQueryWritten=false;
            probeLog("\nDial capability query only (no file transfer).");
            probeTx.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            probeTx.setValue(new byte[]{0x26,0x01});
            probeLog("TX 33F1: 26 01");
            setStatus("Waiting for dial configuration...");
            handler.postDelayed(probeTimeout,10000);
            if(!gatt.writeCharacteristic(probeTx))failProbe("Dial query could not start.");
        }catch(Exception e){failProbe("Dial query error: "+e.getMessage());}
    }
    private void receiveDial(UUID id,byte[] value){
        if(value.length==0||(value[0]&255)!=0x26)return;
        StringBuilder hex=new StringBuilder();
        for(byte b:value)hex.append(String.format(Locale.US,"%02X ",b&255));
        probeLog("RX "+(id.equals(shortUuid(0x33f2))?"33F2":"34F2")+": "+hex.toString().trim());
        if(value.length<2||(value[1]&255)!=1)return;
        if(dialQueryWritten)handler.removeCallbacks(probeTimeout);
        probeStage=8;
        if(value.length<16){
            if(quickPending)cancelQuick("Short dial reply; nothing uploaded.");else setStatus("Short dial reply. Copy the report for analysis.");return;
        }
        java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(value).order(java.nio.ByteOrder.BIG_ENDIAN);
        long dialId=Integer.toUnsignedLong(b.getInt(2));
        int w=Short.toUnsignedInt(b.getShort(6)),h=Short.toUnsignedInt(b.getShort(8));
        long maxBytes=Integer.toUnsignedLong(b.getInt(11));
        probeLog("Candidate dial number: "+dialId);
        probeLog("Candidate resolution: "+w+" x "+h);
        probeLog("Candidate screen type: "+(value[10]&255));
        probeLog("Candidate max data size: "+maxBytes+" bytes");
        probeLog("Candidate compatibility level: "+(value[15]&255));
        if(value.length>=18)probeLog("Candidate corner angle: "+(value[17]&255));
        dialCapacity=maxBytes;
        dialCompatible=value.length>=18&&w==466&&h==466&&maxBytes==1572864L&&
                (value[10]&255)==0&&(value[15]&255)==2&&negotiatedMtu==247;
        probeLog("Dial capability gate: "+(dialCompatible?"PASS":"FAIL")+" (experimental uploader).");
        setStatus(dialCompatible?"Dial capabilities verified. Select an original watch face.":"Unexpected dial capabilities. Installation disabled.");
        refreshInstall();onCapabilitiesReady();
    }

    private boolean transferBusy(){return uploader!=null&&uploader.active();}
    private void requestDisconnect(){
        if(quickPending){cancelQuick("Upload setup cancelled.");return;}
        if(!transferBusy()){stopScan("Stopped.");closeGatt();return;}
        new AlertDialog.Builder(this).setTitle("Interrupt transfer?")
            .setMessage("Stopping may leave the downloadable dial blank. Restore it with the official Aolon app.")
            .setNegativeButton("Continue transfer",null)
            .setPositiveButton("Disconnect",(d,w)->{stopScan("Stopped.");closeGatt();}).show();
    }
    private void refreshInstall(){
        if(quickButton!=null)quickButton.setEnabled(!quickPending&&!transferBusy());
        if(installDialButton!=null)installDialButton.setEnabled(
            !quickPending&&!transferBusy()&&uploader==null&&gattReady&&probeStage==8&&dialCompatible&&dialQueryWritten&&
            selectedDial!=null&&selectedDial.length<=dialCapacity);
    }
    private android.content.SharedPreferences prefs(){return getSharedPreferences("face-studio-setup",MODE_PRIVATE);}
    private File templateFile(){return new File(getFilesDir(),"original-22308001.bin");}
    private void saveTemplate(byte[] data){
        android.util.AtomicFile store=new android.util.AtomicFile(templateFile());
        FileOutputStream out=null;
        try{out=store.startWrite();out.write(data);store.finishWrite(out);}
        catch(Exception e){if(out!=null)store.failWrite(out);probeLog("Template cache unavailable: "+e.getMessage());}
    }
    private void restoreTemplate(){
        try{
            android.util.AtomicFile store=new android.util.AtomicFile(templateFile());
            if(!templateFile().exists())return;
            byte[] data=store.readFully();
            if(DialTransfer.validateOriginal(data)==22308001L)customBase=data;
        }catch(Exception e){customBase=null;}
    }
    private void updateSetupInfo(){
        if(setupInfo!=null)setupInfo.setText((customBase!=null?(templateFile().exists()?"Template saved":"Template loaded"):"Template required")+" • "+
            (prefs().contains("verifiedWatch")?"Watch remembered":"Choose watch on first upload"));
    }
    private static boolean isGtrName(String name){
        String n=name==null?"":name.toUpperCase(Locale.US).replace(" ","");
        return n.contains("AOLON")&&n.contains("GTR3");
    }
    private void requestQuickUpload(){
        if(quickPending||transferBusy())return;
        if(!prefs().getBoolean("uploadWarningAccepted",false)){
            new AlertDialog.Builder(this).setTitle("Upload to your watch")
                .setMessage("Upload replaces the downloadable watch face. Keep the watch charged and nearby, and close the official Aolon app. If interrupted, use the official app to restore the dial. Future taps on Upload to watch will install directly after compatibility checks.")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->{
                    prefs().edit().putBoolean("uploadWarningAccepted",true).apply();startQuickUpload();
                }).show();
        }else startQuickUpload();
    }
    private void startQuickUpload(){
        if(quickPending||transferBusy())return;
        stopScan("");closeGatt();quickPending=true;refreshInstall();
        transferProgress.setProgress(0);
        if(customBase==null)restoreTemplate();
        updateSetupInfo();
        if(customBase==null){
            setStatus("First setup: choose the original 22308001.bin.");
            pickDial();
        }else quickGenerateAndConnect();
    }
    private void quickGenerateAndConnect(){
        if(!quickPending)return;
        setStatus("Generating your watch face…");
        // Let the status paint before the existing synchronous encoder runs.
        handler.post(()->{
            if(!quickPending)return;
            generateCustomDial();
            if(!quickPending)return;
            if(!generatedSelected||selectedDial==null){cancelQuick("Generation failed; check the template and layout.");return;}
            handler.removeCallbacks(quickTimeout);handler.postDelayed(quickTimeout,120000);
            quickConnectOrScan();
        });
    }
    private void quickConnectOrScan(){
        if(!quickPending)return;
        if(adapter==null){cancelQuick("Bluetooth unavailable.");return;}
        if(!permitted()){
            requestPermissions(Build.VERSION.SDK_INT>=31?new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT}:new String[]{Manifest.permission.ACCESS_FINE_LOCATION},BT_PERMS);
            return;
        }
        try{
            if(!adapter.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),BT_ON);return;}
            String address=prefs().getString("verifiedWatch","");
            if(BluetoothAdapter.checkBluetoothAddress(address)){
                connectDevice(adapter.getRemoteDevice(address));return;
            }
            startScan();
            setStatus("First setup: select your Aolon GTR 3 from the results.");
        }catch(Exception e){cancelQuick("Bluetooth setup failed: "+e.getMessage());}
    }
    private void resetGattForQuick(){
        quickResetting=quickPending;
        try{closeGatt();}finally{quickResetting=false;}
    }
    private void cancelQuick(String message){
        quickPending=false;handler.removeCallbacks(quickTimeout);
        stopScan("");closeGatt();if(watchRows!=null)watchRows.setVisibility(View.GONE);
        setStatus(message);transferView.setText("No upload started. Tap Upload to watch to retry.");refreshInstall();
    }
    private void onCapabilitiesReady(){
        if(probeStage!=8||!dialQueryWritten)return;
        if(!dialCompatible){
            if(quickPending)cancelQuick("Watch capabilities did not match. Nothing uploaded.");
            return;
        }
        if(gatt==null||!permitted())return;
        try{
            if(!isGtrName(gatt.getDevice().getName())){
                if(quickPending)cancelQuick("Watch name did not match. Nothing uploaded.");return;
            }
            prefs().edit().putString("verifiedWatch",gatt.getDevice().getAddress()).apply();
            updateSetupInfo();
        }catch(Exception e){if(quickPending)cancelQuick("Unable to verify watch identity.");return;}
        if(!quickPending)return;
        if(!generatedSelected||selectedDial==null||selectedDial.length>dialCapacity){
            cancelQuick("Generated dial is missing or too large.");return;
        }
        quickPending=false;handler.removeCallbacks(quickTimeout);
        // Same checked transfer path as manual installation; no bypass.
        setStatus("Watch verified. Uploading your design…");
        beginDialInstall();refreshInstall();
        if(!transferBusy())setStatus("Upload did not start. Check Advanced diagnostics.");
    }
    private void pickDial(){
        if(transferBusy()){setStatus("Transfer active.");return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,SELECT_DIAL);
    }
    private void loadDial(Uri uri){
        selectedDial=null;selectedDialId=0;customBase=null;generatedSelected=false;generatedBackground=null;generatedLayout=null;generatedFontMasks=null;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Cannot open file");
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){
                if(n==0)continue;
                if(out.size()+n>1572864)throw new IOException("File exceeds dial limit");
                out.write(buf,0,n);
            }
            byte[] data=out.toByteArray();
            selectedDialId=DialTransfer.validateOriginal(data);
            selectedDial=data;
            if(selectedDialId==22308001L){
                customBase=data.clone();saveTemplate(data);
            }
            selectedDialView.setText(selectedDialId+".bin · "+data.length+" bytes · original SHA-256 verified");
            transferView.setText("File validated. Run both watch queries before installing.");
            transferProgress.setProgress(0);
        }catch(Exception e){
            selectedDialView.setText("File rejected: "+e.getMessage());
        }
        updateSetupInfo();refreshInstall();
    }
    private void generateCustomDial(){
        if(transferBusy()){setStatus("Transfer active.");return;}
        if(customBase==null){setStatus("Select the original 22308001.bin first.");return;}
        try{
            Bitmap bitmap=render();
            int[] pixels=new int[466*466];
            try{bitmap.getPixels(pixels,0,466,0,0,466,466);}finally{bitmap.recycle();}
            byte[] base=CustomDial.make(customBase,pixels);
            ElementLayout.Element[] settings=currentLayout();
            byte[][] masks=clockTypeface==null?null:new byte[][]{renderDigits(clockTypeface,settings[0]),renderDigits(clockTypeface,settings[1])};
            byte[] generated=FontDial.make(customBase,base,settings,masks);
            generatedBackground=base;generatedLayout=settings;generatedFontMasks=masks;
            selectedDial=generated;selectedDialId=22308001L;generatedSelected=true;
            selectedDialView.setText("Generated custom dial · "+generated.length+" bytes · structural checks passed");
            transferProgress.setProgress(0);
            transferView.setText("Custom background and live element layout ready. New clock fonts are experimental. Run both watch queries before installing.");
            refreshInstall();
            setStatus("Custom BIN generated. Live element layout and clock font updated.");
        }catch(Exception e){invalidateGeneratedDesign();setStatus("Custom generation failed: "+e.getMessage());}
    }
    private void exportCustomDial(){
        if(quickPending||transferBusy()||!generatedSelected||selectedDial==null){setStatus("Generate a custom dial first; no active upload.");return;}
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/octet-stream");
        i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"22308001-custom.bin");
        startActivityForResult(i,SAVE_CUSTOM);
    }
    private void confirmDialInstall(){
        if(!installDialButton.isEnabled()||transferBusy())return;
        final BluetoothGatt expected=gatt;
        final byte[] file=selectedDial;
        new AlertDialog.Builder(this).setTitle(generatedSelected?"Install generated custom watch face?":"Install original watch face?")
            .setMessage((generatedSelected?"Custom binary; independent element layout, resizing and visibility are experimental. ":"")+"Experimental transfer of "+selectedDialId+".bin. This can erase the current downloadable watch face. A failure may leave the dial blank. Keep the watch charged, nearby, and the official Aolon app closed. You may need that app to restore the face.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Install",(d,w)->{
                if(gatt==expected&&selectedDial==file&&installDialButton.isEnabled())beginDialInstall();
                else setStatus("Connection or file changed; reconnect and verify again.");
            }).show();
    }
    private void beginDialInstall(){
        if(!permitted()||gatt==null||!gattReady||probeStage!=8||!dialCompatible||!dialQueryWritten||negotiatedMtu!=247||
                selectedDial==null||selectedDial.length>dialCapacity||uploader!=null)return;
        final BluetoothGatt session=gatt;
        final BluetoothGattCharacteristic command=probeChar(session,0x55ff,0x33f1);
        final BluetoothGattCharacteristic data=probeChar(session,0x56ff,0x34f1);
        if(command==null||data==null||(command.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE)==0||
                (data.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)==0){
            setStatus("Required write channels missing; nothing sent.");return;
        }
        try{if(generatedSelected)validateCurrentDesign();else DialTransfer.validateOriginal(selectedDial);}catch(Exception e){setStatus("File check failed; nothing sent: "+e.getMessage());return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        uploader=new DialTransfer(selectedDial,negotiatedMtu,new DialTransfer.Host(){
            @Override public boolean write(boolean bulk,byte[] packet){
                if(gatt!=session||!permitted())return false;
                BluetoothGattCharacteristic c=bulk?data:command;
                try{
                    if(Build.VERSION.SDK_INT>=33){
                        return session.writeCharacteristic(c,packet,bulk?
                            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE:BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)==0;
                    }
                    c.setWriteType(bulk?BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE:BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
                    c.setValue(packet);
                    return session.writeCharacteristic(c);
                }catch(Exception e){probeLog("Write error: "+e.getMessage());return false;}
            }
            @Override public void armTimeout(long ms){
                handler.removeCallbacks(transferTimeout);handler.postDelayed(transferTimeout,ms);
            }
            @Override public void clearTimeout(){handler.removeCallbacks(transferTimeout);}
            @Override public void later(Runnable r,long ms){
                final DialTransfer owner=uploader;
                handler.postDelayed(()->{if(gatt==session&&uploader==owner&&owner!=null&&owner.active())r.run();},ms);
            }
            @Override public void log(String line){probeLog(line);}
            @Override public void progress(int percent,String message){
                transferProgress.setProgress(percent);transferView.setText(message);
            }
            @Override public void result(boolean ok,String message){
                transferView.setText(message);probeLog(message);
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                refreshInstall();
                if(!ok){closeGatt();setStatus("Transfer failed. Restore with Aolon if needed.");}
                else setStatus("Watch reported success. Check the display, then disconnect.");
            }
        });
        refreshInstall();
        probeLog("\nExperimental dial install: "+selectedDialId+".bin. No firmware commands.");
        uploader.start();
    }

    private void closeGatt(){
        if(!quickResetting){quickPending=false;handler.removeCallbacks(quickTimeout);}
        firmwareReply=false;firmwareMatches=false;
        handler.removeCallbacks(transferTimeout);
        if(uploader!=null&&uploader.active()){
            uploader.abandon();
            probeLog("Connection closed during transfer. The dial slot may be incomplete; restore via Aolon.");
            if(transferView!=null)transferView.setText("Interrupted. Restore the dial using the official Aolon app.");
        }
        uploader=null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        handler.removeCallbacks(gattTimeout);handler.removeCallbacks(probeTimeout);gattReady=false;probeStage=0;probeTx=null;
        dialCompatible=false;dialQueryWritten=false;dialCapacity=0;negotiatedMtu=23;refreshInstall();BluetoothGatt old=gatt;gatt=null;if(old!=null){try{old.disconnect();}catch(Exception ignored){}try{old.close();}catch(Exception ignored){}}}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);if(request==BT_PERMS){if(permitted()){if(quickPending)quickConnectOrScan();else startScan();}else if(quickPending)cancelQuick("Bluetooth permission is required.");else setStatus("Bluetooth permission is required to scan.");}}
    @Override protected void onDestroy(){stopScan("");closeGatt();handler.removeCallbacksAndMessages(null);super.onDestroy();}
}
