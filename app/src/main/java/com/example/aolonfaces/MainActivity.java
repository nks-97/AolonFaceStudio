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
    private byte[] preparedDial;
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
    private static final int PHOTO=10, SAVE=11, BT_PERMS=12, BT_ON=13, BIN=14, SELECT_DIAL=15, SAVE_CUSTOM=16, PICK_FONT=17, EXPORT_HANDS=18, PICK_LOGO=19, PICK_PREPARED=20;
    private final Runnable scanTimeout=()->stopScan(quickPending?"Select your GTR 3 below, or cancel and retry.":"Scan finished. Select your watch below.");
    private final Runnable gattTimeout=()->{ closeGatt(); setStatus("Connection timed out. Try closing the companion app first."); };
    private static final int FINISH_PAGE=4;
    private LinearLayout[] pages=new LinearLayout[5], tools=new LinearLayout[4];
    private Button[] navButtons=new Button[4], toolButtons=new Button[4];
    private ScrollView pageScroll, watchScroll, toolScroll;
    private LinearLayout pageHeader, canvasPage, detailPage, transferFooter, bottomNav;
    private FaceView finishPreview;
    private ImageView preparedPreview;
    private TextView finishPreviewNote;
    private TextView finishName,finishDevice;
    private Button continueButton;
    private TextView detailTitle;
    private Dialog toolDialog;
    private View toolGrip;
    private final int[] navIcons={R.drawable.ic_studio_gallery,R.drawable.ic_studio_designer,R.drawable.ic_studio_watch,R.drawable.ic_studio_settings};
    private final int[] toolIcons={R.drawable.ic_studio_background,R.drawable.ic_studio_clock,R.drawable.ic_studio_layers,R.drawable.ic_studio_styles};
    // The canvas never participates in either scrolling container.
    private int quickTarget=0;
    private boolean syncingQuick=false;
    private Button targetButton, visibilityButton, quickColorButton;
    private final LinearLayout[] quickRows=new LinearLayout[3];
    private final SeekBar[] quickBars=new SeekBar[3];
    private final TextView[] quickLabels=new TextView[3],quickValues=new TextView[3];
    private final Button[] quickMinus=new Button[3],quickPlus=new Button[3];
    private final int[] quickLow=new int[3],quickHigh=new int[3];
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
    private CheckBox secondCheck,styleMarksCheck;
    private SeekBar markerRadiusBar,markerSizeBar;
    private TextView markerInfo;
    private boolean syncingAnalog=false;
    private Bitmap[] handBitmaps=new Bitmap[3];
    private AnalogDesign.Sprite[] handSprites=new AnalogDesign.Sprite[3];
    private final ArrayList<DesignSnapshot> sessionDesigns=new ArrayList<>();
    private ExtraData.Item[] extras=ExtraData.defaults();
    // In-memory snapshots only. Full persistent gallery is a later milestone.
    private static final int MAX_DECOR=6, MAX_ICONS=8, MAX_HISTORY=10;
    // Fixed firmware layer order: background, marks, decorations, live readouts/hands.
    private static final int MARK_LOCK=8, BG_LOCK=9;
    private int lockMask=0, zoom=100, panX=0, panY=0, selectedDecor=-1;
    private final ArrayList<Decoration> decorations=new ArrayList<>();
    private LinearLayout layerRows;
    private Button undoButton,redoButton;
    private final ArrayDeque<DesignSnapshot> undoHistory=new ArrayDeque<>(),redoHistory=new ArrayDeque<>();
    private DesignSnapshot historyLast;
    private boolean restoringHistory=false,historyGesture=false,gestureRecorded=false;
    private static final class Decoration {
        final String label; final Bitmap image;
        final int x,y,size,color; final boolean visible,locked,builtInIcon;
        Decoration(String label,Bitmap image,int x,int y,int size,int color,boolean visible,boolean locked){
            this(label,image,x,y,size,color,visible,locked,false);
        }
        Decoration(String label,Bitmap image,int x,int y,int size,int color,boolean visible,boolean locked,boolean builtInIcon){
            this.label=label;this.image=image;this.x=LayerGeometry.clamp(x,0,466);this.y=LayerGeometry.clamp(y,0,466);
            this.size=LayerGeometry.clamp(size,image==null?8:16,image==null?100:466);
            this.color=color;this.visible=visible;this.locked=locked;this.builtInIcon=builtInIcon;
        }
        Decoration change(String label,int x,int y,int size,int color,boolean visible,boolean locked){
            return new Decoration(label,image,x,y,size,color,visible,locked,builtInIcon);
        }
        Decoration position(int x,int y){return change(label,x,y,size,color,visible,locked);}
    }
    private static final class DesignSnapshot {
        final String name,fontName; final Bitmap photo; final int preset; final Integer solid;
        final ElementLayout.Element[] elements; final Typeface typeface; final boolean preview; final AnalogDesign analog;
        final int lockMask,zoom,panX,panY; final ArrayList<Decoration> decorations; final ExtraData.Item[] extras;
        DesignSnapshot(String name,Bitmap photo,int preset,Integer solid,ElementLayout.Element[] elements,
                       Typeface typeface,String fontName,boolean preview,AnalogDesign analog,int lockMask,int zoom,int panX,int panY,List<Decoration> decorations,ExtraData.Item[] extras){
            this.name=name;this.photo=photo;this.preset=preset;this.solid=solid;
            this.elements=elements.clone();this.typeface=typeface;this.fontName=fontName;this.preview=preview;this.analog=analog;this.lockMask=lockMask;this.zoom=zoom;this.panX=panX;this.panY=panY;this.decorations=new ArrayList<>(decorations);this.extras=extras.clone();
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
        LinearLayout header=column();pageHeader=header;header.setPadding(dp(16),dp(6),dp(16),dp(5));
        header.addView(text("AOLON  /  GTR 3    •    FACE STUDIO",12,MINT));
        pageTitle=text("Designer",25,WHITE);pageTitle.setTypeface(null,Typeface.BOLD);
        header.addView(pageTitle);shell.addView(header);
        pageScroll=new ScrollView(this);pageScroll.setFillViewport(true);pageScroll.setClipToPadding(false);
        FrameLayout pageHost=new FrameLayout(this);
        shell.addView(pageHost,new LinearLayout.LayoutParams(-1,0,1));
        pageHost.addView(pageScroll,new FrameLayout.LayoutParams(-1,-1));
        FrameLayout host=new FrameLayout(this);
        pageScroll.addView(host,new ScrollView.LayoutParams(-1,-2));
        for(int i=0;i<pages.length;i++){
            pages[i]=column();pages[i].setPadding(dp(i==1?8:14),dp(2),dp(i==1?8:14),dp(i==1?2:12));
            // Designer is a full-height sibling of the other pages' ScrollView.
            if(i==1||i==FINISH_PAGE)pageHost.addView(pages[i],new FrameLayout.LayoutParams(-1,-1));
            else host.addView(pages[i],new FrameLayout.LayoutParams(-1,-2));
            pages[i].setVisibility(View.GONE);
        }
        buildGallery(pages[0]);
        buildDesigner(pages[1]);
        buildFinish(pages[FINISH_PAGE]);
        buildDevice(pages[2]);
        LinearLayout advanced=buildSettings(pages[3]);
        advanced.addView(button("Export hand assets (ZIP)",()->{
            if(!canEdit())return;
            Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("application/zip");
            intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,"aolon-analog-assets.zip");
            startActivityForResult(intent,EXPORT_HANDS);
        }));
        advanced.addView(text("Exports transparent PNG hands and pivot metadata for development. This ZIP is not a watch face BIN.",13,MUTED));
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


        // Transfer controls live outside the editing workspace. The same footer
        // remains available on Device/Settings for manual diagnostics.
        LinearLayout footer=column();transferFooter=footer;footer.setBackgroundColor(PANEL);
        footer.setPadding(dp(14),dp(5),dp(14),dp(5));shell.addView(footer);
        status=text("Ready to design.",12,MINT);status.setMaxLines(1);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);status.setPadding(0,dp(1),0,dp(1));
        status.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Upload status")
            .setMessage(status.getText()+"\n\n"+transferView.getText()).setPositiveButton("OK",null).show());
        footer.addView(status);
        transferView=text("First use: choose your watch. Later uploads need only one tap.",12,MUTED);
        transferView.setMaxLines(2);transferView.setVisibility(View.GONE);footer.addView(transferView);
        transferProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        transferProgress.setMax(100);transferProgress.setVisibility(View.GONE);footer.addView(transferProgress,new LinearLayout.LayoutParams(-1,dp(5)));
        watchScroll=new ScrollView(this);watchScroll.setFillViewport(false);
        watchRows=column();watchScroll.addView(watchRows);footer.addView(watchScroll,new LinearLayout.LayoutParams(-1,dp(116)));
        watchRows.setVisibility(View.GONE);watchScroll.setVisibility(View.GONE);
        LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER_VERTICAL);
        footer.addView(actions);
        quickButton=button("Upload to watch",this::requestQuickUpload);
        quickButton.setTextColor(0xff10241e);buttonTone(quickButton,MINT);setIcon(quickButton,R.drawable.ic_studio_upload,0xff10241e,false);
        actions.addView(quickButton,new LinearLayout.LayoutParams(0,dp(48),1));
        cancelButton=button("Cancel",this::requestDisconnect);
        actions.addView(cancelButton,new LinearLayout.LayoutParams(dp(92),dp(48)));
        cancelButton.setVisibility(View.GONE);
        continueButton=button("Continue editing",this::leaveFinish);
        buttonTone(continueButton,Color.TRANSPARENT);
        footer.addView(continueButton,new LinearLayout.LayoutParams(-1,dp(44)));

        LinearLayout nav=new LinearLayout(this);bottomNav=nav;nav.setBackgroundColor(BG);
        nav.setPadding(dp(6),dp(3),dp(6),dp(3));shell.addView(nav);
        String[] titles={"Gallery","Designer","Device","Settings"};
        for(int i=0;i<titles.length;i++){
            final int index=i;
            navButtons[i]=labelIconButton(titles[i],navIcons[i],()->showPage(index));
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
        updateSetupInfo();showPage(1);refreshInstall();historyLast=snapshot();syncHistoryButtons();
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
        if(index!=pageIndex&&(quickPending||transferBusy())){
            Toast.makeText(this,"Finish or cancel the current upload first.",Toast.LENGTH_SHORT).show();return;
        }
        if(toolDialog!=null)toolDialog.dismiss();
        if(index!=FINISH_PAGE&&preparedDial!=null){
            if(selectedDial==preparedDial){selectedDial=null;selectedDialId=0;generatedSelected=false;
                generatedDigest=null;generatedLayout=null;
            }
            if(selectedDialView!=null)selectedDialView.setText("No file selected.");
            preparedDial=null;
        }
        pageIndex=index;
        String[] titles={"My designs","Designer","My watch","Settings","Finish design"};
        for(int i=0;i<pages.length;i++){
            pages[i].setVisibility(i==index?View.VISIBLE:View.GONE);
            if(i<navButtons.length&&navButtons[i]!=null){
                navButtons[i].setTextColor(i==index?MINT:MUTED);
                buttonTone(navButtons[i],i==index?0xff203831:BG);
                setIcon(navButtons[i],navIcons[i],i==index?MINT:MUTED,true);
                navButtons[i].setSelected(i==index);
            }
        }
        pageTitle.setText(titles[index]);
        boolean workspace=index==1||index==FINISH_PAGE;
        pageHeader.setVisibility(workspace?View.GONE:View.VISIBLE);
        pageScroll.setVisibility(workspace?View.GONE:View.VISIBLE);
        bottomNav.setVisibility(index==FINISH_PAGE?View.GONE:View.VISIBLE);
        transferFooter.setVisibility(index==0||index==1?View.GONE:View.VISIBLE);
        quickButton.setVisibility(index==FINISH_PAGE?View.VISIBLE:View.GONE);
        continueButton.setVisibility(index==FINISH_PAGE?View.VISIBLE:View.GONE);
        if(index==0)refreshGallery();
        if(index==1)showCanvas();
        if(index==FINISH_PAGE){
            boolean imported=preparedDial!=null;
            finishName.setText(imported?PreparedDial.NAME+"  •  466 × 466  •  Imported BIN":
                designName+"  •  466 × 466  •  "+AnalogDesign.MODES[analog.mode]);
            finishPreview.setVisibility(imported?View.GONE:View.VISIBLE);
            preparedPreview.setVisibility(imported?View.VISIBLE:View.GONE);
            finishPreviewNote.setText(imported?"Imported face · illustrative preview; live readings vary.":"Final preview · live data uses sample values where needed.");
            continueButton.setText(imported?"Back to gallery":"Continue editing");
            updateSetupInfo();finishPreview.invalidate();
        }
        refreshInstall();updateWatchList();
        pageScroll.scrollTo(0,0);
    }
    private void showTool(int index){
        if(pageIndex!=1||isFinishing()||isDestroyed())return;
        toolIndex=index;
        detailTitle.setText(new String[]{"Background","Clock","Layers","Styles"}[index]);
        for(int i=0;i<tools.length;i++){
            tools[i].setVisibility(i==index?View.VISIBLE:View.GONE);
            toolButtons[i].setTextColor(i==index?MINT:MUTED);
            buttonTone(toolButtons[i],Color.TRANSPARENT);
            setIcon(toolButtons[i],toolIcons[i],i==index?MINT:MUTED,true);
            toolButtons[i].setSelected(i==index);
        }
        toolScroll.scrollTo(0,0);
        if(toolDialog!=null&&toolDialog.isShowing())return;
        ToolResizeDialog sheet=new ToolResizeDialog();
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        // Reuse the same controls (and their listeners) across all tool visits.
        if(detailPage.getParent() instanceof android.view.ViewGroup)
            ((android.view.ViewGroup)detailPage.getParent()).removeView(detailPage);
        sheet.setContentView(detailPage,new android.view.ViewGroup.LayoutParams(-1,-1));
        sheet.setCanceledOnTouchOutside(true);
        toolDialog=sheet;
        sheet.setOnDismissListener(d->{
            if(toolDialog==sheet){toolDialog=null;resetToolButtons();syncQuickControls();face.invalidate();}
        });
        sheet.show();
        Window w=sheet.getWindow();
        if(w!=null){
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.08f);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            android.graphics.Rect frame=new android.graphics.Rect();
            getWindow().getDecorView().getWindowVisibleDisplayFrame(frame);
            int[] xy=new int[2];face.getLocationOnScreen(xy);
            int below=frame.bottom-(xy[1]+face.getHeight());
            int available=frame.height()>0?frame.height():getResources().getDisplayMetrics().heightPixels;
            // Prefer the space below the canvas; shorter displays can overlap it.
            int height=Math.max(1,Math.min(available*55/100,Math.max(dp(240),below)));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,height);
            sheet.setHeightBounds(height,available);
        }
    }

    // Handle the existing grip at the Dialog boundary, before the ScrollView
    // or any child receives the gesture. Nothing in the panel layout changes.
    private final class ToolResizeDialog extends Dialog {
        private final int[] gripPosition=new int[2];
        private int initialHeight,maximumHeight,currentHeight,startHeight,pointerId;
        private float startY;
        private boolean resizing,dragging,multiTouch;

        ToolResizeDialog(){super(MainActivity.this);}

        void setHeightBounds(int initial,int available){
            initialHeight=initial;
            currentHeight=initial;
            maximumHeight=ToolGripResize.maximum(initial,available);
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                resizing=false;dragging=false;multiTouch=false;
                if(currentHeight>0&&toolGrip!=null&&toolGrip.isShown()
                        &&toolGrip.getWidth()>0&&toolGrip.getHeight()>0){
                    toolGrip.getLocationOnScreen(gripPosition);
                    // Expand the invisible hit area only: the original bar is
                    // still exactly 32 x 4 dp, and no extra row is added.
                    float cx=gripPosition[0]+toolGrip.getWidth()/2f;
                    float cy=gripPosition[1]+toolGrip.getHeight()/2f;
                    if(ToolGripResize.hits(event.getRawX(),event.getRawY(),
                            cx,cy,dp(32),dp(14))){
                        resizing=true;
                        pointerId=event.getPointerId(0);
                        startY=event.getRawY();
                        startHeight=currentHeight;
                        return true;
                    }
                }
            }
            if(!resizing)return super.dispatchTouchEvent(event);
            if(action==MotionEvent.ACTION_POINTER_DOWN)multiTouch=true;
            if(action==MotionEvent.ACTION_MOVE&&!multiTouch
                    &&event.getPointerCount()==1&&event.getPointerId(0)==pointerId){
                // Raw screen coordinates remain stable as the bottom-aligned
                // window's top edge moves. Never use local event.getY().
                float delta=startY-event.getRawY();
                if(Math.abs(delta)>ViewConfiguration.get(MainActivity.this).getScaledTouchSlop())
                    dragging=true;
                if(dragging){
                    int next=ToolGripResize.height(initialHeight,maximumHeight,
                            startHeight,Math.round(delta));
                    Window window=getWindow();
                    if(window!=null&&isShowing()&&next!=currentHeight){
                        currentHeight=next;
                        // Preserve the original full width and bottom gravity.
                        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,next);
                    }
                }
            }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                // No tap-to-expand or separate controls.
                resizing=false;dragging=false;multiTouch=false;
            }
            return true;
        }
    }

    private void resetToolButtons(){
        for(int i=0;i<toolButtons.length;i++){
            Button b=toolButtons[i];if(b==null)continue;
            b.setSelected(false);b.setTextColor(WHITE);buttonTone(b,Color.TRANSPARENT);setIcon(b,toolIcons[i],MINT,true);
        }
    }
    private void showCanvas(){
        if(canvasPage==null||detailPage==null)return;
        if(toolDialog!=null)toolDialog.dismiss();
        canvasPage.setVisibility(View.VISIBLE);
        resetToolButtons();syncQuickControls();face.invalidate();
    }
    @Override public void onBackPressed(){
        if(toolDialog!=null&&toolDialog.isShowing()){showCanvas();return;}
        if(quickPending||transferBusy()){
            Toast.makeText(this,"Finish or cancel the current upload first.",Toast.LENGTH_SHORT).show();return;
        }
        if(pageIndex==FINISH_PAGE){leaveFinish();return;}
        if(pageIndex!=1){showPage(1);return;}
        super.onBackPressed();
    }
    private boolean extraTarget(int n){return n>=ExtraData.TARGET&&n<ExtraData.TARGET+ExtraData.COUNT;}
    private boolean targetAvailable(int n){
        if(extraTarget(n))return true;
        if(n>=0&&n<5)return n>=2||analog.mode!=AnalogDesign.ANALOG;
        if(n>=5&&n<8)return analog.mode!=AnalogDesign.DIGITAL;
        return n==8||n==9||(n>=10&&n-10<decorations.size());
    }
    private String targetName(int n){
        if(extraTarget(n))return ExtraData.NAMES[n-ExtraData.TARGET];
        if(n<5)return (n<2?"Digital ":"")+ElementLayout.NAMES[n];
        if(n<8)return AnalogDesign.HANDS[n-5]+" hand";
        if(n==8)return "Dial marks";
        if(n==9)return "Background";
        return decorations.get(n-10).label;
    }
    private boolean targetLocked(int n){if(extraTarget(n))return extras[n-ExtraData.TARGET].locked;return n>=10?decorations.get(n-10).locked:locked(n);}
    private boolean targetVisible(int n){
        if(extraTarget(n))return extras[n-ExtraData.TARGET].visible;
        if(n<5)return !elements[n].hidden;
        if(n<8)return analog.handVisible(n-5);
        if(n==8)return analog.markersVisible();
        return n==9||decorations.get(n-10).visible;
    }
    private void selectQuickTarget(int n,boolean returnToCanvas){
        if(!targetAvailable(n))return;
        quickTarget=n;selectedDecor=n>=10&&!extraTarget(n)?n-10:-1;
        if(n<5){selectedElement=n;syncElementControls();}
        else if(n<8){selectedHand=n-5;syncAnalogControls();}
        if(returnToCanvas)showCanvas();
        syncQuickControls();face.invalidate();
    }
    private void pickQuickTarget(){
        ArrayList<Integer> ids=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
        for(int n=0;n<10+decorations.size();n++)if(targetAvailable(n)){
            ids.add(n);labels.add(targetName(n)+(targetVisible(n)?"":" [hidden]")+(targetLocked(n)?" [locked]":""));
        }
        for(int i=0;i<ExtraData.COUNT;i++){
            int n=ExtraData.TARGET+i;ids.add(n);labels.add(targetName(n)+(targetVisible(n)?"":" [hidden]")+(targetLocked(n)?" [locked]":""));
        }
        new AlertDialog.Builder(this).setTitle("Select layer")
            .setSingleChoiceItems(labels.toArray(new String[0]),ids.indexOf(quickTarget),(d,i)->{
                selectQuickTarget(ids.get(i),true);d.dismiss();
            }).setNegativeButton("Cancel",null).show();
    }
    private void quickToggle(){
        int n=quickTarget;if(!canEdit()||!targetAvailable(n)||targetLocked(n)||n==9)return;
        if(extraTarget(n)){int i=n-ExtraData.TARGET;changeExtra(i,extras[i].show(!extras[i].visible));}
        else if(n<5){selectedElement=n;changeElement(elements[n].visibility(!elements[n].hidden));}
        else if(n<8)analogChanged(analog.handVisible(n-5,!analog.handSelected(n-5)));
        else if(n==8){
            AnalogDesign next=analog.showMarkers(!analog.markersVisible());
            if(next.showMarkers&&next.markers==0)next=next.markers(1);
            analogChanged(next);
        }else{
            Decoration d=decorations.get(n-10);decorations.set(n-10,d.change(d.label,d.x,d.y,d.size,d.color,!d.visible,d.locked));designEdited();
        }
    }
    private void quickProperties(){
        int n=quickTarget;
        if(extraTarget(n)){extraProperties(n-ExtraData.TARGET);return;}
        if(n<5){
            if(!canEdit()||locked(n)){showTool(2);return;}
            String[] names=n<2?new String[]{"Original color","White","Amber","Cyan","Mint","Red","Yellow","Custom HEX…","Reset element","All layers","Fix digital clock spacing"}:new String[]{"Original color","White","Amber","Cyan","Mint","Red","Yellow","Custom HEX…","Reset element","All layers"};
            int[] colors={-1,0xffffffff,0xffff9900,0xff00bfff,0xff79e2ca,0xffff4040,0xffffe044};
            new AlertDialog.Builder(this).setTitle(targetName(n)).setItems(names,(d,i)->{
                if(!canEdit()||locked(n))return;
                selectedElement=n;
                if(i<colors.length)changeElement(elements[n].color(i==0?ElementLayout.ORIGINAL:ElementLayout.rgb565(colors[i])));
                else if(i==7)askHex(elementPreviewColor(n,elements[n]),c->{
                    if(canEdit()&&!locked(n)){selectElement(n);changeElement(elements[n].color(ElementLayout.rgb565(c)));}
                });
                else if(i==8)changeElement(ElementLayout.defaults()[n]);
                else if(i==10)fixClockSpacing();
                else showTool(2);
            }).setNegativeButton("Cancel",null).show();
        }else if(n<8)showTool(1);
        else if(n==8)showTool(3);
        else if(n==9)showTool(0);
        else editDecoration(n-10);
    }
    private void buildQuickInspector(LinearLayout root){
        LinearLayout inspector=column();inspector.setBackgroundColor(Color.TRANSPARENT);
        inspector.setPadding(dp(4),0,dp(4),0);root.addView(inspector);
        LinearLayout selection=new LinearLayout(this);selection.setGravity(Gravity.CENTER_VERTICAL);inspector.addView(selection);
        targetButton=compactButton("Select layer",this::pickQuickTarget);buttonTone(targetButton,Color.TRANSPARENT);
        targetButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
        selection.addView(targetButton,new LinearLayout.LayoutParams(0,dp(44),1));
        visibilityButton=iconButton("Hide",R.drawable.ic_studio_eye,this::quickToggle);
        selection.addView(visibilityButton,new LinearLayout.LayoutParams(dp(52),dp(44)));
        quickColorButton=iconButton("Selected layer color",R.drawable.ic_studio_styles,()->pickTargetColor(quickTarget));
        quickColorButton.setVisibility(View.GONE);
        selection.addView(quickColorButton,new LinearLayout.LayoutParams(dp(44),dp(44)));
        selection.addView(iconButton("More",R.drawable.ic_studio_more,this::quickProperties),new LinearLayout.LayoutParams(dp(56),dp(44)));
        for(int i=0;i<3;i++){
            final int axis=i;LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
            quickRows[i]=row;inspector.addView(row,new LinearLayout.LayoutParams(-1,dp(44)));
            TextView label=text("",12,MUTED);label.setPadding(0,0,0,0);quickLabels[i]=label;
            row.addView(label,new LinearLayout.LayoutParams(dp(48),-2));
            Button minus=compactButton("−",()->nudgeQuick(axis,-1));buttonTone(minus,Color.TRANSPARENT);minus.setContentDescription("Decrease value");
            quickMinus[i]=minus;row.addView(minus,new LinearLayout.LayoutParams(dp(40),-1));
            SeekBar bar=new SeekBar(this);bar.setPadding(dp(8),0,dp(8),0);quickBars[i]=bar;
            row.addView(bar,new LinearLayout.LayoutParams(0,-1,1));
            Button plus=compactButton("+",()->nudgeQuick(axis,1));buttonTone(plus,Color.TRANSPARENT);plus.setContentDescription("Increase value");
            quickPlus[i]=plus;row.addView(plus,new LinearLayout.LayoutParams(dp(40),-1));
            TextView val=text("",12,MINT);val.setGravity(Gravity.CENTER);val.setPadding(0,0,0,0);
            quickValues[i]=val;row.addView(val,new LinearLayout.LayoutParams(dp(46),-1));
            val.setOnClickListener(v->editQuickValue(axis));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                @Override public void onProgressChanged(SeekBar b,int progress,boolean user){
                    if(user&&!syncingQuick)setQuickValue(axis,quickLow[axis]+progress);
                }
                @Override public void onStartTrackingTouch(SeekBar b){beginHistoryGesture();}
                @Override public void onStopTrackingTouch(SeekBar b){endHistoryGesture();refreshLayers();}
            });
        }
    }
    private void quickRow(int axis,String label,int low,int high,int value,boolean enabled,String suffix){
        quickRows[axis].setVisibility(View.VISIBLE);
        quickLabels[axis].setText(label);
        quickLow[axis]=low;quickHigh[axis]=high;
        quickBars[axis].setMax(high-low);quickBars[axis].setProgress(value-low);
        quickBars[axis].setContentDescription(label);
        quickBars[axis].setEnabled(enabled);
        quickMinus[axis].setEnabled(enabled&&value>low);quickPlus[axis].setEnabled(enabled&&value<high);
        quickMinus[axis].setContentDescription("Decrease "+label);quickPlus[axis].setContentDescription("Increase "+label);
        quickValues[axis].setText(value+suffix);quickValues[axis].setTextColor(MINT);quickValues[axis].setEnabled(enabled);
        quickValues[axis].setContentDescription("Enter exact "+label+", current "+value+suffix);
    }
    private void syncQuickControls(){
        if(targetButton==null||quickBars[2]==null)return;
        if(!targetAvailable(quickTarget))quickTarget=analog.mode==AnalogDesign.ANALOG?5:0;
        int n=quickTarget;
        selectedDecor=n>=10&&!extraTarget(n)?n-10:-1;
        if(n<5)selectedElement=n;else if(n<8)selectedHand=n-5;
        updateModeLabel();
        syncingQuick=true;
        try{
            boolean enabled=!targetLocked(n)&&!quickPending&&!transferBusy();
            targetButton.setText(targetName(n)+(targetLocked(n)?" • locked":!targetVisible(n)?" • hidden":"")+"  ▾");
            visibilityButton.setVisibility(n==9?View.GONE:View.VISIBLE);
            visibilityButton.setContentDescription(targetVisible(n)?"Hide selected layer":"Show selected layer");
            if(android.os.Build.VERSION.SDK_INT>=26)visibilityButton.setTooltipText(visibilityButton.getContentDescription());
            setIcon(visibilityButton,targetVisible(n)?R.drawable.ic_studio_eye:R.drawable.ic_studio_eye_off,WHITE,true);visibilityButton.setEnabled(enabled);
            if(quickColorButton!=null){
                boolean colorable=colorTarget(n);
                quickColorButton.setVisibility(colorable?View.VISIBLE:View.GONE);
                quickColorButton.setEnabled(colorable&&enabled);
                if(colorable)setIcon(quickColorButton,R.drawable.ic_studio_styles,MINT,true);
            }
            if(extraTarget(n)){
                int id=n-ExtraData.TARGET;ExtraData.Item e=extras[id];
                int w=ExtraData.halfWidth(id,e),h=ExtraData.halfHeight(e);
                quickRow(0,"X",w,466-w,e.x,enabled,"");quickRow(1,"Y",h,466-h,e.y,enabled,"");
                quickRow(2,"Size",75,125,e.scale,enabled,"%");
                for(TextView v:quickValues)v.setTextColor(ExtraData.circle(id,e)||!e.visible?MINT:0xffffa060);
            }else if(n<5){
                ElementLayout.Element e=elements[n];
                int w=ElementLayout.halfWidth(n,e),h=ElementLayout.halfHeight(n,e);
                quickRow(0,"X",w,466-w,e.x,enabled,"");
                quickRow(1,"Y",h,466-h,e.y,enabled,"");
                quickRow(2,"Size",75,125,e.scale,enabled,"%");
                boolean fits=ElementLayout.fitsCircle(n,e)||e.hidden;
                for(TextView v:quickValues)v.setTextColor(fits?MINT:0xffffa060);
            }else if(n<8){
                boolean pivot=enabled&&(lockMask&0xe0)==0;
                // All hands share the pivot; bounds remain enforced by AnalogDesign.center.
                quickRow(0,"Pivot X",193,273,analog.cx,pivot,"");
                quickRow(1,"Pivot Y",193,273,analog.cy,pivot,"");
                quickRow(2,"Length",AnalogDesign.LENGTH_MIN[n-5],AnalogDesign.LENGTH_MAX[n-5],analog.hand(n-5).length,enabled,"");
            }else if(n==8){
                quickRow(0,"Radius",AnalogDesign.MARKER_MIN_RADIUS,AnalogDesign.MARKER_MAX_RADIUS,analog.markerRadius,enabled,"");
                quickRow(1,"Size",AnalogDesign.MARKER_MIN_SIZE,AnalogDesign.MARKER_MAX_SIZE,analog.markerSize,enabled,"%");
                quickRows[2].setVisibility(View.GONE);
            }else if(n==9){
                enabled=enabled&&background!=null;
                quickRow(0,"Pan X",-100,100,panX,enabled,"");
                quickRow(1,"Pan Y",-100,100,panY,enabled,"");
                quickRow(2,"Zoom",100,300,zoom,enabled,"%");
            }else{
                Decoration d=decorations.get(n-10);
                quickRow(0,"X",0,466,d.x,enabled,"");
                quickRow(1,"Y",0,466,d.y,enabled,"");
                quickRow(2,"Size",d.image==null?8:16,d.image==null?100:466,d.size,enabled,"");
            }
        }finally{syncingQuick=false;}
    }
    private void nudgeQuick(int axis,int delta){
        if(quickBars[axis].isEnabled())
            setQuickValue(axis,quickLow[axis]+quickBars[axis].getProgress()+delta);
    }
    private void editQuickValue(int axis){
        if(!canEdit()||!quickBars[axis].isEnabled())return;
        final int target=quickTarget;
        LinearLayout box=column();
        EditText input=field(box,quickLabels[axis].getText()+" ("+quickLow[axis]+"–"+quickHigh[axis]+")",
            ""+(quickLow[axis]+quickBars[axis].getProgress()),true);
        fieldsDialog("Exact value",box,()->{
            if(target!=quickTarget||!quickBars[axis].isEnabled())return;
            setQuickValue(axis,readInt(input,quickLow[axis],quickHigh[axis]));
        });
    }
    private void setQuickValue(int axis,int value){
        if(!canEdit()||!targetAvailable(quickTarget)||!quickBars[axis].isEnabled()){syncQuickControls();return;}
        int n=quickTarget;value=LayerGeometry.clamp(value,quickLow[axis],quickHigh[axis]);
        if(extraTarget(n)){
            int id=n-ExtraData.TARGET;ExtraData.Item e=extras[id];
            changeExtra(id,axis==0?e.position(value,e.y):axis==1?e.position(e.x,value):e.size(value));
        }else if(n<5){
            selectedElement=n;ElementLayout.Element e=elements[n];
            changeElement(axis==0?e.position(value,e.y):axis==1?e.position(e.x,value):e.size(value));
        }else if(n<8){
            AnalogDesign next=axis==0?analog.center(value,analog.cy):axis==1?analog.center(analog.cx,value):
                analog.hand(n-5,analog.hand(n-5).length(value));
            analogChanged(next);
        }else if(n==8){
            analogChanged(axis==0?analog.markerRadius(value):analog.markerSize(value));
        }else if(n==9){
            if(axis==0)panX=value;else if(axis==1)panY=value;else zoom=value;
            designEdited();
        }else{
            Decoration d=decorations.get(n-10);
            decorations.set(n-10,d.change(d.label,axis==0?value:d.x,axis==1?value:d.y,axis==2?value:d.size,d.color,d.visible,d.locked));
            designEdited();
        }
        syncQuickControls();face.invalidate();
    }
    private boolean canEdit(){
        if(transferBusy()||quickPending){setStatus("Finish or cancel the current upload first.");return false;}
        return true;
    }

    private boolean locked(int bit){return (lockMask&(1<<bit))!=0;}
    private void toggleLock(int bit){
        if(!canEdit())return;lockMask^=1<<bit;recordHistory();syncElementControls();syncAnalogControls();refreshLayers();
    }
    private void resetCrop(){zoom=100;panX=0;panY=0;}
    private void resetUnlockedElements(){
        ElementLayout.Element[] defaults=ElementLayout.defaults();
        for(int i=0;i<elements.length;i++)if(!locked(i))elements[i]=defaults[i];
    }
    private boolean allowedAnalogChange(AnalogDesign next){
        if(locked(MARK_LOCK)&&(next.markers!=analog.markers||next.markerColor!=analog.markerColor||
            next.showMarkers!=analog.showMarkers||next.markerRadius!=analog.markerRadius||next.markerSize!=analog.markerSize))return false;
        for(int i=0;i<3;i++)if(locked(i+5)){
            AnalogDesign.Hand a=analog.hand(i),b=next.hand(i);
            if(next.cx!=analog.cx||next.cy!=analog.cy||next.handSelected(i)!=analog.handSelected(i)||
                a.length!=b.length||a.width!=b.width||a.color!=b.color||a.shape!=b.shape||a.tail!=b.tail)return false;
        }
        return true;
    }
    private DesignSnapshot snapshot(){
        return new DesignSnapshot(designName,background,preset,solidColor,elements,clockTypeface,clockFontName,
            sample,analog,lockMask,zoom,panX,panY,decorations,extras);
    }
    private boolean sameSnapshot(DesignSnapshot a,DesignSnapshot b){
        return Objects.equals(a.name,b.name)&&a.photo==b.photo&&a.preset==b.preset&&Objects.equals(a.solid,b.solid)&&
            Arrays.equals(a.elements,b.elements)&&a.typeface==b.typeface&&Objects.equals(a.fontName,b.fontName)&&
            a.preview==b.preview&&a.analog==b.analog&&a.lockMask==b.lockMask&&a.zoom==b.zoom&&a.panX==b.panX&&
            a.panY==b.panY&&a.decorations.equals(b.decorations)&&Arrays.equals(a.extras,b.extras);
    }
    private void applySnapshot(DesignSnapshot d){
        background=d.photo;preset=d.preset;solidColor=d.solid;elements=d.elements.clone();
        clockTypeface=d.typeface;clockFontName=d.fontName;sample=d.preview;analog=d.analog;designName=d.name;
        lockMask=d.lockMask;zoom=d.zoom;panX=d.panX;panY=d.panY;
        extras=d.extras.clone();decorations.clear();decorations.addAll(d.decorations);selectedDecor=-1;selectedElement=0;quickTarget=0;
    }
    private void pushHistory(ArrayDeque<DesignSnapshot> stack,DesignSnapshot d){
        stack.addLast(d);while(stack.size()>MAX_HISTORY)stack.removeFirst();
    }
    private void recordHistory(){
        if(restoringHistory||historyLast==null)return;
        DesignSnapshot now=snapshot();
        if(sameSnapshot(historyLast,now))return;
        if(!historyGesture||!gestureRecorded){pushHistory(undoHistory,historyLast);gestureRecorded=true;}
        redoHistory.clear();historyLast=now;syncHistoryButtons();
    }
    private void beginHistoryGesture(){historyGesture=true;gestureRecorded=false;}
    private void endHistoryGesture(){historyGesture=false;gestureRecorded=false;}
    private void syncHistoryButtons(){
        if(undoButton!=null)undoButton.setEnabled(!undoHistory.isEmpty());
        if(redoButton!=null)redoButton.setEnabled(!redoHistory.isEmpty());
    }
    private void restoreHistory(boolean redo){
        if(!canEdit())return;endHistoryGesture();
        ArrayDeque<DesignSnapshot> from=redo?redoHistory:undoHistory,to=redo?undoHistory:redoHistory;
        if(from.isEmpty())return;
        pushHistory(to,snapshot());restoringHistory=true;
        try{applySnapshot(from.removeLast());restoreEditorState();historyLast=snapshot();}
        finally{restoringHistory=false;}
        syncHistoryButtons();
    }
    private void designEdited(){
        invalidateGeneratedDesign();face.invalidate();
    }
    private void askHex(int color,java.util.function.IntConsumer result){
        EditText input=new EditText(this);input.setSingleLine(true);
        input.setText(String.format(Locale.US,"#%06X",color&0xffffff));
        new AlertDialog.Builder(this).setTitle("Custom HEX color").setView(input)
            .setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,w)->{
                try{result.accept(LayerGeometry.color(input.getText().toString()));}
                catch(IllegalArgumentException ex){Toast.makeText(this,ex.getMessage(),Toast.LENGTH_LONG).show();}
            }).show();
    }
    private EditText field(LinearLayout box,String name,String value,boolean number){
        box.addView(text(name,13,MUTED));EditText input=new EditText(this);input.setSingleLine(true);
        if(number)input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        input.setText(value);box.addView(input);return input;
    }
    private int readInt(EditText input,int lo,int hi){
        int n=Integer.parseInt(input.getText().toString().trim());
        if(n<lo||n>hi)throw new IllegalArgumentException("Enter a value from "+lo+" to "+hi);
        return n;
    }
    private void fieldsDialog(String title,LinearLayout fields,Runnable apply){
        ScrollView scroll=new ScrollView(this);scroll.addView(fields);fields.setPadding(dp(18),dp(8),dp(18),dp(8));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title).setView(scroll)
            .setNegativeButton("Cancel",null).setPositiveButton("Apply",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            if(!canEdit())return;
            try{apply.run();dialog.dismiss();}
            catch(IllegalArgumentException ex){Toast.makeText(this,ex.getMessage(),Toast.LENGTH_LONG).show();}
        }));dialog.show();
    }
    private void editCrop(){
        if(!canEdit()||locked(BG_LOCK))return;
        if(background==null){Toast.makeText(this,"Choose a photo first.",Toast.LENGTH_SHORT).show();return;}
        LinearLayout fields=column();
        EditText z=field(fields,"Zoom (100–300%)",""+zoom,true);
        EditText x=field(fields,"Horizontal pan (−100 to 100)",""+panX,true);
        EditText y=field(fields,"Vertical pan (−100 to 100)",""+panY,true);
        fieldsDialog("Photo crop",fields,()->{
            if(locked(BG_LOCK))return;
            int nz=readInt(z,100,300),nx=readInt(x,-100,100),ny=readInt(y,-100,100);
            zoom=nz;panX=nx;panY=ny;designEdited();
        });
    }
    private void editExactElement(){
        if(!canEdit()||locked(selectedElement))return;
        final int n=selectedElement;ElementLayout.Element e=elements[n];
        LinearLayout fields=column();
        EditText x=field(fields,"X center (0–466)",""+e.x,true),y=field(fields,"Y center (0–466)",""+e.y,true);
        EditText size=field(fields,"Scale (75–125%)",""+e.scale,true);
        fieldsDialog(ElementLayout.NAMES[n],fields,()->{
            int nx=readInt(x,0,466),ny=readInt(y,0,466),ns=readInt(size,75,125);
            ElementLayout.Element next=elements[n].position(nx,ny).size(ns);
            if(!ElementLayout.fits(n,next))throw new IllegalArgumentException("Element must fit inside the canvas");
            selectElement(n);changeElement(next);
        });
    }
    private void changeExtra(int id,ExtraData.Item next){
        if(!canEdit()||extras[id].locked)return;
        extras[id]=ExtraData.clamp(id,next);designEdited();
    }
    private boolean colorTarget(int n){
        return targetAvailable(n)&&(extraTarget(n)||n<5||
            (n>=10&&decorations.get(n-10).builtInIcon));
    }
    private int targetColor(int n){
        if(extraTarget(n))return ExtraData.color(extras[n-ExtraData.TARGET]);
        if(n<5)return elementPreviewColor(n,elements[n]);
        return decorations.get(n-10).color;
    }
    private void applyTargetColor(int n,int color){
        if(!canEdit()||!colorTarget(n)||targetLocked(n))return;
        if(extraTarget(n)){
            int id=n-ExtraData.TARGET;
            changeExtra(id,extras[id].color(ElementLayout.rgb565(color)));
        }else if(n<5){
            selectElement(n);changeElement(elements[n].color(ElementLayout.rgb565(color)));
        }else{
            int id=n-10;Decoration d=decorations.get(id);
            decorations.set(id,d.change(d.label,d.x,d.y,d.size,color,d.visible,d.locked));designEdited();
        }
    }
    private void pickTargetColor(int n){
        if(!canEdit()||!colorTarget(n)||targetLocked(n))return;
        int current=targetColor(n);
        String[] labels={"White","Black","Red","Orange","Yellow","Green","Cyan","Blue","Purple","Pink","Mint","Gold","Custom HEX…"};
        int[] colors={0xffffffff,0xff000000,0xffff4040,0xffff9900,0xffffe044,0xff00db60,0xff00bfff,0xff478cff,0xffaa70ff,0xffff70bd,0xff79e2ca,0xffe6d7b5};
        LinearLayout content=column();content.setPadding(dp(12),dp(4),dp(12),dp(8));
        content.addView(text(String.format(Locale.US,"Current color: #%06X",current&0xffffff),13,MUTED));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(targetName(n)+" color").setView(content).setNegativeButton("Cancel",null).create();
        for(int i=0;i<colors.length;i+=3){
            LinearLayout row=new LinearLayout(this);content.addView(row);
            for(int k=i;k<Math.min(i+3,colors.length);k++){
                final int c=colors[k];
                Button b=compactButton(labels[k],()->{dialog.dismiss();applyTargetColor(n,c);});
                buttonTone(b,c);
                b.setTextColor(Color.luminance(c)>.35?Color.BLACK:Color.WHITE);
                row.addView(b,new LinearLayout.LayoutParams(0,dp(44),1));
            }
        }
        content.addView(button("Custom HEX color",()->{dialog.dismiss();askHex(current,c->applyTargetColor(n,c));}));
        dialog.show();
    }
    private void extraProperties(int id){
        if(!canEdit()||extras[id].locked){showTool(2);return;}
        String[] options={"White","Amber","Cyan","Mint","Red","Custom HEX…","Reset position and size","All layers"};
        int[] colors={0xffffffff,0xffff9900,0xff00bfff,0xff79e2ca,0xffff4040};
        new AlertDialog.Builder(this).setTitle(ExtraData.NAMES[id]).setItems(options,(d,i)->{
            if(!canEdit()||extras[id].locked)return;
            if(i<colors.length)changeExtra(id,extras[id].color(ElementLayout.rgb565(colors[i])));
            else if(i==5)askHex(ExtraData.color(extras[id]),c->changeExtra(id,extras[id].color(ElementLayout.rgb565(c))));
            else if(i==6){ExtraData.Item def=ExtraData.defaults()[id];
                changeExtra(id,extras[id].position(def.x,def.y).size(def.scale));}
            else showTool(2);
        }).setNegativeButton("Cancel",null).show();
    }
    private void addLiveElement(){
        if(!canEdit())return;
        String[] labels=new String[ExtraData.COUNT];
        for(int i=0;i<labels.length;i++)labels[i]=ExtraData.NAMES[i]+(extras[i].visible?" (shown)":"")+(i==ExtraData.SECONDS?" • experimental":"");
        new AlertDialog.Builder(this).setTitle("Add live element").setItems(labels,(d,i)->{
            if(!canEdit())return;
            if(!extras[i].locked&&!extras[i].visible)changeExtra(i,extras[i].show(true));
            selectQuickTarget(ExtraData.TARGET+i,true);
        }).setNegativeButton("Cancel",null).show();
    }
    private void addLayerControls(LinearLayout root){
        root.addView(text("Layers",19,WHITE));
        root.addView(text("Live values keep their watch order. Icons, text and PNGs are independent decorative layers below live values. Select the palette icon to change a value or icon color.",13,MUTED));
        root.addView(button("+ Live element",this::addLiveElement));
        root.addView(text("Live data uses watch firmware; preview health values are examples. Battery is a numeric percentage. Digital seconds is experimental.",12,MUTED));
        LinearLayout add=new LinearLayout(this);root.addView(add);
        add.addView(button("+ Text",()->editDecoration(-1)),new LinearLayout.LayoutParams(0,-2,1));
        add.addView(button("+ PNG",this::pickLogo),new LinearLayout.LayoutParams(0,-2,1));
        add.addView(button("+ Icon",this::pickFaceIcon),new LinearLayout.LayoutParams(0,-2,1));
        layerRows=column();root.addView(layerRows);refreshLayers();
    }
    private LinearLayout layerRow(String label,Runnable edit){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);layerRows.addView(row);
        Button b=compactButton(label,edit);b.setSingleLine(false);b.setMaxLines(2);b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        row.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));return row;
    }
    private void layerAction(LinearLayout row,String label,Runnable action,boolean enabled){
        Button b=compactButton(label,action);b.setEnabled(enabled);
        row.addView(b,new LinearLayout.LayoutParams(dp(72),dp(48)));
    }
    private void layerColorAction(LinearLayout row,int n,boolean enabled){
        Button b=iconButton(targetName(n)+" color",R.drawable.ic_studio_styles,()->pickTargetColor(n));
        b.setEnabled(enabled);row.addView(b,new LinearLayout.LayoutParams(dp(44),dp(48)));
    }
    private void liveLayer(String label,int bit,Runnable edit,boolean available,boolean visible,Runnable toggle){
        LinearLayout row=layerRow((available?"":"[Mode] ")+label,()->{if(available)edit.run();});
        if(bit<5)layerColorAction(row,bit,available&&!locked(bit));
        if(toggle!=null)layerAction(row,visible?"Hide":"Show",toggle,available&&!locked(bit));
        layerAction(row,locked(bit)?"Unlock":"Lock",()->toggleLock(bit),true);
    }
    private void refreshLayers(){
        if(layerRows==null)return;
        layerRows.removeAllViews();
        layerRows.addView(text("Visible on watch · live elements (fixed firmware order)",12,MUTED));
        for(int i=2;i>=0;i--){
            final int n=i;liveLayer(AnalogDesign.HANDS[i]+" hand",i+5,
                ()->selectQuickTarget(n+5,true),analog.mode!=AnalogDesign.DIGITAL,analog.handVisible(i),
                ()->analogChanged(analog.handVisible(n,!analog.handSelected(n))));
        }
        for(int i=ElementLayout.COUNT-1;i>=0;i--){
            final int n=i;boolean available=analog.mode!=AnalogDesign.ANALOG||i>=2;
            liveLayer((i<2?"Digital ":"")+ElementLayout.NAMES[i],i,()->selectQuickTarget(n,true),available,available&&!elements[i].hidden,()->{
                if(!canEdit()||locked(n))return;elements[n]=elements[n].visibility(!elements[n].hidden);
                invalidateGeneratedDesign();syncElementControls();
            });
        }
        for(int i=0;i<ExtraData.COUNT;i++){
            final int id=i;ExtraData.Item item=extras[id];
            LinearLayout row=layerRow(ExtraData.NAMES[id],()->selectQuickTarget(ExtraData.TARGET+id,true));
            layerColorAction(row,ExtraData.TARGET+id,!item.locked);
            layerAction(row,item.visible?"Hide":"Show",()->changeExtra(id,extras[id].show(!extras[id].visible)),!item.locked);
            layerAction(row,item.locked?"Unlock":"Lock",()->{
                if(!canEdit())return;extras[id]=extras[id].lock(!extras[id].locked);designEdited();
            },true);
        }
        layerRows.addView(text("Decorations · top to bottom",12,MUTED));
        if(decorations.isEmpty())layerRows.addView(text("Add a built-in icon, text or a transparent PNG.",12,MUTED));
        for(int i=decorations.size()-1;i>=0;i--){
            final int n=i;Decoration d=decorations.get(i);
            LinearLayout row=layerRow((d.visible?"":"[Hidden] ")+d.label,()->selectQuickTarget(10+n,true));
            if(d.builtInIcon)layerColorAction(row,10+n,!d.locked);
            layerAction(row,d.visible?"Hide":"Show",()->{
                if(!canEdit()||d.locked)return;decorations.set(n,d.change(d.label,d.x,d.y,d.size,d.color,!d.visible,d.locked));designEdited();
            },!d.locked);
            layerAction(row,d.locked?"Unlock":"Lock",()->{
                if(!canEdit())return;decorations.set(n,d.change(d.label,d.x,d.y,d.size,d.color,d.visible,!d.locked));designEdited();
            },true);
            LinearLayout actions=new LinearLayout(this);layerRows.addView(actions);
            actions.addView(compactButton("Edit",()->editDecoration(n)),new LinearLayout.LayoutParams(0,dp(40),1));
            actions.addView(compactButton("Up",()->moveDecoration(n,1)),new LinearLayout.LayoutParams(0,dp(40),1));
            actions.addView(compactButton("Down",()->moveDecoration(n,-1)),new LinearLayout.LayoutParams(0,dp(40),1));
            actions.addView(compactButton("Delete",()->{
                if(!canEdit()||d.locked)return;decorations.remove(n);selectedDecor=-1;quickTarget=0;designEdited();
            }),new LinearLayout.LayoutParams(0,dp(40),1));
        }
        liveLayer("Dial marks",MARK_LOCK,()->selectQuickTarget(8,true),true,analog.markersVisible(),()->{
            AnalogDesign next=analog.showMarkers(!analog.markersVisible());
            if(next.showMarkers&&next.markers==0)next=next.markers(1);
            analogChanged(next);
        });
        liveLayer("Background",BG_LOCK,()->selectQuickTarget(9,true),true,true,null);
    }
    private void moveDecoration(int n,int delta){
        if(!canEdit()||n<0||n>=decorations.size()||decorations.get(n).locked)return;
        int to=n+delta;if(to<0||to>=decorations.size()||decorations.get(to).locked)return;
        if(LayerGeometry.move(decorations,n,delta)){selectedDecor=to;quickTarget=10+to;designEdited();}
    }
    private int decorationCount(boolean icons){
        int count=0;for(Decoration d:decorations)if(d.builtInIcon==icons)count++;
        return count;
    }
    private void pickFaceIcon(){
        if(!canEdit())return;
        if(decorationCount(true)>=MAX_ICONS){Toast.makeText(this,"Up to eight built-in icons.",Toast.LENGTH_SHORT).show();return;}
        String[] labels={"Battery icon","Heart rate icon","Calories icon","Steps icon","Seconds icon","Charging icon","Percent symbol"};
        int[] ids={R.drawable.ic_face_battery,R.drawable.ic_face_heart,R.drawable.ic_face_flame,
            R.drawable.ic_face_steps,R.drawable.ic_face_seconds,R.drawable.ic_face_lightning,R.drawable.ic_face_percent};
        LinearLayout body=column();body.setPadding(dp(8),dp(4),dp(8),dp(4));
        ScrollView scroll=new ScrollView(this);scroll.addView(body);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Add independent icon").setView(scroll)
            .setNegativeButton("Cancel",null).create();
        for(int i=0;i<labels.length;i++){
            final int n=i;
            Button b=button(labels[i],()->{dialog.dismiss();addFaceIcon(labels[n],ids[n]);});
            setIcon(b,ids[i],MINT,false);b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            body.addView(b,new LinearLayout.LayoutParams(-1,dp(48)));
        }
        dialog.show();
    }
    private void addFaceIcon(String label,int resource){
        if(!canEdit()||decorationCount(true)>=MAX_ICONS)return;
        Bitmap bitmap=Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888);
        bitmap.setDensity(Bitmap.DENSITY_NONE);
        android.graphics.drawable.Drawable icon=getDrawable(resource).mutate();
        icon.setBounds(0,0,192,192);icon.draw(new Canvas(bitmap));
        decorations.add(new Decoration(label,bitmap,233,100,32,Color.WHITE,true,false,true));
        selectQuickTarget(10+decorations.size()-1,true);designEdited();
    }
    private void editDecoration(int index){
        if(!canEdit())return;
        if(index<0&&decorationCount(false)>=MAX_DECOR){Toast.makeText(this,"Maximum six decorations.",Toast.LENGTH_SHORT).show();return;}
        Decoration d=index<0?new Decoration("Your text",null,233,100,32,0xffffffff,true,false):decorations.get(index);
        if(d.locked){Toast.makeText(this,"Unlock this layer first.",Toast.LENGTH_SHORT).show();return;}
        LinearLayout fields=column();
        EditText label=field(fields,d.image==null?"Text":"Layer name",d.label,false);
        EditText x=field(fields,"X center (0–466)",""+d.x,true),y=field(fields,"Y center (0–466)",""+d.y,true);
        EditText size=field(fields,d.image==null?"Text size (8–100 px)":"Longest side (16–466 px)",""+d.size,true);
        EditText color=d.image==null||d.builtInIcon?field(fields,"HEX color",String.format(Locale.US,"#%06X",d.color&0xffffff),false):null;
        fieldsDialog(index<0?"Add text":"Edit layer",fields,()->{
            String name=label.getText().toString().trim();
            if(name.isEmpty()||name.length()>60)throw new IllegalArgumentException("Use 1–60 characters");
            int nx=readInt(x,0,466),ny=readInt(y,0,466),ns=readInt(size,d.image==null?8:16,d.image==null?100:466);
            int nc=color==null?d.color:LayerGeometry.color(color.getText().toString());
            Decoration next=d.change(name,nx,ny,ns,nc,d.visible,d.locked);
            if(index<0){if(decorationCount(false)>=MAX_DECOR)return;decorations.add(next);selectedDecor=decorations.size()-1;}
            else{if(decorations.get(index).locked)return;decorations.set(index,next);selectedDecor=index;}
            quickTarget=10+selectedDecor;designEdited();showCanvas();
        });
    }
    private void pickLogo(){
        if(!canEdit()||decorationCount(false)>=MAX_DECOR){Toast.makeText(this,"Up to six decorations.",Toast.LENGTH_SHORT).show();return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/png");i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i,PICK_LOGO);
    }
    private void importLogo(Uri uri)throws IOException{
        if(!canEdit()||decorationCount(false)>=MAX_DECOR)return;
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Invalid PNG");
        o.inJustDecodeBounds=false;o.inSampleSize=1;o.inPreferredConfig=Bitmap.Config.ARGB_8888;
        while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>466)o.inSampleSize*=2;
        Bitmap b;try(InputStream in=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}
        if(b==null)throw new IOException("Unable to decode PNG");
        decorations.add(new Decoration("PNG logo",b,233,125,100,0xffffffff,true,false));
        selectedDecor=decorations.size()-1;quickTarget=10+selectedDecor;designEdited();showCanvas();
    }
    private RectF decorationBounds(Decoration d,Paint p){
        float w,h;
        if(d.image!=null){
            float scale=d.size/(float)Math.max(d.image.getWidth(),d.image.getHeight());
            w=d.image.getWidth()*scale;h=d.image.getHeight()*scale;
        }else{
            p.setTypeface(Typeface.DEFAULT);p.setTextSize(d.size);
            w=p.measureText(d.label);h=p.descent()-p.ascent();
        }
        return new RectF(d.x-w/2,d.y-h/2,d.x+w/2,d.y+h/2);
    }
    private void paintDecorations(Canvas c){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        p.setTextAlign(Paint.Align.CENTER);
        for(Decoration d:decorations){
            if(!d.visible)continue;RectF r=decorationBounds(d,p);
            if(d.image!=null){
                p.setColor(Color.WHITE);
                if(d.builtInIcon)p.setColorFilter(new PorterDuffColorFilter(d.color,PorterDuff.Mode.SRC_IN));
                c.drawBitmap(d.image,null,r,p);
                p.setColorFilter(null);
            }else{p.setColor(d.color);c.drawText(d.label,d.x,d.y-(p.ascent()+p.descent())/2,p);}
        }
    }

    private void buildDesigner(LinearLayout root){
        canvasPage=column();root.addView(canvasPage,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout nameRow=new LinearLayout(this);nameRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout nameBox=column();nameRow.addView(nameBox,new LinearLayout.LayoutParams(0,-2,1));
        designTitle=text(designName,16,WHITE);designTitle.setSingleLine(true);designTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        designTitle.setPadding(0,0,0,0);nameBox.addView(designTitle);
        modeInfo=text("466 × 466 • Digital",11,MUTED);modeInfo.setPadding(0,0,0,0);modeInfo.setSingleLine(true);nameBox.addView(modeInfo);
        modeInfo.setOnClickListener(view->{if(analog.mode!=AnalogDesign.ANALOG&&ClockSpacing.needsSpace(elements[0],elements[1]))fixClockSpacing();});
        undoButton=iconButton("Undo",R.drawable.ic_studio_undo,()->restoreHistory(false));redoButton=iconButton("Redo",R.drawable.ic_studio_redo,()->restoreHistory(true));
        nameRow.addView(undoButton,new LinearLayout.LayoutParams(dp(44),dp(44)));
        nameRow.addView(redoButton,new LinearLayout.LayoutParams(dp(44),dp(44)));
        nameRow.addView(iconButton("Save",R.drawable.ic_studio_save,this::saveDesign),new LinearLayout.LayoutParams(dp(44),dp(44)));
        Button finish=iconButton("Finish design",R.drawable.ic_studio_finish,this::openFinish);
        buttonTone(finish,MINT);setIcon(finish,R.drawable.ic_studio_finish,0xff10241e,true);
        nameRow.addView(finish,new LinearLayout.LayoutParams(dp(44),dp(44)));
        canvasPage.addView(nameRow);

        face=new FaceView();face.setBackgroundColor(Color.TRANSPARENT);
        // Only the canvas is flexible: editing controls remain on screen.
        canvasPage.addView(face,new LinearLayout.LayoutParams(-1,0,1));
        buildQuickInspector(canvasPage);
        LinearLayout tabs=new LinearLayout(this);canvasPage.addView(tabs);
        String[] titles={"Background","Clock","Layers","Styles"};
        for(int i=0;i<titles.length;i++){
            final int n=i;toolButtons[i]=iconButton(titles[i],toolIcons[i],()->showTool(n));
            tabs.addView(toolButtons[i],new LinearLayout.LayoutParams(0,dp(44),1));
        }

        detailPage=column();detailPage.setBackground(rounded(PANEL,20));
        detailPage.setPadding(dp(10),dp(6),dp(10),dp(6));
        toolGrip=new View(this);View handle=toolGrip;handle.setBackground(rounded(0xff65737e,3));
        LinearLayout.LayoutParams grip=new LinearLayout.LayoutParams(dp(32),dp(4));grip.gravity=Gravity.CENTER_HORIZONTAL;grip.bottomMargin=dp(4);detailPage.addView(handle,grip);
        LinearLayout detailHeader=new LinearLayout(this);detailHeader.setGravity(Gravity.CENTER_VERTICAL);
        detailTitle=text("Tools",19,WHITE);detailHeader.addView(detailTitle,new LinearLayout.LayoutParams(0,-2,1));
        detailHeader.addView(iconButton("Done",R.drawable.ic_studio_close,this::showCanvas),new LinearLayout.LayoutParams(dp(60),dp(44)));
        detailPage.addView(detailHeader);
        toolScroll=new ScrollView(this);toolScroll.setFillViewport(true);
        detailPage.addView(toolScroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout toolHost=column();toolScroll.addView(toolHost,new ScrollView.LayoutParams(-1,-2));
        for(int i=0;i<tools.length;i++){tools[i]=panel(toolHost);tools[i].setVisibility(View.GONE);}

        LinearLayout bg=tools[0];bg.addView(text("Background",19,WHITE));
        bg.addView(button("Choose a photo",()->{
            if(!canEdit()||locked(BG_LOCK))return;
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PHOTO);
        }));
        bg.addView(text("Presets",13,MUTED));LinearLayout presets=new LinearLayout(this);bg.addView(presets);
        String[] labels={"Midnight","Ocean","Ember"};
        for(int i=0;i<labels.length;i++){
            final int n=i;presets.addView(compactButton(labels[i],()->{
                if(!canEdit()||locked(BG_LOCK))return;preset=n;background=null;solidColor=null;resetCrop();face.invalidate();invalidateGeneratedDesign();
            }),new LinearLayout.LayoutParams(0,dp(48),1));
        }
        bg.addView(text("Solid colors",13,MUTED));
        int[] colors={0xff111917,0xff000000,0xff142a45,0xff471b24,0xff57472b,0xffddd7c8};
        String[] colorNames={"Forest","Black","Navy","Wine","Bronze","Ivory"};
        for(int start=0;start<colors.length;start+=3){
            LinearLayout row=new LinearLayout(this);bg.addView(row);
            for(int i=start;i<Math.min(start+3,colors.length);i++){
                final int n=i;Button b=compactButton(colorNames[i],()->{
                    if(!canEdit()||locked(BG_LOCK))return;solidColor=colors[n];background=null;resetCrop();face.invalidate();invalidateGeneratedDesign();
                });
                buttonTone(b,colors[i]);
                b.setTextColor(i==5?0xff111917:WHITE);row.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));
            }
        }
        bg.addView(button("Photo zoom / position",this::editCrop));
        bg.addView(button("Custom background HEX color",()->{
            if(!canEdit()||locked(BG_LOCK))return;
            askHex(solidColor==null?0xff111917:solidColor,c->{if(canEdit()&&!locked(BG_LOCK)){solidColor=c;background=null;resetCrop();designEdited();}});
        }));
        bg.addView(text("Photos cover the display; pan is limited to the available crop.",12,MUTED));
        addAnalogControls(tools[1]);
        addLayerControls(tools[2]);addElementControls(tools[2]);
        LinearLayout styles=tools[3];addMarkerControls(styles);styles.addView(text("Clock layouts",19,WHITE));
        styles.addView(button("Horizontal",()->{if(canEdit())clockPreset(true,100);}));
        styles.addView(button("Stacked",()->{if(canEdit())clockPreset(false,100);}));
        styles.addView(button("Minimal",()->{if(canEdit())clockPreset(true,75);}));
        styles.addView(button("Fix digital clock spacing",this::fixClockSpacing));
        styles.addView(text("Digital layouts keep the clock live on the watch. Adjust digital elements in Elements.",13,MUTED));
        previewCheck=new CheckBox(this);previewCheck.setText("Show live-element preview");
        previewCheck.setTextColor(WHITE);previewCheck.setChecked(sample);
        previewCheck.setOnCheckedChangeListener((v,b)->{sample=b;face.invalidate();if(!restoringHistory)recordHistory();});styles.addView(previewCheck);
        styles.addView(button("Reset all elements",()->{
            if(!canEdit())return;resetUnlockedElements();invalidateGeneratedDesign();syncElementControls();
        }));
    }
    private void buildFinish(LinearLayout root){
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(iconButton("Back",R.drawable.ic_studio_back,this::leaveFinish),
            new LinearLayout.LayoutParams(dp(44),dp(44)));
        LinearLayout title=column();heading.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        title.addView(text("Finish design",21,WHITE));
        finishName=text("",12,MUTED);finishName.setSingleLine(true);
        finishName.setEllipsize(android.text.TextUtils.TruncateAt.END);title.addView(finishName);
        root.addView(heading);
        finishPreview=new FaceView(true);
        root.addView(finishPreview,new LinearLayout.LayoutParams(-1,0,1));
        preparedPreview=new ImageView(this);
        preparedPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preparedPreview.setImageResource(R.drawable.preview_charcoal_analog);
        preparedPreview.setContentDescription("Charcoal Analog watch face preview");
        preparedPreview.setVisibility(View.GONE);
        root.addView(preparedPreview,new LinearLayout.LayoutParams(-1,0,1));
        finishPreviewNote=text("Final preview · live data uses sample values where needed.",12,MUTED);
        root.addView(finishPreviewNote);
        LinearLayout device=panel(root);
        device.addView(text("Aolon GTR 3",17,WHITE));
        finishDevice=text("",12,MINT);device.addView(finishDevice);
    }
    private void leaveFinish(){showPage(preparedDial!=null?0:1);}
    private void pickPreparedDial(){
        if(!canEdit())return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_PREPARED);
    }
    private void loadPreparedDial(Uri uri)throws Exception{
        if(!canEdit())return;
        byte[] bytes;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Cannot open BIN");
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;
            while((n=in.read(buffer))!=-1){
                if(n==0)continue;
                if(out.size()+n>PreparedDial.LENGTH)throw new IOException("Not the supplied Charcoal Analog BIN");
                out.write(buffer,0,n);
            }
            bytes=out.toByteArray();
        }
        PreparedDial.validate(bytes);
        // Review the exact external bytes; do not change the current editable design.
        preparedDial=bytes;selectedDial=null;selectedDialId=0;generatedSelected=false;
        generatedDigest=null;generatedLayout=null;
        selectedDialView.setText("Imported "+PreparedDial.NAME+" · SHA-256 verified");
        showPage(FINISH_PAGE);
        transferProgress.setProgress(0);
        transferView.setText("The selected BIN will be uploaded unchanged after device checks.");
        setStatus("Imported BIN verified. Tap Upload to watch.");
        refreshInstall();
    }
    private boolean preparedSelected(){return preparedDial!=null&&selectedDial==preparedDial;}
    private void openFinish(){
        if(!canEdit())return;
        // Opening Finish is a review action only; no generation, scan or write.
        showPage(FINISH_PAGE);
        if(!quickPending&&!transferBusy()){
            setStatus("Ready to upload. Tap Upload to watch.");
            transferView.setText("The app will generate, verify and install your design.");
            transferProgress.setProgress(0);
        }
    }
    private void buildGallery(LinearLayout root){
        root.addView(text("Design workspace",18,WHITE));
        root.addView(button("Import ready-made BIN",this::pickPreparedDial));
        root.addView(text("Currently accepts the supplied Charcoal Analog BIN only.",12,MUTED));
        root.addView(text("Save and reopen designs during this session. Designs are not stored after the app closes.",13,MUTED));
        root.addView(button("New design",()->{
            if(!canEdit())return;
            new AlertDialog.Builder(this).setTitle("Start a new design?")
                .setMessage("Unsaved changes to the current design will be replaced.")
                .setNegativeButton("Cancel",null).setPositiveButton("New design",(d,w)->{
                    if(!canEdit())return;
                    background=null;solidColor=null;preset=0;elements=ElementLayout.defaults();
                    selectedElement=0;clockTypeface=null;clockFontName="Classic";sample=true;analog=AnalogDesign.defaults();
                    designName="Untitled design";extras=ExtraData.defaults();decorations.clear();selectedDecor=-1;lockMask=0;resetCrop();quickTarget=0;restoreEditorState();showPage(1);
                }).show();
        }));
        galleryItems=column();root.addView(galleryItems);
    }
    private void saveDesign(){
        if(!canEdit())return;
        if(sessionDesigns.size()>=6){Toast.makeText(this,"Session gallery is full. Delete a design first (maximum 6).",Toast.LENGTH_LONG).show();return;}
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
                sessionDesigns.add(new DesignSnapshot(n,background,preset,solidColor,elements,clockTypeface,clockFontName,sample,analog,lockMask,zoom,panX,panY,decorations,extras));
                designName=n;designTitle.setText(n);recordHistory();Toast.makeText(this,"Design saved in session gallery.",Toast.LENGTH_SHORT).show();
            }).show();
    }
    private void restoreEditorState(){
        invalidateGeneratedDesign();designTitle.setText(designName);
        fontInfo.setText("Clock font: "+clockFontName);
        previewCheck.setChecked(sample);syncElementControls();syncAnalogControls();refreshLayers();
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
                applySnapshot(design);
                restoreEditorState();showPage(1);
            }),new LinearLayout.LayoutParams(0,-2,1));
            row.addView(button("Upload",()->{
                if(!canEdit())return;
                applySnapshot(design);
                restoreEditorState();openFinish();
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
        card.addView(text("Tap the checkmark in Designer to review and upload. Automatic installation verifies the watch before sending your design.",14,MUTED));
        card.addView(button("Find nearby watches",()->{if(!quickPending&&!transferBusy())startScan();}));
        card.addView(button("Disconnect / stop scan",this::requestDisconnect));
        card.addView(button("Forget saved watch",()->{
            if(!canEdit())return;prefs().edit().remove("verifiedWatch").apply();updateSetupInfo();
            setStatus("Saved watch cleared. Next upload will ask you to select a watch.");
        }));
        root.addView(text("Use Settings for manual protocol diagnostics and transfer logs.",13,MUTED));
    }
    private LinearLayout buildSettings(LinearLayout root){
        LinearLayout general=panel(root);general.addView(text("Face Studio v0.9.7.4",20,WHITE));
        general.addView(text("Standalone watch face compiler",14,MINT));
        general.addView(text("No original BIN is required. Digital, Analog and Hybrid uploads are supported; watch-side analog rotation remains experimental.",14,MUTED));
        LinearLayout advanced=panel(root);advanced.setVisibility(View.GONE);
        // Put the toggle before its panel.
        Button toggle=button("Advanced diagnostics",()->advanced.setVisibility(advanced.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        root.addView(toggle,root.indexOfChild(advanced));
        return advanced;
    }
    private void updateWatchList(){
        if(watchScroll!=null&&watchRows!=null)
            watchScroll.setVisibility(pageIndex==FINISH_PAGE&&!quickPending?View.GONE:watchRows.getVisibility());
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(5),0,dp(5));return t;}
    private void buttonTone(Button b,int color){
        // Explicit rounded ripple drawable, rather than tinting the platform's rectangular button.
        android.graphics.drawable.StateListDrawable fill=new android.graphics.drawable.StateListDrawable();
        int disabled=color==Color.TRANSPARENT?Color.TRANSPARENT:0xff000000|(((color&0x00fefefe)>>>1)+((BG&0x00fefefe)>>>1));
        fill.addState(new int[]{-android.R.attr.state_enabled},rounded(disabled,10));
        fill.addState(new int[0],rounded(color,10));
        android.graphics.drawable.RippleDrawable ripple=new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x338ee6c7),fill,rounded(0xffffffff,10));
        b.setBackgroundTintList(null);
        b.setBackground(new android.graphics.drawable.InsetDrawable(ripple,dp(3),dp(3),dp(3),dp(3)));
        b.setStateListAnimator(null);
    }
    private void setIcon(Button b,int res,int color,boolean stacked){
        android.graphics.drawable.Drawable d=getDrawable(res).mutate();
        d.setTint(color);
        if(b instanceof StudioIconButton){((StudioIconButton)b).setGlyph(d);return;}
        int edge=dp(stacked?17:20);d.setBounds(0,0,edge,edge);
        if(stacked){b.setCompoundDrawables(null,d,null,null);b.setCompoundDrawablePadding(dp(1));}
        else {b.setCompoundDrawables(d,null,null,null);b.setCompoundDrawablePadding(dp(8));}
    }
    // A real vector drawable is drawn at the exact centre, not a text character.
    private class StudioIconButton extends Button {
        private android.graphics.drawable.Drawable glyph;
        StudioIconButton(){super(MainActivity.this);setText("");setAllCaps(false);
            setMinWidth(0);setMinimumWidth(0);setMinHeight(0);setMinimumHeight(0);setPadding(0,0,0,0);}
        void setGlyph(android.graphics.drawable.Drawable value){glyph=value;invalidate();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            if(glyph==null)return;
            int edge=Math.min(dp(24),Math.min(getWidth(),getHeight()));
            int x=(getWidth()-edge)/2,y=(getHeight()-edge)/2;
            glyph.setBounds(x,y,x+edge,y+edge);glyph.setAlpha(isEnabled()?255:90);glyph.draw(c);
        }
    }
    private Button iconButton(String label,int res,Runnable action){
        Button b=new StudioIconButton();buttonTone(b,Color.TRANSPARENT);
        b.setContentDescription(label);
        if(android.os.Build.VERSION.SDK_INT>=26)b.setTooltipText(label);
        b.setOnClickListener(view->action.run());setIcon(b,res,MINT,true);return b;
    }
    private Button labelIconButton(String label,int res,Runnable action){
        Button b=compactButton(label,action);b.setTextSize(10);b.setGravity(Gravity.CENTER);
        b.setContentDescription(label);setIcon(b,res,MINT,true);return b;
    }
    private Button button(String s,Runnable r){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(WHITE);
        buttonTone(b,PANEL);b.setPadding(dp(12),dp(5),dp(12),dp(5));b.setOnClickListener(v->r.run());return b;
    }
    private void setStatus(String s){status.setText(s);}
    private void openCompanion(){if(transferBusy()||quickPending){setStatus("Upload active. Do not open Aolon until it finishes.");return;}Intent i=getPackageManager().getLaunchIntentForPackage("com.yc.aolon");if(i==null)i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.yc.aolon"));try{startActivity(i);}catch(ActivityNotFoundException e){Toast.makeText(this,"Open Aolon manually.",Toast.LENGTH_LONG).show();}}
    private void paintBackground(Canvas c){Paint p=new Paint(3); if(solidColor!=null){c.drawColor(solidColor);return;} if(background!=null){c.drawColor(Color.BLACK);float[] r=LayerGeometry.photo(background.getWidth(),background.getHeight(),zoom,panX,panY);c.drawBitmap(background,null,new RectF(r[0],r[1],r[2],r[3]),p);return;}
        int[][] colors={{0xff090d14,0xff273445},{0xff061b2c,0xff087c88},{0xff200b1d,0xffa43b32}};p.setShader(new RadialGradient(233,165,340,colors[preset][1],colors[preset][0],Shader.TileMode.CLAMP));c.drawRect(0,0,466,466,p);p.setShader(null); }
    private Bitmap render(){Bitmap b=Bitmap.createBitmap(466,466,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);paintBackground(c);paintDialMarkers(c);paintDecorations(c);return b;}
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
        final Bitmap[] clockStrips=new Bitmap[2];
        final Typeface[] clockStripFonts=new Typeface[2];
        final int[] clockStripWidths=new int[2],clockStripHeights=new int[2],clockStripColors=new int[2];
        boolean dragging=false,draggingDecor=false;
        float dragDx,dragDy;
        final boolean readOnly;
        FaceView(){this(false);}
        FaceView(boolean readOnly){
            super(MainActivity.this);this.readOnly=readOnly;
            setContentDescription(readOnly?"Final watch face preview":"Watch face preview. Select an element and drag it, or use the sliders.");
            setClickable(!readOnly);
        }
        private float displaySize(){return Math.min(getWidth(),getHeight())-dp(12);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            float size=displaySize();if(size<=0)return;
            c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/466,size/466);
            Path clip=new Path();clip.addCircle(233,233,231,Path.Direction.CW);c.clipPath(clip);
            paintBackground(c);paintDialMarkers(c);paintDecorations(c);
            if(sample||readOnly){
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
                        if(i<2){
                            if(analog.mode==AnalogDesign.HYBRID){
                                Calendar now=Calendar.getInstance();
                                // The photographed GTR 3 shows 12-hour hybrid digits.
                                int hour=now.get(Calendar.HOUR);
                                values[i]=String.format(Locale.US,"%02d",i==0?(hour==0?12:hour):now.get(Calendar.MINUTE));
                            }
                            drawClockGlyphs(c,i,e,values[i]);
                        }else drawCentered(c,values[i],e.x,e.y,p);
                    }
                }
                if(!readOnly&&quickTarget>=0&&quickTarget<5&&selectedDecor<0&&!elements[selectedElement].hidden&&!(analog.mode==AnalogDesign.ANALOG&&selectedElement<2)){
                ElementLayout.Element e=elements[selectedElement];
                int hw=ElementLayout.halfWidth(selectedElement,e),hh=ElementLayout.halfHeight(selectedElement,e);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);
                p.setColor(0x5579e2ca);c.drawLine(233,0,233,466,p);c.drawLine(0,233,466,233,p);
                p.setColor(MINT);p.setStrokeWidth(2f);
                p.setPathEffect(new DashPathEffect(new float[]{6,4},0));
                c.drawRect(e.x-hw,e.y-hh,e.x+hw,e.y+hh,p);
                p.setPathEffect(null);p.setStyle(Paint.Style.FILL);
                }
                for(int id=0;id<ExtraData.COUNT;id++){
                    ExtraData.Item e=extras[id];if(!e.visible)continue;
                    String value= id==ExtraData.SECONDS?String.format(Locale.US,"%02d",Calendar.getInstance().get(Calendar.SECOND)):ExtraData.EXAMPLES[id];
                    drawExtraGlyphs(c,id,e,value);
                    if(!readOnly&&quickTarget==ExtraData.TARGET+id){
                        int hw=ExtraData.halfWidth(id,e),hh=ExtraData.halfHeight(e);
                        p.setStyle(Paint.Style.STROKE);p.setColor(MINT);p.setStrokeWidth(2);
                        p.setPathEffect(new DashPathEffect(new float[]{6,4},0));c.drawRect(e.x-hw,e.y-hh,e.x+hw,e.y+hh,p);
                        p.setPathEffect(null);p.setStyle(Paint.Style.FILL);
                    }
                }
                paintHands(c);
                if(!readOnly&&quickTarget>=5&&quickTarget<8&&analog.mode!=AnalogDesign.DIGITAL){
                    p.setStyle(Paint.Style.STROKE);p.setColor(MINT);p.setStrokeWidth(1.5f);
                    c.drawCircle(analog.cx,analog.cy,10,p);p.setStyle(Paint.Style.FILL);
                }
                if(analog.mode!=AnalogDesign.DIGITAL||extras[ExtraData.SECONDS].visible)postInvalidateDelayed(1000);
            }
            if(!readOnly&&quickTarget>=10&&selectedDecor>=0&&selectedDecor<decorations.size()){
                Decoration d=decorations.get(selectedDecor);
                if(d.visible){RectF r=decorationBounds(d,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
                    p.setColor(MINT);c.drawRect(r,p);p.setStyle(Paint.Style.FILL);}
            }
            c.restore();
        }
        private void drawClockGlyphs(Canvas c,int i,ElementLayout.Element e,String value){
            Typeface tf=clockTypeface!=null?clockTypeface:Typeface.create("sans-serif",Typeface.BOLD);
            int w=NativeDial.width(i,elements),h=NativeDial.height(i,elements);
            int color=NativeDial.previewClockColor(i,elements);
            try{
                if(clockStrips[i]==null||!tf.equals(clockStripFonts[i])||w!=clockStripWidths[i]||
                   h!=clockStripHeights[i]||color!=clockStripColors[i]){
                    byte[] mask=renderNativeFrames(tf,w,h,NativeDial.frames(i));
                    int[] pixels=new int[mask.length];
                    for(int k=0;k<pixels.length;k++){
                        int a=((mask[k]&255)+8)/17*17;
                        pixels[k]=a==0?0:(a<<24)|(color&0xffffff);
                    }
                    Bitmap next=Bitmap.createBitmap(pixels,w,mask.length/w,Bitmap.Config.ARGB_8888);
                    next.setDensity(Bitmap.DENSITY_NONE);
                    if(clockStrips[i]!=null)clockStrips[i].recycle();
                    clockStrips[i]=next;clockStripFonts[i]=tf;clockStripWidths[i]=w;
                    clockStripHeights[i]=h;clockStripColors[i]=color;
                }
                // Two adjacent fixed-width frames, matching the native digit group.
                Paint glyphPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
                for(int k=0;k<2;k++){
                    int frame=3+value.charAt(k)-'0';
                    float left=e.x-w+k*w,top=e.y-h/2f;
                    c.drawBitmap(clockStrips[i],new Rect(0,frame*h,w,(frame+1)*h),
                        new RectF(left,top,left+w,top+h),glyphPaint);
                }
            }catch(IOException|RuntimeException ex){
                // Do not silently depict a different font when it cannot be compiled.
                p.setColor(0xffffa060);p.setTextSize(18);drawCentered(c,"Font error",e.x,e.y,p);
            }
        }
        final Bitmap[] extraStrips=new Bitmap[ExtraData.COUNT];
        final Typeface[] extraFonts=new Typeface[ExtraData.COUNT];
        final int[] extraWidths=new int[ExtraData.COUNT],extraHeights=new int[ExtraData.COUNT],extraColors=new int[ExtraData.COUNT];
        private void drawExtraGlyphs(Canvas c,int id,ExtraData.Item e,String value){
            Typeface tf=clockTypeface!=null?clockTypeface:Typeface.create("sans-serif",Typeface.BOLD);
            int w=ExtraData.width(e),h=ExtraData.height(e),color=ExtraData.color(e);
            try{
                if(extraStrips[id]==null||!tf.equals(extraFonts[id])||w!=extraWidths[id]||h!=extraHeights[id]||color!=extraColors[id]){
                    byte[] mask=renderNativeFrames(tf,w,h,NativeDial.NUMERIC);
                    int[] pixels=new int[mask.length];
                    for(int k=0;k<pixels.length;k++){
                        int a=((mask[k]&255)+8)/17*17;pixels[k]=a==0?0:(a<<24)|(color&0xffffff);
                    }
                    Bitmap next=Bitmap.createBitmap(pixels,w,mask.length/w,Bitmap.Config.ARGB_8888);next.setDensity(Bitmap.DENSITY_NONE);
                    if(extraStrips[id]!=null)extraStrips[id].recycle();
                    extraStrips[id]=next;extraFonts[id]=tf;extraWidths[id]=w;extraHeights[id]=h;extraColors[id]=color;
                }
                Paint glyph=new Paint(Paint.FILTER_BITMAP_FLAG);
                for(int k=0;k<value.length();k++){
                    int frame=3+value.charAt(k)-'0';float left=e.x-value.length()*w/2f+k*w,top=e.y-h/2f;
                    c.drawBitmap(extraStrips[id],new Rect(0,frame*h,w,(frame+1)*h),new RectF(left,top,left+w,top+h),glyph);
                }
            }catch(IOException|RuntimeException ex){p.setColor(0xffffa060);p.setTextSize(18);drawCentered(c,"Font error",e.x,e.y,p);}
        }
        void releaseClockPreview(){
            for(int i=0;i<extraStrips.length;i++)if(extraStrips[i]!=null){extraStrips[i].recycle();extraStrips[i]=null;}
            for(int i=0;i<clockStrips.length;i++)if(clockStrips[i]!=null){
                clockStrips[i].recycle();clockStrips[i]=null;
            }
        }
        private void drawCentered(Canvas c,String value,float x,float y,Paint paint){
            c.drawText(value,x,y-(paint.ascent()+paint.descent())/2,paint);
        }
        @Override public boolean performClick(){super.performClick();return true;}
        @Override public boolean onTouchEvent(MotionEvent event){
            if(readOnly)return false;
            float size=displaySize();
            if(size<=0)return false;
            float x=(event.getX()-(getWidth()-size)/2)*466/size;
            float y=(event.getY()-(getHeight()-size)/2)*466/size;
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(!canEdit())return false;
                    if((x-233)*(x-233)+(y-233)*(y-233)>233*233)return false;
                    for(int i=decorations.size()-1;i>=0;i--){
                        Decoration d=decorations.get(i);
                        if(!d.visible||d.locked)continue;
                        RectF bounds=decorationBounds(d,new Paint(3));bounds.inset(-8,-8);
                        if(bounds.contains(x,y)){
                            selectQuickTarget(10+i,false);face.invalidate();
                            dragDx=d.x-x;dragDy=d.y-y;dragging=true;draggingDecor=true;beginHistoryGesture();
                            getParent().requestDisallowInterceptTouchEvent(true);return true;
                        }
                    }
                    if(!sample)return false;
                    int best=-1;double distance=Double.POSITIVE_INFINITY;
                    for(int i=0;i<ElementLayout.COUNT;i++){
                        ElementLayout.Element e=elements[i];
                        if(e.hidden||locked(i)||(analog.mode==AnalogDesign.ANALOG&&i<2))continue;
                        if(Math.abs(x-e.x)>ElementLayout.halfWidth(i,e)+10||
                            Math.abs(y-e.y)>ElementLayout.halfHeight(i,e)+10)continue;
                        double d=Math.hypot(x-e.x,y-e.y);
                        if(d<distance){distance=d;best=i;}
                    }
                    for(int i=0;i<ExtraData.COUNT;i++){
                        ExtraData.Item e=extras[i];
                        if(!e.visible||e.locked||Math.abs(x-e.x)>ExtraData.halfWidth(i,e)+10||
                            Math.abs(y-e.y)>ExtraData.halfHeight(e)+10)continue;
                        double d=Math.hypot(x-e.x,y-e.y);
                        if(d<distance){distance=d;best=ExtraData.TARGET+i;}
                    }
                    if(best<0)return false;
                    selectQuickTarget(best,false);
                    if(extraTarget(best)){ExtraData.Item e=extras[best-ExtraData.TARGET];dragDx=e.x-x;dragDy=e.y-y;}
                    else{dragDx=elements[best].x-x;dragDy=elements[best].y-y;}
                    dragging=true;draggingDecor=false;beginHistoryGesture();getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if(!dragging)return false;
                    if(transferBusy())return true;
                    int nx=Math.round(x+dragDx),ny=Math.round(y+dragDy);
                    if(Math.abs(nx-233)<=6)nx=233;if(Math.abs(ny-233)<=6)ny=233;
                    if(draggingDecor&&selectedDecor>=0&&selectedDecor<decorations.size()){
                        Decoration d=decorations.get(selectedDecor);
                        if(!d.locked&&canEdit()){decorations.set(selectedDecor,d.position(nx,ny));designEdited();}
                    }else if(extraTarget(quickTarget)){int id=quickTarget-ExtraData.TARGET;changeExtra(id,extras[id].position(nx,ny));}
                    else changeElement(elements[selectedElement].position(nx,ny));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if(!dragging)return false;
                    dragging=false;draggingDecor=false;endHistoryGesture();refreshLayers();getParent().requestDisallowInterceptTouchEvent(false);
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
        ExtraDial.validateExact(selectedDial,generatedLayout,analog,extras,generatedDigest);
    }
    private void invalidateGeneratedDesign(){
        recordHistory();if(!historyGesture)refreshLayers();syncQuickControls();
        if(quickPending)cancelQuick("Design changed. Tap Upload to watch again.");
        if(generatedSelected){
            generatedSelected=false;selectedDial=null;selectedDialId=0;
            generatedDigest=null;generatedLayout=null;
            if(selectedDialView!=null)selectedDialView.setText("Design changed. Generate custom watch face again.");
            if(transferView!=null&&!transferBusy())transferView.setText("Regenerate before installing.");
            refreshInstall();
        }
    }
    private void selectElement(int i){selectedDecor=-1;selectedElement=i;quickTarget=i;syncElementControls();}
    private void changeElement(ElementLayout.Element e){
        if(!canEdit()||locked(selectedElement)||(analog.mode==AnalogDesign.ANALOG&&selectedElement<2)){syncElementControls();return;}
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
        elementHidden.setEnabled(!locked(selectedElement)&&!(analog.mode==AnalogDesign.ANALOG&&selectedElement<2));
        elementXBar.setEnabled(!locked(selectedElement));elementYBar.setEnabled(!locked(selectedElement));elementScaleBar.setEnabled(!locked(selectedElement));
        syncVisibility();
        for(int i=0;i<elementButtons.length;i++)if(elementButtons[i]!=null){
            elementButtons[i].setEnabled(analog.mode!=AnalogDesign.ANALOG||i>=2);
            elementButtons[i].setTextColor(i==selectedElement?MINT:WHITE);
        }
        boolean fits=ElementLayout.fitsCircle(selectedElement,e);
        elementInfo.setText(ElementLayout.NAMES[selectedElement]+" • X "+e.x+", Y "+e.y+" • "+e.scale+"% • "+(e.rgb==ElementLayout.ORIGINAL?"Original color":String.format(Locale.US,"#%06X",elementPreviewColor(selectedElement,e)&0xffffff))+
            (e.hidden?" • Hidden":"")+(fits||e.hidden?"":"\nMay be clipped by the circular display."));
        elementInfo.setTextColor(fits||e.hidden?MUTED:0xffffa060);
        syncingControls=false;syncQuickControls();
    }
    private void syncVisibility(){
        boolean before=syncingControls;syncingControls=true;
        try{
            if(styleMarksCheck!=null){styleMarksCheck.setChecked(analog.markersVisible());styleMarksCheck.setEnabled(!locked(MARK_LOCK));}
        }finally{syncingControls=before;}
    }
    private SeekBar elementSlider(LinearLayout root,String title,int max,java.util.function.IntConsumer action){
        root.addView(text(title,14,WHITE));SeekBar bar=new SeekBar(this);bar.setMax(max);root.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onProgressChanged(SeekBar b,int progress,boolean user){
                if(user&&!syncingControls)action.accept(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar b){beginHistoryGesture();}
            @Override public void onStopTrackingTouch(SeekBar b){endHistoryGesture();refreshLayers();}
        });return bar;
    }
    private void addElementControls(LinearLayout root){
        root.addView(button("Dial mark styles",()->showTool(3)));
        root.addView(button("Hide all optional elements",()->{
            if(!canEdit())return;
            for(int i=0;i<elements.length;i++)if(!locked(i))elements[i]=elements[i].visibility(true);
            for(int i=0;i<decorations.size();i++){
                Decoration d=decorations.get(i);if(!d.locked&&d.visible)decorations.set(i,d.change(d.label,d.x,d.y,d.size,d.color,false,false));
            }
            AnalogDesign next=locked(MARK_LOCK)?analog:analog.showMarkers(false);
            for(int i=0;i<3;i++)if(!locked(i+5))next=next.handVisible(i,false);
            analogChanged(next);syncElementControls();
        }));
        root.addView(text("Edit element",19,WHITE));
        root.addView(text("For live position and size, tap a layer above to return to the canvas. Extra color and reset controls are below.",13,MUTED));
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
        root.addView(button("Exact position / size",this::editExactElement));
        root.addView(button("Custom element HEX color",()->{
            final int n=selectedElement;if(!canEdit()||locked(n))return;
            askHex(elementPreviewColor(n,elements[n]),c->{if(canEdit()&&!locked(n)){selectElement(n);changeElement(elements[n].color(ElementLayout.rgb565(c)));}});
        }));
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
            resetUnlockedElements();invalidateGeneratedDesign();syncElementControls();
        }));
        syncElementControls();
    }

    private void chooseClockFont(Typeface font,String name){
        if(!canEdit()||locked(0)||locked(1))return;
        clockTypeface=font;clockFontName=name;
        fontInfo.setText("Clock font: "+clockFontName);
        invalidateGeneratedDesign();face.invalidate();
    }
    private void updateModeLabel(){
        if(modeInfo==null)return;
        boolean close=analog.mode!=AnalogDesign.ANALOG&&ClockSpacing.needsSpace(elements[0],elements[1]);
        modeInfo.setText("466 × 466 • "+AnalogDesign.MODES[analog.mode]+(close?" • Fix spacing":""));
        modeInfo.setTextColor(close?0xffffa060:MUTED);
        modeInfo.setContentDescription(close?"Clock digits too close. Tap to fix spacing.":modeInfo.getText());
    }
    private void fixClockSpacing(){
        if(!canEdit()||locked(0)||locked(1)||analog.mode==AnalogDesign.ANALOG){
            Toast.makeText(this,"Show and unlock both digital groups first.",Toast.LENGTH_SHORT).show();return;
        }
        ElementLayout.Element[] pair=ClockSpacing.separate(elements[0],elements[1]);
        if(pair==null){
            Toast.makeText(this,"Not enough room on this row. Move the clock inward or reduce size.",Toast.LENGTH_LONG).show();return;
        }
        if(pair[0]==elements[0]&&pair[1]==elements[1]){
            Toast.makeText(this,"Digital clock spacing is already clear.",Toast.LENGTH_SHORT).show();return;
        }
        elements[0]=pair[0];elements[1]=pair[1];invalidateGeneratedDesign();syncElementControls();
        Toast.makeText(this,"Digital clock spacing adjusted. Preview updated.",Toast.LENGTH_SHORT).show();
    }
    private void clockPreset(boolean horizontal,int scale){
        if(!canEdit()||locked(0)||locked(1))return;
        elements[0]=ElementLayout.clamp(0,elements[0].size(scale).position(horizontal?176:233,horizontal?154:150));
        elements[1]=ElementLayout.clamp(1,elements[1].size(scale).position(horizontal?290:233,horizontal?154:230));
        invalidateGeneratedDesign();syncElementControls();
    }
    private void analogChanged(AnalogDesign design){
        if(!canEdit()||!allowedAnalogChange(design)){syncAnalogControls();syncElementControls();return;}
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
            @Override public void onStartTrackingTouch(SeekBar b){beginHistoryGesture();}
            @Override public void onStopTrackingTouch(SeekBar b){endHistoryGesture();refreshLayers();}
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
        return AnalogDesign.COLORS.length;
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
        String[] colors={"White","Gold","Mint","Coral","Blue","Black","Silver","Red","Amber","Purple","Turquoise","Lime","Custom"};
        analogPanel=column();root.addView(analogPanel);
        analogPanel.addView(text("Analog hands",19,WHITE));
        LinearLayout handRow=new LinearLayout(this);analogPanel.addView(handRow);
        for(int i=0;i<3;i++){
            final int n=i;handButtons[i]=compactButton(AnalogDesign.HANDS[i],()->{selectedHand=n;quickTarget=n+5;syncAnalogControls();});
            handRow.addView(handButtons[i],new LinearLayout.LayoutParams(0,dp(48),1));
        }
        analogInfo=text("",14,MINT);analogPanel.addView(analogInfo);
        handLength=analogSlider(analogPanel,"Hand length",100,v->analogChanged(analog.hand(selectedHand,analog.hand(selectedHand).length(AnalogDesign.LENGTH_MIN[selectedHand]+v))));
        handWidth=analogSlider(analogPanel,"Hand width",28,v->analogChanged(analog.hand(selectedHand,analog.hand(selectedHand).width(v+2))));
        handShape=analogSpinner(analogPanel,"Hand shape",AnalogDesign.SHAPES,n->{if(n!=analog.hand(selectedHand).shape)analogChanged(analog.hand(selectedHand,analog.hand(selectedHand).shape(n)));});
        handColor=analogSpinner(analogPanel,"Hand color",colors,n->{if(n<AnalogDesign.COLORS.length&&AnalogDesign.COLORS[n]!=analog.hand(selectedHand).color)analogChanged(analog.hand(selectedHand,analog.hand(selectedHand).color(AnalogDesign.COLORS[n])));});
        analogPanel.addView(button("Custom hand HEX color",()->{
            final int n=selectedHand;if(!canEdit()||locked(n+5))return;
            askHex(analog.hand(n).color,c->analogChanged(analog.hand(n,analog.hand(n).color(c))));
        }));
        centerX=analogSlider(analogPanel,"Pivot X",80,v->analogChanged(analog.center(v+193,analog.cy)));
        centerY=analogSlider(analogPanel,"Pivot Y",80,v->analogChanged(analog.center(analog.cx,v+193)));
        secondCheck=new CheckBox(this);secondCheck.setText("Show selected hand");secondCheck.setTextColor(WHITE);analogPanel.addView(secondCheck);
        secondCheck.setOnCheckedChangeListener((v,b)->{if(!syncingAnalog&&b!=analog.handSelected(selectedHand))analogChanged(analog.handVisible(selectedHand,b));});
        analogPanel.addView(button("Reset analog hands",()->{
            AnalogDesign defaults=AnalogDesign.defaults(),next=analog.center(233,233);
            for(int i=0;i<3;i++)next=next.hand(i,defaults.hand(i));
            analogChanged(next);
        }));
        syncAnalogControls();
    }
    private void addMarkerControls(LinearLayout root){
        root.addView(text("Dial marks",19,WHITE));
        root.addView(button("Clean dial • no marks or rings",()->{
            if(canEdit()&&!locked(MARK_LOCK))analogChanged(analog.showMarkers(false).markers(0));
        }));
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
        markerColor=analogSpinner(root,"Mark color",new String[]{"White","Gold","Mint","Coral","Blue","Black","Silver","Red","Amber","Purple","Turquoise","Lime","Custom"},n->{
            if(n<AnalogDesign.COLORS.length&&AnalogDesign.COLORS[n]!=analog.markerColor)analogChanged(analog.markerColor(AnalogDesign.COLORS[n]));
        });
        root.addView(button("Custom marks HEX color",()->{
            if(canEdit()&&!locked(MARK_LOCK))askHex(analog.markerColor,c->analogChanged(analog.markerColor(c)));
        }));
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
            if(markerType!=null){markerType.setSelection(analog.markers);markerType.setEnabled(!locked(MARK_LOCK));}
            if(markerColor!=null){markerColor.setSelection(colorIndex(analog.markerColor));markerColor.setEnabled(!locked(MARK_LOCK));}
            if(markerRadiusBar!=null){markerRadiusBar.setProgress(analog.markerRadius-AnalogDesign.MARKER_MIN_RADIUS);markerRadiusBar.setEnabled(!locked(MARK_LOCK));}
            if(markerSizeBar!=null){markerSizeBar.setProgress(analog.markerSize-AnalogDesign.MARKER_MIN_SIZE);markerSizeBar.setEnabled(!locked(MARK_LOCK));}
            if(markerInfo!=null)markerInfo.setText((analog.markersVisible()?"Visible":"Hidden")+" • Radius "+analog.markerRadius+" px • Size "+analog.markerSize+"%");
            syncVisibility();
            AnalogDesign.Hand h=analog.hand(selectedHand);
            handLength.setMax(AnalogDesign.LENGTH_MAX[selectedHand]-AnalogDesign.LENGTH_MIN[selectedHand]);
            handLength.setProgress(h.length-AnalogDesign.LENGTH_MIN[selectedHand]);
            boolean editable=!locked(selectedHand+5);handLength.setEnabled(editable);handWidth.setEnabled(editable);handShape.setEnabled(editable);handColor.setEnabled(editable);secondCheck.setEnabled(editable);centerX.setEnabled((lockMask&0xe0)==0);centerY.setEnabled((lockMask&0xe0)==0);
            handWidth.setMax(AnalogDesign.WIDTH_MAX[selectedHand]-2);handWidth.setProgress(h.width-2);
            handShape.setSelection(h.shape);handColor.setSelection(colorIndex(h.color));
            centerX.setProgress(analog.cx-193);centerY.setProgress(analog.cy-193);
            secondCheck.setChecked(analog.handSelected(selectedHand));
            analogInfo.setText(AnalogDesign.HANDS[selectedHand]+" • "+h.length+" px length • "+h.width+" px width • Pivot "+analog.cx+", "+analog.cy);
            updateModeLabel();
            if(analog.mode!=AnalogDesign.DIGITAL)refreshHandSprites();
            face.invalidate();refreshInstall();
        }finally{syncingAnalog=false;syncQuickControls();}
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
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==BT_ON){if(result==RESULT_OK){if(quickPending)quickConnectOrScan();else startScan();}else if(quickPending)cancelQuick("Bluetooth was not enabled.");return;}if(result!=RESULT_OK||data==null||data.getData()==null){return;}Uri uri=data.getData();try{if(req==PICK_PREPARED){try{loadPreparedDial(uri);}catch(Exception e){Toast.makeText(this,"BIN rejected: "+e.getMessage(),Toast.LENGTH_LONG).show();}return;}if(req==PICK_LOGO){importLogo(uri);return;}if(req==EXPORT_HANDS){if(canEdit())writeHandAssets(uri);return;}if(req==SAVE_CUSTOM){if(!generatedSelected||selectedDial==null)throw new IOException("Generate a custom dial first");validateCurrentDesign();try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Cannot save");out.write(selectedDial);}Toast.makeText(this,"Custom BIN saved",Toast.LENGTH_LONG).show();return;}if(req==PICK_FONT){if(!transferBusy())importClockFont(uri);return;}if(req==SELECT_DIAL){if(!quickPending&&!transferBusy())loadDial(uri);return;}if(req==BIN){inspectBin(uri);return;}if(req==PHOTO){if(!canEdit()||locked(BG_LOCK))return;BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Unsupported image");o.inJustDecodeBounds=false;o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1024)o.inSampleSize*=2;try(InputStream in=getContentResolver().openInputStream(uri)){Bitmap b=BitmapFactory.decodeStream(in,null,o);if(b==null)throw new IOException("Unsupported image");background=b;solidColor=null;resetCrop();designEdited();}}else if(req==SAVE){try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null||!render().compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Unable to save");}Toast.makeText(this,"Background saved",Toast.LENGTH_LONG).show();}}catch(Exception e){Toast.makeText(this,"Image error: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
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
        boolean active=quickPending||transferBusy();
        if(cancelButton!=null){
            cancelButton.setVisibility(active||(pageIndex==FINISH_PAGE&&gattReady)?View.VISIBLE:View.GONE);
            cancelButton.setText(active?"Cancel":"Disconnect");
        }
        if(continueButton!=null)continueButton.setEnabled(!active);
        updateWatchList();
        if(transferProgress!=null)transferProgress.setVisibility(active?View.VISIBLE:View.GONE);
        if(transferView!=null)transferView.setVisibility(active?View.VISIBLE:View.GONE);
        syncQuickControls();
        if(installDialButton!=null)installDialButton.setEnabled(
            !quickPending&&!transferBusy()&&(analog.mode==AnalogDesign.DIGITAL||generatedSelected)&&uploader==null&&gattReady&&probeStage==8&&dialCompatible&&dialQueryWritten&&
            selectedDial!=null&&selectedDial.length<=dialCapacity);
    }
    private android.content.SharedPreferences prefs(){return getSharedPreferences("face-studio-setup",MODE_PRIVATE);}
    private void updateSetupInfo(){
        if(setupInfo!=null)setupInfo.setText("Native compiler • No BIN required • "+
            (prefs().contains("verifiedWatch")?"Watch remembered":"Choose watch on first upload"));
        if(finishDevice!=null)finishDevice.setText(prefs().contains("verifiedWatch")?
            "Remembered watch • automatic connection":"Select your watch on first upload");
    }
    private static boolean isGtrName(String name){
        String n=name==null?"":name.toUpperCase(Locale.US).replace(" ","");
        return n.contains("AOLON")&&n.contains("GTR3");
    }
    private void requestQuickUpload(){
        if(pageIndex!=FINISH_PAGE||quickPending||transferBusy())return;
        if(preparedDial!=null&&!prefs().getBoolean("charcoalWarningAccepted",false)){
            new AlertDialog.Builder(this).setTitle("First upload of Charcoal Analog")
                .setMessage("This independently generated face has passed local binary checks, but has not yet been tested on the physical watch. It replaces the downloadable dial. Keep your watch charged and the official app available for recovery.")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->{
                    prefs().edit().putBoolean("charcoalWarningAccepted",true).apply();requestQuickUpload();
                }).show();return;
        }
        if(preparedDial==null&&analog.mode!=AnalogDesign.DIGITAL&&!prefs().getBoolean("analogWarningAccepted",false)){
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
        if(pageIndex!=FINISH_PAGE||quickPending||transferBusy())return;
        stopScan("");closeGatt();
        watchRows.setVisibility(View.GONE);updateWatchList();
        quickPending=true;refreshInstall();
        transferProgress.setProgress(0);
        updateSetupInfo();
        quickGenerateAndConnect();
    }
    private void quickGenerateAndConnect(){
        if(!quickPending)return;
        setStatus(preparedDial!=null?"Checking imported BIN…":"Generating your watch face…");
        // Let the status paint before the existing synchronous encoder runs.
        handler.post(()->{
            if(!quickPending)return;
            if(preparedDial!=null){
                try{
                    selectedDialId=PreparedDial.validate(preparedDial);
                    selectedDial=preparedDial;generatedSelected=false;generatedDigest=null;generatedLayout=null;
                }catch(Exception e){cancelQuick("BIN rejected: "+e.getMessage());return;}
            }else generateCustomDial();
            if(!quickPending)return;
            if((!generatedSelected&&!preparedSelected())||selectedDial==null){cancelQuick("Generation or import failed.");return;}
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
        if((!generatedSelected&&!preparedSelected())||selectedDial==null||selectedDial.length>dialCapacity){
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
            byte[][] extraMasks=new byte[ExtraData.COUNT][];
            Typeface extraFont=clockTypeface!=null?clockTypeface:Typeface.create("sans-serif",Typeface.BOLD);
            for(int id:ExtraData.selected(extras)){
                ExtraData.Item e=extras[id];
                extraMasks[id]=renderNativeFrames(extraFont,ExtraData.width(e),ExtraData.height(e),NativeDial.NUMERIC);
            }
            byte[] generated=ExtraDial.make(pixels,settings,masks,analog,extras,extraMasks);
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
        if(analog.mode!=AnalogDesign.DIGITAL&&!generatedSelected&&!preparedSelected()){setStatus("Generate an analog design first; nothing sent.");return;}
        if(!permitted()||gatt==null||!gattReady||probeStage!=8||!dialCompatible||!dialQueryWritten||negotiatedMtu!=247||
                selectedDial==null||selectedDial.length>dialCapacity||uploader!=null)return;
        final BluetoothGatt session=gatt;
        final BluetoothGattCharacteristic command=probeChar(session,0x55ff,0x33f1);
        final BluetoothGattCharacteristic data=probeChar(session,0x56ff,0x34f1);
        if(command==null||data==null||(command.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE)==0||
                (data.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)==0){
            setStatus("Required write channels missing; nothing sent.");return;
        }
        try{if(preparedSelected())PreparedDial.validate(selectedDial);else if(generatedSelected)validateCurrentDesign();else DialTransfer.validateOriginal(selectedDial);}catch(Exception e){setStatus("File check failed; nothing sent: "+e.getMessage());return;}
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
    @Override protected void onDestroy(){if(toolDialog!=null)toolDialog.dismiss();if(face!=null)face.releaseClockPreview();if(finishPreview!=null)finishPreview.releaseClockPreview();stopScan("");closeGatt();handler.removeCallbacksAndMessages(null);super.onDestroy();}
}
