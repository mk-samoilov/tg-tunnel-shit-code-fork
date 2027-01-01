package com.example.tgtunnel;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.net.VpnService;
import android.content.res.ColorStateList;
import android.content.pm.ResolveInfo;
import android.text.TextWatcher;
import android.text.Editable;
import java.util.*;
import org.json.JSONArray;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.HapticFeedbackConstants;
import android.content.pm.Signature;
import java.util.Arrays;
import java.util.HashSet;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.*;
import android.widget.*;
import java.io.File;
import org.json.JSONObject;
import mobile.Mobile;

public final class MainActivity extends Activity {
    private static final int BG=0xff10141c, CARD=0xff181f2a, LINE=0xff303a49, TEXT=0xffecf0f8, MUTED=0xffa1adbf, ACCENT=0xffa2eacc, INK=0xff123628;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private static final int PURPLE=0xffd1b3f6, PURPLE_INK=0xff35204d;
    private SharedPreferences modePrefs; private boolean modeDialogOpen=false,restoreChecked=false,rulesLoading=false;
    private TextView modeButton,emptyTitle,emptyDesc,rulesButton;
    private WebView web; private LinearLayout empty,root; private TextView status,updateInfo,serviceButton,emptyButton,updateButton; private String current="";
    private SharedPreferences prefs; private volatile String webUpdateStatus=""; private boolean visible=false,busy=false,starting=false,wasTransition=false; private long startedAt,lastCheck=0;
    private final Runnable tick=new Runnable(){@Override public void run(){
        String address=TunnelService.panelURL;boolean active=!address.isEmpty();
        if(!address.equals(current)){current=address;web.loadUrl(active?current:"about:blank");web.setVisibility(active?View.VISIBLE:View.GONE);empty.setVisibility(active?View.GONE:View.VISIBLE);}
        if((active&&!TunnelService.transition)||!TunnelService.startupError.isEmpty()||SystemClock.elapsedRealtime()-startedAt>15000)starting=false;
        boolean tg=TunnelService.telegramRunning(),vpn=TunnelService.vpnReady;
        status.setText(TunnelService.stopping?"◌  Остановка…":!TunnelService.startupError.isEmpty()?TunnelService.startupError:starting?"◌  Запуск…":TunnelService.transition?"◌  Переключение…":(tg?"● TG":"○ TG")+"    "+(vpn?"● VPN":"○ VPN"));
        boolean general=isGeneral();status.setTextColor(active?(general?0xffd1b3f6:ACCENT):MUTED);serviceButton.setText(TunnelService.stopping?"Остановка…":"Выйти из службы");serviceButton.setVisibility(active||starting||TunnelService.transition||TunnelService.stopping?View.VISIBLE:View.GONE);serviceButton.setEnabled(!TunnelService.stopping);emptyButton.setEnabled(!starting&&!TunnelService.stopping&&!TunnelService.transition);emptyButton.setText(starting?"Запуск…":general?"Запустить Локальный VPN":"Запустить прокси");
        boolean transitioning=starting||TunnelService.transition;
        if(transitioning!=wasTransition){wasTransition=transitioning;emptyButton.animate().cancel();if(transitioning&&android.animation.ValueAnimator.areAnimatorsEnabled()){emptyButton.animate().alpha(.58f).setDuration(350).withEndAction(()->{if(wasTransition)emptyButton.animate().alpha(1f).setDuration(650).start();}).start();}else emptyButton.setAlpha(1f);}
        String progress=Mobile.updateProgress();if(!progress.isEmpty()){updateInfo.setText(progress);if(progressLabel!=null)progressLabel.setText(progress);webUpdateStatus=progress;}
        if(visible&&!busy&&SystemClock.elapsedRealtime()-lastCheck>30*60*1000L)check(false);
        handler.postDelayed(this,750);
    }};
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int border,int rad){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(rad));if(border!=0)d.setStroke(dp(1),border);return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private TextView button(String s,boolean primary){TextView b=text(s,14,primary?INK:TEXT,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(13),dp(11),dp(13),dp(11));b.setMinHeight(dp(44));b.setClickable(true);b.setFocusable(true);b.setBackground(shape(primary?ACCENT:CARD,primary?0:LINE,12));b.setOnTouchListener((v,e)->{if(v.isEnabled()){if(e.getActionMasked()==MotionEvent.ACTION_DOWN)haptic(v,true);else if(e.getActionMasked()==MotionEvent.ACTION_UP)haptic(v,false);}return false;});return b;}
    private void haptic(View view,boolean down){if(!visible||view==null)return;int type=down?HapticFeedbackConstants.VIRTUAL_KEY:Build.VERSION.SDK_INT>=27?HapticFeedbackConstants.VIRTUAL_KEY_RELEASE:HapticFeedbackConstants.CLOCK_TICK;view.performHapticFeedback(type);}
    private void modeHaptic(){
        if(!visible||Settings.System.getInt(getContentResolver(),Settings.System.HAPTIC_FEEDBACK_ENABLED,1)==0)return;
        Vibrator v=(Vibrator)getSystemService(VIBRATOR_SERVICE);if(v==null||!v.hasVibrator())return;
        try{if(v.hasAmplitudeControl())v.vibrate(VibrationEffect.createWaveform(
          new long[]{0,14,14,14,14,14,14,14,14,14,14,14,14,14},
          new int[]{0,16,16,55,110,110,205,205,55,55,16,16,16,16},-1));
          else v.vibrate(VibrationEffect.createWaveform(new long[]{0,12,12,12,12,26,10,40,10,24,10,12},-1));
        }catch(Exception ignored){}
    }
    private boolean isGeneral(){return "general".equals(modePrefs.getString("mode",""));}
    private String profile(){return new File(getFilesDir(),"proxy-modes.json").getAbsolutePath();}
    private void paintMode(){
        boolean g=isGeneral();int color=g?PURPLE:ACCENT;
        modeButton.setText("lanNet  ⌄");modeButton.setTextColor(TEXT);
        emptyTitle.setText(g?"Локальный VPN":"Подключение Telegram");
        emptyDesc.setText(g?"Локальный VPN направляет трафик через lanNet. Настройте сервисы и приложения перед запуском.":"Запустите локальный прокси. Панель подключения и статистика появятся здесь.");
        emptyButton.setText(g?"Запустить Локальный VPN":"Запустить прокси");emptyButton.setTextColor(g?PURPLE_INK:INK);emptyButton.setBackground(shape(color,0,12));
        serviceButton.setTextColor(g?PURPLE_INK:INK);serviceButton.setBackground(shape(color,0,12));
        rulesButton.setVisibility(g?View.VISIBLE:View.GONE);
    }
    private void animateMode(){
        View target=current.isEmpty()?empty:web;
        if(Build.VERSION.SDK_INT>=26&&!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        target.animate().cancel();target.setAlpha(.55f);target.setTranslationY(dp(7));
        target.animate().alpha(1).translationY(0).setDuration(220).start();
    }
    private Dialog styledDialog(LinearLayout content,boolean fullscreen){
        Dialog d=new Dialog(this);d.setContentView(content);d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        d.getWindow().setLayout(fullscreen?-1:Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(480)),fullscreen?-1:-2);
        d.getWindow().setStatusBarColor(BG);d.getWindow().setNavigationBarColor(BG);return d;
    }
    private void chooseMode(boolean first){
        if(modeDialogOpen||starting||TunnelService.transition)return;
        modeDialogOpen=true;LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(20),dp(22),dp(20),dp(18));c.setBackground(shape(CARD,LINE,20));
        c.addView(text("Выберите режим",23,TEXT,true));
        TextView note=text("Выбранный режим отмечен галочкой. Цветная точка означает, что туннель работает.",14,MUTED,false);note.setPadding(0,dp(8),0,dp(14));c.addView(note);
        Dialog dialog=styledDialog(c,false);dialog.setCancelable(!first);dialog.setOnDismissListener(x->modeDialogOpen=false);
        for(String mode:new String[]{"telegram","general"}){
            boolean g=mode.equals("general");boolean selected=mode.equals(modePrefs.getString("mode",""));
            LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setPadding(dp(15),dp(15),dp(15),dp(15));tile.setBackground(shape(g?0xff30243f:0xff1d352e,selected?(g?PURPLE:ACCENT):LINE,14));
            LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
            TextView label=text(g?"Локальный VPN":"TG прокси",18,g?PURPLE:ACCENT,true);top.addView(label,new LinearLayout.LayoutParams(0,-2,1));
            if(selected){TextView tag=text("✓  Выбран",12,g?PURPLE:ACCENT,true);tag.setPadding(dp(9),dp(5),dp(9),dp(5));tag.setBackground(shape(g?0xff443158:0xff28463b,0,9));top.addView(tag);}
            tile.addView(top);
            boolean running=g?TunnelService.vpnReady:TunnelService.telegramRunning();
            TextView live=text(running?"● Работает":"○ Остановлен",13,running?(g?PURPLE:ACCENT):MUTED,true);live.setPadding(0,dp(8),0,0);tile.addView(live);
            TextView desc=text(g?"Сайты и приложения · локальный системный туннель":"MTProto для Telegram",13,MUTED,false);desc.setPadding(0,dp(4),0,0);tile.addView(desc);
            LinearLayout.LayoutParams l=lp(-1,-2);l.bottomMargin=dp(10);c.addView(tile,l);
            tile.setOnClickListener(v->{if(!selected){
                modePrefs.edit().putString("mode",mode).apply();
                if(!TunnelService.panelURL.isEmpty())startService(new Intent(this,TunnelService.class).setAction(TunnelService.SELECT));TunnelService.startupError="";modeHaptic();paintMode();animateMode();
            }dialog.dismiss();});
        }
        if(!first){TextView cancel=button("Закрыть",false);c.addView(cancel);cancel.setOnClickListener(v->dialog.dismiss());}
        dialog.show();dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(480)),-2);
    }
    private CheckBox checkbox(String label, boolean checked){
        CheckBox b=new CheckBox(this);b.setText(label);b.setTextColor(TEXT);b.setTextSize(15);b.setButtonTintList(ColorStateList.valueOf(PURPLE));b.setChecked(checked);b.setMinHeight(dp(44));return b;
    }
    private static final class AppEntry {
        final String pkg,label;final android.graphics.drawable.Drawable icon;
        AppEntry(String p,String l,android.graphics.drawable.Drawable i){pkg=p;label=l;icon=i;}
    }
    private TextView routeChoice(String name,int route,java.util.function.IntConsumer change){
        TextView choice=text("",15,TEXT,true);
        choice.setGravity(Gravity.CENTER_VERTICAL);choice.setMinHeight(dp(54));
        choice.setPadding(dp(10),dp(8),dp(6),dp(8));
        java.util.function.IntConsumer render=state->renderRoute(choice,name,state);
        render.accept(route);
        choice.setOnClickListener(v->{int next=((Integer)v.getTag()+1)%3;render.accept(next);change.accept(next);});
        return choice;
    }
    private void renderRoute(TextView choice,String name,int state){
        String[] states={"☐  Напрямую","☑  Обфускация","◆  VPN · Xray"};
        int[] colors={MUTED,0xff9be3cc,PURPLE};
            choice.setTag(state);
            choice.setText(name+"\n"+states[state]);
            choice.setTextColor(colors[state]);
            choice.setContentDescription(name+", "+states[state].substring(3)+". Нажмите для смены маршрута");
    }
    private void rulesScreen(){
        if(!isGeneral()||rulesLoading||isDestroyed())return;
        rulesLoading=true;
        LinearLayout loading=new LinearLayout(this);loading.setOrientation(1);loading.setGravity(Gravity.CENTER);loading.setPadding(dp(25),dp(28),dp(25),dp(24));loading.setBackground(shape(CARD,LINE,20));
        ProgressBar spinner=new ProgressBar(this);spinner.setIndeterminateTintList(ColorStateList.valueOf(PURPLE));loading.addView(spinner,lp(dp(44),dp(44)));
        TextView title=text("Сканирование приложений",19,TEXT,true);title.setGravity(Gravity.CENTER);title.setPadding(0,dp(18),0,dp(6));loading.addView(title);
        TextView count=text("Загрузка правил и списка приложений…",14,MUTED,false);count.setGravity(Gravity.CENTER);loading.addView(count);
        Dialog dialog=styledDialog(loading,false);dialog.setOnDismissListener(d->rulesLoading=false);
        dialog.show();dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(440)),-2);
        new Thread(()->{
            try{
                JSONObject data=new JSONObject(Mobile.generalRules(profile()));
                PackageManager pm=getPackageManager();List<ResolveInfo> found=pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);
                List<AppEntry> result=new ArrayList<>();HashSet<String> seen=new HashSet<>();int n=0;
                for(ResolveInfo info:found){
                    String pkg=info.activityInfo.packageName;if(pkg.equals(getPackageName())||!seen.add(pkg))continue;
                    android.graphics.drawable.Drawable icon=null;try{icon=info.loadIcon(pm);}catch(Exception ignored){}
                    result.add(new AppEntry(pkg,info.loadLabel(pm).toString(),icon));
                    if(++n%8==0){final int scanned=n;runOnUiThread(()->{if(dialog.isShowing())count.setText("Найдено приложений: "+scanned);});}
                }
                result.sort(Comparator.comparing(x->x.label.toLowerCase(Locale.ROOT)));
                runOnUiThread(()->{if(isDestroyed()||!dialog.isShowing())return;dialog.dismiss();showRules(data,result);});
            }catch(Exception e){runOnUiThread(()->{if(isDestroyed()||!dialog.isShowing())return;dialog.dismiss();Toast.makeText(this,"Не удалось загрузить список: "+e.getMessage(),Toast.LENGTH_LONG).show();});}
        },"app-scan").start();
    }
    private void showRules(JSONObject data,List<AppEntry> found){
        if(!isGeneral()||isDestroyed())return;
        try{
            JSONObject rules=data.getJSONObject("rules");JSONArray presets=data.getJSONArray("presets");
            LinearLayout screen=new LinearLayout(this);screen.setOrientation(1);screen.setBackgroundColor(BG);screen.setPadding(dp(16),dp(16),dp(16),dp(16));
            if(Build.VERSION.SDK_INT>=35)screen.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(16)+a.left,dp(16)+a.top,dp(16)+a.right,dp(16)+a.bottom);return i;});
            LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);TextView title=text("Приложения и сайты",21,TEXT,true);head.addView(title,new LinearLayout.LayoutParams(0,-2,1));TextView close=button("×",false);head.addView(close);screen.addView(head);
            Dialog dialog=styledDialog(screen,true);close.setOnClickListener(v->dialog.dismiss());
            ScrollView scroll=new ScrollView(this);LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setPadding(0,dp(14),0,dp(14));scroll.addView(body);screen.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            CheckBox allTraffic=checkbox("Обрабатывать весь трафик",rules.optBoolean("allTraffic",false));body.addView(allTraffic);body.addView(text("Обработка TLS для всех адресов. Остальные протоколы без изменения. Выбор сервисов и приложений сохраняется.",13,MUTED,false));HashSet<String> selectedGroups=new HashSet<>();JSONArray groups=rules.getJSONArray("groups");for(int i=0;i<groups.length();i++)selectedGroups.add(groups.getString(i));
            LinearLayout targetSelection=new LinearLayout(this);targetSelection.setOrientation(1);body.addView(targetSelection);
            Set<String> vpnGroups=new HashSet<>();
            JSONArray vpnRules=rules.optJSONArray("xrayGroups");
            if(vpnRules!=null)for(int i=0;i<vpnRules.length();i++)vpnGroups.add(vpnRules.getString(i));
            targetSelection.addView(text("Нажмите на строку для смены маршрута. ☐ Напрямую → ☑ Обфускация → ◆ VPN. Без профиля Xray действуют локальные правила.",14,MUTED,false));
            LinearLayout serviceList=new LinearLayout(this);serviceList.setOrientation(1);serviceList.setVisibility(View.GONE);
            TextView serviceToggle=button("Сервисы · "+(selectedGroups.size()+vpnGroups.size())+" / "+presets.length()+"  ▾",false);
            Runnable updateServiceTitle=()->serviceToggle.setText("Сервисы · "+(selectedGroups.size()+vpnGroups.size())+" / "+presets.length()+(serviceList.getVisibility()==View.VISIBLE?"  ▴":"  ▾"));
            serviceToggle.setOnClickListener(v->{serviceList.setVisibility(serviceList.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);updateServiceTitle.run();});
            Map<String,Set<String>> presetApps=new HashMap<>();
            final Runnable[] refreshApps={()->{}};
            final TextView[] youtubeChoice=new TextView[1];
            for(int i=0;i<presets.length();i++){
                JSONObject preset=presets.getJSONObject(i);String name=preset.getString("name");
                Set<String> ids=new HashSet<>();JSONArray packages=preset.optJSONArray("packages");
                if(packages!=null)for(int j=0;j<packages.length();j++)ids.add(packages.getString(j));
                presetApps.put(name,ids);
                LinearLayout groupParent=serviceList;
                if("YouTube".equals(name)){
                    groupParent=targetSelection;
                    groupParent.addView(text("Для видео через сервер выберите ◆ VPN · Xray. Нужен активный профиль. Ручной маршрут приложения имеет приоритет.",13,MUTED,false));
                }
                TextView serviceChoice=routeChoice(name,vpnGroups.contains(name)?2:selectedGroups.contains(name)?1:0,state->{
                    selectedGroups.remove(name);vpnGroups.remove(name);
                    if(state==1)selectedGroups.add(name);
                    if(state==2)vpnGroups.add(name);
                    updateServiceTitle.run();refreshApps[0].run();
                });
                groupParent.addView(serviceChoice);
                if("YouTube".equals(name))youtubeChoice[0]=serviceChoice;
            }
            targetSelection.addView(serviceToggle);targetSelection.addView(serviceList);
            targetSelection.addView(text("Домены и IP",18,PURPLE,true));targetSelection.addView(text("Домен, *.example.org, IP или CIDR",13,MUTED,false));
            ArrayList<String> custom=new ArrayList<>();JSONArray old=rules.getJSONArray("custom");for(int i=0;i<old.length();i++)custom.add(old.getString(i));
            LinearLayout rows=new LinearLayout(this);rows.setOrientation(1);targetSelection.addView(rows);
            Runnable redraw=()->{rows.removeAllViews();for(String item:new ArrayList<>(custom)){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);TextView label=text(item,14,TEXT,false);row.addView(label,new LinearLayout.LayoutParams(0,-2,1));TextView del=button("Удалить",false);row.addView(del);rows.addView(row);del.setOnClickListener(v->{custom.remove(item);row.setVisibility(View.GONE);});}};
            redraw.run();LinearLayout entry=new LinearLayout(this);entry.setGravity(Gravity.CENTER_VERTICAL);EditText input=new EditText(this);input.setSingleLine(true);input.setTextColor(TEXT);input.setHintTextColor(MUTED);input.setHint("*.example.org");entry.addView(input,new LinearLayout.LayoutParams(0,-2,1));TextView add=button("+",false);entry.addView(add);targetSelection.addView(entry);add.setOnClickListener(v->{String val=input.getText().toString().trim();if(!val.isEmpty()&&!custom.contains(val)){custom.add(val);input.setText("");redraw.run();}});
            CheckBox preferTCP=checkbox("TCP вместо HTTP/3 (UDP/443)",rules.optBoolean("preferTCP",false));body.addView(preferTCP);
            body.addView(text("Необязательный тест для YouTube и браузеров: отклоняет публичный UDP/443, чтобы приложения могли перейти на HTTPS/TCP. Остальные UDP-порты и локальная сеть не меняются. Не все приложения поддерживают такой переход.",13,MUTED,false));
            body.addView(text("Обработка TLS",18,PURPLE,true));RadioGroup tech=new RadioGroup(this);String[] codes={"auto","records","split","records+split","direct"},names={"Автоматический подбор","Разделение TLS-записи","Разделение TCP-записи","TLS + TCP-разделение","Без обработки"};for(int i=0;i<codes.length;i++){RadioButton b=new RadioButton(this);b.setId(View.generateViewId());b.setTextColor(TEXT);b.setButtonTintList(ColorStateList.valueOf(PURPLE));b.setText(names[i]);b.setTag(codes[i]);tech.addView(b);if(codes[i].equals(rules.optString("technique")))tech.check(b.getId());}body.addView(tech);
            LinearLayout appSelection=new LinearLayout(this);appSelection.setOrientation(1);body.addView(appSelection);
            appSelection.addView(text("Установленные приложения",18,PURPLE,true));appSelection.addView(text(Build.VERSION.SDK_INT>=29?"Приложения наследуют маршрут сервиса. Ручной выбор важнее. Удерживайте строку, чтобы вернуть автоматический выбор. Для остальных приложений действуют правила сайтов.":"Выбор приложений требует Android 10; правила доменов работают отдельно.",13,MUTED,false));
            Set<String> selectedApps=new HashSet<>(modePrefs.getStringSet("apps",Collections.emptySet()));
            Set<String> excludedApps=new HashSet<>(modePrefs.getStringSet("apps_excluded",Collections.emptySet()));
            Set<String> vpnApps=new HashSet<>(modePrefs.getStringSet("apps_xray",Collections.emptySet()));
            if(youtubeChoice[0]!=null){
                LinearLayout video=new LinearLayout(this);
                video.setOrientation(1);
                body.addView(video,0);
                if(data.optBoolean("xrayConfigured")){
                    TextView useVideo=button("YouTube через Xray",false);
                    video.addView(useVideo);
                    video.addView(text("Заменит ручные правила приложений YouTube, Music и Kids. Для применения нажмите «Сохранить правила».",13,MUTED,false));
                    useVideo.setOnClickListener(v->{
                        selectedGroups.remove("YouTube");
                        vpnGroups.add("YouTube");
                        renderRoute(youtubeChoice[0],"YouTube",2);
                        updateServiceTitle.run();
                        Set<String> ids=presetApps.get("YouTube");
                        selectedApps.removeAll(ids);
                        excludedApps.removeAll(ids);
                        vpnApps.removeAll(ids);
                        refreshApps[0].run();
                        Toast.makeText(this,"Выбран Xray для YouTube. Сохраните правила.",Toast.LENGTH_SHORT).show();
                    });
                }else{
                    video.addView(text("Xray выключен или не настроен. Для VPN выберите сервер в настройках Xray.",14,MUTED,false));
                }
            }
            java.util.function.ToIntFunction<String> appState=pkg->{
                if(vpnApps.contains(pkg))return 2;
                if(selectedApps.contains(pkg))return 1;
                if(excludedApps.contains(pkg))return 0;
                for(String group:vpnGroups)if(presetApps.getOrDefault(group,Collections.emptySet()).contains(pkg))return 2;
                for(String group:selectedGroups)if(presetApps.getOrDefault(group,Collections.emptySet()).contains(pkg))return 1;
                return 0;
            };
            java.util.function.Predicate<String> checkedApp=pkg->appState.applyAsInt(pkg)!=0;
            EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(TEXT);search.setHintTextColor(MUTED);search.setHint("Поиск приложения");appSelection.addView(search);
            ListView apps=new ListView(this);apps.setNestedScrollingEnabled(true);appSelection.addView(apps,lp(-1,dp(320)));
            ArrayList<AppEntry> filtered=new ArrayList<>(found);
            Map<String,Runnable> pendingMoves=new HashMap<>();
            Comparator<AppEntry> appOrder=Comparator.<AppEntry,Boolean>comparing(x->!pendingMoves.containsKey(x.pkg)&&!checkedApp.test(x.pkg)).thenComparing(x->x.label.toLowerCase(Locale.ROOT)).thenComparing(x->x.pkg);
            filtered.sort(appOrder);
            BaseAdapter adapter=new BaseAdapter(){
                private void reorder(String pkg){
                    Runnable old=pendingMoves.remove(pkg);
                    if(old!=null)apps.removeCallbacks(old);
                    if(!checkedApp.test(pkg)){
                        Runnable move=()->{
                            pendingMoves.remove(pkg);
                            if(dialog.isShowing()){filtered.sort(appOrder);notifyDataSetChanged();}
                        };
                        pendingMoves.put(pkg,move);
                        apps.postDelayed(move,7000L);
                    }else filtered.sort(appOrder);
                    notifyDataSetChanged();
                }
                public int getCount(){return filtered.size();}
                public Object getItem(int p){return filtered.get(p);}
                public long getItemId(int p){return p;}
                public View getView(int p,View old,android.view.ViewGroup parent){
                    AppEntry info=filtered.get(p);LinearLayout row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);
                    ImageView icon=new ImageView(MainActivity.this);icon.setImageDrawable(info.icon);row.addView(icon,lp(dp(36),dp(36)));
                    String pkg=info.pkg;
                    boolean manual=vpnApps.contains(pkg)||selectedApps.contains(pkg)||excludedApps.contains(pkg);
                    TextView b=routeChoice(info.label+(manual?" · вручную":"")+"\n"+pkg,appState.applyAsInt(pkg),state->{
                        selectedApps.remove(pkg);vpnApps.remove(pkg);excludedApps.remove(pkg);
                        if(state==2)vpnApps.add(pkg);else if(state==1)selectedApps.add(pkg);else excludedApps.add(pkg);
                        reorder(pkg);
                    });
                    b.setEnabled(Build.VERSION.SDK_INT>=29);
                    b.setOnLongClickListener(v->{
                        selectedApps.remove(pkg);vpnApps.remove(pkg);excludedApps.remove(pkg);
                        reorder(pkg);return true;
                    });
                    row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
                    row.setOnClickListener(v->{if(b.isEnabled())b.performClick();});return row;
                }
            };apps.setAdapter(adapter);refreshApps[0]=()->{filtered.sort(appOrder);adapter.notifyDataSetChanged();};
            search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){String q=s.toString().toLowerCase(Locale.ROOT);filtered.clear();for(AppEntry info:found)if((info.label+" "+info.pkg).toLowerCase(Locale.ROOT).contains(q))filtered.add(info);filtered.sort(appOrder);adapter.notifyDataSetChanged();}public void afterTextChanged(Editable e){}});
            Runnable toggleTargets=()->{int visibility=allTraffic.isChecked()?View.GONE:View.VISIBLE;targetSelection.setVisibility(visibility);appSelection.setVisibility(visibility);};
            allTraffic.setOnCheckedChangeListener((v,on)->toggleTargets.run());toggleTargets.run();
            TextView save=button("Сохранить правила",true);save.setTextColor(PURPLE_INK);save.setBackground(shape(PURPLE,0,12));screen.addView(save);save.setOnClickListener(v->{try{String val=input.getText().toString().trim();if(!val.isEmpty()&&!custom.contains(val))custom.add(val);JSONObject cfg=new JSONObject();cfg.put("groups",new JSONArray(selectedGroups));cfg.put("xrayGroups",new JSONArray(vpnGroups));cfg.put("custom",new JSONArray(custom));RadioButton checked=tech.findViewById(tech.getCheckedRadioButtonId());cfg.put("technique",checked==null?"auto":checked.getTag());cfg.put("preferTCP",preferTCP.isChecked());cfg.put("allTraffic",allTraffic.isChecked());String raw=cfg.toString();Set<String> vpnSnapshot=new HashSet<>(vpnApps);Set<String> appsSnapshot=new HashSet<>(selectedApps);Set<String> excludedSnapshot=new HashSet<>(excludedApps);save.setEnabled(false);save.setText("Сохранение…");new Thread(()->{try{Mobile.saveGeneralRules(profile(),raw);modePrefs.edit().putStringSet("apps_xray",vpnSnapshot).putStringSet("apps",appsSnapshot).putStringSet("apps_excluded",excludedSnapshot).apply();runOnUiThread(()->{if(isDestroyed())return;dialog.dismiss();Toast.makeText(this,"Правила сохранены",Toast.LENGTH_SHORT).show();});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;save.setEnabled(true);save.setText("Сохранить правила");Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();});}},"rules-save").start();}catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}});
            dialog.show();dialog.getWindow().setLayout(-1,-1);body.setAlpha(0f);body.animate().alpha(1f).setDuration(220).start();
        }catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    private final class NativeBridge {
        @JavascriptInterface public void openRules(){runOnUiThread(()->rulesScreen());}
        @JavascriptInterface public boolean vpnReady(){return TunnelService.vpnReady;}
        @JavascriptInterface public boolean transitioning(){return TunnelService.transition||TunnelService.stopping;}
        @JavascriptInterface public String vpnPackets(){return TunnelService.packetCounts;}
        @JavascriptInterface public void toggleService(){runOnUiThread(()->{if(TunnelService.transition||TunnelService.stopping)return;if("general".equals(modePrefs.getString("mode","telegram"))?TunnelService.vpnReady:TunnelService.telegramRunning())startService(new Intent(MainActivity.this,TunnelService.class).setAction(TunnelService.STOP));else startSelected();});}
        @JavascriptInterface public void wifiSettings(){runOnUiThread(()->{try{startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));}catch(Exception ignored){}});}
        @JavascriptInterface public void haptic(boolean down){runOnUiThread(()->MainActivity.this.haptic(web,down));}
        @JavascriptInterface public String getChannel(){return channel();}
        @JavascriptInterface public boolean getDebug(){return prefs.getBoolean("debug",false);}
        @JavascriptInterface public void setDebug(boolean value){prefs.edit().putBoolean("debug",value).apply();}
        @JavascriptInterface public boolean getAuto(){return prefs.getBoolean("auto",false);}
        @JavascriptInterface public void setAuto(boolean value){prefs.edit().putBoolean("auto",value).apply();}
        @JavascriptInterface public String getUpdateStatus(){return webUpdateStatus;}
        @JavascriptInterface public void installCandidate(String selected,String latest){
            if(!"stable".equals(selected)&&!"prerelease".equals(selected))return;
            runOnUiThread(()->{if(!visible||busy)return;setChannel(selected);download(selected,latest,true);});
        }
        @JavascriptInterface public void setChannel(String value){if("stable".equals(value)||"prerelease".equals(value))prefs.edit().putString("channel",value).apply();}
        @JavascriptInterface public void openUpdate(String value){setChannel(value);runOnUiThread(()->check(true));}
        @JavascriptInterface public void copyErrors(String profile){if(!getDebug()||(!"general".equals(profile)&&!"telegram".equals(profile)))return;new Thread(()->{String value=Mobile.errorJournal(profile);runOnUiThread(()->{if(!visible||isDestroyed()||!getDebug())return;android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);c.setPrimaryClip(ClipData.newPlainText("lanNet — журнал ошибок",value));Toast.makeText(MainActivity.this,"Журнал скопирован",Toast.LENGTH_SHORT).show();});},"copy-errors").start();}
        @JavascriptInterface public void copyLink(String value){runOnUiThread(()->{try{JSONObject state=new JSONObject(TunnelService.statusJSON);String actual=state.optString("link");JSONObject tg=state.optJSONObject("telegram");if(tg!=null&&tg.optBoolean("running"))actual=tg.optString("link",actual);JSONObject general=state.optJSONObject("general");boolean permitted=value!=null&&(value.equals(actual)&&value.startsWith("tg://proxy?")||"general".equals(state.optString("mode"))&&general!=null&&(value.equals("127.0.0.1:"+general.optInt("port"))||value.equals("127.0.0.1:"+general.optInt("appPort"))));if(permitted){android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);c.setPrimaryClip(ClipData.newPlainText("lanNet",value));}}catch(Exception ignored){}});}
    }
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private void toggle(){
        if(TunnelService.stopping)return;
        if(!TunnelService.panelURL.isEmpty()||starting||TunnelService.transition){
            try{startService(new Intent(this,TunnelService.class).setAction(TunnelService.EXIT));starting=false;serviceButton.setEnabled(false);}
            catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
            return;
        }
        if(starting||TunnelService.stopping)return;
        if(!modePrefs.contains("mode")){chooseMode(true);return;}
        startSelected();
    }
    private void startSelected(){
        if(starting||TunnelService.stopping)return;
        if(isGeneral()){Intent consent=VpnService.prepare(this);if(consent!=null){startActivityForResult(consent,501);return;}}
        startServiceCommand();
    }
    private void startServiceCommand(){
        starting=true;startedAt=SystemClock.elapsedRealtime();
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},1);
        try{startForegroundService(new Intent(this,TunnelService.class).setAction(TunnelService.START));}catch(Exception e){starting=false;Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==501&&result==RESULT_OK)startServiceCommand();if(request==502&&result==RESULT_OK)startVPNFromNotification();}
    @Override public void onCreate(Bundle state){super.onCreate(state);prefs=getSharedPreferences("updates",MODE_PRIVATE);modePrefs=getSharedPreferences("tunnel",MODE_PRIVATE);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        // Respect system bars on Android 15 (edge-to-edge) without obscuring controls.
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);return i;});
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(16),dp(11),dp(16),dp(10));ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.ic_tunnel);header.addView(icon,lp(dp(44),dp(44)));
        LinearLayout branding=new LinearLayout(this);branding.setOrientation(LinearLayout.VERTICAL);branding.setPadding(dp(11),0,0,0);modeButton=text("lanNet  ⌄",19,TEXT,true);modeButton.setOnClickListener(v->chooseMode(!modePrefs.contains("mode")));branding.addView(modeButton);status=text("○  Служба остановлена",12,MUTED,false);branding.addView(status);header.addView(branding,new LinearLayout.LayoutParams(0,-2,1));updateButton=button("⋮",false);updateButton.setTextSize(25);updateButton.setPadding(0,0,0,0);updateButton.setContentDescription("Параметры");header.addView(updateButton,lp(dp(48),dp(48)));updateButton.setOnClickListener(v->nativeSettings());root.addView(header);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(16),0,dp(16),dp(10));serviceButton=button("Запустить",true);bar.addView(serviceButton,new LinearLayout.LayoutParams(0,-2,1));TextView spacer=text("",12,MUTED,false);bar.addView(spacer,lp(dp(10),1));updateInfo=text(Mobile.currentVersion(),12,MUTED,false);updateInfo.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);bar.addView(updateInfo,new LinearLayout.LayoutParams(0,-2,1));root.addView(bar);serviceButton.setVisibility(View.GONE);serviceButton.setOnClickListener(v->toggle());
        empty=new LinearLayout(this);empty.setOrientation(LinearLayout.VERTICAL);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(30),dp(24),dp(30),dp(24));ImageView big=new ImageView(this);big.setImageResource(R.drawable.ic_tunnel);empty.addView(big,lp(dp(112),dp(112)));emptyTitle=text("Подключение Telegram",24,TEXT,true);TextView title=emptyTitle;title.setGravity(Gravity.CENTER);LinearLayout.LayoutParams tp=lp(-1,-2);tp.topMargin=dp(22);empty.addView(title,tp);emptyDesc=text("Запустите локальный прокси. Панель подключения и статистика появятся здесь.",15,MUTED,false);TextView desc=emptyDesc;desc.setGravity(Gravity.CENTER);LinearLayout.LayoutParams dd=lp(-1,-2);dd.topMargin=dp(8);empty.addView(desc,dd);emptyButton=button("Запустить прокси",true);LinearLayout.LayoutParams ep=lp(-1,-2);ep.topMargin=dp(24);empty.addView(emptyButton,ep);emptyButton.setOnClickListener(v->toggle());rulesButton=button("Приложения и сайты",false);LinearLayout.LayoutParams rp=lp(-1,-2);rp.topMargin=dp(10);empty.addView(rulesButton,rp);rulesButton.setOnClickListener(v->rulesScreen());root.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
        web=new WebView(this);web.setBackgroundColor(BG);web.setVisibility(View.GONE);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);web.setLongClickable(true);web.addJavascriptInterface(new NativeBridge(),"TGNative");
        web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){Uri uri=req.getUrl();if(req.isForMainFrame()&&isRelease(uri)){openExternal(uri);return true;}if(req.isForMainFrame()&&"tg".equals(uri.getScheme())&&"proxy".equals(uri.getHost())){try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(ActivityNotFoundException e){Toast.makeText(MainActivity.this,"Telegram не установлен",Toast.LENGTH_SHORT).show();}return true;}return current.isEmpty()||!uri.toString().startsWith(current);}});
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);paintMode();handler.post(()->handleNotificationIntent(getIntent()));
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleNotificationIntent(intent);}
    private void handleNotificationIntent(Intent intent){
        if(intent==null||!TunnelService.REQUEST_VPN.equals(intent.getAction()))return;
        intent.setAction(null);
        Intent consent=VpnService.prepare(this);if(consent!=null)startActivityForResult(consent,502);else startVPNFromNotification();
    }
    private void startVPNFromNotification(){
        try{startForegroundService(new Intent(this,TunnelService.class).setAction(TunnelService.START_VPN));}
        catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    private LinearLayout settingsRow(String title,String subtitle){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(13),dp(12),dp(13),dp(12));row.setBackground(shape(BG,LINE,14));
        LinearLayout words=new LinearLayout(this);words.setOrientation(1);words.addView(text(title,15,TEXT,true));
        if(!subtitle.isEmpty()){TextView detail=text(subtitle,12,MUTED,false);detail.setPadding(0,dp(4),0,0);words.addView(detail);}
        row.addView(words,new LinearLayout.LayoutParams(0,-2,1));return row;
    }
    private void addSettingsRow(LinearLayout parent,LinearLayout row){
        LinearLayout.LayoutParams l=lp(-1,-2);l.topMargin=dp(8);parent.addView(row,l);
    }
    private Switch settingsSwitch(boolean value){
        Switch sw=new Switch(this);sw.setChecked(value);int accent=isGeneral()?PURPLE:ACCENT;
        sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent,MUTED}));
        sw.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent,LINE}));return sw;
    }
    private void nativeSettings(){
        LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(18),dp(18),dp(18),dp(16));c.setBackground(shape(CARD,LINE,22));
        LinearLayout wrapper=new LinearLayout(this);wrapper.setOrientation(1);ScrollView menuScroll=new ScrollView(this);menuScroll.addView(c);wrapper.addView(menuScroll);
        Dialog dialog=styledDialog(wrapper,false);
        LinearLayout titleRow=new LinearLayout(this);titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(text("Параметры",22,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView close=button("×",false);close.setContentDescription("Закрыть");titleRow.addView(close,lp(dp(44),dp(44)));close.setOnClickListener(v->dialog.dismiss());c.addView(titleRow);
        TextView currentMode=text(isGeneral()?"Локальный VPN":"TG прокси",13,isGeneral()?PURPLE:ACCENT,true);currentMode.setPadding(0,dp(5),0,dp(8));c.addView(currentMode);
        LinearLayout keepRow=settingsRow("Не отключать TG прокси","Сохранять Telegram в фоне при смене режима");
        Switch keep=settingsSwitch(true);keep.setEnabled(false);keepRow.addView(keep);addSettingsRow(c,keepRow);keepRow.setOnClickListener(v->{if(keep.isEnabled())keep.toggle();});
        new Thread(()->{
            boolean value=Mobile.keepTelegram(profile());
            runOnUiThread(()->{if(!dialog.isShowing()||isDestroyed())return;keep.setChecked(value);keep.setEnabled(true);
                keep.setOnCheckedChangeListener((b,on)->{keep.setEnabled(false);new Thread(()->{try{Mobile.setKeepTelegram(profile(),on);runOnUiThread(()->keep.setEnabled(true));}catch(Exception e){runOnUiThread(()->{Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();keep.setEnabled(true);});}},"settings-save").start();});
            });
        },"settings-read").start();
        LinearLayout keepVPNRow=settingsRow("Не отключать локальный VPN","Сохранять тоннель в фоне при смене режима");
        Switch keepVPN=settingsSwitch(true);keepVPN.setEnabled(false);keepVPNRow.addView(keepVPN);addSettingsRow(c,keepVPNRow);keepVPNRow.setOnClickListener(v->{if(keepVPN.isEnabled())keepVPN.toggle();});
        new Thread(()->{boolean value=Mobile.keepGeneral(profile());runOnUiThread(()->{if(!dialog.isShowing()||isDestroyed())return;keepVPN.setChecked(value);keepVPN.setEnabled(true);keepVPN.setOnCheckedChangeListener((b,on)->{
            keepVPN.setEnabled(false);new Thread(()->{try{Mobile.setKeepGeneral(profile(),on);runOnUiThread(()->{if(!on&&!isGeneral()&&TunnelService.vpnReady)startService(new Intent(this,TunnelService.class).setAction(TunnelService.STOP_VPN));keepVPN.setEnabled(true);});}catch(Exception e){runOnUiThread(()->{Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();keepVPN.setEnabled(true);});}},"keep-vpn").start();
        });});},"keep-vpn-read").start();
        LinearLayout extra=settingsRow("Настройки","Уведомления и параметры локального туннеля");extra.addView(text("›",24,MUTED,true));addSettingsRow(c,extra);extra.setOnClickListener(v->{dialog.dismiss();portSettings();});
        LinearLayout debugRow=settingsRow("Режим Debug","Расширенная диагностика и маршруты");Switch debug=settingsSwitch(prefs.getBoolean("debug",false));debugRow.addView(debug);addSettingsRow(c,debugRow);debugRow.setOnClickListener(v->debug.toggle());debug.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean("debug",on).apply());
        LinearLayout routes=settingsRow("Активный маршрут",isGeneral()?"Выбрать обработку TLS":"Выбрать транспорт Telegram");
        routes.addView(text("›",24,MUTED,true));addSettingsRow(c,routes);routes.setOnClickListener(v->{dialog.dismiss();if(!current.isEmpty())web.evaluateJavascript("window.openTGSettings('routes')",null);else if(isGeneral())rulesScreen();else Toast.makeText(this,"Запустите службу для выбора маршрута",Toast.LENGTH_SHORT).show();});
        LinearLayout updates=settingsRow("Обновления",("stable".equals(channel())?"Стабильный канал":"Все версии")+"  ·  "+Mobile.currentVersion());updates.addView(text("›",24,MUTED,true));addSettingsRow(c,updates);updates.setOnClickListener(v->{dialog.dismiss();if(!current.isEmpty())web.evaluateJavascript("window.openTGSettings('updates');document.getElementById('check-update').click()",null);else updateSettings();});
        dialog.show();dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(480)),-2);
        c.setAlpha(0f);c.setTranslationY(dp(8));c.animate().alpha(1f).translationY(0).setDuration(170).start();
    }
    private boolean testingPaths;
    private void testPaths(){
        if(testingPaths||!TunnelService.vpnReady){
            Toast.makeText(this,testingPaths?"Проверка уже запущена":"Сначала включите VPN",Toast.LENGTH_SHORT).show();
            return;
        }
        testingPaths=true;
        UpdateCard progress=new UpdateCard("Проверяем сеть","Проверка займёт до 20 секунд. Результат останется в журнале VPN.");
        progress.action("Скрыть",false,null);
        progress.show();
        new Thread(()->{
            String result=Mobile.checkVPNPaths();
            runOnUiThread(()->{
                testingPaths=false;
                if(isDestroyed()||!progress.dialog.isShowing())return;
                progress.dialog.dismiss();
                UpdateCard report=new UpdateCard("Проверка сети",result+"\n\nЛюбой код HTTP означает, что сервер ответил. Доступность видео и вход в аккаунт не проверяются.");
                report.action("Скопировать результат",true,()->{
                    ClipboardManager clipboard=getSystemService(ClipboardManager.class);
                    clipboard.setPrimaryClip(ClipData.newPlainText("lanNet VPN",result));
                });
                report.action("Закрыть",false,null);
                report.show();
            });
        },"vpn-path-check").start();
    }
    private void portSettings(){
        LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(20),dp(20),dp(20),dp(20));c.setBackground(shape(CARD,LINE,20));
        c.addView(text("Настройки",22,TEXT,true));c.addView(text("IP меняется только для соединений через Xray.",14,MUTED,false));
        LinearLayout settingsWrapper=new LinearLayout(this);settingsWrapper.setOrientation(1);ScrollView settingsScroll=new ScrollView(this);settingsScroll.addView(c);settingsWrapper.addView(settingsScroll);Dialog dialog=styledDialog(settingsWrapper,false);TextView close=button("Закрыть",false);
        LinearLayout xrayRow=settingsRow("VPN · Xray","Подписка, ключ Xray и выбор сервера");
        xrayRow.addView(text("›",24,MUTED,true));addSettingsRow(c,xrayRow);
        xrayRow.setOnClickListener(v->{
            if(current.isEmpty()){Toast.makeText(this,"Сначала запустите службу",Toast.LENGTH_SHORT).show();return;}
            dialog.dismiss();web.evaluateJavascript("window.openXray()",null);
        });
        CheckBox hidePanel=checkbox("Не показывать панель lanNet",modePrefs.getBoolean(TunnelService.HIDE_PANEL,false));
        c.addView(hidePanel);
        c.addView(text("При активном подключении Android требует уведомление. Его можно отключить в системном канале «Фоновая служба».",14,MUTED,false));
        hidePanel.setOnCheckedChangeListener((b,on)->modePrefs.edit().putBoolean(TunnelService.HIDE_PANEL,on).apply());
        LinearLayout notificationRow=settingsRow("Расширенное уведомление","Самолёт — TG, щит — VPN, минус — «Скрыть», стрелка — выход. «Скрыть» действует до следующего включения TG или VPN.");
        Switch notification=settingsSwitch(modePrefs.getBoolean("rich_notification",true));notificationRow.addView(notification);addSettingsRow(c,notificationRow);notificationRow.setOnClickListener(v->notification.toggle());notification.setOnCheckedChangeListener((b,on)->modePrefs.edit().putBoolean("rich_notification",on).apply());
        LinearLayout pin=settingsRow("Добавить плитку lanNet","Плитка показывает состояние VPN и TG и открывает управление. Она остаётся после очистки уведомлений.");
        pin.addView(text("＋",24,updateAccent(),true));
        addSettingsRow(c,pin);
        pin.setOnClickListener(v->{
            if(Build.VERSION.SDK_INT>=33){
                try{
                    getSystemService(android.app.StatusBarManager.class).requestAddTileService(
                        new ComponentName(this,LanNetTile.class),"lanNet",
                        android.graphics.drawable.Icon.createWithResource(this,R.drawable.ic_tunnel_notification),
                        getMainExecutor(),result->{
                            String msg=result==android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED?"Плитка добавлена":
                                result==android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED?"Плитка уже добавлена":"Добавьте lanNet через редактирование шторки";
                            Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();
                        });
                    return;
                }catch(RuntimeException ignored){}
            }
            Toast.makeText(this,"Откройте шторку → Изменить → перетащите lanNet в быстрые настройки",Toast.LENGTH_LONG).show();
        });
        LinearLayout notificationSystem=settingsRow("Системные уведомления","Управление показом уведомлений в Android");notificationSystem.addView(text("›",24,MUTED,true));addSettingsRow(c,notificationSystem);notificationSystem.setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception e){Toast.makeText(this,"Откройте настройки уведомлений Android",Toast.LENGTH_SHORT).show();}});
        if(!prefs.getBoolean("debug",false)){c.addView(text("Включите Debug в меню для настройки портов.",14,MUTED,false));c.addView(close);close.setOnClickListener(v->dialog.dismiss());dialog.show();return;}
        LinearLayout checkRow=settingsRow("Проверить сеть","Сравнить HTTPS напрямую и через ядро VPN. Запросы к t.me, YouTube, Facebook и Signal без входа в аккаунт.");
        checkRow.addView(text("›",24,PURPLE,true));
        addSettingsRow(c,checkRow);
        checkRow.setOnClickListener(v->testPaths());
        c.addView(text("Порты (0 — автоматически). Применятся после выхода из службы и её нового запуска.",14,MUTED,false));
        String[] keys={"tg","general","app","panel"},names={"MTProto","HTTP-прокси","Прокси приложений","Панель"};
        EditText[] fields=new EditText[4];
        for(int i=0;i<4;i++){c.addView(text(names[i],13,MUTED,true));EditText f=new EditText(this);f.setSingleLine(true);f.setTextColor(TEXT);f.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);f.setEnabled(false);c.addView(f);fields[i]=f;}
        TextView save=button("Сохранить",true);save.setEnabled(false);c.addView(save);c.addView(close);close.setOnClickListener(v->dialog.dismiss());
        dialog.show();dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(480)),-2);
        new Thread(()->{try{JSONObject p=new JSONObject(Mobile.portSettings(profile()));runOnUiThread(()->{if(!dialog.isShowing())return;for(int i=0;i<4;i++){fields[i].setText(String.valueOf(p.optInt(keys[i])));fields[i].setEnabled(true);}save.setEnabled(true);});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show());}},"ports-read").start();
        save.setOnClickListener(v->{try{JSONObject p=new JSONObject();for(int i=0;i<4;i++){String raw=fields[i].getText().toString();p.put(keys[i],raw.isEmpty()?0:Integer.parseInt(raw));}save.setEnabled(false);String raw=p.toString();new Thread(()->{try{Mobile.savePorts(profile(),raw);runOnUiThread(()->{dialog.dismiss();Toast.makeText(this,"Порты сохранены. Перезапустите службу.",Toast.LENGTH_LONG).show();});}catch(Exception e){runOnUiThread(()->{save.setEnabled(true);Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();});}},"ports-save").start();}catch(Exception e){Toast.makeText(this,"Введите корректные порты",Toast.LENGTH_LONG).show();}});
    }
    private String channel(){return prefs.getString("channel",Mobile.defaultChannel());}
    private int updateAccent(){return isGeneral()?PURPLE:ACCENT;}
    private final class UpdateCard {
        final LinearLayout body=new LinearLayout(MainActivity.this);
        final Dialog dialog;
        UpdateCard(String title,String message){
            LinearLayout frame=new LinearLayout(MainActivity.this);
            frame.setBackground(shape(CARD,LINE,22));
            ScrollView scroll=new ScrollView(MainActivity.this);
            frame.addView(scroll,lp(-1,-2));
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(22),dp(22),dp(22),dp(20));
            scroll.addView(body);
            body.addView(text("lanNet  ·  "+Mobile.currentVersion(),13,updateAccent(),true));
            TextView heading=text(title,23,TEXT,true);
            heading.setPadding(0,dp(8),0,dp(12));
            body.addView(heading);
            if(!message.isEmpty())body.addView(text(message,15,MUTED,false));
            dialog=styledDialog(frame,false);
        }
        void action(String label,boolean primary,Runnable task){
            TextView view=button(label,primary);
            if(primary){
                view.setBackground(shape(updateAccent(),0,13));
                view.setTextColor(isGeneral()?PURPLE_INK:INK);
            }
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
            params.topMargin=dp(primary?18:9);
            body.addView(view,params);
            view.setOnClickListener(v->{dialog.dismiss();if(task!=null)task.run();});
        }
        void show(){
            if(visible&&!isFinishing()&&!isDestroyed())dialog.show();
        }
    }
    private void updateError(String message){
        if(!visible)return;
        UpdateCard card=new UpdateCard("Обновление не удалось",message);
        card.action("Закрыть",true,null);
        card.show();
    }
    private Dialog progressDialog;
    private TextView progressLabel;
    private void showProgress(String label){
        if(!visible)return;
        UpdateCard card=new UpdateCard(label,"");
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        bar.setIndeterminateTintList(ColorStateList.valueOf(updateAccent()));
        card.body.addView(bar,lp(-1,dp(12)));
        progressLabel=text("Можно продолжать пользоваться lanNet",14,MUTED,false);
        progressLabel.setPadding(0,dp(12),0,0);
        card.body.addView(progressLabel);
        card.action("Скрыть",false,null);
        progressDialog=card.dialog;
        card.show();
    }
    private void hideProgress(){
        if(progressDialog!=null)progressDialog.dismiss();
        progressDialog=null;
        progressLabel=null;
    }
    private void updateSettings(){
        UpdateCard card=new UpdateCard("Обновления","Канал обновлений");
        RadioGroup group=new RadioGroup(this);
        for(String label:new String[]{"Только стабильные релизы","Релизы и пререлизы"}){
            RadioButton radio=new RadioButton(this);
            radio.setText(label);
            radio.setTextColor(TEXT);
            radio.setTextSize(15);
            radio.setMinHeight(dp(48));
            radio.setButtonTintList(ColorStateList.valueOf(updateAccent()));
            radio.setId(View.generateViewId());
            group.addView(radio);
        }
        int stable=group.getChildAt(0).getId();
        group.check(channel().equals("stable")?stable:group.getChildAt(1).getId());
        card.body.addView(group);
        Switch automatic=settingsSwitch(prefs.getBoolean("auto",false));
        LinearLayout row=settingsRow("Автозагрузка","Android запросит подтверждение перед установкой.");
        row.addView(automatic);
        row.setOnClickListener(v->automatic.toggle());
        addSettingsRow(card.body,row);
        Runnable save=()->prefs.edit().putString("channel",group.getCheckedRadioButtonId()==stable?"stable":"prerelease").putBoolean("auto",automatic.isChecked()).apply();
        card.action("Сохранить и проверить",true,()->{save.run();check(true);});
        card.action("Сохранить",false,save);
        card.action("Отмена",false,null);
        card.show();
    }
    private String offeredInActivity=""; private void check(boolean manual){if(busy)return;busy=true;if(manual)showProgress("Проверяем обновления");lastCheck=SystemClock.elapsedRealtime();updateInfo.setText("Проверка…");String selected=channel();new Thread(()->{try{JSONObject result=new JSONObject(manual?Mobile.checkChannelFresh(selected):Mobile.checkChannel(selected));runOnUiThread(()->{if(isDestroyed())return;hideProgress();busy=false;String latest=result.optString("latest");boolean available=result.optBoolean("available");prefs.edit().putString("lastChecked",result.optString("checkedAt")).apply();updateInfo.setText(available?"Доступна "+latest:Mobile.currentVersion());if(!visible||!selected.equals(channel()))return;if(!manual&&available&&latest.equals(offeredInActivity))return;if(!manual&&available){offeredInActivity=latest;if(prefs.getBoolean("auto",false)&&!result.optString("download").isEmpty()){download(selected,latest,false,true);return;}}if(manual||available){UpdateCard card=new UpdateCard(available?"Доступна "+latest:"Обновления",
                    latest.isEmpty()?"В этом канале пока нет публикаций":available?"Загрузить обновление и проверить подпись APK?":"Последняя версия в канале — "+latest);
                if(available&&!result.optString("download").isEmpty())card.action("Загрузить",true,()->download(selected,latest));
                else if(!latest.isEmpty()&&!latest.equals(Mobile.currentVersion()))card.action("Открыть релиз",true,()->openExternal(Uri.parse(result.optString("url"))));
                card.action(available?"Позже":"Закрыть",false,null);
                card.show();}});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;hideProgress();busy=false;updateInfo.setText(Mobile.currentVersion());if(manual)updateError("Не удалось проверить обновления. Проверьте подключение и повторите попытку.");});}},"update-check").start();}
    private String pendingVersion=""; private void download(String selected,String latest){download(selected,latest,false);} private void download(String selected,String latest,boolean candidate){download(selected,latest,candidate,false);} private void download(String selected,String latest,boolean candidate,boolean prefetch){if(busy)return;busy=true;if(!prefetch)showProgress("Загружаем и проверяем APK");webUpdateStatus="Загрузка и проверка APK…";updateInfo.setText("Загрузка…");new Thread(()->{try{File stage=new File(candidate?Mobile.downloadCandidate(selected,getFilesDir().getAbsolutePath(),latest):Mobile.downloadUpdate(selected,getFilesDir().getAbsolutePath(),latest));File dest=new File(getFilesDir(),"verified-update.apk");validateUpdate(stage);if(!stage.renameTo(dest)){stage.delete();throw new IllegalStateException("Не удалось сохранить APK");}runOnUiThread(()->{if(isDestroyed())return;hideProgress();busy=false;pendingVersion=latest;webUpdateStatus="Подпись, пакет и versionCode совместимы: "+latest;updateInfo.setText("Готово: "+latest);if(visible){if(prefetch){
                pendingVersion="";
                UpdateCard card=new UpdateCard("Обновление готово",latest+" скачано и проверено. Установить сейчас?");
                card.action("Установить",true,()->{pendingVersion=latest;install();});
                card.action("Позже",false,null);
                card.show();
            }else install();}else if(prefetch)pendingVersion="";});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;hideProgress();busy=false;webUpdateStatus=e.getMessage()==null?"Ошибка проверки APK":e.getMessage();updateInfo.setText("APK несовместим или недоступен");if(!prefetch)updateError(webUpdateStatus);});}},"update-download").start();}
    private long versionCode(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    private Signature[] signatures(PackageInfo p){return Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;}
    private void validateUpdate(File apk) throws Exception {
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo archive=getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),flags);
        PackageInfo installed=getPackageManager().getPackageInfo(getPackageName(),flags);
        if(archive==null||!getPackageName().equals(archive.packageName)){apk.delete();throw new IllegalStateException("APK другого приложения");}
        Signature[] a=signatures(archive),b=signatures(installed);
        if(a==null||b==null||a.length==0||!new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b)))){apk.delete();throw new IllegalStateException("Подписи APK не совпадают. Обновление поверх этой версии невозможно. Нужен прежний ключ подписи.");}
        if(versionCode(archive)<=versionCode(installed)){apk.delete();throw new IllegalStateException("Android не разрешает откат без удаления: versionCode APK "+versionCode(archive)+", установлен "+versionCode(installed)+". Нужна сборка с более высоким versionCode и прежней подписью.");}
    }
    private boolean waitingPermission=false; private void install(){if(!getPackageManager().canRequestPackageInstalls()){String version=pendingVersion;
        pendingVersion="";
        UpdateCard card=new UpdateCard("Разрешение установки","Разрешите lanNet устанавливать обновления в настройках Android. Затем вернитесь в приложение.");
        card.action("Открыть настройки",true,()->{
            try{
                waitingPermission=true;
                pendingVersion=version;
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));
            }catch(Exception e){waitingPermission=false;pendingVersion="";updateError("Не удалось открыть настройки Android");}
        });
        card.action("Отмена",false,null);
        card.show();
        return;}Uri uri=Uri.parse("content://"+getPackageName()+".updates/update.apk");Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivity(i);prefs.edit().putString("offered",pendingVersion).apply();pendingVersion="";waitingPermission=false;}catch(Exception e){pendingVersion="";updateError("Не удалось открыть установщик");}}
    private boolean isRelease(Uri uri){return "https".equals(uri.getScheme())&&"github.com".equals(uri.getHost())&&uri.getPort()==-1&&uri.getUserInfo()==null&&("/isamo09/tg-tunnel/releases".equals(uri.getPath())||(uri.getPath()!=null&&uri.getPath().startsWith("/isamo09/tg-tunnel/releases/")));}
    private void openExternal(Uri uri){if(!isRelease(uri))return;try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(ActivityNotFoundException e){Toast.makeText(this,"Браузер не найден",Toast.LENGTH_SHORT).show();}}
    @Override public void onStart(){super.onStart();visible=true;handler.post(tick);if(!modePrefs.contains("mode"))handler.post(()->chooseMode(true));if(!restoreChecked){restoreChecked=true;if(modePrefs.contains("mode")&&TunnelService.panelURL.isEmpty())new Thread(()->{if(Mobile.wantTelegram(profile())||Mobile.wantGeneral(profile())&&VpnService.prepare(this)==null)runOnUiThread(()->{if(!visible||isDestroyed()||!TunnelService.panelURL.isEmpty()||TunnelService.transition||TunnelService.stopping)return;try{startForegroundService(new Intent(this,TunnelService.class).setAction(TunnelService.RESTORE));}catch(Exception e){TunnelService.startupError=e.getMessage();}});},"restore-profile").start();}if(lastCheck==0)check(false);}
    @Override public void onResume(){super.onResume();if(waitingPermission){waitingPermission=false;if(getPackageManager().canRequestPackageInstalls())install();else pendingVersion="";}else if(!pendingVersion.isEmpty()&&!waitingPermission)install();}
    @Override public void onStop(){visible=false;handler.removeCallbacks(tick);super.onStop();}
    @Override public void onDestroy(){hideProgress();web.removeJavascriptInterface("TGNative");web.destroy();super.onDestroy();}
}
