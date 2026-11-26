package com.stilltune.tuner;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BG = 0xff111715, PANEL = 0xff1c2521, BORDER = 0xff34423b,
        INK = 0xfff2f5f2, MUTED = 0xffa2b1a9, GREEN = 0xffb3e7c6, AMBER = 0xffefc58e;
    private static final int MIC_REQUEST = 11;
    private TextView autoButton, manualButton, note, frequency, status, hint, mic;
    private final TextView[] strings = new TextView[6];
    private Gauge gauge;
    private boolean auto = true, resumed, requested;
    private int selected = 0, detected = -1, generation = 0, misses;
    private double smoothed = Double.NaN;
    private AudioInput input;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        auto = getPreferences(MODE_PRIVATE).getBoolean("auto", true);
        selected = Math.max(0, Math.min(5, getPreferences(MODE_PRIVATE).getInt("selected", 0)));
        requested = getPreferences(MODE_PRIVATE).getBoolean("requested", false);
        buildUI();
    }
    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color, float radius, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke); return d;
    }
    private TextView text(String label, int size, int color, boolean medium) {
        TextView t = new TextView(this); t.setText(label); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL)); return t;
    }
    private LinearLayout vertical() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout horizontal() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void add(LinearLayout parent, View view, int height, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, height < 0 ? height : dp(height)); p.topMargin = dp(top); parent.addView(view,p);
    }
    private void buildUI() {
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setVerticalScrollBarEnabled(false); scroll.setBackgroundColor(BG);
        LinearLayout root = vertical(); root.setGravity(Gravity.CENTER_HORIZONTAL); root.setPadding(dp(24),dp(24),dp(24),dp(22));
        scroll.addView(root, new ScrollView.LayoutParams(-1,-2)); setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 35) scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom); return insets;
        });
        TextView title = text("stilltune", 29, INK, true); title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        TextView sub = text("GUITAR TUNER  /  A4 = 440 Hz", 11, MUTED, true); sub.setGravity(Gravity.START); sub.setLetterSpacing(.09f);
        add(root,title,39,0); add(root,sub,20,4);
        LinearLayout modes = horizontal(); modes.setPadding(dp(4),dp(4),dp(4),dp(4)); modes.setBackground(shape(PANEL,17,BORDER));
        autoButton = text("Auto",15,INK,true); manualButton = text("Manual",15,INK,true);
        modes.addView(autoButton,new LinearLayout.LayoutParams(0,dp(44),1)); modes.addView(manualButton,new LinearLayout.LayoutParams(0,dp(44),1));
        autoButton.setOnClickListener(v -> setMode(true)); manualButton.setOnClickListener(v -> setMode(false)); add(root,modes,52,24);
        LinearLayout card = vertical(); card.setGravity(Gravity.CENTER_HORIZONTAL); card.setPadding(dp(12),dp(20),dp(12),dp(20)); card.setBackground(shape(PANEL,24,BORDER));
        note = text("—",78,INK,true); add(card,note,94,0);
        frequency = text("Waiting for a note",14,MUTED,false); add(card,frequency,22,0);
        gauge = new Gauge(); add(card,gauge,108,10);
        status = text("Pluck a string",20,INK,true); add(card,status,34,4);
        hint = text("Play one open string at a time",12,MUTED,false); add(card,hint,-2,3);
        add(root,card,-2,22);
        TextView stringLabel = text("STANDARD TUNING",11,MUTED,true); stringLabel.setLetterSpacing(.12f); stringLabel.setGravity(Gravity.START); add(root,stringLabel,22,24);
        LinearLayout row = horizontal();
        for(int i=0;i<6;i++) {
            final int index=i; LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,dp(58),1); if(i>0)p.leftMargin=dp(5);
            TextView b=text(Tuning.NOTES[i]+"\n"+Tuning.OCTAVES[i],17,INK,true); b.setLineSpacing(dp(2),1); b.setContentDescription("String "+(6-i)+", "+Tuning.NOTES[i]+Tuning.OCTAVES[i]);
            b.setOnClickListener(v -> { detected=-1; selected=index; setMode(false); }); strings[i]=b; row.addView(b,p);
        }
        add(root,row,58,8);
        TextView stringHelp=text("Tap any string for manual tuning",12,MUTED,false); add(root,stringHelp,22,9);
        View space=new View(this); root.addView(space,new LinearLayout.LayoutParams(-1,0,1));
        mic=text("●  Listening  ·  On-device audio",12,MUTED,false); mic.setOnClickListener(v -> retry()); add(root,mic,48,14);
        updateButtons(); showIdle();
    }
    private void setMode(boolean value) {
        if (!value && auto && detected >= 0) selected = detected;
        auto=value; detected=-1; smoothed=Double.NaN; misses=0;
        getPreferences(MODE_PRIVATE).edit().putBoolean("auto",auto).putInt("selected",selected).apply();
        updateButtons(); showIdle();
    }
    private void updateButtons() {
        autoButton.setBackground(shape(auto?GREEN:PANEL,13,0)); autoButton.setTextColor(auto?BG:MUTED); autoButton.setSelected(auto);
        manualButton.setBackground(shape(!auto?GREEN:PANEL,13,0)); manualButton.setTextColor(!auto?BG:MUTED); manualButton.setSelected(!auto);
        int active = auto ? detected : selected;
        for(int i=0;i<6;i++) {
            boolean on = i==active; strings[i].setBackground(shape(on?GREEN:PANEL,14,on?0:BORDER)); strings[i].setTextColor(on?BG:INK); strings[i].setSelected(on);
        }
    }
    private void showIdle() {
        note.setText(auto?"—":Tuning.NOTES[selected]+Tuning.OCTAVES[selected]); note.setTextColor(INK);
        frequency.setText(auto?"Waiting for a note":String.format(Locale.US,"Target  %.1f Hz",Tuning.TARGETS[selected]));
        status.setText("Pluck a string"); status.setTextColor(INK); hint.setText(auto?"Play one open string at a time":"Tune the selected open string"); gauge.setPitch(Double.NaN,false); updateButtons();
    }
    private void onPitch(double hz) {
        if(!Double.isFinite(hz)) { if(++misses>=4) { smoothed=Double.NaN; detected=-1; showIdle(); } return; }
        misses=0;
        if(!Double.isFinite(smoothed) || Math.abs(Tuning.cents(hz,smoothed))>55) smoothed=hz;
        else smoothed=.65*smoothed+.35*hz;
        int index=auto?Tuning.closest(smoothed):selected;
        detected=index;
        double cents=Tuning.cents(smoothed,Tuning.TARGETS[index]); boolean inTune=Math.abs(cents)<=Tuning.TOLERANCE;
        note.setText(Tuning.NOTES[index]+Tuning.OCTAVES[index]); note.setTextColor(inTune?GREEN:INK);
        frequency.setText(String.format(Locale.US,"%.1f Hz  /  %.1f Hz target",smoothed,Tuning.TARGETS[index]));
        status.setText(inTune?"In tune":cents<0?"Too flat":"Too sharp"); status.setTextColor(inTune?GREEN:AMBER);
        hint.setText(inTune?"You're right on target":Math.abs(cents)>250?"Check the string and target note":cents<0?"Tighten the string gently":"Loosen the string gently");
        gauge.setPitch(cents,inTune); updateButtons();
    }
    @Override protected void onResume() { super.onResume(); resumed=true; ensureMic(); }
    @Override protected void onPause() { resumed=false; stopAudio(); super.onPause(); }
    private void ensureMic() {
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) { startAudio(); return; }
        mic.setText("Microphone permission needed · Tap to enable");
        if(!requested) { requested=true; getPreferences(MODE_PRIVATE).edit().putBoolean("requested",true).apply(); requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC_REQUEST); }
    }
    private void retry() {
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) { if(input==null)startAudio(); }
        else if(shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC_REQUEST);
        else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(requestCode,permissions,results);
        if(requestCode==MIC_REQUEST && resumed && results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED) startAudio();
    }
    private void startAudio() {
        if(!resumed || input!=null)return; final int token=++generation;
        mic.setText("●  Listening  ·  On-device audio");
        input=new AudioInput(new AudioInput.Listener() {
            public void onPitch(double hz) { runOnUiThread(() -> { if(resumed && generation==token)MainActivity.this.onPitch(hz); }); }
            public void onError(String message) { runOnUiThread(() -> { if(generation==token){stopAudio(); mic.setText(message);} }); }
        }); input.start();
    }
    private void stopAudio() {
        generation++; if(input!=null){input.stop(); input=null;} smoothed=Double.NaN; detected=-1; misses=0; showIdle();
    }
    private final class Gauge extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); double cents=Double.NaN; boolean tuned;
        Gauge(){super(MainActivity.this); setContentDescription("Pitch deviation meter");}
        void setPitch(double c,boolean t){cents=c;tuned=t;invalidate();}
        private void line(Canvas c,float x,float y,float x2,float y2,int color,float width){p.setColor(color);p.setStrokeWidth(dp(width));p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c); float left=dp(18),right=getWidth()-dp(18),center=(left+right)/2f, y=dp(42),range=right-left;
            p.setColor(0xff304439); c.drawRoundRect(center-range*.035f,y-dp(21),center+range*.035f,y+dp(21),dp(5),dp(5),p);
            for(int i=-10;i<=10;i++){float x=center+range*i/20f; float h=dp(i%5==0?18:8); line(c,x,y-h/2,x,y+h/2,i==0?GREEN:BORDER,i==0?2:1);}
            if(Double.isFinite(cents)){float x=center+(float)(Math.max(-50,Math.min(50,cents))/100)*range; line(c,x,y-dp(25),x,y+dp(25),tuned?GREEN:AMBER,3);p.setColor(tuned?GREEN:AMBER);c.drawCircle(x,y+dp(26),dp(4),p);}
            p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));p.setTextSize(12*getResources().getDisplayMetrics().scaledDensity);p.setColor(MUTED);p.setTextAlign(Paint.Align.LEFT);c.drawText("FLAT",left,dp(88),p);p.setTextAlign(Paint.Align.RIGHT);c.drawText("SHARP",right,dp(88),p);
            p.setTextAlign(Paint.Align.CENTER);p.setColor(Double.isFinite(cents)?(tuned?GREEN:INK):MUTED);String value=Double.isFinite(cents)?String.format(Locale.US,"%+.0f cents",cents):"— cents";c.drawText(value,center,dp(88),p);
        }
    }
}
