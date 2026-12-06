package com.yagay.ytoutiao;
import android.app.Activity;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class SettingsActivity extends Activity {
    private LinearLayout root;
    private SharedPreferences prefs;
    private final Map<String,Switch> switches=new LinkedHashMap<>();
    private final Map<String,EditText> inputs=new LinkedHashMap<>();
    private LinearLayout expanded;
    @Override public void onCreate(Bundle b){super.onCreate(b);render();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void render(){
        switches.clear();inputs.clear();expanded=null;
        ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(20),dp(16),dp(20),dp(24));scroll.addView(root);setContentView(scroll);
        label(root,"YToutiao · Y头条",25);
        label(root,"0.1.0-alpha · 今日头条 17.6.9 候选适配",14);
        try{prefs=ToutiaoApp.prefs();}catch(Exception e){prefs=null;}
        if(prefs==null){label(root,"尚未连接 LSPosed。请启用模块并勾选今日头条，随后重新连接。",16);button(root,"重新连接",this::render);return;}
        label(root,"已连接框架 · 修改后刷新列表；界面恢复需重启宿主",14);
        toggle(root,"enabled","启用模块");
        LinearLayout ads=group("广告清理");toggle(ads,"feed_ads","信息流广告");toggle(ads,"article_ads","文章广告（实验，重启恢复）");
        LinearLayout content=group("内容过滤");toggle(content,"live","直播");toggle(content,"video","视频");toggle(content,"wenda","问答");toggle(content,"keywords_enabled","标题关键词");input(content,"keywords","每行一个关键词");toggle(content,"authors_enabled","作者昵称关键词");input(content,"authors","每行一个昵称关键词");toggle(content,"allow_empty","允许整页过滤为空");
        LinearLayout nav=group("界面清理");toggle(nav,"tabs_enabled","底部导航过滤（实验）");input(nav,"tabs","每行一个真实 Tab ID（不填写名称）");
        LinearLayout debug=group("诊断");toggle(debug,"diagnostics","详细命中日志");button(debug,"导出配置诊断",this::export);
        button(root,"保存全部设置",this::save);
        label(root,"开屏、短剧、商城、频道、播放增强和自动动态重扫尚未接入；不会显示无效开关。",14);
    }
    private void label(LinearLayout p,String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setPadding(0,dp(8),0,dp(8));p.addView(t);}
    private void button(LinearLayout p,String text,Runnable action){Button b=new Button(this);b.setText(text);b.setOnClickListener(v->action.run());p.addView(b);}
    private LinearLayout group(String name){
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setVisibility(View.GONE);
        button(root,name,()->{boolean open=box.getVisibility()!=View.VISIBLE;if(expanded!=null)expanded.setVisibility(View.GONE);expanded=open?box:null;box.setVisibility(open?View.VISIBLE:View.GONE);});
        root.addView(box);return box;
    }
    private void toggle(LinearLayout parent,String key,String title){Switch s=new Switch(this);s.setText(title);s.setChecked(prefs.getBoolean(key,false));s.setPadding(0,dp(8),0,dp(8));parent.addView(s);switches.put(key,s);}
    private void input(LinearLayout parent,String key,String hint){EditText e=new EditText(this);e.setHint(hint);e.setText(prefs.getString(key,""));e.setMinLines(2);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);parent.addView(e);inputs.put(key,e);}
    private void save(){try{SharedPreferences.Editor e=prefs.edit();switches.forEach((k,v)->e.putBoolean(k,v.isChecked()));inputs.forEach((k,v)->e.putString(k,v.getText().toString()));boolean ok=e.commit();Toast.makeText(this,ok?"已保存":"保存失败",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"框架连接失效，请重新打开设置",Toast.LENGTH_LONG).show();}}
    private void export(){StringBuilder b=new StringBuilder("YToutiao 0.1.0-alpha\nAndroid API "+Build.VERSION.SDK_INT+"\n");try{android.content.pm.PackageInfo p=getPackageManager().getPackageInfo("com.ss.android.article.news",0);b.append("Host ").append(p.versionName).append(" / ").append(p.getLongVersionCode()).append('\n');}catch(Exception e){b.append("Host not found\n");}for(String k:Rules.FLAGS)b.append(k).append('=').append(prefs.getBoolean(k,false)).append('\n');b.append("Host runtime evidence: LSPosed log or adb logcat -s YToutiao. No keyword or author text exported.");Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,b.toString());startActivity(Intent.createChooser(i,"导出诊断"));}
}
