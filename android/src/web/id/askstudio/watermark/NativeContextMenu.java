package web.id.askstudio.watermark;

import android.app.Activity;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.HashSet;
import java.util.Set;

final class NativeContextMenu {
    interface Result { void finish(int token,String action); }
    private static final Set<String> COLLECTION=new HashSet<>(java.util.Arrays.asList("menuSelect","menuLayout","menuSort","menuTrash","menuBackupImport","menuAppUpdate","menuMotionProbe","menuTheme","menuPrivacy","menuSample","menuDeleteFolder"));
    private static final Set<String> EDITOR=new HashSet<>(java.util.Arrays.asList("menuSaveNew","menuCrop","menuFullPreview","menuEditorMotionProbe","menuEditorPrivacy","clear"));
    static final class Request {
        int token; String kind; boolean dark,reduced; double width,height,x,y,w,h; JSONArray rows;
    }
    static Request parse(String raw){
        if(raw==null||raw.length()>5000)return null;
        try{
            JSONObject j=new JSONObject(raw);Request r=new Request();
            r.token=j.getInt("token");r.kind=j.getString("kind");r.dark=j.getBoolean("dark");r.reduced=j.getBoolean("reduced");
            r.width=j.getDouble("width");r.height=j.getDouble("height");r.x=j.getDouble("x");r.y=j.getDouble("y");r.w=j.getDouble("w");r.h=j.getDouble("h");
            if(!Double.isFinite(r.width)||!Double.isFinite(r.height)||!Double.isFinite(r.x)||!Double.isFinite(r.y)||!Double.isFinite(r.w)||!Double.isFinite(r.h)||r.token<1||r.width<100||r.width>4000||r.height<100||r.height>6000||r.x<0||r.y<0||r.w<1||r.h<1||r.x+r.w>r.width+2||r.y+r.h>r.height+2)return null;
            Set<String> allowed="library".equals(r.kind)?COLLECTION:"editor".equals(r.kind)?EDITOR:null;if(allowed==null)return null;
            r.rows=j.getJSONArray("rows");if(r.rows.length()<1||r.rows.length()>allowed.size())return null;
            Set<String> seen=new HashSet<>();
            for(int i=0;i<r.rows.length();i++){
                JSONObject row=r.rows.getJSONObject(i);String id=row.getString("id"),label=row.getString("label");
                if(!allowed.contains(id)||!seen.add(id)||label.length()<1||label.length()>100||label.matches("(?s).*\\p{Cntrl}.*"))return null;
                row.getBoolean("enabled");
            }
            return r;
        }catch(Exception e){return null;}
    }
    private final Activity activity;private final WebView web;private final Request request;private final Result result;
    private FrameLayout layer;private ScrollView panel;private int previousAccessibility;private boolean previousFocusable,previousTouchFocusable,closing,finished,accessibilityChanged;
    NativeContextMenu(Activity a,WebView w,Request r,Result callback){activity=a;web=w;request=r;result=callback;}
    int token(){return request.token;}
    private int dp(float v){return Math.round(v*activity.getResources().getDisplayMetrics().density);}
    private GradientDrawable rounded(int fill,int border,float radius){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(Math.max(1,dp(1)),border);return d;
    }
    boolean show(){
        int sw=web.getWidth(),sh=web.getHeight();if(sw<1||sh<1||!web.isAttachedToWindow())return false;
        try{
            int surface=request.dark?Color.rgb(31,35,35):Color.rgb(252,253,253),ink=request.dark?Color.rgb(245,245,247):Color.rgb(29,29,31);
            int border=request.dark?Color.rgb(56,62,62):Color.rgb(218,222,222),pressed=request.dark?0x25FFFFFF:0x16000000;
            layer=new FrameLayout(activity);layer.setClipChildren(false);layer.setClipToPadding(false);layer.setClickable(true);layer.setOnClickListener(v->dismiss("",true));
            layer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            if(Build.VERSION.SDK_INT>=28)layer.setAccessibilityPaneTitle("Menu "+("library".equals(request.kind)?"koleksi":"dokumen"));
            panel=new ScrollView(activity);panel.setFillViewport(false);panel.setVerticalScrollBarEnabled(false);panel.setOverScrollMode(View.OVER_SCROLL_NEVER);panel.setBackground(rounded(surface,border,22));panel.setClipToOutline(true);panel.setElevation(dp(9));panel.setClickable(true);panel.setFocusable(false);
            LinearLayout rows=new LinearLayout(activity);rows.setOrientation(LinearLayout.VERTICAL);rows.setPadding(dp(6),dp(6),dp(6),dp(6));
            panel.addView(rows,new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
            Button first=null,last=null;
            for(int i=0;i<request.rows.length();i++){
                JSONObject item=request.rows.getJSONObject(i);String id=item.getString("id"),label=item.getString("label");boolean enabled=item.getBoolean("enabled");
                int textColor=("clear".equals(id)||"menuDeleteFolder".equals(id))?(request.dark?0xFFFF7770:0xFFD62925):ink;
                Button row=new Button(activity,null,android.R.attr.borderlessButtonStyle);row.setAllCaps(false);row.setText(label);row.setTextSize(14);row.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));row.setTextColor(textColor);row.setMinHeight(dp(48));row.setMinimumHeight(dp(48));row.setMinWidth(0);row.setMinimumWidth(0);row.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(9),dp(12),dp(9));row.setLetterSpacing(0);row.setElevation(0);row.setStateListAnimator(null);row.setBackground(new RippleDrawable(ColorStateList.valueOf(pressed),null,rounded(Color.WHITE,0,12)));row.setEnabled(enabled);row.setAlpha(enabled?1f:.4f);
                if(hasIcon(id)){Drawable icon=new MenuIcon(id,textColor,dp(21));row.setCompoundDrawablesRelativeWithIntrinsicBounds(icon,null,null,null);row.setCompoundDrawablePadding(dp(11));}
                row.setOnClickListener(v->dismiss(id,false));rows.addView(row,new LinearLayout.LayoutParams(-1,-2));if(enabled){if(first==null)first=row;last=row;}
                if(i+1<request.rows.length()){View line=new View(activity);line.setBackgroundColor(border);rows.addView(line,new LinearLayout.LayoutParams(-1,1));}
            }
            if(first!=null&&last!=null){first.setId(View.generateViewId());if(first!=last)last.setId(View.generateViewId());first.setNextFocusUpId(last.getId());last.setNextFocusDownId(first.getId());last.setNextFocusForwardId(first.getId());}
            double sx=sw/request.width,sy=sh/request.height;int margin=dp(10),width=Math.min(sw-2*margin,(int)Math.round(254*sx));
            panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(Math.max(dp(90),sh-2*margin),View.MeasureSpec.AT_MOST));
            int height=panel.getMeasuredHeight(),left=Math.max(margin,Math.min(sw-margin-width,(int)Math.round((request.x+request.w)*sx)-width));
            int top=(int)Math.round((request.y+request.h)*sy)+dp(8),anchorTop=(int)Math.round(request.y*sy);boolean above=false;
            if(top+height>sh-margin&&anchorTop-height-dp(8)>=margin){top=anchorTop-height-dp(8);above=true;}
            top=Math.max(margin,Math.min(sh-margin-height,top));
            FrameLayout.LayoutParams place=new FrameLayout.LayoutParams(width,height);place.leftMargin=left;place.topMargin=top;layer.addView(panel,place);
            panel.setPivotX(Math.max(dp(12),Math.min(width,(float)((request.x+request.w/2)*sx-left))));panel.setPivotY(above?height:0);
            previousAccessibility=web.getImportantForAccessibility();previousFocusable=web.isFocusable();previousTouchFocusable=web.isFocusableInTouchMode();accessibilityChanged=true;
            web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);web.setFocusableInTouchMode(false);web.setFocusable(false);
            activity.addContentView(layer,new ViewGroup.LayoutParams(-1,-1));
            if(first!=null)first.requestFocus();
            if(animated()){panel.setScaleX(.88f);panel.setScaleY(.88f);panel.setTranslationY(-dp(3));panel.animate().scaleX(1).scaleY(1).translationY(0).setDuration(240).setInterpolator(new PathInterpolator(.22f,.78f,.24f,1f)).withLayer().start();}
            return true;
        }catch(RuntimeException|LinkageError|org.json.JSONException e){cleanup();return false;}
    }
    private boolean animated(){return !request.reduced&&(Build.VERSION.SDK_INT<26||ValueAnimator.areAnimatorsEnabled());}
    void dismiss(String action,boolean motion){
        if(finished||closing)return;closing=true;panel.animate().cancel();
        if(motion&&animated()){panel.animate().scaleX(.88f).scaleY(.88f).translationY(-dp(3)).setDuration(180).setInterpolator(new PathInterpolator(.22f,.78f,.24f,1f)).withLayer().withEndAction(()->finish(action)).start();}
        else finish(action);
    }
    void closeNow(){if(!finished){if(panel!=null)panel.animate().cancel();finish("");}}
    private void finish(String action){if(finished)return;finished=true;cleanup();result.finish(request.token,action);}
    private void cleanup(){
        if(layer!=null&&layer.getParent() instanceof ViewGroup)((ViewGroup)layer.getParent()).removeView(layer);
        if(accessibilityChanged){web.setImportantForAccessibility(previousAccessibility);web.setFocusable(previousFocusable);web.setFocusableInTouchMode(previousTouchFocusable);accessibilityChanged=false;}
        layer=null;panel=null;
    }
    private static boolean hasIcon(String id){return !java.util.Arrays.asList("menuSelect","menuLayout","menuSort","menuTrash","menuBackupImport").contains(id);}
    private static final class MenuIcon extends Drawable {
        private final String id;private final int size;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        MenuIcon(String id,int ink,int size){this.id=id;this.size=size;p.setColor(ink);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
        @Override public int getIntrinsicWidth(){return size;}@Override public int getIntrinsicHeight(){return size;}
        private void path(Canvas c,float... a){Path q=new Path();q.moveTo(a[0],a[1]);for(int i=2;i<a.length;i+=2)q.lineTo(a[i],a[i+1]);c.drawPath(q,p);}
        @Override public void draw(Canvas c){int s=c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);
            switch(id){
                case "menuAppUpdate":path(c,12,3,12,15,17,10);path(c,7,10,12,15);path(c,4,16,4,21,20,21,20,16);break;
                case "menuMotionProbe":case "menuEditorMotionProbe":path(c,3,12,7,12,10,6,14,18,17,12,21,12);break;
                case "menuTheme":c.drawCircle(12,12,8,p);path(c,12,4,12,20);break;
                case "menuPrivacy":case "menuEditorPrivacy":c.drawRoundRect(5,10,19,21,2,2,p);c.drawArc(8,2,16,15,180,180,false,p);break;
                case "menuCrop":path(c,7,3,7,17,21,17);path(c,3,7,17,7,17,21);break;
                case "menuFullPreview":path(c,3,9,3,3,9,3);path(c,15,3,21,3,21,9);path(c,21,15,21,21,15,21);path(c,9,21,3,21,3,15);break;
                case "clear":case "menuDeleteFolder":path(c,4,6,20,6);path(c,8,6,8,3,16,3,16,6);path(c,6,6,7,21,17,21,18,6);path(c,10,10,10,17);path(c,14,10,14,17);break;
                case "menuSaveNew":c.drawRoundRect(7,3,20,18,2,2,p);path(c,4,6,4,21,17,21);path(c,10,10,17,10);path(c,13.5f,6.5f,13.5f,13.5f);break;
                default:c.drawRoundRect(4,3,20,21,3,3,p);path(c,8,8,16,8);path(c,8,12,16,12);path(c,8,16,13,16);
            }c.restoreToCount(s);}
        @Override public void setAlpha(int a){p.setAlpha(a);}@Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
