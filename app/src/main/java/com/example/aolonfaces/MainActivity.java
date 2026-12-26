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
    private final int BG=0xff0c1015, PANEL=0xff151b23, WHITE=0xffedf5ff, MUTED=0xffa8b4c0, MINT=0xff8ee6c7;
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
    private byte[] selectedDial, generatedDigest;
    private ElementLayout.Element[] generatedLayout;
    private Typeface clockTypeface=null;
    private String clockFontName="Classic";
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
    private static final int PHOTO=10, SAVE=11, BT_PERMS=12, BT_ON=13, BIN=14, SELECT_DIAL=15, SAVE_CUSTOM=16, PICK_FONT=17, EXPORT_HANDS=18;
    private final Runnable scanTimeout=()->stopScan(quickPending?"Select your GTR 3 below, or cancel and retry.":"Scan finished. Select your watch below.");
    private final Runnable gattTimeout=()->{ closeGatt(); setStatus("Connection timed out. Try closing the companion app first."); };
    private LinearLayout[] pages=new LinearLayout[4], tools=new LinearLayout[4];
    private Button[] navButtons=new Button[4], toolButtons=new Button[4];
    private ScrollView pageScroll, watchScroll;
    private LinearLayout galleryItems;
    private TextView pageTitle, designTitle;
    private Button cancelButton;
    private int pageIndex=1, toolIndex=0, designSerial=1;
    private Integer solidColor=null;
    private String designName="Untitled design";
    private AnalogDesign analog=AnalogDesign.defaults();
    private int selectedHand=0;
    private TextView modeInfo,analogInfo;
    private LinearLayout analogPanel,digitalFontPanel;
    private Button[] modeButtons=new Button[3],handButtons=new Button[3];
    private SeekBar handLength,handWidth,centerX,centerY;
    private Spinner handShape,handColor,markerType,markerColor;
    private CheckBox secondCheck,marksCheck,styleMarksCheck;
    private final CheckBox[] visibleDigits=new CheckBox[ElementLayout.COUNT],visibleHands=new CheckBox[3];
    private SeekBar markerRadiusBar,markerSizeBar;
    private TextView markerInfo;
    private boolean syncingAnalog=false;
    private Bitmap[] handBitmaps=new Bitmap[3];
    private AnalogDesign.Sprite[] handSprites=new AnalogDesign.Sprite[3];
    private final ArrayList<DesignSnapshot> sessionDesigns=new ArrayList<>();
    // In-memory snapshots only. Full persistent gallery is a later milestone.
    private static final class DesignSnapshot {
        final String name,fontName; final Bitmap photo; final int preset; final Integer solid;
        final ElementLayout.Element[] elements; final Typeface typeface; final boolean preview; final AnalogDesign analog;
        DesignSnapshot(String name,Bitmap photo,int preset,Integer solid,ElementLayout.Element[] elements,
                       Typeface typeface,String fontName,boolean preview,AnalogDesign analog){
            this.name=name;this.photo=photo;this.preset=preset;this.solid=solid;
            this.elements=elements.clone();this.typeface=typeface;this.fontName=fontName;this.preview=preview;this.analog=analog;
        }
    }
    private CheckBox previewCheck;
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        LinearLayout shell=column();shell.setBackgroundColor(BG);
        shell.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                         i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        setContentView(shell);
        LinearLayout header=column();header.setPadding(dp(16),dp(6),dp(16),dp(5));
        header.addView(text("AOLON  /  GTR 3    •    FACE STUDIO",12,MINT));
        pageTitle=text("Designer",25,WHITE);pageTitle.setTypeface(null,Typeface.BOLD);
        header.addView(pageTitle);shell.addView(header);
        pageScroll=new ScrollView(this);pageScroll.setFillViewport(true);pageScroll.setClipToPadding(false);
        shell.addView(pageScroll,new LinearLayout.LayoutParams(-1,0,1));
        android.widget.FrameLayout host=new android.widget.FrameLayout(this);
        pageScroll.addView(host,new ScrollView.LayoutParams(-1,-2));
        for(int i=0;i<pages.length;i++){
            pages[i]=column();pages[i].setPadding(dp(14),dp(2),dp(14),dp(12));
            host.addView(pages[i],new android.widget.FrameLayout.LayoutParams(-1,-2));
            pages[i].setVisibility(View.GONE);
        }
        buildGallery(pages[0]);
        buildDesigner(pages[1]);
        buildDevice(pages[2]);
        LinearLayout advanced=buildSettings(pages[3]);
        advanced.addView(button("Save 466 × 466 PNG",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("image/png");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"aolon-face.png");startActivityForResult(i,SAVE);}));
        advanced.addView(button("Open official Aolon app",this::openCompanion));
        advanced.addView(text("The PNG is a background, not a watch-face binary. Import it manually if your companion app offers photo dials. The native compiler builds all resources internally.",14,MUTED));
        advanced.addView(text("Watch face file inspector",25,WHITE));
        advanced.addView(text("Checks the 24-byte header, payload length, 466 × 466 dimensions and CRC32. A passing file is not proof that installation is safe.",14,MUTED));
        advanced.addView(button("Inspect .bin watch face",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,BIN);}));
        advanced.addView(text("Bluetooth explorer",25,WHITE)); advanced.addView(text("Discover services and run the firmware/dial queries before installing. Experimental watch face transfer only; never firmware.",14,MUTED));
        advanced.addView(button("Scan nearby BLE devices",()->{if(!quickPending)startScan();})); advanced.addView(button("Stop scan / disconnect",this::requestDisconnect));
        advanced.addView(button("Test GTR 3 protocol",()->{if(!quickPending)startProbe();}));
        advanced.addView(button("Query watch face capabilities",()->{if(!quickPending)queryDial();}));
        advanced.addView(text("Manual watch face installer",25,WHITE));
        advanced.addView(text("Optional manual import accepts only the two verified original GTR 3 samples. Installing may erase the current downloadable dial; use the official Aolon app to restore it if needed.",14,MUTED));
        advanced.addView(button("Select original .bin watch face",()->{if(!quickPending)pickDial();}));
        advanced.addView(text("Native compiler: choose a background and edit the elements in Designer. No original BIN is needed. Generate again after every design change. Thumbnail support is experimental.",14,MUTED));
        advanced.addView(button("Generate custom watch face",()->{if(!quickPending)generateCustomDial();}));
        advanced.addView(button("Export generated .bin",this::exportCustomDial));
        selectedDialView=text("No file selected.",14,MUTED);advanced.addView(selectedDialView);
        installDialButton=button("Install Watch Face (experimental)",this::confirmDialInstall);
        advanced.addView(installDialButton);installDialButton.setEnabled(false);
        reportView=text("No service report yet.",12,MUTED); reportView.setTextIsSelectable(true);advanced.addView(reportView);
        advanced.addView(button("Copy service report",()->{if(report.length()==0){setStatus("No report to copy.");return;} ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("BLE service report",report.toString()));setStatus("Service report copied.");}));


        // A shared transfer footer keeps progress, first-use scan results, and
        // cancellation visible irrespective of the selected tab.
        LinearLayout footer=column();footer.setBackgroundColor(PANEL);
        footer.setPadding(dp(14),dp(5),dp(14),dp(5));shell.addView(footer);
        status=text("Ready to design.",13,MINT);status.setMaxLines(3);footer.addView(status);
        transferView=text("First use: choose your watch. Later uploads need only one tap.",12,MUTED);
        transferView.setMaxLines(3);footer.addView(transferView);
        transferProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        transferProgress.setMax(100);footer.addView(transferProgress,new LinearLayout.LayoutParams(-1,dp(5)));
        watchScroll=new ScrollView(this);watchScroll.setFillViewport(false);
        watchRows=column();watchScroll.addView(watchRows);footer.addView(watchScroll,new LinearLayout.LayoutParams(-1,dp(116)));
        watchRows.setVisibility(View.GONE);watchScroll.setVisibility(View.GONE);
        LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER_VERTICAL);
        footer.addView(actions);
        quickButton=button("Upload to watch",this::requestQuickUpload);
        quickButton.setTextColor(0xff10241e);quickButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(MINT));
        actions.addView(quickButton,new LinearLayout.LayoutParams(0,dp(52),1));
        cancelButton=button("Cancel",this::requestDisconnect);
        actions.addView(cancelButton,new LinearLayout.LayoutParams(dp(92),dp(52)));
        cancelButton.setVisibility(View.GONE);

        LinearLayout nav=new LinearLayout(this);nav.setBackgroundColor(BG);
        nav.setPadding(dp(6),dp(3),dp(6),dp(3));shell.addView(nav);
        String[] titles={"Gallery","Designer","Device","Settings"};
        for(int i=0;i<titles.length;i++){
            final int index=i;
            navButtons[i]=compactButton(titles[i],()->showPage(index));
            nav.addView(navButtons[i],new LinearLayout.LayoutParams(0,dp(48),1));
        }
        deviceRows=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,names){
            @Override public void notifyDataSetChanged(){
                super.notifyDataSetChanged();watchRows.removeAllViews();
                for(int i=0;i<names.size();i++){final int n=i;watchRows.addView(button(names.get(i),()->connect(n)));}
                watchRows.setVisibility(names.isEmpty()?View.GONE:View.VISIBLE);updateWatchList();
            }
        };
        BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
        adapter=manager==null?null:manager.getAdapter();
        new android.util.AtomicFile(new File(getFilesDir(),"original-22308001.bin")).delete();
        updateSetupInfo();showPage(1);showTool(0);refreshInstall();
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private android.graphics.drawable.GradientDrawable rounded(int color,int radius){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private LinearLayout panel(LinearLayout parent){
        LinearLayout l=column();l.setPadding(dp(12),dp(8),dp(12),dp(10));
        l.setBackground(rounded(PANEL,14));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(8);parent.addView(l,lp);return l;
    }
    private Button compactButton(String label,Runnable action){
        Button b=button(label,action);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setPadding(dp(2),0,dp(2),0);b.setTextSize(12);b.setSingleLine(true);return b;
    }
    private void showPage(int index){
        pageIndex=index;
        String[] titles={"My designs","Designer","My watch","Settings"};
        for(int i=0;i<pages.length;i++){
            pages[i].setVisibility(i==index?View.VISIBLE:View.GONE);
            if(navButtons[i]!=null){
                navButtons[i].setTextColor(i==index?MINT:MUTED);
                navButtons[i].setBackgroundTintList(android.content.res.ColorStateList.valueOf(i==index?0xff203831:BG));
                navButtons[i].setSelected(i==index);
            }
        }
        pageTitle.setText(titles[index]);
        if(index==0)refreshGallery();
        if(quickButton!=null)quickButton.setVisibility(index==1||index==2?View.VISIBLE:View.GONE);
        pageScroll.scrollTo(0,0);
    }
    private void showTool(int index){
        toolIndex=index;
        for(int i=0;i<tools.length;i++){
            tools[i].setVisibility(i==index?View.VISIBLE:View.GONE);
            toolButtons[i].setTextColor(i==index?MINT:MUTED);
            toolButtons[i].setBackgroundTintList(android.content.res.ColorStateList.valueOf(i==index?0xff203831:PANEL));
            toolButtons[i].setSelected(i==index);
        }
    }
    private boolean canEdit(){
        if(transferBusy()||quickPending){setStatus("Finish or cancel the current upload first.");return false;}
        return true;
    }
    private void buildDesigner(LinearLayout root){
        LinearLayout nameRow=new LinearLayout(this);nameRow.setGravity(Gravity.CENTER_VERTICAL);
        designTitle=text(designName,17,WHITE);nameRow.addView(designTitle,new LinearLayout.LayoutParams(0,-2,1));
        nameRow.addView(compactButton("Save",this::saveDesign),new LinearLayout.LayoutParams(dp(64),dp(44)));
        root.addView(nameRow);
        modeInfo=text("466 × 466  •  Digital  •  Native compiler",12,MUTED);root.addView(modeInfo);
        face=new FaceView();face.setBackground(rounded(0xff090c10,16));
        int previewHeight=Math.min(290,Math.max(210,(int)(getResources().getDisplayMetrics().heightPixels/
                getResources().getDisplayMetrics().density/3)));
        root.addView(face,new LinearLayout.LayoutParams(-1,dp(previewHeight)));
        root.addView(text("Tap or drag an element in the preview.",12,MUTED));
        LinearLayout tabs=new LinearLayout(this);root.addView(tabs);
        String[] titles={"Background","Clock","Elements","Styles"};
        for(int i=0;i<titles.length;i++){
            final int n=i;toolButtons[i]=compactButton(titles[i],()->showTool(n));
            tabs.addView(toolButtons[i],new LinearLayout.LayoutParams(0,dp(48),1));
        }
        for(int i=0;i<tools.length;i++)tools[i]=panel(root);

        LinearLayout bg=tools[0];bg.addView(text("Background",19,WHITE));
        bg.addView(button("Choose a photo",()->{
            if(!canEdit())return;
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PHOTO);
        }));
        bg.addView(text("Presets",13,MUTED));LinearLayout presets=new LinearLayout(this);bg.addView(presets);
        String[] labels={"Midnight","Ocean","Ember"};
        for(int i=0;i<labels.length;i++){
            final int n=i;presets.addView(compactButton(labels[i],()->{
                if(!canEdit())return;preset=n;background=null;solidColor=null;face.invalidate();invalidateGeneratedDesign();
            }),new LinearLayout.LayoutParams(0,dp(48),1));
        }
        bg.addView(text("Solid colors",13,MUTED));
        int[] colors={0xff111917,0xff000000,0xff142a45,0xff471b24,0xff57472b,0xffddd7c8};
        String[] colorNames={"Forest","Black","Navy","Wine","Bronze","Ivory"};
        for(int start=0;start<colors.length;start+=3){
            LinearLayout row=new LinearLayout(this);bg.addView(row);
            for(int i=start;i<Math.min(start+3,colors.length);i++){
                final int n=i;Button b=compactButton(colorNames[i],()->{
                    if(!canEdit())return;solidColor=colors[n];background=null;face.invalidate();invalidateGeneratedDesign();
                });
                b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(colors[i]));
                b.setTextColor(i==5?0xff111917:WHITE);row.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));
            }
        }
        bg.addView(text("Photos are center-cropped to the watch display.",12,MUTED));
        addAnalogControls(tools[1]);
        addElementControls(tools[2]);
        LinearLayout styles=tools[3];addMarkerControls(styles);styles.addView(text("Clock layouts",19,WHITE));
        styles.addView(button("Horizontal",()->{if(canEdit())clockPreset(true,100);}));
        styles.addView(button("Stacked",()->{if(canEdit())clockPreset(false,100);}));
        styles.addView(button("Minimal",()->{if(canEdit())clockPreset(true,75);}));
        styles.addView(text("Digital layouts keep the clock live on the watch. Adjust digital elements in Elements.",13,MUTED));
        previewCheck=new CheckBox(this);previewCheck.setText("Show live-element preview");
        previewCheck.setTextColor(WHITE);previewCheck.setChecked(sample);
        previewCheck.setOnCheckedChangeListener((v,b)->{sample=b;face.invalidate();});styles.addView(previewCheck);
        styles.addView(button("Reset all elements",()->{
            if(!canEdit())return;elements=ElementLayout.defaults();invalidateGeneratedDesign();syncElementControls();
        }));
    }
    private void buildGallery(LinearLayout root){
        root.addView(text("Design workspace",18,WHITE));
        root.addView(text("Save and reopen designs during this session. Designs are not stored after the app closes.",13,MUTED));
        root.addView(button("New design",()->{
            if(!canEdit())return;
            new AlertDialog.Builder(this).setTitle("Start a new design?")
                .setMessage("Unsaved changes to the current design will be replaced.")
                .setNegativeButton("Cancel",null).setPositiveButton("New design",(d,w)->{
                    if(!canEdit())return;
                    background=null;solidColor=null;preset=0;elements=ElementLayout.defaults();
                    selectedElement=0;clockTypeface=null;clockFontName="Classic";sample=true;analog=AnalogDesign.defaults();
                    designName="Untitled design";restoreEditorState();showPage(1);showTool(0);
                }).show();
        }));
        galleryItems=column();root.addView(galleryItems);
    }
    private void saveDesign(){
        if(!canEdit())return;
        if(sessionDesigns.size()>=6){setStatus("Session gallery is full. Delete a design first (maximum 6).");return;}
        final EditText name=new EditText(this);name.setSingleLine(true);
        name.setText(designName.equals("Untitled design")?"Design "+designSerial:designName);
        new AlertDialog.Builder(this).setTitle("Save session copy").setView(name)
            .setMessage("This copy is available until the app is closed.")
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
                if(!canEdit()||sessionDesigns.size()>=6)return;
                String n=name.getText().toString().trim();
                if(n.isEmpty())n="Design "+designSerial;
                if(n.length()>60)n=n.substring(0,60);
                designSerial++;
                sessionDesigns.add(new DesignSnapshot(n,background,preset,solidColor,elements,clockTypeface,clockFontName,sample,analog));
                designName=n;designTitle.setText(n);setStatus("Design saved in session gallery.");
            }).show();
    }
    private void restoreEditorState(){
        invalidateGeneratedDesign();designTitle.setText(designName);
        fontInfo.setText("Clock font: "+clockFontName);
        previewCheck.setChecked(sample);syncElementControls();syncAnalogControls();
        if(status!=null)setStatus(analog.mode==AnalogDesign.DIGITAL?"Digital design ready.":"Analog/Hybrid experimental upload ready.");
    }
    private void refreshGallery(){
        galleryItems.removeAllViews();
        if(sessionDesigns.isEmpty()){galleryItems.addView(text("No saved designs. Use Save in Designer to create a session copy.",14,MUTED));return;}
        for(DesignSnapshot design:new ArrayList<>(sessionDesigns)){
            LinearLayout card=panel(galleryItems);card.addView(text(design.name,17,WHITE));
            card.addView(text(design.fontName+"  •  "+AnalogDesign.MODES[design.analog.mode]+"  •  466 × 466",12,MUTED));
            LinearLayout row=new LinearLayout(this);card.addView(row);
            row.addView(button("Open",()->{
                if(!canEdit())return;
                background=design.photo;preset=design.preset;solidColor=design.solid;
                elements=design.elements.clone();clockTypeface=design.typeface;clockFontName=design.fontName;
                sample=design.preview;selectedElement=0;designName=design.name;analog=design.analog;
                restoreEditorState();showPage(1);
            }),new LinearLayout.LayoutParams(0,-2,1));
            row.addView(button("Delete",()->{
                if(!canEdit())return;
                new AlertDialog.Builder(this).setTitle("Delete session copy?")
                    .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{
                        sessionDesigns.remove(design);refreshGallery();
                    }).show();
            }),new LinearLayout.LayoutParams(0,-2,1));
        }
    }
    private void buildDevice(LinearLayout root){
        LinearLayout card=panel(root);
        card.addView(text("Aolon GTR 3",23,WHITE));card.addView(text("466 × 466 circular display",14,MUTED));
        setupInfo=text("",13,MINT);card.addView(setupInfo);
        card.addView(text("Upload automatically connects, verifies the firmware and sends the current design. First use may ask you to select your watch.",14,MUTED));
        card.addView(button("Find nearby watches",()->{if(!quickPending&&!transferBusy())startScan();}));
        card.addView(button("Disconnect / stop scan",this::requestDisconnect));
        card.addView(button("Forget saved watch",()->{
            if(!canEdit())return;prefs().edit().remove("verifiedWatch").apply();updateSetupInfo();
            setStatus("Saved watch cleared. Next upload will ask you to select a watch.");
        }));
        root.addView(text("Use Settings for manual protocol diagnostics and transfer logs.",13,MUTED));
    }
    private LinearLayout buildSettings(LinearLayout root){
        LinearLayout general=panel(root);general.addView(text("Face Studio v0.9.3",20,WHITE));
        general.addView(text("Standalone digital compiler",14,MINT));
        general.addView(text("No original BIN is required. Digital, Analog and Hybrid uploads are supported; watch-side analog rotation remains experimental.",14,MUTED));
        LinearLayout advanced=panel(root);advanced.setVisibility(View.GONE);
        // Put the toggle before its panel.
        Button toggle=button("Advanced diagnostics",()->advanced.setVisibility(advanced.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        root.addView(toggle,root.indexOfChild(advanced));
        return advanced;
    }
    private void updateWatchList(){
        if(watchScroll!=null&&watchRows!=null)watchScroll.setVisibility(watchRows.getVisibility());
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(5),0,dp(5));return t;}
    private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PANEL));b.setOnClickListener(v->r.run());return b;}
    private void setStatus(String s){status.setText(s);}
    private void openCompanion(){if(transferBusy()||quickPending){setStatus("Upload active. Do not open Aolon until it finishes.");return;}Intent i=getPackageManager().getLaunchIntentForPackage("com.yc.aolon");if(i==null)i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.yc.aolon"));try{startActivity(i);}catch(ActivityNotFoundException e){Toast.makeText(this,"Open Aolon manually.",Toast.LENGTH_LONG).show();}}
    private void paintBackground(Canvas c){Paint p=new Paint(3); if(solidColor!=null){c.drawColor(solidColor);return;} if(background!=null){float scale=Math.max(466f/background.getWidth(),466f/background.getHeight());float w=background.getWidth()*scale,h=background.getHeight()*scale;c.drawBitmap(background,null,new RectF((466-w)/2,(466-h)/2,(466+w)/2,(466+h)/2),p);return;}
        int[][] colors={{0xff090d14,0xff273445},{0xff061b2c,0xff087c88},{0xff200b1d,0xffa43b32}};p.setShader(new RadialGradient(233,165,340,colors[preset][1],colors[preset][0],Shader.TileMode.CLAMP));c.drawRect(0,0,466,466,p);p.setShader(null); }
    private Bitmap render(){Bitmap b=Bitmap.createBitmap(466,466,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);paintBackground(c);paintDialMarkers(c);return b;}
    private void paintDialMarkers(Canvas c){
        Paint p=new Paint(3);p.setColor(analog.markerColor);p.setTextAlign(Paint.Align.CENTER);
        DialMarks.draw(analog,new DialMarks.Sink(){
            public void line(float x1,float y1,float x2,float y2,float width){
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);c.drawLine(x1,y1,x2,y2,p);
            }
            public void dot(float x,float y,float radius){
                p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,radius,p);
            }
            public void polygon(float[] xy){
                p.setStyle(Paint.Style.FILL);Path path=new Path();path.moveTo(xy[0],xy[1]);
                for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
                path.close();c.drawPath(path,p);
            }
            public void ring(float radius,float width){
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);c.drawCircle(233,233,radius,p);
            }
            public void label(String value,float x,float y,float size,boolean serif){
                p.setStyle(Paint.Style.FILL);p.setTypeface(serif?Typeface.SERIF:Typeface.DEFAULT);
                p.setTextSize(size);c.drawText(value,x,y-(p.ascent()+p.descent())/2,p);
            }
        });
    }
    private void refreshHandSprites(){
        for(int i=0;i<3;i++){
            AnalogDesign.Sprite sprite=AnalogDesign.rasterize(analog.hand(i));
            if(handBitmaps[i]!=null)handBitmaps[i].recycle();
            handSprites[i]=sprite;
            handBitmaps[i]=Bitmap.createBitmap(sprite.pixels,sprite.width,sprite.height,Bitmap.Config.ARGB_8888);
            handBitmaps[i].setDensity(Bitmap.DENSITY_NONE);
        }
    }
    private void paintHands(Canvas c){
        if(analog.mode==AnalogDesign.DIGITAL)return;
        if(handBitmaps[0]==null)refreshHandSprites();
        Calendar time=Calendar.getInstance();Paint p=new Paint(3);
        for(int i=0;i<3;i++){
            if(!analog.handVisible(i))continue;
            AnalogDesign.Sprite sprite=handSprites[i];
            c.save();c.translate(analog.cx,analog.cy);
            c.rotate(AnalogDesign.angle(i,time.get(Calendar.HOUR_OF_DAY),time.get(Calendar.MINUTE),time.get(Calendar.SECOND)));
            c.drawBitmap(handBitmaps[i],-sprite.pivotX,-sprite.pivotY,p);c.restore();
        }
    }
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
            paintBackground(c);paintDialMarkers(c);
            if(sample){
                p.setTypeface(Typeface.create("sans-serif-bold",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);
                for(int i=0;i<ElementLayout.COUNT;i++){
                    ElementLayout.Element e=elements[i];
                    if(e.hidden||(analog.mode==AnalogDesign.ANALOG&&i<2))continue;
                    p.setTypeface(i<2&&clockTypeface!=null?clockTypeface:Typeface.create("sans-serif-bold",Typeface.NORMAL));
                    p.setColor(elementPreviewColor(i,e));
                    p.setTextSize((i==ElementLayout.HOUR||i==ElementLayout.MINUTE?66f:24f)*e.scale/100f);
                    if(i==ElementLayout.DATE){
                        int sep=ElementLayout.scaled(22,e.scale);
                        drawCentered(c,"12",e.x-sep,e.y,p);drawCentered(c,"26",e.x+sep,e.y,p);
                    }else{
                        String[] values={"10","08","","SAT","0"};
                        if(analog.mode==AnalogDesign.HYBRID&&i<2){
                            Calendar now=Calendar.getInstance();
                            values[i]=String.format(Locale.US,"%02d",now.get(i==0?Calendar.HOUR_OF_DAY:Calendar.MINUTE));
                        }
                        drawCentered(c,values[i],e.x,e.y,p);
                    }
                }
                if(toolIndex==2&&!elements[selectedElement].hidden&&!(analog.mode==AnalogDesign.ANALOG&&selectedElement<2)){
                ElementLayout.Element e=elements[selectedElement];
                int hw=ElementLayout.halfWidth(selectedElement,e),hh=ElementLayout.halfHeight(selectedElement,e);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);
                p.setColor(0x5579e2ca);c.drawLine(233,0,233,466,p);c.drawLine(0,233,466,233,p);
                p.setColor(MINT);p.setStrokeWidth(2f);
                p.setPathEffect(new DashPathEffect(new float[]{6,4},0));
                c.drawRect(e.x-hw,e.y-hh,e.x+hw,e.y+hh,p);
                p.setPathEffect(null);p.setStyle(Paint.Style.FILL);
                }
                paintHands(c);
                if(analog.mode!=AnalogDesign.DIGITAL)postInvalidateDelayed(1000);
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
                        if(e.hidden||(analog.mode==AnalogDesign.ANALOG&&i<2))continue;
                        if(Math.abs(x-e.x)>ElementLayout.halfWidth(i,e)+10||
                            Math.abs(y-e.y)>ElementLayout.halfHeight(i,e)+10)continue;
                        double d=Math.hypot(x-e.x,y-e.y);
                        if(d<distance){distance=d;best=i;}
                    }
                    if(best<0)return false;
                    selectElement(best);showTool(2);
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
        AnalogDial.validateExact(selectedDial,generatedLayout,analog,generatedDigest);
    }
    private void invalidateGeneratedDesign(){
        if(quickPending)cancelQuick("Design changed. Tap Upload to watch again.");
        if(generatedSelected){
            generatedSelected=false;selectedDial=null;selectedDialId=0;
            generatedDigest=null;generatedLayout=null;
            if(selectedDialView!=null)selectedDialView.setText("Design changed. Generate custom watch face again.");
            if(transferView!=null&&!transferBusy())transferView.setText("Regenerate before installing.");
            refreshInstall();
        }
    }
    private void selectElement(int i){selectedElement=i;syncElementControls();}
    private void changeElement(ElementLayout.Element e){
        if(!canEdit()||(analog.mode==AnalogDesign.ANALOG&&selectedElement<2)){syncElementControls();return;}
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
        if(analog.mode==AnalogDesign.ANALOG&&selectedElement<2)selectedElement=ElementLayout.DATE;
        ElementLayout.Element e=elements[selectedElement];
        elementXBar.setProgress(e.x);elementYBar.setProgress(e.y);elementScaleBar.setProgress(e.scale-75);
        elementHidden.setChecked(e.hidden);
        elementHidden.setEnabled(!(analog.mode==AnalogDesign.ANALOG&&selectedElement<2));
        syncVisibility();
        for(int i=0;i<elementButtons.length;i++)if(elementButtons[i]!=null){
            elementButtons[i].setEnabled(analog.mode!=AnalogDesign.ANALOG||i>=2);
            elementButtons[i].setTextColor(i==selectedElement?MINT:WHITE);
        }
        boolean fits=ElementLayout.fitsCircle(selectedElement,e);
        elementInfo.setText(ElementLayout.NAMES[selectedElement]+" • X "+e.x+", Y "+e.y+" • "+e.scale+"% • "+(e.rgb==ElementLayout.ORIGINAL?"Original color":String.format(Locale.US,"#%06X",elementPreviewColor(selectedElement,e)&0xffffff))+
            (e.hidden?" • Hidden":"")+(fits||e.hidden?"":"\nMay be clipped by the circular display."));
        elementInfo.setTextColor(fits||e.hidden?MUTED:0xffffa060);
        syncingControls=false;
    }
    private void syncVisibility(){
        boolean before=syncingControls;syncingControls=true;
        try{
            for(int i=0;i<visibleDigits.length;i++)if(visibleDigits[i]!=null){
                boolean available=analog.mode!=AnalogDesign.ANALOG||i>=2;
                visibleDigits[i].setEnabled(available);
                visibleDigits[i].setChecked(available&&!elements[i].hidden);
            }
            for(int i=0;i<visibleHands.length;i++)if(visibleHands[i]!=null){
                visibleHands[i].setEnabled(analog.mode!=AnalogDesign.DIGITAL);
                visibleHands[i].setChecked(analog.handVisible(i));
            }
            if(marksCheck!=null)marksCheck.setChecked(analog.markersVisible());
            if(styleMarksCheck!=null)styleMarksCheck.setChecked(analog.markersVisible());
        }finally{syncingControls=before;}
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
        root.addView(text("Visible on watch",19,WHITE));
        root.addView(text("Tick only what you want. Unchecked items are hidden on the uploaded face. Clock mode controls which time elements are available.",13,MUTED));
        String[] names={"Digital hour","Digital minute","Date (month/day)","Weekday","Steps"};
        for(int i=0;i<ElementLayout.COUNT;i++){
            final int n=i;CheckBox check=new CheckBox(this);check.setText(names[i]);check.setTextColor(WHITE);
            visibleDigits[i]=check;root.addView(check);
            check.setOnCheckedChangeListener((v,b)->{
                if(syncingControls||syncingAnalog)return;
                if(!canEdit()||(analog.mode==AnalogDesign.ANALOG&&n<2)){syncElementControls();return;}
                if(elements[n].hidden==b){elements[n]=elements[n].visibility(!b);invalidateGeneratedDesign();}
                syncElementControls();
            });
        }
        for(int i=0;i<3;i++){
            final int n=i;CheckBox check=new CheckBox(this);check.setText("Analog "+AnalogDesign.HANDS[i].toLowerCase(Locale.US)+" hand");check.setTextColor(WHITE);
            visibleHands[i]=check;root.addView(check);
            check.setOnCheckedChangeListener((v,b)->{
                if(!syncingControls&&!syncingAnalog&&analog.mode!=AnalogDesign.DIGITAL&&b!=analog.handSelected(n))analogChanged(analog.handVisible(n,b));
            });
        }
        marksCheck=new CheckBox(this);marksCheck.setText("Dial marks");marksCheck.setTextColor(WHITE);root.addView(marksCheck);
        marksCheck.setOnCheckedChangeListener((v,b)->{
            if(syncingControls||syncingAnalog)return;
            AnalogDesign next=analog.showMarkers(b);
            if(b&&next.markers==0)next=next.markers(1);
            analogChanged(next);
        });
        root.addView(button("Dial mark styles",()->showTool(3)));
        root.addView(button("Hide all optional elements",()->{
            if(!canEdit())return;
            for(int i=0;i<elements.length;i++)elements[i]=elements[i].visibility(true);
            AnalogDesign next=analog.showMarkers(false);
            for(int i=0;i<3;i++)next=next.handVisible(i,false);
            analogChanged(next);syncElementControls();
        }));
        root.addView(text("Edit element",19,WHITE));
        root.addView(text("Select an element to move, resize, recolor or hide.",13,MUTED));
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
        elementHidden=new CheckBox(this);elementHidden.setText("Hide selected element");
        elementHidden.setTextColor(WHITE);root.addView(elementHidden);
        elementHidden.setOnCheckedChangeListener((v,b)->{if(!syncingControls)changeElement(elements[selectedElement].visibility(b));});
        root.addView(button("Reset selected element",()->changeElement(ElementLayout.defaults()[selectedElement])));
        root.addView(button("Reset all elements",()->{
            if(!canEdit())return;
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
        elements[0]=ElementLayout.clamp(0,elements[0].size(scale).position(horizontal?176:233,horizontal?154:150));
        elements[1]=ElementLayout.clamp(1,elements[1].size(scale).position(horizontal?290:233,horizontal?154:230));
        invalidateGeneratedDesign();syncElementControls();
    }
    private void analogChanged(AnalogDesign design){
        if(!canEdit()){syncAnalogControls();return;}
        analog=design;
        if(analog.mode==AnalogDesign.ANALOG&&selectedElement<2)selectedElement=ElementLayout.DATE;
        invalidateGeneratedDesign();syncAnalogControls();syncElementControls();
        if(status!=null)setStatus(analog.mode==AnalogDesign.DIGITAL?"Digital design ready. Upload with one tap.":
            "Analog design ready. Experimental watch upload available.");
    }
    private SeekBar analogSlider(LinearLayout root,String title,int max,java.util.function.IntConsumer action){
        root.addView(text(title,14,WHITE));SeekBar bar=new SeekBar(this);bar.setMax(max);root.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onProgressChanged(SeekBar b,int value,boolean user){if(user&&!syncingAnalog)action.accept(value);}
            @Override public void onStartTrackingTouch(SeekBar b){}
            @Override public void onStopTrackingTouch(SeekBar b){}
        });
        return bar;
    }
    private Spinner analogSpinner(LinearLayout root,String title,String[] options,java.util.function.IntConsumer action){
        root.addView(text(title,14,WHITE));Spinner sp=new Spinner(this);
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,options);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sp.setAdapter(a);root.addView(sp);
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){
                if(!syncingAnalog&&analogPanel!=null&&secondCheck!=null&&sp.getSelectedItemPosition()==pos)action.accept(pos);
            }
            @Override public void onNothingSelected(AdapterView<?> parent){}
        });
        return sp;
    }
    private static int colorIndex(int argb){
        for(int i=0;i<AnalogDesign.COLORS.length;i++)if(AnalogDesign.COLORS[i]==argb)return i;
        return 0;
    }
    private void addAnalogControls(LinearLayout root){
        root.addView(text("Clock type",19,WHITE));
        LinearLayout modes=new LinearLayout(this);root.addView(modes);
        for(int i=0;i<3;i++){
            final int n=i;modeButtons[i]=compactButton(AnalogDesign.MODES[i],()->{
                if(analog.mode!=n)analogChanged(analog.mode(n));
            });
            modes.addView(modeButtons[i],new LinearLayout.LayoutParams(0,dp(48),1));
        }
        root.addView(text("Analog and Hybrid uploads are experimental. Start with default hands and keep a known working dial for recovery.",13,MUTED));
        digitalFontPanel=column();root.addView(digitalFontPanel);addFontControls(digitalFontPanel);
        String[] colors={"White","Gold","Mint","Coral","Blue","Black","Silver","Red","Amber","Purple","Turquoise","Lime"};
        analogPanel=column();root.addView(analogPanel);
        analogPanel.addView(text("Analog hands",19,WHITE));
        LinearLayout handRow=new LinearLayout(this);analogPanel.addView(handRow);
        for(int i=0;i<3;i++){
            final int n=i;handButtons[i]=compactButton(AnalogDesign.HANDS[i],()->{selectedHand=n;syncAnalogControls();});
            handRow.addView(handButtons[i],new LinearLayout.LayoutParams(0,dp(48),1));
        }
        analogInfo=text("",14,MINT);analogPanel.addView(analogInfo);
        handLength=analogSlider(analogPanel,"Hand length",100,v->analogChanged(analog.hand(selectedHand,analog.hand(selectedHand).length(AnalogDesign.LENGTH_MIN[selectedHand]+v))));
        handWidth=analogSlider(analogPanel,"Hand width",28,v->analogChanged(analog.hand(selectedHand,analog.hand(selectedHand).width(v+2))));
        handShape=analogSpinner(analogPanel,"Hand shape",AnalogDesign.SHAPES,n->{if(n!=analog.hand(selectedHand).shape)analogChanged(analog.hand(selectedHand,analog.hand(selectedHand).shape(n)));});
        handColor=analogSpinner(analogPanel,"Hand color",colors,n->{if(AnalogDesign.COLORS[n]!=analog.hand(selectedHand).color)analogChanged(analog.hand(selectedHand,analog.hand(selectedHand).color(AnalogDesign.COLORS[n])));});
        centerX=analogSlider(analogPanel,"Pivot X",80,v->analogChanged(analog.center(v+193,analog.cy)));
        centerY=analogSlider(analogPanel,"Pivot Y",80,v->analogChanged(analog.center(analog.cx,v+193)));
        secondCheck=new CheckBox(this);secondCheck.setText("Show selected hand");secondCheck.setTextColor(WHITE);analogPanel.addView(secondCheck);
        secondCheck.setOnCheckedChangeListener((v,b)->{if(!syncingAnalog&&b!=analog.handSelected(selectedHand))analogChanged(analog.handVisible(selectedHand,b));});
        analogPanel.addView(button("Reset analog hands",()->{
            AnalogDesign defaults=AnalogDesign.defaults(),next=analog.center(233,233);
            for(int i=0;i<3;i++)next=next.hand(i,defaults.hand(i));
            analogChanged(next);
        }));
        analogPanel.addView(button("Export hand assets (ZIP)",()->{
            if(!canEdit())return;
            Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("application/zip");
            intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,"aolon-analog-assets.zip");
            startActivityForResult(intent,EXPORT_HANDS);
        }));
        analogPanel.addView(text("Exports transparent PNG hands and pivot metadata for development. This ZIP is not a watch face BIN.",13,MUTED));
        syncAnalogControls();
    }
    private void addMarkerControls(LinearLayout root){
        root.addView(text("Dial marks",19,WHITE));
        root.addView(text("Choose a style, color, ring radius and mark size. These are drawn on your photo, solid color or gradient and included in the generated BIN.",13,MUTED));
        styleMarksCheck=new CheckBox(this);styleMarksCheck.setText("Show dial marks");styleMarksCheck.setTextColor(WHITE);root.addView(styleMarksCheck);
        styleMarksCheck.setOnCheckedChangeListener((v,b)->{
            if(syncingControls||syncingAnalog)return;
            AnalogDesign next=analog.showMarkers(b);
            if(b&&next.markers==0)next=next.markers(1);
            analogChanged(next);
        });
        markerType=analogSpinner(root,"Mark style",AnalogDesign.MARKERS,n->{
            if(n!=analog.markers)analogChanged(analog.markers(n).showMarkers(n!=0));
        });
        markerColor=analogSpinner(root,"Mark color",new String[]{"White","Gold","Mint","Coral","Blue","Black","Silver","Red","Amber","Purple","Turquoise","Lime"},n->{
            if(AnalogDesign.COLORS[n]!=analog.markerColor)analogChanged(analog.markerColor(AnalogDesign.COLORS[n]));
        });
        markerRadiusBar=analogSlider(root,"Ring radius",AnalogDesign.MARKER_MAX_RADIUS-AnalogDesign.MARKER_MIN_RADIUS,
            v->analogChanged(analog.markerRadius(v+AnalogDesign.MARKER_MIN_RADIUS)));
        markerSizeBar=analogSlider(root,"Mark size",AnalogDesign.MARKER_MAX_SIZE-AnalogDesign.MARKER_MIN_SIZE,
            v->analogChanged(analog.markerSize(v+AnalogDesign.MARKER_MIN_SIZE)));
        markerInfo=text("",13,MUTED);root.addView(markerInfo);
        syncAnalogControls();
    }
    private void syncAnalogControls(){
        if(analogPanel==null||handLength==null||secondCheck==null)return;
        syncingAnalog=true;
        try{
            for(int i=0;i<3;i++){
                modeButtons[i].setTextColor(i==analog.mode?MINT:MUTED);
                modeButtons[i].setSelected(i==analog.mode);
                handButtons[i].setTextColor(i==selectedHand?MINT:MUTED);
                handButtons[i].setSelected(i==selectedHand);
            }
            analogPanel.setVisibility(analog.mode==AnalogDesign.DIGITAL?View.GONE:View.VISIBLE);
            digitalFontPanel.setVisibility(analog.mode==AnalogDesign.ANALOG?View.GONE:View.VISIBLE);
            if(markerType!=null)markerType.setSelection(analog.markers);
            if(markerColor!=null)markerColor.setSelection(colorIndex(analog.markerColor));
            if(markerRadiusBar!=null)markerRadiusBar.setProgress(analog.markerRadius-AnalogDesign.MARKER_MIN_RADIUS);
            if(markerSizeBar!=null)markerSizeBar.setProgress(analog.markerSize-AnalogDesign.MARKER_MIN_SIZE);
            if(markerInfo!=null)markerInfo.setText((analog.markersVisible()?"Visible":"Hidden")+" • Radius "+analog.markerRadius+" px • Size "+analog.markerSize+"%");
            syncVisibility();
            AnalogDesign.Hand h=analog.hand(selectedHand);
            handLength.setMax(AnalogDesign.LENGTH_MAX[selectedHand]-AnalogDesign.LENGTH_MIN[selectedHand]);
            handLength.setProgress(h.length-AnalogDesign.LENGTH_MIN[selectedHand]);
            handWidth.setMax(AnalogDesign.WIDTH_MAX[selectedHand]-2);handWidth.setProgress(h.width-2);
            handShape.setSelection(h.shape);handColor.setSelection(colorIndex(h.color));
            centerX.setProgress(analog.cx-193);centerY.setProgress(analog.cy-193);
            secondCheck.setChecked(analog.handSelected(selectedHand));
            analogInfo.setText(AnalogDesign.HANDS[selectedHand]+" • "+h.length+" px length • "+h.width+" px width • Pivot "+analog.cx+", "+analog.cy);
            modeInfo.setText("466 × 466  •  "+AnalogDesign.MODES[analog.mode]+
                (analog.mode==AnalogDesign.DIGITAL?"  •  Native compiler":"  •  Experimental"));
            if(analog.mode!=AnalogDesign.DIGITAL)refreshHandSprites();
            face.invalidate();refreshInstall();
        }finally{syncingAnalog=false;}
    }
    private void writeHandAssets(Uri uri)throws IOException{
        AnalogDesign design=analog;
        StringBuilder metadata=new StringBuilder("{\"screenWidth\":466,\"screenHeight\":466,\"centerX\":")
            .append(design.cx).append(",\"centerY\":").append(design.cy)
            .append(",\"showSeconds\":").append(design.showSeconds).append(",\"handMask\":").append(design.handMask).append(",\"hands\":[");
        try(OutputStream raw=getContentResolver().openOutputStream(uri)){
            if(raw==null)throw new IOException("Cannot open output");
            try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(raw)){
                for(int i=0;i<3;i++){
                    AnalogDesign.Sprite sprite=AnalogDesign.rasterize(design.hand(i));
                    String name=AnalogDesign.HANDS[i].toLowerCase(Locale.US)+".png";
                    zip.putNextEntry(new java.util.zip.ZipEntry(name));
                    Bitmap b=Bitmap.createBitmap(sprite.pixels,sprite.width,sprite.height,Bitmap.Config.ARGB_8888);
                    try{if(!b.compress(Bitmap.CompressFormat.PNG,100,zip))throw new IOException("PNG encoding failed");}finally{b.recycle();}
                    zip.closeEntry();
                    if(i>0)metadata.append(',');
                    metadata.append("{\"file\":\"").append(name).append("\",\"width\":").append(sprite.width)
                        .append(",\"height\":").append(sprite.height).append(",\"pivotX\":").append(sprite.pivotX)
                        .append(",\"pivotY\":").append(sprite.pivotY).append('}');
                }
                metadata.append("]}");
                zip.putNextEntry(new java.util.zip.ZipEntry("pivots.json"));
                zip.write(metadata.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();
            }
        }
        Toast.makeText(this,"Hand assets exported",Toast.LENGTH_LONG).show();
    }
    private void addFontControls(LinearLayout root){
        root.addView(text("Digital clock",19,WHITE));
        root.addView(text("Choose a font for the live hour and minute digits.",13,MUTED));
        fontInfo=text("Clock font: Classic",14,MINT);root.addView(fontInfo);
        String[] names={"Classic","Thin","Regular","Bold","Serif","Mono"};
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
        root.addView(text("Choose Styles for digital clock layouts.",13,MUTED));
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
    private byte[] renderNativeFrames(Typeface typeface,int w,int h,String[] labels)throws IOException{
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(typeface);paint.setColor(0xffffffff);paint.setTextSize(100f);
        Rect bounds=new Rect();int maxW=1,maxH=1;
        for(String label:labels){
            paint.getTextBounds(label,0,label.length(),bounds);
            maxW=Math.max(maxW,bounds.width());maxH=Math.max(maxH,bounds.height());
        }
        paint.setTextSize(100f*Math.min((w-2f)/maxW,(h-4f)/maxH));
        byte[] mask=new byte[labels.length*w*h];
        Bitmap bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        try{
            Canvas canvas=new Canvas(bmp);int[] pixels=new int[w*h];
            for(int k=0;k<labels.length;k++){
                String label=labels[k];bmp.eraseColor(Color.TRANSPARENT);
                paint.getTextBounds(label,0,label.length(),bounds);
                canvas.drawText(label,(w-bounds.width())/2f-bounds.left,(h-bounds.height())/2f-bounds.top,paint);
                bmp.getPixels(pixels,0,w,0,0,w,h);
                boolean ink=false;
                for(int i=0;i<pixels.length;i++){
                    int a=pixels[i]>>>24;mask[k*w*h+i]=(byte)a;if(a>127)ink=true;
                }
                if(!ink)throw new IOException("Font frame is empty: "+label);
            }
        }finally{bmp.recycle();}
        return mask;
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==BT_ON){if(result==RESULT_OK){if(quickPending)quickConnectOrScan();else startScan();}else if(quickPending)cancelQuick("Bluetooth was not enabled.");return;}if(result!=RESULT_OK||data==null||data.getData()==null){return;}Uri uri=data.getData();try{if(req==EXPORT_HANDS){if(canEdit())writeHandAssets(uri);return;}if(req==SAVE_CUSTOM){if(!generatedSelected||selectedDial==null)throw new IOException("Generate a custom dial first");validateCurrentDesign();try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Cannot save");out.write(selectedDial);}Toast.makeText(this,"Custom BIN saved",Toast.LENGTH_LONG).show();return;}if(req==PICK_FONT){if(!transferBusy())importClockFont(uri);return;}if(req==SELECT_DIAL){if(!quickPending&&!transferBusy())loadDial(uri);return;}if(req==BIN){inspectBin(uri);return;}if(req==PHOTO){if(transferBusy())return;BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Unsupported image");o.inJustDecodeBounds=false;o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1800)o.inSampleSize*=2;try(InputStream in=getContentResolver().openInputStream(uri)){Bitmap b=BitmapFactory.decodeStream(in,null,o);if(b==null)throw new IOException("Unsupported image");background=b;solidColor=null;face.invalidate();invalidateGeneratedDesign();}}else if(req==SAVE){try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null||!render().compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Unable to save");}Toast.makeText(this,"Background saved",Toast.LENGTH_LONG).show();}}catch(Exception e){Toast.makeText(this,"Image error: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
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
        stopScan("");if(watchRows!=null){watchRows.setVisibility(View.GONE);updateWatchList();}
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
        setStatus(dialCompatible?"Dial capabilities verified. Ready to install.":"Unexpected dial capabilities. Installation disabled.");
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
        if(quickButton!=null){
            quickButton.setEnabled(!quickPending&&!transferBusy());
            quickButton.setText("Upload to watch");
        }
        if(cancelButton!=null)cancelButton.setVisibility(quickPending||transferBusy()?View.VISIBLE:View.GONE);
        if(installDialButton!=null)installDialButton.setEnabled(
            !quickPending&&!transferBusy()&&(analog.mode==AnalogDesign.DIGITAL||generatedSelected)&&uploader==null&&gattReady&&probeStage==8&&dialCompatible&&dialQueryWritten&&
            selectedDial!=null&&selectedDial.length<=dialCapacity);
    }
    private android.content.SharedPreferences prefs(){return getSharedPreferences("face-studio-setup",MODE_PRIVATE);}
    private void updateSetupInfo(){
        if(setupInfo!=null)setupInfo.setText("Native compiler • No BIN required • "+
            (prefs().contains("verifiedWatch")?"Watch remembered":"Choose watch on first upload"));
    }
    private static boolean isGtrName(String name){
        String n=name==null?"":name.toUpperCase(Locale.US).replace(" ","");
        return n.contains("AOLON")&&n.contains("GTR3");
    }
    private void requestQuickUpload(){
        if(quickPending||transferBusy())return;
        if(analog.mode!=AnalogDesign.DIGITAL&&!prefs().getBoolean("analogWarningAccepted",false)){
            new AlertDialog.Builder(this).setTitle("Experimental analog upload")
                .setMessage("The analog format is inferred from compatible samples, but generated analog dials are not yet tested on your watch. Keep the watch charged and a working digital design available for recovery. Continue once to enable one-tap analog uploads.")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->{
                    prefs().edit().putBoolean("analogWarningAccepted",true).apply();requestQuickUpload();
                }).show();return;
        }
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
        updateSetupInfo();
        quickGenerateAndConnect();
    }
    private void quickGenerateAndConnect(){
        if(!quickPending)return;
        setStatus("Generating your watch face…");
        // Let the status paint before the existing synchronous encoder runs.
        handler.post(()->{
            if(!quickPending)return;
            generateCustomDial();
            if(!quickPending)return;
            if(!generatedSelected||selectedDial==null){cancelQuick("Generation failed; check the layout and font.");return;}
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
        stopScan("");closeGatt();if(watchRows!=null){watchRows.setVisibility(View.GONE);updateWatchList();}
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
        selectedDial=null;selectedDialId=0;generatedSelected=false;generatedDigest=null;generatedLayout=null;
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
        try{
            Bitmap bitmap=render();
            int[] pixels=new int[466*466];
            try{bitmap.getPixels(pixels,0,466,0,0,466,466);}finally{bitmap.recycle();}
            ElementLayout.Element[] settings=AnalogDial.layout(currentLayout(),analog);
            byte[][] masks=new byte[NativeDial.MASKS][];
            for(int i=0;i<masks.length;i++){
                Typeface tf=i<2&&clockTypeface!=null?clockTypeface:Typeface.create("sans-serif",Typeface.BOLD);
                int w=NativeDial.width(i,settings),h=NativeDial.height(i,settings);
                String[] frames=NativeDial.frames(i);
                masks[i]=settings[NativeDial.group(i)].hidden?new byte[w*h*frames.length]:renderNativeFrames(tf,w,h,frames);
            }
            byte[] generated=AnalogDial.make(pixels,settings,masks,analog);
            generatedDigest=NativeDial.digest(generated);generatedLayout=settings;
            selectedDial=generated;selectedDialId=NativeDial.ID;generatedSelected=true;
            selectedDialView.setText("Generated custom dial · "+generated.length+" bytes · structural checks passed");
            transferProgress.setProgress(0);
            transferView.setText("Native watch face generated. Compatibility checks run automatically during quick upload.");
            refreshInstall();
            setStatus("Native BIN generated without a template.");
        }catch(Exception e){invalidateGeneratedDesign();setStatus("Custom generation failed: "+e.getMessage());}
    }
    private void exportCustomDial(){
        if(quickPending||transferBusy()||!generatedSelected||selectedDial==null){setStatus("Generate a custom dial first; no active upload.");return;}
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/octet-stream");
        i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"aolon-native-face.bin");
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
        if(analog.mode!=AnalogDesign.DIGITAL&&!generatedSelected){setStatus("Generate an analog design first; nothing sent.");return;}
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
