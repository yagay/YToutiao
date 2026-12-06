package com.yagay.ytoutiao;
import android.app.Activity;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class SettingsActivity extends Activity {
    private LinearLayout root;
    private com.yagay.xhongguo.ui.UiTheme theme;
    private SharedPreferences prefs;
    private final Map<String,Switch> switches=new LinkedHashMap<>();
    private final Map<String,EditText> inputs=new LinkedHashMap<>();
    private LinearLayout expanded;
    @Override public void onCreate(Bundle b){super.onCreate(b);if(b!=null)includeRoot=b.getBoolean("include_root");render();}
    @Override protected void onResume(){super.onResume();if(prefs==null&&ToutiaoApp.service!=null)render();}
    @Override protected void onSaveInstanceState(Bundle b){b.putBoolean("include_root",includeRoot);super.onSaveInstanceState(b);}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void render(){
        switches.clear();inputs.clear();expanded=null;
        try{prefs=ToutiaoApp.prefs();}catch(Exception e){prefs=null;}
        theme=new com.yagay.xhongguo.ui.UiTheme(this,prefs,null,false);
        var frame=com.yagay.xhongguo.ui.CommonSettingsPage.list(theme,16,24,true,false);root=frame.getContent();setContentView(frame.getScroll());
        root.setOnApplyWindowInsetsListener((v,insets)->{var bars=insets.getInsets(android.view.WindowInsets.Type.systemBars());v.setPadding(dp(16),bars.top+dp(16),dp(16),bars.bottom+dp(24));return insets;});root.requestApplyInsets();
        label(root,"YToutiao · Y头条",25);
        label(root,"0.10.0-diagnostics · 今日头条 17.6.9 候选适配",14);
        try{prefs=ToutiaoApp.prefs();}catch(Exception e){prefs=null;}
        if(prefs==null){label(root,"尚未连接 LSPosed。请启用模块并勾选今日头条，随后重新连接。",16);button(root,"重新连接",this::render);return;}
        label(root,"已连接框架 · 修改后刷新列表；界面恢复需重启宿主",14);
        toggle(root,"enabled","启用模块");
        LinearLayout ads=group("广告清理");toggle(ads,"feed_ads","信息流广告");toggle(ads,"splash_ads","开屏容器隐藏（实验）");toggle(ads,"article_ads","文章广告（实验，重启恢复）");toggle(ads,"video_ads","短视频广告卡片（实验）");toggle(ads,"search_ads","搜索页横幅及顶部广告");toggle(ads,"search_web_ads","搜索网页广告标记过滤（实验）");input(ads,"search_selectors","每行一个已确认的 CSS 选择器，例如 .ad-card 或 [data-is-ad=\"1\"]");toggle(ads,"ad_autoplay","禁止信息流广告自动播放");toggle(ads,"video_related_ads","视频相关推荐广告");
        LinearLayout content=group("内容过滤");toggle(content,"live","直播");toggle(content,"video","视频");toggle(content,"wenda","问答");toggle(content,"series","系列视频（包含短剧，不保证仅短剧）");toggle(content,"novel","小说历史卡片");toggle(content,"short_video","短视频");toggle(content,"drama","热门短剧卡片");toggle(content,"red_packet","红包卡片");toggle(content,"follow_cards","推荐关注卡片（实验）");toggle(content,"commerce_cards","电商组合及问卷卡片（实验）");toggle(content,"products","含商品列表的微头条");toggle(content,"keywords_enabled","标题关键词");input(content,"keywords","每行一个关键词");toggle(content,"authors_enabled","作者昵称关键词");input(content,"authors","每行一个昵称关键词");toggle(content,"author_ids_enabled","作者 UID 精确过滤");input(content,"author_ids","每行一个 UID");toggle(content,"allow_empty","允许整页过滤为空");
        LinearLayout nav=group("界面清理");toggle(nav,"tabs_enabled","底部导航过滤（实验）");input(nav,"tabs","每行一个真实 Tab ID（不填写名称）");toggle(nav,"channels_enabled","频道过滤（实验）");input(nav,"channels","每行一个实际频道键，可在日志查看");toggle(nav,"channel_sort","自定义频道顺序（实验）");input(nav,"channel_order","每行一个频道 ID，未列出的保留原顺序");button(nav,"从诊断日志选择导航和频道（Root）",this::chooseNav);
        LinearLayout mine=group("我的页面清理");toggle(mine,"mine_mall","商城及电商直播卡");toggle(mine,"mine_coin","金币／红包卡片");toggle(mine,"mine_banner","横幅推广");toggle(mine,"mine_brand","顶部品牌广告");toggle(mine,"mine_carousel","营销轮播");toggle(mine,"mine_ai","AI 入口");toggle(mine,"mine_audio","听书／音频卡片");toggle(mine,"mine_live","直播卡片");toggle(mine,"mine_playlet","短剧收藏卡片");
        LinearLayout playback=group("播放增强");toggle(playback,"background_play","使用官方后台播放（保留官方可用性限制）");toggle(playback,"background_avoid_technical_pause","官方后台可用时关闭技术性自动暂停（实验）");toggle(playback,"system_media","启用官方系统媒体连接（实验）");toggle(playback,"gesture_speed","开启官方长按倍速手势");toggle(playback,"gesture_half_progress","开启半屏进度手势");toggle(playback,"window_all_pages","开放官方小窗页面配置（不绕过权限）");toggle(playback,"search_autoplay","禁止搜索视频自动播放");toggle(playback,"video_no_auto_next","关闭官方自动播放下一条");toggle(playback,"default_speed_enabled","默认倍速（传统播放器，实验）");input(playback,"default_speed","输入 0.5–3，如 1.25");toggle(playback,"video_related_live","隐藏视频相关推荐直播");
        LinearLayout reading=group("阅读增强");toggle(reading,"read_select","原生文章文本选择（实验）");toggle(reading,"read_comment_select","评论／回复文字选择（原生绑定，实验）");toggle(reading,"search_web_select","搜索网页系统文字选择（实验）");toggle(reading,"article_related","隐藏文章相关推荐（原生组件）");
        LinearLayout debug=group("诊断");toggle(debug,"diagnostics","详细命中日志");toggle(debug,"auto_repair","异常后尝试自动修复（重启宿主生效）");button(debug,"查看功能诊断状态（Root）",this::showDiagnosticStatus);button(debug,"开始新的诊断测试",this::clearDiagnostics);button(debug,"导出配置诊断",this::export);button(debug,"导出完整诊断 ZIP",this::exportZip);
        button(root,"保存全部设置",this::save);
        label(root,"搜索网页规则只作用于官方搜索 URL；原生媒体与小窗保留权限、场景及音频焦点。所有新增功能均为待设备验证的候选。",14);
    }
    private void label(LinearLayout p,String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(theme.getText());t.setPadding(0,dp(8),0,dp(8));p.addView(t);}
    private void button(LinearLayout p,String text,Runnable action){TextView b=theme.button(text,false,()->{action.run();return kotlin.Unit.INSTANCE;});p.addView(b);}
    private LinearLayout group(String name){
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);theme.applyCardSurface(box,theme.getCardRadius(),theme.getSurface());box.setVisibility(View.GONE);
        button(root,name,()->{boolean open=box.getVisibility()!=View.VISIBLE;if(expanded!=null)expanded.setVisibility(View.GONE);expanded=open?box:null;box.setVisibility(open?View.VISIBLE:View.GONE);});
        root.addView(box);return box;
    }
    private void toggle(LinearLayout parent,String key,String title){Switch s=new Switch(this);s.setText(title);s.setTextColor(theme.getText());s.setChecked(prefs.getBoolean(key,false));s.setPadding(0,dp(8),0,dp(8));parent.addView(s);switches.put(key,s);}
    private void input(LinearLayout parent,String key,String hint){EditText e=new EditText(this);e.setHint(hint);e.setTextColor(theme.getText());e.setHintTextColor(theme.getSecondary());e.setText(prefs.getString(key,""));e.setMinLines(2);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);parent.addView(e);inputs.put(key,e);}
    private void save(){try{
        if(prefs==null||ToutiaoApp.service==null)throw new IllegalStateException("framework disconnected");
        if(switches.get("default_speed_enabled").isChecked()&&!Float.isFinite(PlaybackPolicy.speed(inputs.get("default_speed").getText().toString()))){
            Toast.makeText(this,"默认倍速必须为 0.5–3",Toast.LENGTH_LONG).show();return;
        }
        if(switches.get("search_web_ads").isChecked()){
            String raw=inputs.get("search_selectors").getText().toString();
            if(Rules.lines(raw).size()!=WebEnhancements.rules(raw).size()){
                Toast.makeText(this,"网页选择器含不支持的规则或超过 30 条，请检查",Toast.LENGTH_LONG).show();return;
            }
        }
        SharedPreferences.Editor e=prefs.edit();switches.forEach((k,v)->e.putBoolean(k,v.isChecked()));inputs.forEach((k,v)->e.putString(k,v.getText().toString()));boolean ok=e.commit();Toast.makeText(this,ok?"已保存":"保存失败",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"框架连接失效，请重新打开设置",Toast.LENGTH_LONG).show();}}
    private void chooseNav(){
        new android.app.AlertDialog.Builder(this).setTitle("读取导航 ID")
            .setMessage("只读取最近 YToutiao 日志中的 NAV_ID。先启用详细日志并打开头条首页。需要 Root；不会自动保存设置。")
            .setNegativeButton("取消",null).setPositiveButton("读取",(d,w)->new Thread(()->{
                String logs=RootLog.read();Map<String,Set<String>> found=new LinkedHashMap<>();
                java.util.regex.Matcher m=java.util.regex.Pattern.compile("NAV_ID (tabs|channel) ([A-Za-z0-9_.:-]{1,120})").matcher(logs);
                while(m.find())found.computeIfAbsent(m.group(1),k->new LinkedHashSet<>()).add(m.group(2));
                runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())showNavChoices(found);});
            },"YToutiao-nav").start()).show();
    }
    private void showNavChoices(Map<String,Set<String>> found){
        if(found.isEmpty()){Toast.makeText(this,"未发现导航 ID，请先刷新头条并检查 Root",Toast.LENGTH_LONG).show();return;}
        ArrayList<String> ids=new ArrayList<>(),groups=new ArrayList<>(),labels=new ArrayList<>();
        for(var entry:found.entrySet())for(String id:entry.getValue()){ids.add(id);groups.add(entry.getKey());labels.add((entry.getKey().equals("tabs")?"底部：":"频道：")+id);}
        Set<String> tabs=Rules.lines(inputs.get("tabs").getText().toString()),channels=Rules.lines(inputs.get("channels").getText().toString());
        boolean[] selected=new boolean[ids.size()];
        for(int i=0;i<ids.size();i++)selected[i]=(groups.get(i).equals("tabs")?tabs:channels).contains(ids.get(i));
        new android.app.AlertDialog.Builder(this).setTitle("勾选需要隐藏的入口")
            .setMultiChoiceItems(labels.toArray(new String[0]),selected,(d,i,v)->selected[i]=v)
            .setNegativeButton("取消",null).setPositiveButton("应用到草稿",(d,w)->{
                for(int i=0;i<ids.size();i++){Set<String> set=groups.get(i).equals("tabs")?tabs:channels;if(selected[i])set.add(ids.get(i));else set.remove(ids.get(i));}
                inputs.get("tabs").setText(String.join("\n",tabs));inputs.get("channels").setText(String.join("\n",channels));
                Toast.makeText(this,"已填入草稿，请保存设置",Toast.LENGTH_SHORT).show();
            }).show();
    }
    private String diagnosticEpoch(){try{return prefs==null?"initial":prefs.getString("diagnostic_epoch","initial");}catch(Exception e){return "initial";}}
    private String hostDataDir(){
        try{return getPackageManager().getApplicationInfo("com.ss.android.article.news",0).dataDir;}catch(Exception e){return null;}
    }
    private void clearDiagnostics(){
        new android.app.AlertDialog.Builder(this).setTitle("开始新的诊断测试")
            .setMessage("重置 YToutiao 本次功能计数和诊断快照，不清除系统 Logcat，也不改变功能设置。宿主停止时下次启动生效。")
            .setNegativeButton("取消",null).setPositiveButton("开始",(d,w)->{
                try{if(prefs==null||!prefs.edit().putString("diagnostic_epoch",UUID.randomUUID().toString()).commit())throw new IllegalStateException();
                    Toast.makeText(this,"已建立新测试标记，请打开头条复现问题",Toast.LENGTH_LONG).show();
                }catch(Exception e){Toast.makeText(this,"无法写入诊断标记",Toast.LENGTH_LONG).show();}
            }).show();
    }
    private String featuresOnly(String report){
        int start=report.indexOf("[features]"),end=report.indexOf("[routes]");
        return start>=0&&end>start?report.substring(start,end):report;
    }
    private void showDiagnosticStatus(){
        new android.app.AlertDialog.Builder(this).setTitle("读取功能诊断")
            .setMessage("读取今日头条私有目录中 YToutiao 的结构化诊断快照，需要 Root。最多约 5 秒刷新间隔；功能命中不代表界面效果已验证。")
            .setNegativeButton("取消",null).setPositiveButton("读取",(d,w)->{
                String epoch=diagnosticEpoch(),path=hostDataDir();
                new Thread(()->{
                    String content=featuresOnly(RootLog.snapshot(path,"current.txt",epoch));
                    runOnUiThread(()->{
                        if(isFinishing()||isDestroyed())return;
                        TextView t=new TextView(this);t.setTextIsSelectable(true);t.setText(content);t.setPadding(dp(12),dp(12),dp(12),dp(12));ScrollView scroll=new ScrollView(this);scroll.addView(t);
                        new android.app.AlertDialog.Builder(this).setTitle("52 项功能状态").setView(scroll).setPositiveButton("关闭",null).show();
                    });
                },"YToutiao-status").start();
            }).show();
    }
    private static final int ZIP_REQUEST=77;
    private volatile boolean includeRoot;
    private void exportZip(){
        new android.app.AlertDialog.Builder(this).setTitle("导出诊断 ZIP")
            .setMessage("完整模式使用 Root 读取当前及上次宿主结构化快照、最近 YToutiao 标签日志；仅配置模式不需要 Root。原始 Logcat 可能含历史测试记录。不会上传。分享前请检查报告。")
            .setNegativeButton("取消",null).setNeutralButton("仅配置",(d,w)->chooseZip(false)).setPositiveButton("完整诊断（Root）",(d,w)->chooseZip(true)).show();
    }
    private void chooseZip(boolean rootLogs){includeRoot=rootLogs;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE,"YToutiao-diagnostic-"+System.currentTimeMillis()+".zip");startActivityForResult(i,ZIP_REQUEST);}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=ZIP_REQUEST||result!=RESULT_OK||data==null||data.getData()==null)return;
        android.net.Uri dest=data.getData();boolean rootLogs=includeRoot;String configText=configReport();
        String epoch=diagnosticEpoch(),path=hostDataDir();
        new Thread(()->{
            java.util.Map<String,String> report=new java.util.LinkedHashMap<>();report.put("config.txt",configText);
            String current=rootLogs?RootLog.snapshot(path,"current.txt",epoch):"Root not requested; host evidence not available.";
            report.put("feature-status.txt",featuresOnly(current));
            report.put("host/current.txt",current);
            report.put("host/previous.txt",rootLogs?RootLog.snapshot(path,"previous.txt",epoch):"Root not requested");
            report.put("runtime.txt",rootLogs?RootLog.read():"Root log not requested");
            report.put("README.txt","Structured snapshots are periodic checkpoints, not exact crash traces. MODULE_CHANGE_RECORDED means module operation only, not confirmed visible effect. Raw logcat may include earlier epochs. No user keywords, titles, author names or rule text in structured files.\n");
            try(java.io.OutputStream out=getContentResolver().openOutputStream(dest,"w")){
                if(out==null)throw new java.io.IOException("output unavailable");com.yagay.common.ReportZip.writeTree(out,report);
                runOnUiThread(()->Toast.makeText(this,"诊断已保存",Toast.LENGTH_SHORT).show());
            }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"导出失败",Toast.LENGTH_SHORT).show());}
        },"YToutiao-report").start();
    }
    private String configReport(){
        StringBuilder b=new StringBuilder("YToutiao 0.10.0-diagnostics\nAndroid API "+Build.VERSION.SDK_INT+"\n");
        try{android.content.pm.PackageInfo p=getPackageManager().getPackageInfo("com.ss.android.article.news",0);b.append("Host ").append(p.versionName).append(" / ").append(p.getLongVersionCode()).append('\n');}catch(Exception e){b.append("Host not found\n");}
        for(String k:Rules.FLAGS)b.append(k).append('=').append(prefs!=null&&prefs.getBoolean(k,false)).append('\n');
        return b.toString();
    }
    private void export(){StringBuilder b=new StringBuilder("YToutiao 0.10.0-diagnostics\nAndroid API "+Build.VERSION.SDK_INT+"\n");try{android.content.pm.PackageInfo p=getPackageManager().getPackageInfo("com.ss.android.article.news",0);b.append("Host ").append(p.versionName).append(" / ").append(p.getLongVersionCode()).append('\n');}catch(Exception e){b.append("Host not found\n");}for(String k:Rules.FLAGS)b.append(k).append('=').append(prefs.getBoolean(k,false)).append('\n');b.append("Host runtime evidence: LSPosed log or adb logcat -s YToutiao. Includes matches, counts, native observations and repair phases. No keyword or author text exported.");Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,b.toString());startActivity(Intent.createChooser(i,"导出诊断"));}
}
