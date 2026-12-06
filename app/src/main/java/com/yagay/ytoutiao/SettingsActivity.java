package com.yagay.ytoutiao;
import android.app.Activity;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import com.yagay.xhongguo.ui.CommonDetailDialogs;
import com.yagay.xhongguo.ui.CommonSettingsRow;
import com.yagay.hook.CommonFeatureReport;

public final class SettingsActivity extends Activity {
    private LinearLayout root;
    private com.yagay.xhongguo.ui.UiTheme theme;
    private SharedPreferences prefs;
    private io.github.libxposed.service.XposedService boundService;
    private boolean resumed;
    private int connectionRetries;
    private final Handler connectionHandler=new Handler(Looper.getMainLooper());
    private final Runnable connectionObserver=this::onConnectionChanged;
    private final Runnable retryConnection=this::onConnectionChanged;
    private final Map<String,Object> confirmedValues=new LinkedHashMap<>();
    private Map<String,Object> initialValues=Map.of();
    private TextView connectionNote;
    private SharedPreferences appearance;
    private boolean restoringSettings;
    private boolean appearancePending;
    private boolean checkingUpdate;
    private String moduleVersion="0.17.2-catalog-fix";
    private CommonSettingsRow rootRow;
    private TextView evidenceSummary;
    private boolean evidenceReading,evidencePending,evidenceOpenPending,observingEvidence;
    private RuntimeEvidence.Snapshot currentEvidence;
    private final android.database.ContentObserver evidenceObserver=new android.database.ContentObserver(new Handler(Looper.getMainLooper())){
        @Override public void onChange(boolean selfChange){readRuntimeEvidence(false);}
    };
    private String rootResult="尚未检测";
    private final Map<String,String> settingPages=new LinkedHashMap<>();
    private final Map<LinearLayout,String> pageNames=new IdentityHashMap<>();
    private SharedPreferences listenedPrefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener=(p,k)->runOnUiThread(this::refreshExternal);
    private final Map<String,CompoundButton> switches=new LinkedHashMap<>();
    private final Map<String,EditText> inputs=new LinkedHashMap<>();
    private final Map<String,String> settingTitles=new LinkedHashMap<>();
    private ScanTransport.Snapshot scanSnapshot;
    private TextView scanStatus;
    private com.yagay.xhongguo.ui.CommonCatalogHost catalog;
    @Override public void onCreate(Bundle b){super.onCreate(b);if(b!=null)includeRoot=b.getBoolean("include_root");render();if(b==null)handleShortcut(getIntent());}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleShortcut(intent);}
    @Override protected void onResume(){
        super.onResume();resumed=true;connectionRetries=0;ToutiaoApp.observe(connectionObserver);onConnectionChanged();
        listenPreferences();refreshExternal();readScan(false,null);refreshNotification(false);observeEvidence();readRuntimeEvidence(false);
    }
    private Map<String,Object> readSettings(SharedPreferences source){
        Map<String,Object> values=new LinkedHashMap<>();
        for(String key:Rules.FLAGS)values.put(key,source.getBoolean(key,Rules.defaultFlag(key)));
        for(String key:Rules.TEXT_KEYS){
            String value=source.getString(key,Rules.defaultText(key));
            if(key.equals("default_speed")&&value.isBlank())value="1.0";
            values.put(key,value);
        }
        return values;
    }
    private void rememberConfirmed(Map<String,Object> values){confirmedValues.clear();confirmedValues.putAll(values);}
    private boolean initialFlag(String key){return Boolean.TRUE.equals(initialValues.getOrDefault(key,Rules.defaultFlag(key)));}
    private String initialText(String key){return String.valueOf(initialValues.getOrDefault(key,Rules.defaultText(key)));}
    private boolean canEdit(){
        if(prefs!=null&&boundService!=null&&boundService==ToutiaoApp.service)return true;
        Toast.makeText(this,"LSPosed 尚未连接，功能仅供浏览",Toast.LENGTH_SHORT).show();return false;
    }
    private void onConnectionChanged(){
        if(!resumed||isDestroyed()||isFinishing()||catalog==null)return;
        if(boundService!=ToutiaoApp.service||prefs==null){
            if(prefs!=null){prefs=null;listenPreferences();}
            catalog.setEditingEnabled(false,"LSPosed 未连接 · 只读");
            if(connectionNote!=null){connectionNote.setText("LSPosed 尚未连接。完整功能仍可浏览；连接后自动加载真实配置。");connectionNote.setVisibility(View.VISIBLE);}
            catalog.updateDashboardStatus("今日头条","等待 LSPosed 连接",false,false);
            if(ToutiaoApp.service!=null&&!catalog.isSaving()){
                if(catalog.hasUnsavedChanges()){
                    if(connectionNote!=null)connectionNote.setText("连接已恢复，但有未保存修改。点击刷新连接，确认重新读取已保存配置。");
                    return;
                }
                int route=catalog.currentRoute();String page=catalog.currentPage();
                render();if(route==1&&page!=null)catalog.openCategory(page);else catalog.select(route);
            }
            if(prefs==null&&ToutiaoApp.service!=null&&connectionRetries<5){
                connectionHandler.removeCallbacks(retryConnection);
                connectionHandler.postDelayed(retryConnection,500L<<connectionRetries++);
            }
        }
    }
    private void listenPreferences(){
        if(listenedPrefs==prefs)return;
        if(listenedPrefs!=null)try{listenedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceListener);}catch(Exception ignored){}
        listenedPrefs=prefs;
        if(listenedPrefs!=null)try{listenedPrefs.registerOnSharedPreferenceChangeListener(preferenceListener);}catch(Exception ignored){}
    }
    private void refreshExternal(){
        if(prefs==null||catalog==null||isDestroyed()||isFinishing()||restoringSettings||ToutiaoApp.service==null)return;
        try{
            Map<String,Object> values=readSettings(prefs);
            if(catalog.syncExternal(values,inputs))rememberConfirmed(values);
        }catch(Exception|LinkageError ignored){}
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putBoolean("include_root",includeRoot);super.onSaveInstanceState(b);}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void render(){
        switches.clear();inputs.clear();settingTitles.clear();settingPages.clear();pageNames.clear();scanStatus=null;rootRow=null;evidenceSummary=null;currentEvidence=null;
        prefs=null;boundService=null;
        initialValues=confirmedValues.isEmpty()?SettingsTransfer.defaults():new LinkedHashMap<>(confirmedValues);
        try{
            var service=ToutiaoApp.service;
            SharedPreferences source=ToutiaoApp.prefs();
            if(source!=null&&service!=null&&service==ToutiaoApp.service){
                Map<String,Object> values=readSettings(source);
                if(service==ToutiaoApp.service){prefs=source;boundService=service;initialValues=values;rememberConfirmed(values);}
            }
        }catch(Exception|LinkageError ignored){prefs=null;boundService=null;}
        appearance=getSharedPreferences("module_appearance",MODE_PRIVATE);
        theme=new com.yagay.xhongguo.ui.UiTheme(this,appearance,null,false);
        theme.window(getWindow());
        Set<String> capabilities=new LinkedHashSet<>(Arrays.asList(Rules.FLAGS));capabilities.addAll(Rules.TEXT_KEYS);
        catalog=new com.yagay.xhongguo.ui.CommonCatalogHost(this,theme,getSharedPreferences("common_catalog_ui",MODE_PRIVATE),
            new int[]{R.drawable.ic_nav_home,R.drawable.ic_nav_features,R.drawable.ic_nav_status,R.drawable.ic_nav_tools},
            "enabled",com.yagay.common.ModuleCapabilities.only(capabilities),new String[]{"首页","功能","状态","工具"});
        catalog.useDashboardLayout("YToutiao");
        catalog.compactDashboard(true);
        catalog.rememberPosition(appearance.getBoolean("remember_position",true));
        catalog.defaultFavorites(List.of("ads_master","feed_ads","tabs_enabled","read_select","diagnostics"));
        catalog.cleanupKeys(List.of("feed_ads","splash_ads","article_ads","video_ads","search_ads","search_web_ads","ad_autoplay","video_related_ads",
            "live","video","wenda","series","novel","short_video","drama","red_packet","follow_cards","commerce_cards","products",
            "mine_mall","mine_coin","mine_banner","mine_brand","mine_carousel","mine_ai","mine_audio","mine_live","mine_playlet","video_related_live","article_related"));
        root=catalog.content(0);setContentView(catalog.getView());catalog.getView().requestApplyInsets();catalog.getView().post(()->theme.window(getWindow()));
        String installed="未安装或无法读取";
        try{var pi=getPackageManager().getPackageInfo(ScanTransport.HOST,0);installed=pi.versionName+" ("+pi.getLongVersionCode()+")";}catch(Exception ignored){}
        moduleVersion="0.17.2-catalog-fix";
        try{moduleVersion=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){}
        int icon=getApplicationInfo().icon!=0?getApplicationInfo().icon:android.R.drawable.ic_menu_manage;
        catalog.dashboardHome("Y头条","模块 "+moduleVersion,icon,
            prefs==null?"等待 LSPosed 连接":"Hook 待验证",prefs!=null,"今日头条",installed+" · 候选适配 17.6.9",
            this::openHost,this::restartHost,this::exportZip,this::refreshConnection);
        connectionNote=theme.pageSummary(confirmedValues.isEmpty()?"LSPosed 尚未连接。以下功能可浏览，显示默认值，不代表已保存配置。":"LSPosed 尚未连接。以下功能显示本次打开期间最近读取的配置，只读。");
        root.addView(connectionNote);connectionNote.setVisibility(prefs==null?View.VISIBLE:View.GONE);
        toggle(root,"enabled","模块总开关");
        catalog.category("ads","广告清理","信息流、开屏、文章、短视频与搜索广告","shield");
        catalog.category("content","内容过滤","内容类型、标题、作者与 UID 规则","filter");
        catalog.category("interface","界面清理","首页导航、频道与个人页入口","grid");
        catalog.category("playback","播放增强","后台、系统媒体、手势、倍速与小窗","play");
        catalog.category("reading","阅读增强","文章、评论与搜索网页文本选择","text");
        catalog.categorySection("ads","内容与清理");catalog.categorySection("content","内容与清理");catalog.categorySection("interface","内容与清理");
        catalog.categorySection("playback","播放与阅读");catalog.categorySection("reading","播放与阅读");
        catalog.category("module","模块设置","外观、入口、浏览位置和诊断设置","settings");
        catalog.categorySection("module","模块与工具");
        catalog.subcategory("module","appearance","外观","主题、配色及界面密度","display");
        catalog.subcategory("module","entry","模块入口","桌面图标、通知栏快捷入口及浏览位置","grid");
        catalog.subcategory("module","diagnostic","诊断设置","功能检测与自动修复","status");
        LinearLayout appearanceGroup=catalog.pageDirectGroup("appearance");addAppearance(appearanceGroup);
        LinearLayout entryGroup=catalog.pageDirectGroup("entry");
        catalog.searchableAction(entryGroup,"action_launcher","隐藏／恢复桌面图标","保留 LSPosed 设置入口","grid","",this::launcherVisibility);
        catalog.searchableAction(entryGroup,"action_notification","通知栏快捷入口","按需启用","settings","",this::configureNotification);
        catalog.searchableAction(entryGroup,"action_position","记住上次浏览位置","恢复分类及滚动位置","status",appearance.getBoolean("remember_position",true)?"开启":"关闭",this::configurePosition);
        catalog.subcategory("interface","navigation","底部导航与频道","自动扫描、隐藏及排序","panel-bottom");
        catalog.subcategory("interface","mine","我的页面","推广、直播、音频及收藏入口","grid");
        LinearLayout adPolicy=named(catalog.pageDirectGroup("ads"),"广告清理");toggle(adPolicy,"ads_master","广告清理总开关");
        LinearLayout ads=named(catalog.pageGroup("ads","广告容器与卡片","清理已识别的原生广告","shield"),"广告容器与卡片");toggle(ads,"feed_ads","信息流广告");toggle(ads,"splash_ads","开屏容器隐藏（实验）");toggle(ads,"article_ads","文章广告（实验，重启恢复）");toggle(ads,"video_ads","短视频广告卡片（实验）");LinearLayout searchAds=named(catalog.pageGroup("ads","搜索广告","原生搜索与网页规则","search"),"搜索广告");toggle(searchAds,"search_ads","搜索页横幅及顶部广告");toggle(searchAds,"search_web_ads","搜索网页广告标记过滤（实验）");input(searchAds,"search_selectors","每行一个已确认的 CSS 选择器，例如 .ad-card 或 [data-is-ad=\"1\"]");LinearLayout videoAds=named(catalog.pageGroup("ads","播放与相关推荐","广告自动播放及视频详情","play"),"播放与相关推荐");toggle(videoAds,"ad_autoplay","禁止信息流广告自动播放");toggle(videoAds,"video_related_ads","视频相关推荐广告");
        LinearLayout content=named(catalog.pageGroup("content","内容类型","按已识别的数据模型过滤","filter"),"内容类型");toggle(content,"live","直播");toggle(content,"video","视频");toggle(content,"wenda","问答");toggle(content,"series","系列视频（包含短剧，不保证仅短剧）");toggle(content,"novel","小说历史卡片");toggle(content,"short_video","短视频");toggle(content,"drama","热门短剧卡片");LinearLayout cards=named(catalog.subsection(content,"推荐卡片","grid"),"推荐卡片");toggle(cards,"red_packet","红包卡片");toggle(cards,"follow_cards","推荐关注卡片（实验）");toggle(cards,"commerce_cards","电商组合及问卷卡片（实验）");toggle(cards,"products","含商品列表的微头条");
        LinearLayout keywords=named(catalog.pageGroup("content","关键词与作者","自定义标题、作者及 UID 匹配","search"),"关键词与作者");toggle(keywords,"keywords_enabled","标题关键词");input(keywords,"keywords","每行一个关键词");toggle(keywords,"authors_enabled","作者昵称关键词");input(keywords,"authors","每行一个昵称关键词");toggle(keywords,"author_ids_enabled","作者 UID 精确过滤");input(keywords,"author_ids","每行一个 UID");toggle(keywords,"allow_empty","允许整页过滤为空");
        LinearLayout nav=named(catalog.pageDirectGroup("navigation"),"界面清理 · 导航与频道");
        scanStatus=new TextView(this);scanStatus.setTextColor(theme.getSecondary());scanStatus.setText("打开今日头条首页后自动扫描");nav.addView(scanStatus);
        toggle(nav,"tabs_enabled","底部导航过滤（实验）");backing("tabs");catalog.searchableAction(nav,"action_tabs","选择隐藏的底部导航","从自动扫描结果选择","grid","",()->chooseScan("tabs"));
        toggle(nav,"channels_enabled","频道过滤（实验）");backing("channels");catalog.searchableAction(nav,"action_channels","选择隐藏的频道","从自动扫描结果选择","grid","",()->chooseScan("channels"));
        toggle(nav,"channel_sort","自定义频道顺序（实验）");backing("channel_order");catalog.searchableAction(nav,"action_order","调整频道顺序","核心入口保持原位","tune","",this::chooseOrder);
        button(nav,"刷新自动扫描列表",()->readScan(false,()->Toast.makeText(this,scanSnapshot==null?"尚无扫描结果，请打开头条首页":"已刷新扫描列表",Toast.LENGTH_SHORT).show()));
        button(nav,"读取宿主扫描缓存（可选 Root）",()->readScan(true,null));
        LinearLayout mine=named(catalog.pageDirectGroup("mine"),"界面清理 · 我的页面");toggle(mine,"mine_mall","商城及电商直播卡");toggle(mine,"mine_coin","金币／红包卡片");toggle(mine,"mine_banner","横幅推广");toggle(mine,"mine_brand","顶部品牌广告");toggle(mine,"mine_carousel","营销轮播");toggle(mine,"mine_ai","AI 入口");toggle(mine,"mine_audio","听书／音频卡片");toggle(mine,"mine_live","直播卡片");toggle(mine,"mine_playlet","短剧收藏卡片");
        LinearLayout playback=named(catalog.pageGroup("playback","后台与系统媒体","保留原生场景、音频焦点及权限","play"),"后台与系统媒体");toggle(playback,"background_play","使用官方后台播放（保留官方可用性限制）");toggle(playback,"background_avoid_technical_pause","官方后台可用时关闭技术性自动暂停（实验）");toggle(playback,"system_media","启用官方系统媒体连接（实验）");LinearLayout gestures=named(catalog.pageGroup("playback","手势与小窗","官方长按、半屏进度及小窗选项","tune"),"手势与小窗");toggle(gestures,"gesture_speed","开启官方长按倍速手势");toggle(gestures,"gesture_half_progress","开启半屏进度手势");toggle(gestures,"window_all_pages","开放官方小窗页面配置（不绕过权限）");
        LinearLayout video=named(catalog.pageGroup("playback","播放行为","自动播放、默认倍速及相关推荐","play"),"播放行为");toggle(video,"search_autoplay","禁止搜索视频自动播放");toggle(video,"video_no_auto_next","关闭官方自动播放下一条");toggle(video,"default_speed_enabled","默认倍速（传统播放器，实验）");input(video,"default_speed","输入 0.5–3，如 1.25");toggle(video,"video_related_live","隐藏视频相关推荐直播");
        LinearLayout reading=named(catalog.pageGroup("reading","文字选择","原生正文、评论及网页文本","text"),"文字选择");toggle(reading,"read_select","原生文章文本选择（实验）");toggle(reading,"read_comment_select","评论／回复文字选择（原生绑定，实验）");toggle(reading,"search_web_select","搜索网页系统文字选择（实验）");LinearLayout related=named(catalog.pageGroup("reading","相关推荐","原生文章相关推荐容器","grid"),"相关推荐");toggle(related,"article_related","隐藏文章相关推荐（原生组件）");
        label(catalog.content(2),"展示最近的运行证据，不代表进程此刻仍在线。",12);
        LinearLayout device=catalog.directGroup(2,"设备与模块");
        rootRow=new CommonSettingsRow(theme,"Root 权限",false,theme.getCompact(),false);
        rootRow.value(rootResult);rootRow.getRow().setOnClickListener(v->checkRootAccess());device.addView(rootRow.getRow());
        line(device,"模块版本",moduleVersion,"file","",false,null);
        line(device,"当前安装版本",installed,"status","",false,null);
        LinearLayout evidence=catalog.directGroup(2,"客户端运行状态");
        evidenceSummary=theme.label("尚未读取功能检测快照",14,theme.getSecondary(),false);
        evidence.addView(evidenceSummary);
        line(evidence,"功能检测详情","自动同步最近快照；不可用时可选 Root","grid","",false,this::showDiagnosticStatus);
        line(evidence,"自动扫描与清理发现","查看已发现的原生模型与菜单记录","scan","",false,this::showScanEvidence);
        LinearLayout debug=named(catalog.pageDirectGroup("diagnostic"),"模块设置 · 诊断");toggle(debug,"diagnostics","详细命中日志");toggle(debug,"auto_repair","异常后尝试自动修复（重启宿主生效）");
        // Runtime evidence lives in Status; diagnostic configuration lives in Features. Export lives in Tools.
        LinearLayout compatible=catalog.directGroup(3,"今日头条版本");line(compatible,"当前安装版本",installed,"file","",false,null);
        line(compatible,"今日头条应用信息","系统应用管理","status","",false,this::openHostInfo);
        LinearLayout backup=catalog.directGroup(3,"配置管理");
        line(backup,"备份设置","","file","",false,()->chooseBackup(false));
        line(backup,"恢复设置","导入前预览差异","refresh","",false,()->chooseBackup(true));
        line(backup,"恢复默认设置","重置模块功能配置","refresh","",true,this::resetSettings);
        LinearLayout tools=catalog.directGroup(3,"诊断工具");
        line(tools,"导出诊断日志","ZIP · Hook 与运行日志","file","",false,this::exportZip);
        line(tools,"导出配置诊断","","file","",false,this::export);
        line(tools,"开始新的诊断测试","","refresh","",false,this::clearDiagnostics);
        line(tools,"重试保存设置","","refresh","",false,this::save);
        line(compatible,"检查模块更新","公开正式 Release","refresh","",false,this::checkModuleUpdate);
        LinearLayout host=catalog.directGroup(3,"进程管理");
        // Opening the host belongs on Home; stop/restart belongs here.
        line(host,"重新启动今日头条","需要 Root，不清除账号或缓存","refresh","",true,this::restartHost);
        line(host,"强制停止今日头条","停止进程，不清除账号或缓存","status","",true,()->stopHost(false));
        catalog.bulkActions(ads,List.of("feed_ads","splash_ads","article_ads","video_ads"));
        catalog.bulkActions(content,List.of("live","video","wenda","series","novel","short_video","drama","red_packet","follow_cards","commerce_cards","products"));
        catalog.bulkActions(mine,List.of("mine_mall","mine_coin","mine_banner","mine_brand","mine_carousel","mine_ai","mine_audio","mine_live","mine_playlet"));
                for(String key:Rules.AD_FLAGS)catalog.setDependencies(key,List.of("ads_master"));
        Map<String,String> dependencies=Map.of("keywords","keywords_enabled","authors","authors_enabled","author_ids","author_ids_enabled","default_speed","default_speed_enabled","search_selectors","search_web_ads","background_avoid_technical_pause","background_play");
        dependencies.forEach((key,parent)->catalog.setDependencies(key,List.of(parent)));
        catalog.valueFormatter("default_speed",v->v.isBlank()?"未设置":v+"×");
        for(String key:List.of("keywords","authors","author_ids","search_selectors"))catalog.valueFormatter(key,v->Rules.lines(v).size()+" 条");
        catalog.featureMeta("feed_ads","广告 推广 信息流","");catalog.featureMeta("tabs_enabled","底栏 导航 菜单","实验功能 · 需实际验证");
        catalog.featureMeta("channels_enabled","频道 标签 栏目","实验功能 · 需实际验证");
        catalog.featureMeta("article_ads","文章 正文 广告","实验功能 · 重启宿主恢复");
        catalog.onCategoryReset(this::resetCategory);
        for(String key:List.of("action_tabs","action_channels","action_order"))catalog.requireEditing(key);
        Set<String> expected=new LinkedHashSet<>(Arrays.asList(Rules.FLAGS));expected.addAll(Rules.TEXT_KEYS);
        Set<String> actual=new LinkedHashSet<>(switches.keySet());actual.addAll(inputs.keySet());
        if(!actual.equals(expected))throw new IllegalStateException("Settings catalog coverage mismatch");
        catalog.setEditingEnabled(prefs!=null,"LSPosed 未连接 · 只读");
        catalog.finishCatalog();catalog.setOnDraftChanged(this::save);listenPreferences();readRuntimeEvidence(false);
        label(catalog.content(2),"更改后自动保存。Hook 注册不等于已实际生效，新增功能仍需真机验证。",12);
    }
    private void label(LinearLayout p,String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(theme.getText());t.setPadding(0,dp(8),0,dp(8));p.addView(t);}
    @Override public void onBackPressed(){if(catalog==null||!catalog.back())super.onBackPressed();}
    @Override protected void onPause(){resumed=false;ToutiaoApp.removeObserver(connectionObserver);connectionHandler.removeCallbacks(retryConnection);if(catalog!=null)catalog.flushDraft();if(listenedPrefs!=null)try{listenedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceListener);}catch(Exception ignored){}listenedPrefs=null;if(observingEvidence){try{getContentResolver().unregisterContentObserver(evidenceObserver);}catch(Exception ignored){}observingEvidence=false;}super.onPause();}
    private LinearLayout named(LinearLayout p,String title){pageNames.put(p,title);return p;}
    private void configurePosition(){
        String[] values={"关闭","开启"};
        com.yagay.xhongguo.ui.CommonSettingsEditors.choices(theme,"记住上次浏览位置",values,appearance.getBoolean("remember_position",true)?1:0,index->{
            appearance.edit().putBoolean("remember_position",index==1).apply();catalog.rememberPosition(index==1);refreshAppearance();return kotlin.Unit.INSTANCE;
        });
    }
    private void button(LinearLayout p,String text,Runnable action){catalog.action(p,text,action);}
    private void line(LinearLayout p,String title,String summary,String icon,String value,boolean danger,Runnable action){
        catalog.action(p,title,summary,icon,value,danger,action);
    }
    private void toggle(LinearLayout parent,String key,String title){
        String original=title;
        title=title.replace("（实验，重启恢复）","").replace("（实验）","").replace("（重启宿主生效）","");
        settingTitles.put(key,title);settingPages.put(key,pageNames.getOrDefault(parent,"功能设置"));
        String detail=FeatureDescriptions.describe(key);
        String summary=switch(key){
            case "enabled"->"控制今日头条内的功能；保留已保存的各项配置";
            case "ads_master"->"独立启停广告清理，保留各项选择";
            case "tabs_enabled"->"按自动扫描结果隐藏底部导航";
            case "channels_enabled"->"按自动扫描结果隐藏频道";
            case "channel_sort"->"调整已发现频道的顺序";
            case "background_play"->"使用官方后台播放能力";
            case "system_media"->"连接官方系统媒体会话";
            case "default_speed_enabled"->"为支持的播放器设置默认倍速";
            case "diagnostics"->"记录功能命中及异常";
            case "auto_repair"->"尝试重新定位失效的 Hook";
            default->"";
        };
        switches.put(key,catalog.toggle(parent,key,title,detail,initialFlag(key),summary));
        if(original.contains("实验")||original.contains("重启"))catalog.featureMeta(key,"",original.contains("重启")?"需要重启宿主验证":"实验功能 · 实际效果待验证");
    }
    private void input(LinearLayout parent,String key,String hint){
        String title=switch(key){
            case "default_speed"->"默认倍速值";case "keywords"->"关键词规则";case "authors"->"作者昵称规则";case "author_ids"->"作者 UID 规则";case "search_selectors"->"网页选择器";default->hint;
        };
        settingTitles.put(key,title);settingPages.put(key,pageNames.getOrDefault(parent,"功能设置"));
        String stored=initialText(key);
        String initial=key.equals("default_speed")&&stored.isBlank()?"1.0":stored;
        inputs.put(key,catalog.input(parent,key,hint,initial,raw->{
            if(key.equals("default_speed")&&!Float.isFinite(PlaybackPolicy.speed(raw)))throw new IllegalArgumentException("倍速必须为 0.5–3");
            if(key.equals("search_selectors")&&Rules.lines(raw).size()!=WebEnhancements.rules(raw).size())throw new IllegalArgumentException("选择器不支持或超过30条");
            return raw;
        },title));
        if(!Objects.equals(stored,initial))catalog.markUnsaved(key);
    }
    private void save(){if(restoringSettings)return;try{
        if(prefs==null||boundService!=ToutiaoApp.service)throw new IllegalStateException("framework disconnected");
        if(switches.get("default_speed_enabled").isChecked()&&!Float.isFinite(PlaybackPolicy.speed(inputs.get("default_speed").getText().toString()))){
            catalog.reportSaveFailure();Toast.makeText(this,"默认倍速必须为 0.5–3",Toast.LENGTH_LONG).show();return;
        }
        if(switches.get("search_web_ads").isChecked()){
            String raw=inputs.get("search_selectors").getText().toString();
            if(Rules.lines(raw).size()!=WebEnhancements.rules(raw).size()){
                catalog.reportSaveFailure();Toast.makeText(this,"网页选择器含不支持的规则或超过 30 条，请检查",Toast.LENGTH_LONG).show();return;
            }
        }
        catalog.saveDraftAsync(prefs,switches,inputs,ok->{
            if(isDestroyed()||isFinishing())return;
            if(!ok){Toast.makeText(this,"保存失败，可在工具中重试",Toast.LENGTH_LONG).show();onConnectionChanged();}
            if(ok){
                refreshNotification(false);
                // Let the old catalog finish draining any queued batch before rebinding.
                catalog.getView().post(()->{
                    if(isDestroyed()||isFinishing()||catalog.isSaving()||catalog.hasUnsavedChanges())return;
                    if(boundService!=ToutiaoApp.service||prefs==null){onConnectionChanged();return;}
                    if(appearancePending){appearancePending=false;refreshAppearance();}else refreshExternal();
                });
            }
        });}catch(Exception e){if(catalog!=null)catalog.reportSaveFailure();Toast.makeText(this,"框架连接失效，请重新打开设置",Toast.LENGTH_LONG).show();}}
    private void addAppearance(LinearLayout appearanceGroup){
        String[] themes={"跟随系统","浅色","深色","纯黑"};
        int selected=Math.max(0,Math.min(3,appearance.getInt("ui_theme",0)));
        catalog.searchableAction(appearanceGroup,"action_theme","主题","","display",themes[selected],()->com.yagay.xhongguo.ui.CommonSettingsEditors.choices(theme,"主题",themes,selected,index->{
            changeAppearance("ui_theme",index);return kotlin.Unit.INSTANCE;
        }));
        String[] densities={"标准","紧凑"};
        int density=appearance.getInt("ui_density",0)==1?1:0;
        catalog.searchableAction(appearanceGroup,"action_density","界面密度","","tune",densities[density],()->com.yagay.xhongguo.ui.CommonSettingsEditors.choices(theme,"界面密度",densities,density,index->{
            changeAppearance("ui_density",index);return kotlin.Unit.INSTANCE;
        }));
        catalog.searchableAction(appearanceGroup,"action_color","主题颜色","","display","",()->com.yagay.xhongguo.ui.CommonPaletteEditor.choose(theme,"主题颜色",theme.getPaletteId(),index->{
            if(index==com.yagay.xhongguo.ui.UiPalette.CUSTOM){
                com.yagay.xhongguo.ui.CommonPaletteEditor.custom(theme,theme.getCustomRgb(),(rgb,done)->{
                    if(appearance.edit().putInt("ui_color",index).putInt("ui_custom_rgb",rgb).commit()){done.run();refreshAppearance();}
                    else Toast.makeText(this,"保存外观失败",Toast.LENGTH_SHORT).show();
                    return kotlin.Unit.INSTANCE;
                });
            }else changeAppearance("ui_color",index);
            return kotlin.Unit.INSTANCE;
        }));
        line(appearanceGroup,"恢复默认外观","","refresh","",false,()->{
            if(appearance.edit().remove("ui_theme").remove("ui_density").remove("ui_color").remove("ui_custom_rgb").commit())refreshAppearance();
        });
    }
    private void changeAppearance(String key,int value){if(appearance.edit().putInt(key,value).commit())refreshAppearance();}
    private void refreshConnection(){
        if(catalog!=null){
            catalog.flushDraft();
            if(catalog.isSaving()){Toast.makeText(this,"设置正在保存，请稍后刷新",Toast.LENGTH_SHORT).show();return;}
            if(catalog.hasUnsavedChanges()){
                if(ToutiaoApp.service==null){Toast.makeText(this,"LSPosed 尚未连接",Toast.LENGTH_SHORT).show();return;}
                com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext())
                    .setTitle("重新读取已保存设置").setMessage("当前有未保存修改。重新读取会放弃尚未成功写入的修改，不会重置已保存的设置。")
                    .setNegativeButton("取消",null).setPositiveButton("重新读取",(dialog,w)->rebuildCurrentRoute()),theme);return;
            }
        }
        rebuildCurrentRoute();
    }
    private void rebuildCurrentRoute(){
        int route=catalog==null?0:catalog.currentRoute();String page=catalog==null?null:catalog.currentPage();
        render();if(route==1&&page!=null)catalog.openCategory(page);else catalog.select(route);
    }
    private void checkModuleUpdate(){
        if(checkingUpdate)return;checkingUpdate=true;
        Toast.makeText(this,"正在检查公开发布版本…",Toast.LENGTH_SHORT).show();
        String current=moduleVersion;
        new Thread(()->{
            var result=com.yagay.common.CommonReleaseCheck.check("yagay/YToutiao",current);
            runOnUiThread(()->{
                checkingUpdate=false;if(isDestroyed()||isFinishing())return;
                String message=switch(result.getStatus()){
                    case AVAILABLE->"发现正式发布版本 "+result.getTag()+"。当前 "+current+"。";
                    case CURRENT->"未发现版本号更新的正式发布。当前 "+current+"，发布 "+result.getTag()+"。";
                    case NO_RELEASE->"未查询到公开正式 Release；不会将 Debug 构建当作更新。";
                    case UNKNOWN_VERSION->"发布标签与当前版本无法可靠比较。发布 "+result.getTag()+"。";
                    case FAILED->"查询失败，请检查网络或打开发布页面。";
                };
                var builder=new android.app.AlertDialog.Builder(theme.dialogContext()).setTitle("模块更新").setMessage(message+"\n仅查询版本信息，不自动下载或安装。")
                    .setNegativeButton("关闭",null).setPositiveButton("查看发布页面",(dialog,w)->{
                        try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/yagay/YToutiao/releases")));}catch(Exception ignored){Toast.makeText(this,"无法打开发布页面",Toast.LENGTH_SHORT).show();}
                    });
                com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(builder,theme);
            });
        },"YToutiao-update").start();
    }
    private void refreshAppearance(){
        if(catalog!=null){
            catalog.flushDraft();
            if(catalog.isSaving()){appearancePending=true;return;}
            if(catalog.hasUnsavedChanges()){Toast.makeText(this,"先重试保存功能设置",Toast.LENGTH_SHORT).show();return;}
        }
        int route=catalog==null?0:catalog.currentRoute();String page=catalog==null?null:catalog.currentPage();
        render();if(route==1&&page!=null)catalog.openCategory(page);else catalog.select(route);
    }
    private static final int NOTICE_ID=21051,NOTICE_PERMISSION=83;
    private static final String SHORTCUT="com.yagay.ytoutiao.shortcut.";
    private SharedPreferences entryPrefs(){return getSharedPreferences("module_entry",MODE_PRIVATE);}
    private void configureNotification(){
        boolean enabled=entryPrefs().getBoolean("notification",false);
        com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext()).setTitle("通知栏模块快捷入口")
            .setMessage(enabled?"已选择启用。可刷新通知或关闭入口。":"启用后可从通知栏打开设置、启停模块或重启今日头条。不启动常驻服务；启停和重启仍需要确认。")
            .setNegativeButton("取消",null)
            .setNeutralButton("关闭",(d,w)->{entryPrefs().edit().putBoolean("notification",false).apply();com.yagay.common.CommonModuleNotification.cancel(this,NOTICE_ID);})
            .setPositiveButton(enabled?"刷新":"启用",(d,w)->{
                if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},NOTICE_PERMISSION);
                }else{entryPrefs().edit().putBoolean("notification",true).apply();refreshNotification(true);}
            }),theme);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code!=NOTICE_PERMISSION)return;
        if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED){
            entryPrefs().edit().putBoolean("notification",true).apply();refreshNotification(true);
        }else Toast.makeText(this,"通知权限未授予",Toast.LENGTH_SHORT).show();
    }
    private android.app.PendingIntent shortcut(String name,int request){
        Intent intent=new Intent(this,SettingsActivity.class).setAction(SHORTCUT+name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return com.yagay.common.CommonModuleNotification.activityIntent(this,intent,request);
    }
    private void refreshNotification(boolean feedback){
        if(!entryPrefs().getBoolean("notification",false))return;
        var settings=shortcut("SETTINGS",NOTICE_ID);
        String text="等待 LSPosed 连接";
        try{
            if(prefs!=null&&ToutiaoApp.service!=null)text=prefs.getBoolean("enabled",Rules.defaultFlag("enabled"))?"模块已启用":"模块已停用";
        }catch(Exception|LinkageError ignored){}
        var result=com.yagay.common.CommonModuleNotification.post(this,"module_shortcut","YToutiao 快捷入口",NOTICE_ID,
            android.R.drawable.ic_menu_manage,"YToutiao 模块",text,settings,List.of(
                new com.yagay.common.CommonModuleNotification.Action("设置",settings,android.R.drawable.ic_menu_edit),
                new com.yagay.common.CommonModuleNotification.Action("启停模块",shortcut("TOGGLE",NOTICE_ID+1),android.R.drawable.ic_menu_view),
                new com.yagay.common.CommonModuleNotification.Action("重启宿主",shortcut("RESTART",NOTICE_ID+2),android.R.drawable.ic_menu_close_clear_cancel)));
        if(feedback)Toast.makeText(this,result==com.yagay.common.CommonModuleNotification.Result.POSTED?"快捷入口已显示":"通知不可用："+result.name(),Toast.LENGTH_LONG).show();
    }
    private void handleShortcut(Intent intent){
        if(intent==null||intent.getAction()==null)return;
        String action=intent.getAction();
        if(!action.startsWith(SHORTCUT))return;
        intent.setAction(Intent.ACTION_MAIN);
        if(!entryPrefs().getBoolean("notification",false))return;
        if(action.equals(SHORTCUT+"RESTART")){restartHost();return;}
        if(action.equals(SHORTCUT+"TOGGLE")){
            CompoundButton control=switches.get("enabled");
            if(control==null||prefs==null||ToutiaoApp.service==null){Toast.makeText(this,"请先连接 LSPosed",Toast.LENGTH_LONG).show();return;}
            com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext()).setTitle(control.isChecked()?"停用模块":"启用模块")
                .setMessage("保留所有清理选项，只修改模块总开关。")
                .setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->control.setChecked(!control.isChecked())),theme);
        }
    }
    private void openHost(){
        if(!com.yagay.common.CommonModuleActions.launch(this,ScanTransport.HOST))Toast.makeText(this,"未找到今日头条",Toast.LENGTH_SHORT).show();
    }
    private boolean rootOperationRunning;
    private void checkRootAccess(){
        if(rootOperationRunning)return;rootOperationRunning=true;
        rootResult="正在检测…";if(rootRow!=null)rootRow.value(rootResult);
        new Thread(()->{
            boolean ok=com.yagay.hook.CommonRootCommand.authorized();
            runOnUiThread(()->{
                rootOperationRunning=false;rootResult=ok?"已授权":"未授权或不可用";
                if(!isFinishing()&&!isDestroyed()&&rootRow!=null)rootRow.value(rootResult);
            });
        },"YToutiao-root-check").start();
    }
    private void restartHost(){stopHost(true);}
    private void stopHost(boolean relaunch){
        if(rootOperationRunning)return;
        com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext()).setTitle(relaunch?"重启今日头条":"强制停止今日头条")
            .setMessage("需要 Root。只操作当前 Android 用户的今日头条，不清除数据。会中断当前阅读或播放。")
            .setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->{
                if(rootOperationRunning)return;rootOperationRunning=true;
                new Thread(()->{
                    var result=com.yagay.hook.CommonRootCommand.stopPackage(ScanTransport.HOST,Set.of(ScanTransport.HOST),true);
                    runOnUiThread(()->{
                        rootOperationRunning=false;
                        if(isDestroyed()||isFinishing())return;
                        if(result.ok()){if(relaunch)openHost();else Toast.makeText(this,"已停止今日头条",Toast.LENGTH_SHORT).show();}
                        else Toast.makeText(this,"操作失败："+result.status(),Toast.LENGTH_LONG).show();
                    });
                },"YToutiao-restart").start();
            }),theme);
    }
    private void openHostInfo(){
        if(!com.yagay.common.CommonModuleActions.appInfo(this,ScanTransport.HOST))Toast.makeText(this,"无法打开应用信息",Toast.LENGTH_SHORT).show();
    }
    private void launcherVisibility(){
        ComponentName alias=new ComponentName(this,getPackageName()+".LauncherAlias");
        boolean visible=getPackageManager().getComponentEnabledSetting(alias)!=android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        if(!visible){
            if(com.yagay.common.CommonModuleActions.launcherAlias(this,alias,true,true))Toast.makeText(this,"桌面图标已恢复",Toast.LENGTH_SHORT).show();
            else Toast.makeText(this,"恢复失败",Toast.LENGTH_SHORT).show();
            return;
        }
        com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext()).setTitle("隐藏模块桌面图标")
            .setMessage("只隐藏 YToutiao 自身桌面图标，不隐藏今日头条。请先确认可以通过 LSPosed 管理器打开模块设置。")
            .setNegativeButton("取消",null).setPositiveButton("确认隐藏",(dialog,w)->{
                if(ToutiaoApp.service==null){Toast.makeText(this,"框架未连接，不允许隐藏",Toast.LENGTH_LONG).show();return;}
                boolean ok=com.yagay.common.CommonModuleActions.launcherAlias(this,alias,false,true);
                Toast.makeText(this,ok?"桌面图标已隐藏，可通过 LSPosed 打开设置":"隐藏失败",Toast.LENGTH_LONG).show();
            }),theme);
    }
    private static final int BACKUP_EXPORT=78,BACKUP_IMPORT=79;
    private void chooseBackup(boolean restore){
        if(!canEdit())return;
        startActivityForResult(com.yagay.common.BackupTransport.intent(restore,"YToutiao-settings.json"),restore?BACKUP_IMPORT:BACKUP_EXPORT);
    }
    private Map<String,Object> collectDraft(){
        Map<String,Object> values=new LinkedHashMap<>();switches.forEach((k,v)->values.put(k,v.isChecked()));inputs.forEach((k,v)->values.put(k,v.getText().toString()));return values;
    }
    private void applyDraft(Map<String,Object> values){if(!canEdit())return;
        restoringSettings=true;
        try{
            for(var e:values.entrySet()){
                if(e.getValue() instanceof Boolean b&&switches.containsKey(e.getKey()))switches.get(e.getKey()).setChecked(b);
                else if(e.getValue() instanceof String s&&inputs.containsKey(e.getKey()))inputs.get(e.getKey()).setText(s);
            }
        }finally{restoringSettings=false;}
        save();
    }
    private void confirmTransfer(Map<String,Object> values,String heading){
        Map<String,Object> current=collectDraft();
        List<String> keys=com.yagay.common.CommonConfigPlan.changedKeys(current,values,false,current::containsKey);
        if(keys.isEmpty()){Toast.makeText(this,"当前设置已一致",Toast.LENGTH_SHORT).show();return;}
        List<CommonDetailDialogs.Detail> details=new ArrayList<>();
        Map<String,String> navigationNames=Map.of("tabs","底部导航隐藏规则","channels","频道隐藏规则","channel_order","频道排序规则");
        for(String key:keys){
            Object before=current.get(key),after=values.get(key);
            String description=before instanceof Boolean old&&after instanceof Boolean next?(old?"开启":"关闭")+" → "+(next?"开启":"关闭"):"配置值已修改";
            details.add(new CommonDetailDialogs.Detail(settingPages.getOrDefault(key,"功能设置"),settingTitles.getOrDefault(key,navigationNames.getOrDefault(key,key)),description));
        }
        CommonDetailDialogs.confirm(theme,heading+" · "+keys.size()+" 项变化","保留账号、缓存、扫描记录、诊断记录和外观；未包含的设置保持不变。",details,()->{if(prefs!=null)applyDraft(values);});
    }
    private void resetSettings(){if(!canEdit())return;confirmTransfer(SettingsTransfer.defaults(),"恢复默认功能设置");}
    private void resetCategory(String page){if(!canEdit())return;
        Set<String> keys=new LinkedHashSet<>(catalog.categoryKeys(page));
        if(keys.contains("tabs_enabled"))keys.add("tabs");
        if(keys.contains("channels_enabled"))keys.add("channels");
        if(keys.contains("channel_sort"))keys.add("channel_order");
        Map<String,Object> defaults=new LinkedHashMap<>();
        SettingsTransfer.defaults().forEach((k,v)->{if(keys.contains(k))defaults.put(k,v);});
        confirmTransfer(defaults,"恢复本分类默认设置");
    }
    private void handleBackup(int request,android.net.Uri uri){
        if(request==BACKUP_EXPORT){
            Map<String,Object> draft=collectDraft();
            new Thread(()->{try{
                com.yagay.common.BackupTransport.write(this,uri,SettingsTransfer.encode(draft),SettingsTransfer.LIMIT);
                runOnUiThread(()->Toast.makeText(this,"配置备份已保存（包含自定义过滤规则，请妥善保管）",Toast.LENGTH_LONG).show());
            }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"配置备份失败",Toast.LENGTH_LONG).show());}},"YToutiao-backup").start();
        }else new Thread(()->{try{
            Map<String,Object> values=SettingsTransfer.decode(com.yagay.common.BackupTransport.read(this,uri,SettingsTransfer.LIMIT));
            runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())confirmTransfer(values,"恢复备份");});
        }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"备份无效或读取失败",Toast.LENGTH_LONG).show());}},"YToutiao-restore").start();
    }
    private void backing(String key){EditText e=new EditText(this);e.setText(initialText(key));inputs.put(key,e);}
    private String scanLabel(ScanInventory.Entry e){
        return (e.title().isBlank()?e.id():e.title())+(e.protectedEntry()?"（保护）":"")+(e.historical()?"（上次发现）":"");
    }
    private void readScan(boolean root,Runnable done){
        if(scanStatus==null||isDestroyed())return;
        new Thread(()->{
            ScanTransport.Snapshot next=null;String error="";
            try{
                long[] identity=ScanTransport.identity(this);
                String raw=root?RootLog.scan(hostDataDir()):ScanTransport.read(ScanTransport.file(this));
                next=ScanTransport.decode(raw,identity);
                if(root){
                    // A stale Root fallback must not overwrite a newer provider-delivered snapshot.
                    synchronized(ScanProvider.class){
                        ScanTransport.Snapshot old=null;try{old=ScanTransport.decode(ScanTransport.read(ScanTransport.file(this)),identity);}catch(Exception ignored){}
                        if(old==null||next.time()>=old.time())ScanTransport.write(ScanTransport.file(this),raw);else next=old;
                    }
                }
            }catch(Exception e){error=e.getClass().getSimpleName();}
            ScanTransport.Snapshot result=next;String failure=error;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                if(result!=null&&(scanSnapshot==null||result.time()>=scanSnapshot.time()))scanSnapshot=result;
                if(result==null&&scanSnapshot!=null){
                    try{long[] id=ScanTransport.identity(this);if(scanSnapshot.version()!=id[0]||scanSnapshot.hostUpdate()!=id[1])scanSnapshot=null;}catch(Exception e){scanSnapshot=null;}
                }
                if(scanSnapshot!=null&&catalog!=null&&currentEvidence==null)catalog.updateDashboardStatus("今日头条","已收到扫描记录",prefs!=null,true);
                if(scanStatus!=null)scanStatus.setText(scanSnapshot==null?"未收到扫描结果。打开头条首页和频道；若仍未收到，可读取 Root 缓存。":
                    "底部 "+scanSnapshot.tabs().size()+" 项 · 频道 "+scanSnapshot.channels().size()+" 项\n缓存更新时间："+new java.text.SimpleDateFormat("MM-dd HH:mm:ss",Locale.getDefault()).format(new java.util.Date(scanSnapshot.time())));
                if(root&&result==null)Toast.makeText(this,"读取扫描缓存失败："+failure,Toast.LENGTH_LONG).show();
                if(done!=null)done.run();
            });
        },"YToutiao-scan-read").start();
    }
    private void chooseScan(String group){if(!canEdit())return;
        readScan(false,()->{
            if(scanSnapshot==null){Toast.makeText(this,"请先打开今日头条完成扫描",Toast.LENGTH_LONG).show();return;}
            List<ScanInventory.Entry> list=group.equals("tabs")?scanSnapshot.tabs():scanSnapshot.channels();
            if(list.isEmpty()){Toast.makeText(this,"还未发现此类入口，请打开对应页面",Toast.LENGTH_LONG).show();return;}
            Set<String> blocked=Rules.lines(inputs.get(group).getText().toString());
            List<CommonDetailDialogs.Option> options=new ArrayList<>();
            for(var e:list)options.add(new CommonDetailDialogs.Option(e.id(),scanLabel(e),e.protectedEntry()));
            CommonDetailDialogs.choose(theme,group.equals("tabs")?"底部导航 · 勾选隐藏":"频道 · 勾选隐藏",options,blocked,next->{
                inputs.get(group).setText(String.join("\n",next));save();
                Toast.makeText(this,"规则已更新，下次官方列表刷新或重启生效",Toast.LENGTH_SHORT).show();
            });
        });
    }
    private void chooseOrder(){if(!canEdit())return;
        readScan(false,()->{
            if(scanSnapshot==null||scanSnapshot.channels().isEmpty()){Toast.makeText(this,"请先打开头条频道",Toast.LENGTH_LONG).show();return;}
            List<ScanInventory.Entry> movable=new ArrayList<>();
            for(var e:scanSnapshot.channels())if(!e.protectedEntry()&&!e.historical())movable.add(e);
            List<String> old=new ArrayList<>(Rules.lines(inputs.get("channel_order").getText().toString()));
            movable.sort(Comparator.comparingInt(e->{int index=old.indexOf(e.id());return index<0?Integer.MAX_VALUE:index;}));
            List<CommonDetailDialogs.Option> options=new ArrayList<>();
            for(var e:movable)options.add(new CommonDetailDialogs.Option(e.id(),scanLabel(e),false));
            CommonDetailDialogs.order(theme,"频道排序","核心频道位置保持不变。",options,next->{
                List<String> ids=new ArrayList<>(next);
                for(String id:old)if(!ids.contains(id))ids.add(id);
                inputs.get("channel_order").setText(String.join("\n",ids));save();
            },()->{inputs.get("channel_order").setText("");save();});
        });
    }
    private void showScanEvidence(){
        readScan(false,()->{
            if(scanSnapshot==null){Toast.makeText(this,"尚无自动扫描快照",Toast.LENGTH_LONG).show();return;}
            List<CommonDetailDialogs.Detail> entries=new ArrayList<>();
            scanSnapshot.features().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->entries.add(new CommonDetailDialogs.Detail("发现次数",e.getKey(),String.valueOf(e.getValue()))));
            for(String m:scanSnapshot.models())entries.add(new CommonDetailDialogs.Detail("内容模型",m,"未知模型只记录，不自动删除"));
            CommonDetailDialogs.details(theme,"自动扫描与清理发现","原生容器/列表及明确网页广告标记发现次数，不是清理成功次数。超过容量："+scanSnapshot.dropped(),entries,true);
        });
    }
    private String diagnosticEpoch(){try{return prefs==null?"initial":prefs.getString("diagnostic_epoch","initial");}catch(Exception e){return "initial";}}
    private String hostDataDir(){
        try{return getPackageManager().getApplicationInfo("com.ss.android.article.news",0).dataDir;}catch(Exception e){return null;}
    }
    private void clearDiagnostics(){if(!canEdit())return;
        com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext()).setTitle("开始新的诊断测试")
            .setMessage("重置 YToutiao 本次功能计数和诊断快照，不清除系统 Logcat，也不改变功能设置。宿主停止时下次启动生效。")
            .setNegativeButton("取消",null).setPositiveButton("开始",(d,w)->{
                try{if(prefs==null||!prefs.edit().putString("diagnostic_epoch",UUID.randomUUID().toString()).commit())throw new IllegalStateException();
                    currentEvidence=null;readRuntimeEvidence(false);
                    Toast.makeText(this,"已建立新测试标记，请打开头条复现问题",Toast.LENGTH_LONG).show();
                }catch(Exception e){Toast.makeText(this,"无法写入诊断标记",Toast.LENGTH_LONG).show();}
            }),theme);
    }
    private String featuresOnly(String report){
        int start=report.indexOf("[features]"),end=report.indexOf("[routes]");
        return start>=0&&end>start?report.substring(start,end):report;
    }
    private static String stateTitle(String state){
        return switch(state){
            case "DISABLED"->"未启用";case "MASTER_DISABLED"->"总开关关闭";case "POLICY_ENABLED"->"配置已开启";
            case "MODULE_CHANGE_RECORDED"->"已观察模块操作";case "TRIGGERED_NO_CHANGE_EVIDENCE"->"已触发，未记录改变";
            case "REGISTERED_NOT_TRIGGERED"->"已注册，尚未触发";case "UNMATCHED_OR_REGISTRATION_FAILED"->"未匹配或注册失败";
            case "ISOLATED"->"已隔离";case "ERROR_NO_CHANGE_EVIDENCE"->"异常，未记录改变";default->"尚未检测或延迟注册";
        };
    }
    private void observeEvidence(){
        if(observingEvidence)return;
        try{getContentResolver().registerContentObserver(android.net.Uri.parse("content://"+ScanTransport.AUTHORITY+"/evidence"),false,evidenceObserver);observingEvidence=true;}catch(Exception ignored){}
    }
    private void readRuntimeEvidence(boolean open){
        if(isDestroyed()||isFinishing()||prefs==null)return;
        if(evidenceReading){evidencePending=true;evidenceOpenPending|=open;return;}
        evidenceReading=true;String epoch=diagnosticEpoch();
        new Thread(()->{
            RuntimeEvidence.Snapshot result=null;
            try{var value=RuntimeEvidence.read(this);if(epoch.equals(value.epoch()))result=value;}catch(Exception ignored){}
            RuntimeEvidence.Snapshot next=result;
            runOnUiThread(()->{
                evidenceReading=false;
                if(isDestroyed()||isFinishing())return;
                boolean show=open||evidenceOpenPending;evidenceOpenPending=false;
                if(next!=null&&epoch.equals(diagnosticEpoch())){
                    if(currentEvidence==null||!currentEvidence.epoch().equals(next.epoch())||currentEvidence.time()<next.time()){
                        currentEvidence=next;presentEvidence(next.rows(),next.time(),false);
                    }
                    if(show)presentEvidence(currentEvidence.rows(),currentEvidence.time(),true);
                }else{
                    currentEvidence=null;
                    if(evidenceSummary!=null)evidenceSummary.setText("尚未收到当前测试快照");
                    for(String key:Rules.FLAGS)catalog.featureEvidence(key,"");
                    catalog.refreshEvidence();
                    if(show)readRootDiagnostic();
                }
                if(evidencePending){evidencePending=false;readRuntimeEvidence(false);}
            });
        },"YToutiao-evidence-read").start();
    }
    private void showDiagnosticStatus(){if(prefs==null){readRootDiagnostic();return;}readRuntimeEvidence(true);}
    private void presentEvidence(List<CommonFeatureReport.Row> rows,long time,boolean show){
        List<CommonDetailDialogs.Detail> details=new ArrayList<>();Map<String,Integer> counts=new LinkedHashMap<>();
        for(var row:rows){
            String state=stateTitle(row.state());counts.merge(state,1,Integer::sum);
            catalog.featureEvidence(row.key(),"最近检测："+state);
            Map<String,Long> n=row.counters();
            details.add(new CommonDetailDialogs.Detail(state,settingTitles.getOrDefault(row.key(),row.key()),
                "注册 "+n.getOrDefault("registered",0L)+" · 回调 "+n.getOrDefault("callbacks",0L)+" · 操作证据 "+n.getOrDefault("change_evidence",0L)+" · 异常 "+n.getOrDefault("errors",0L)));
        }
        StringJoiner summary=new StringJoiner(" · ");counts.forEach((key,count)->summary.add(key+" "+count));
        String stamp=time>0?new java.text.SimpleDateFormat("MM-dd HH:mm:ss",Locale.getDefault()).format(new Date(time)):"手动读取";
        if(evidenceSummary!=null)evidenceSummary.setText("最近记录："+stamp+"\n"+summary);
        catalog.refreshEvidence();
        catalog.updateDashboardStatus("今日头条","有运行记录 · "+stamp,prefs!=null,true);
        if(show)CommonDetailDialogs.details(theme,"功能检测 · "+rows.size()+" 项","最近快照："+stamp+"。不代表当前进程在线，也不代表实际可见效果。",details,true);
    }
    private void readRootDiagnostic(){
        com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext()).setTitle("读取功能诊断")
            .setMessage("读取宿主结构化诊断快照需要 Root。功能命中不代表界面效果已验证。")
            .setNegativeButton("取消",null).setPositiveButton("读取",(d,w)->{
                String epoch=diagnosticEpoch(),path=hostDataDir();
                new Thread(()->{
                    String report=RootLog.snapshot(path,"current.txt",epoch);
                    List<CommonFeatureReport.Row> rows=CommonFeatureReport.parse(report,Arrays.asList(Rules.FLAGS));
                    runOnUiThread(()->{
                        if(isFinishing()||isDestroyed())return;
                        if(!epoch.equals(diagnosticEpoch()))return;
                        if(rows.isEmpty()){if(evidenceSummary!=null)evidenceSummary.setText("未取得当前测试快照");Toast.makeText(this,"未取得有效诊断快照，请检查 Root 或先打开头条",Toast.LENGTH_LONG).show();return;}
                        presentEvidence(rows,0,true);
                    });
                },"YToutiao-status").start();
            }),theme);
    }
    private static final int ZIP_REQUEST=77;
    private volatile boolean includeRoot;
    private void exportZip(){
        com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext()).setTitle("导出诊断 ZIP")
            .setMessage("完整模式使用 Root 读取当前及上次宿主结构化快照、最近 YToutiao 标签日志；仅配置模式不需要 Root。原始 Logcat 可能含历史测试记录。不会上传。分享前请检查报告。")
            .setNegativeButton("取消",null).setNeutralButton("仅配置",(d,w)->chooseZip(false)).setPositiveButton("完整诊断（Root）",(d,w)->chooseZip(true)),theme);
    }
    private void chooseZip(boolean rootLogs){includeRoot=rootLogs;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE,"YToutiao-diagnostic-"+System.currentTimeMillis()+".zip");startActivityForResult(i,ZIP_REQUEST);}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(request==BACKUP_EXPORT||request==BACKUP_IMPORT){handleBackup(request,data.getData());return;}
        if(request!=ZIP_REQUEST)return;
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
        StringBuilder b=new StringBuilder("YToutiao 0.17.2-catalog-fix\nAndroid API "+Build.VERSION.SDK_INT+"\n");
        try{android.content.pm.PackageInfo p=getPackageManager().getPackageInfo("com.ss.android.article.news",0);b.append("Host ").append(p.versionName).append(" / ").append(p.getLongVersionCode()).append('\n');}catch(Exception e){b.append("Host not found\n");}
        for(String k:Rules.FLAGS)b.append(k).append('=').append(prefs!=null&&prefs.getBoolean(k,Rules.defaultFlag(k))).append('\n');
        return b.toString();
    }
    private void export(){StringBuilder b=new StringBuilder("YToutiao 0.17.2-catalog-fix\nAndroid API "+Build.VERSION.SDK_INT+"\n");try{android.content.pm.PackageInfo p=getPackageManager().getPackageInfo("com.ss.android.article.news",0);b.append("Host ").append(p.versionName).append(" / ").append(p.getLongVersionCode()).append('\n');}catch(Exception e){b.append("Host not found\n");}for(String k:Rules.FLAGS)b.append(k).append('=').append(prefs.getBoolean(k,Rules.defaultFlag(k))).append('\n');b.append("Host runtime evidence: LSPosed log or adb logcat -s YToutiao. Includes matches, counts, native observations and repair phases. No keyword or author text exported.");Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,b.toString());startActivity(Intent.createChooser(i,"导出诊断"));}
}
