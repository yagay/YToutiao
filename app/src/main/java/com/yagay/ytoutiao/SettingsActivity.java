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
    private final Map<String,CompoundButton> switches=new LinkedHashMap<>();
    private final Map<String,EditText> inputs=new LinkedHashMap<>();
    private com.yagay.xhongguo.ui.CommonCatalogHost catalog;
    @Override public void onCreate(Bundle b){super.onCreate(b);if(b!=null)includeRoot=b.getBoolean("include_root");render();}
    @Override protected void onResume(){super.onResume();if(prefs==null&&ToutiaoApp.service!=null)render();}
    @Override protected void onSaveInstanceState(Bundle b){b.putBoolean("include_root",includeRoot);super.onSaveInstanceState(b);}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void render(){
        switches.clear();inputs.clear();
        try{prefs=ToutiaoApp.prefs();}catch(Exception e){prefs=null;}
        theme=new com.yagay.xhongguo.ui.UiTheme(this,prefs,null,false);
        catalog=new com.yagay.xhongguo.ui.CommonCatalogHost(this,theme,getSharedPreferences("common_catalog_ui",MODE_PRIVATE),
            new int[]{R.drawable.ic_nav_home,R.drawable.ic_nav_features,R.drawable.ic_nav_status,R.drawable.ic_nav_tools});
        root=catalog.content(0);setContentView(catalog.getView());catalog.getView().requestApplyInsets();
        catalog.homeHeader("YToutiao · Y头条","0.12.0-common-ui · 今日头条 17.6.9 候选适配");
        try{prefs=ToutiaoApp.prefs();}catch(Exception e){prefs=null;}
        if(prefs==null){label(root,"尚未连接 LSPosed。请启用模块并勾选今日头条，随后重新连接。",16);button(root,"重新连接",this::render);return;}
        label(root,"已连接框架 · 修改后刷新列表；界面恢复需重启宿主",14);
        toggle(root,"enabled","启用模块");
        catalog.category("ads","广告清理","信息流、开屏、文章、短视频与搜索广告","shield");
        catalog.category("content","内容过滤","内容类型、标题、作者与 UID 规则","filter");
        catalog.category("interface","界面清理","首页导航、频道与个人页入口","grid");
        catalog.category("playback","播放增强","后台、系统媒体、手势、倍速与小窗","play");
        catalog.category("reading","阅读增强","文章、评论与搜索网页文本选择","text");
        LinearLayout ads=catalog.pageGroup("ads","广告容器与卡片","清理已识别的原生广告","shield");toggle(ads,"feed_ads","信息流广告");toggle(ads,"splash_ads","开屏容器隐藏（实验）");toggle(ads,"article_ads","文章广告（实验，重启恢复）");toggle(ads,"video_ads","短视频广告卡片（实验）");LinearLayout searchAds=catalog.pageGroup("ads","搜索广告","原生搜索与网页规则","search");toggle(searchAds,"search_ads","搜索页横幅及顶部广告");toggle(searchAds,"search_web_ads","搜索网页广告标记过滤（实验）");input(searchAds,"search_selectors","每行一个已确认的 CSS 选择器，例如 .ad-card 或 [data-is-ad=\"1\"]");LinearLayout videoAds=catalog.pageGroup("ads","播放与相关推荐","广告自动播放及视频详情","play");toggle(videoAds,"ad_autoplay","禁止信息流广告自动播放");toggle(videoAds,"video_related_ads","视频相关推荐广告");
        LinearLayout content=catalog.pageGroup("content","内容类型","按已识别的数据模型过滤","filter");toggle(content,"live","直播");toggle(content,"video","视频");toggle(content,"wenda","问答");toggle(content,"series","系列视频（包含短剧，不保证仅短剧）");toggle(content,"novel","小说历史卡片");toggle(content,"short_video","短视频");toggle(content,"drama","热门短剧卡片");LinearLayout cards=catalog.subsection(content,"推荐卡片","grid");toggle(cards,"red_packet","红包卡片");toggle(cards,"follow_cards","推荐关注卡片（实验）");toggle(cards,"commerce_cards","电商组合及问卷卡片（实验）");toggle(cards,"products","含商品列表的微头条");
        LinearLayout keywords=catalog.pageGroup("content","关键词与作者","自定义标题、作者及 UID 匹配","search");toggle(keywords,"keywords_enabled","标题关键词");input(keywords,"keywords","每行一个关键词");toggle(keywords,"authors_enabled","作者昵称关键词");input(keywords,"authors","每行一个昵称关键词");toggle(keywords,"author_ids_enabled","作者 UID 精确过滤");input(keywords,"author_ids","每行一个 UID");toggle(keywords,"allow_empty","允许整页过滤为空");
        LinearLayout nav=catalog.pageGroup("interface","底部导航与频道","保护当前入口和核心频道","panel-bottom");toggle(nav,"tabs_enabled","底部导航过滤（实验）");input(nav,"tabs","每行一个真实 Tab ID（不填写名称）");toggle(nav,"channels_enabled","频道过滤（实验）");input(nav,"channels","每行一个实际频道键，可在日志查看");toggle(nav,"channel_sort","自定义频道顺序（实验）");input(nav,"channel_order","每行一个频道 ID，未列出的保留原顺序");button(nav,"从诊断日志选择导航和频道（Root）",this::chooseNav);
        LinearLayout mine=catalog.pageGroup("interface","我的页面","推广、直播、音频及收藏入口","grid");toggle(mine,"mine_mall","商城及电商直播卡");toggle(mine,"mine_coin","金币／红包卡片");toggle(mine,"mine_banner","横幅推广");toggle(mine,"mine_brand","顶部品牌广告");toggle(mine,"mine_carousel","营销轮播");toggle(mine,"mine_ai","AI 入口");toggle(mine,"mine_audio","听书／音频卡片");toggle(mine,"mine_live","直播卡片");toggle(mine,"mine_playlet","短剧收藏卡片");
        LinearLayout playback=catalog.pageGroup("playback","后台与系统媒体","保留原生场景、音频焦点及权限","play");toggle(playback,"background_play","使用官方后台播放（保留官方可用性限制）");toggle(playback,"background_avoid_technical_pause","官方后台可用时关闭技术性自动暂停（实验）");toggle(playback,"system_media","启用官方系统媒体连接（实验）");LinearLayout gestures=catalog.pageGroup("playback","手势与小窗","官方长按、半屏进度及小窗选项","tune");toggle(gestures,"gesture_speed","开启官方长按倍速手势");toggle(gestures,"gesture_half_progress","开启半屏进度手势");toggle(gestures,"window_all_pages","开放官方小窗页面配置（不绕过权限）");
        LinearLayout video=catalog.pageGroup("playback","播放行为","自动播放、默认倍速及相关推荐","play");toggle(video,"search_autoplay","禁止搜索视频自动播放");toggle(video,"video_no_auto_next","关闭官方自动播放下一条");toggle(video,"default_speed_enabled","默认倍速（传统播放器，实验）");input(video,"default_speed","输入 0.5–3，如 1.25");toggle(video,"video_related_live","隐藏视频相关推荐直播");
        LinearLayout reading=catalog.pageGroup("reading","文字选择","原生正文、评论及网页文本","text");toggle(reading,"read_select","原生文章文本选择（实验）");toggle(reading,"read_comment_select","评论／回复文字选择（原生绑定，实验）");toggle(reading,"search_web_select","搜索网页系统文字选择（实验）");LinearLayout related=catalog.pageGroup("reading","相关推荐","原生文章相关推荐容器","grid");toggle(related,"article_related","隐藏文章相关推荐（原生组件）");
        LinearLayout debug=catalog.group(2,"诊断状态");toggle(debug,"diagnostics","详细命中日志");toggle(debug,"auto_repair","异常后尝试自动修复（重启宿主生效）");button(debug,"查看功能诊断状态（Root）",this::showDiagnosticStatus);
        LinearLayout tools=catalog.group(3,"日志与报告");button(tools,"开始新的诊断测试",this::clearDiagnostics);button(tools,"导出配置诊断",this::export);button(tools,"导出完整诊断 ZIP",this::exportZip);
        button(tools,"重试保存设置",this::save);
        catalog.bulkActions(ads,List.of("feed_ads","splash_ads","article_ads","video_ads"));
        catalog.bulkActions(content,List.of("live","video","wenda","series","novel","short_video","drama","red_packet","follow_cards","commerce_cards","products"));
        catalog.bulkActions(mine,List.of("mine_mall","mine_coin","mine_banner","mine_brand","mine_carousel","mine_ai","mine_audio","mine_live","mine_playlet"));
        catalog.finishCatalog();catalog.setOnDraftChanged(this::save);
        label(root,"更改后自动保存 · 无需保存全部设置",14);
        label(root,"搜索网页规则只作用于官方搜索 URL；原生媒体与小窗保留权限、场景及音频焦点。所有新增功能均为待设备验证的候选。",14);
    }
    private void label(LinearLayout p,String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(theme.getText());t.setPadding(0,dp(8),0,dp(8));p.addView(t);}
    @Override public void onBackPressed(){if(catalog==null||!catalog.back())super.onBackPressed();}
    @Override protected void onPause(){if(catalog!=null&&prefs!=null)catalog.flushDraft();super.onPause();}
    private void button(LinearLayout p,String text,Runnable action){catalog.action(p,text,action);}
    private void toggle(LinearLayout parent,String key,String title){
        switches.put(key,catalog.toggle(parent,key,title,FeatureDescriptions.describe(key),prefs.getBoolean(key,false)));
    }
    private void input(LinearLayout parent,String key,String hint){
        String stored=prefs.getString(key,"");
        String initial=key.equals("default_speed")&&stored.isBlank()?"1.0":stored;
        inputs.put(key,catalog.input(parent,key,hint,initial,raw->{
            if(key.equals("default_speed")&&!Float.isFinite(PlaybackPolicy.speed(raw)))throw new IllegalArgumentException("倍速必须为 0.5–3");
            if(key.equals("search_selectors")&&Rules.lines(raw).size()!=WebEnhancements.rules(raw).size())throw new IllegalArgumentException("选择器不支持或超过30条");
            return raw;
        }));
        if(!Objects.equals(stored,initial))catalog.markUnsaved(key);
    }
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
        catalog.saveDraftAsync(prefs,switches,inputs,ok->{if(!ok&&!isDestroyed())Toast.makeText(this,"保存失败，可在工具中重试",Toast.LENGTH_LONG).show();});}catch(Exception e){Toast.makeText(this,"框架连接失效，请重新打开设置",Toast.LENGTH_LONG).show();}}
    private void chooseNav(){
        new android.app.AlertDialog.Builder(this).setTitle("读取导航 ID")
            .setMessage("只读取最近 YToutiao 日志中的 NAV_ID。先启用详细日志并打开头条首页。需要 Root；确认选择后自动保存规则。")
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
                Toast.makeText(this,"已填入规则，将自动保存",Toast.LENGTH_SHORT).show();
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
        StringBuilder b=new StringBuilder("YToutiao 0.12.0-common-ui\nAndroid API "+Build.VERSION.SDK_INT+"\n");
        try{android.content.pm.PackageInfo p=getPackageManager().getPackageInfo("com.ss.android.article.news",0);b.append("Host ").append(p.versionName).append(" / ").append(p.getLongVersionCode()).append('\n');}catch(Exception e){b.append("Host not found\n");}
        for(String k:Rules.FLAGS)b.append(k).append('=').append(prefs!=null&&prefs.getBoolean(k,false)).append('\n');
        return b.toString();
    }
    private void export(){StringBuilder b=new StringBuilder("YToutiao 0.12.0-common-ui\nAndroid API "+Build.VERSION.SDK_INT+"\n");try{android.content.pm.PackageInfo p=getPackageManager().getPackageInfo("com.ss.android.article.news",0);b.append("Host ").append(p.versionName).append(" / ").append(p.getLongVersionCode()).append('\n');}catch(Exception e){b.append("Host not found\n");}for(String k:Rules.FLAGS)b.append(k).append('=').append(prefs.getBoolean(k,false)).append('\n');b.append("Host runtime evidence: LSPosed log or adb logcat -s YToutiao. Includes matches, counts, native observations and repair phases. No keyword or author text exported.");Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,b.toString());startActivity(Intent.createChooser(i,"导出诊断"));}
}
