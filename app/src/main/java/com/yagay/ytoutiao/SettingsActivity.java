package com.yagay.ytoutiao;
import android.app.Activity;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import com.yagay.xhongguo.ui.CommonDetailDialogs;
import com.yagay.xhongguo.ui.CommonDashboardCards;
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
    private com.yagay.xhongguo.ui.CommonModuleUpdater updater;
    private com.yagay.xhongguo.ui.CommonModuleUpdater updater(){
        if(updater==null)updater=new com.yagay.xhongguo.ui.CommonModuleUpdater(this,"yagay/YToutiao","YToutiao-release.apk","latest.json",()->theme,()->{
            if(catalog!=null&&!isFinishing()&&!isDestroyed())catalog.updateDashboardUpdate(updater.statusText());
        });
        return updater;
    }
    private String moduleVersion="0.22.11-nav-first-frame";
    private CommonSettingsRow rootRow;
    private LinearLayout statusClient,statusCounts,recentEvidence;
    private CommonDashboardCards statusCards;
    private String statusInstalledVersion,statusCompatibility;
    private boolean statusHostInstalled;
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
        super.onResume();resumed=true;connectionRetries=0;ToutiaoApp.observe(connectionObserver);onConnectionChanged();if(catalog!=null)catalog.refreshSystemBars();
        listenPreferences();refreshExternal();readScan(false,null);refreshNotification(false);observeEvidence();readRuntimeEvidence(false);updater().checkAutomatic();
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
            if(statusClient!=null&&statusCards!=null){
                statusClient.removeAllViews();statusCards.clientSummary(statusClient,"今日头条",ScanTransport.HOST,statusHostInstalled,statusInstalledVersion,statusCompatibility,"等待 LSPosed 连接",false,currentEvidence!=null);
            }
            if(ToutiaoApp.service!=null&&!catalog.isSaving()){
                if(catalog.hasUnsavedChanges()){
                    if(connectionNote!=null)connectionNote.setText("连接已恢复，但有未保存修改。点击首页右上角刷新，确认重新读取已保存配置。");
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
        switches.clear();inputs.clear();settingTitles.clear();settingPages.clear();pageNames.clear();scanStatus=null;rootRow=null;statusClient=null;statusCounts=null;recentEvidence=null;statusCards=null;currentEvidence=null;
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
        Set<String> capabilities=new LinkedHashSet<>(Arrays.asList(Rules.FLAGS));capabilities.addAll(Rules.TEXT_KEYS);
        catalog=new com.yagay.xhongguo.ui.CommonCatalogHost(this,theme,getSharedPreferences("common_catalog_ui",MODE_PRIVATE),
            new int[]{R.drawable.ic_nav_home,R.drawable.ic_nav_features,R.drawable.ic_nav_status,R.drawable.ic_nav_tools},
            "enabled",com.yagay.common.ModuleCapabilities.only(capabilities),new String[]{"首页","功能","状态","工具"});
        catalog.useDashboardLayout("YToutiao");
        catalog.compactDashboard(true);
        catalog.rememberPosition(appearance.getBoolean("remember_position",true));
        catalog.defaultFavorites(List.of("ads_master","feed_ads","tabs_enabled","read_select","diagnostics"));
        catalog.cleanupKeys(SettingsSchema.countedCleanup());
        catalog.checkboxKeys(SettingsSchema.checkboxKeys());
        root=catalog.content(0);setContentView(catalog.getView());catalog.getView().requestApplyInsets();
        String installed="未安装或无法读取";boolean hostInstalled=false;boolean referenceMatch=false;
        try{var pi=getPackageManager().getPackageInfo(ScanTransport.HOST,0);installed=pi.versionName+" ("+pi.getLongVersionCode()+")";hostInstalled=true;referenceMatch="17.6.9".equals(pi.versionName);}catch(Exception ignored){}
        moduleVersion="0.22.11-nav-first-frame";
        try{moduleVersion=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){}
        int icon=getApplicationInfo().icon!=0?getApplicationInfo().icon:android.R.drawable.ic_menu_manage;
        catalog.detailedDashboardHome("Y头条","模块 "+moduleVersion,icon,
            prefs==null?"等待 LSPosed 连接":"Hook 待验证",prefs!=null,
            new com.yagay.xhongguo.ui.CommonCatalogHost.DashboardClient("今日头条",ScanTransport.HOST,hostInstalled,installed,referenceMatch?"APK 静态分析参考版本 · 实际效果待验证":"其他版本 · 动态适配待验证"),
            "17.6.9 · APK 静态分析参考，真机效果待验证",this::openHost,this::restartHost,this::exportZip,this::refreshHome,this::checkModuleUpdate,updater().statusText());
        connectionNote=theme.pageSummary(confirmedValues.isEmpty()?"LSPosed 尚未连接。以下功能可浏览，显示默认值，不代表已保存配置。":"LSPosed 尚未连接。以下功能显示本次打开期间最近读取的配置，只读。");
        root.addView(connectionNote);connectionNote.setVisibility(prefs==null?View.VISIBLE:View.GONE);
        SettingsSchema.validate();
        renderItems(root,"root");
        for(var page:SettingsSchema.PAGES){
            if(page.parent().isEmpty()){catalog.category(page.id(),page.title(),page.summary(),page.icon());catalog.categorySection(page.id(),page.section());}
            else catalog.subcategory(page.parent(),page.id(),page.title(),page.summary(),page.icon());
        }
        LinearLayout appearanceGroup=catalog.pageDirectGroup("appearance");addAppearance(appearanceGroup);
        catalog.searchableAction(appearanceGroup,"action_position","记住上次浏览位置","恢复分类及滚动位置","status",appearance.getBoolean("remember_position",true)?"开启":"关闭",this::configurePosition);
        LinearLayout entryGroup=catalog.pageDirectGroup("entry");
        catalog.searchableAction(entryGroup,"action_launcher","隐藏／恢复桌面图标","保留 LSPosed 设置入口","grid","",this::launcherVisibility);
        catalog.searchableAction(entryGroup,"action_notification","通知栏快捷入口","按需启用","settings","",this::configureNotification);
        Map<String,LinearLayout> groups=new LinkedHashMap<>();
        for(var group:SettingsSchema.GROUPS){
            LinearLayout parent=switch(group.layout()){
                case DIRECT->catalog.pageDirectGroup(group.page());
                case SECTION->catalog.pageSection(group.page(),group.title());
                case FOLD->catalog.pageGroup(group.page(),group.title(),"",SettingsSchema.groupIcon(group));
            };
            groups.put(group.id(),named(parent,group.title().isEmpty()?group.page():group.title()));
            renderItems(parent,group.id());
            if(group.id().equals("tabs")){
                scanStatus=theme.label("打开今日头条首页后自动扫描",12,theme.getSecondary(),false);parent.addView(scanStatus);
                catalog.searchableAction(parent,"action_tabs","选择隐藏的底部导航","从自动扫描结果选择","grid","",()->chooseScan("tabs"));
                catalog.searchableAction(parent,"action_refresh_scan","刷新扫描记录","优先读取缓存，Root 为可选备用方式","refresh","",this::refreshScan);
            }else if(group.id().equals("channels")){
                catalog.searchableAction(parent,"action_channels","管理频道","隐藏频道或调整顺序","tune","",this::manageChannels);
            }
        }
        statusInstalledVersion=installed;statusHostInstalled=hostInstalled;
        statusCompatibility=referenceMatch?"APK 静态分析参考版本 · 真机待验证":"其他版本 · 动态适配待验证";
        renderStatusTools();
        for(var group:SettingsSchema.GROUPS){
            List<String> keys=new ArrayList<>();
            for(var item:SettingsSchema.items(group.id()))if(SettingsSchema.CLEANUP.contains(item.key()))keys.add(item.key());
            if(keys.size()>=3)catalog.bulkActions(groups.get(group.id()),keys);
        }
        SettingsSchema.dependencies().forEach(catalog::setDependencies);
        catalog.valueFormatter("default_speed",v->v.isBlank()?"未设置":v+"×");
        for(String key:List.of("keywords","authors","author_ids","search_selectors","home_popup_ids"))catalog.valueFormatter(key,v->Rules.lines(v).size()+" 条");
        catalog.featureMeta("feed_ads","广告 推广 信息流","");catalog.featureMeta("tabs_enabled","底栏 导航 菜单","实验功能 · 需实际验证");
        catalog.featureMeta("channels_enabled","频道 标签 栏目","实验功能 · 需实际验证");
        catalog.featureMeta("article_ads","文章 正文 广告","实验功能 · 重启宿主恢复");
        catalog.onCategoryReset(this::resetCategory);
        for(String key:List.of("action_tabs","action_channels"))catalog.requireEditing(key);
        Set<String> expected=new LinkedHashSet<>(Arrays.asList(Rules.FLAGS));expected.addAll(Rules.TEXT_KEYS);
        Set<String> actual=new LinkedHashSet<>(switches.keySet());actual.addAll(inputs.keySet());
        if(!actual.equals(expected))throw new IllegalStateException("Settings catalog coverage mismatch");
        catalog.setEditingEnabled(prefs!=null,"LSPosed 未连接 · 只读");
        catalog.finishCatalog();
        if(!catalog.registeredSettingKeys().equals(SettingsSchema.visibleKeys())||!catalog.unreachableSettingKeys().isEmpty())throw new IllegalStateException("Settings page reachability mismatch");
        var owner=boundService;catalog.setWriteGuard(()->owner!=null&&owner==ToutiaoApp.service);
        catalog.onRetrySave(this::save);catalog.setOnDraftChanged(this::save);listenPreferences();readRuntimeEvidence(false);

    }
    private void renderStatusTools(){
        catalog.setStatusRefresh(this::refreshStatus);
        statusCards=new CommonDashboardCards(theme,catalog.content(2));
        statusCards.note("展示最近运行证据，不代表进程此刻仍在线。");
        LinearLayout device=statusCards.section("设备与模块");
        rootRow=new CommonSettingsRow(theme,"Root 权限",false,theme.getCompact(),false);
        rootRow.value(rootResult);rootRow.getRow().setOnClickListener(v->checkRootAccess());device.addView(rootRow.getRow());
        statusCards.action(device,"模块版本",moduleVersion,"file",false,null);
        statusCards.action(device,"参考适配版本","17.6.9 · APK 静态分析参考","status",false,null);
        statusCards.action(device,"验证说明","Hook 注册不等于实际生效；其他版本动态匹配，未确认能力保留原生行为。","file",false,null);
        LinearLayout client=statusCards.section("客户端运行状态");
        statusClient=theme.column();client.addView(statusClient);
        statusCounts=theme.column();client.addView(statusCounts);
        statusCards.action(client,"功能检测详情","按状态筛选 · 注册、回调、操作证据及异常","grid",false,this::showDiagnosticStatus);
        statusCards.action(client,"自动扫描与清理发现","查看原生模型与菜单记录","scan",false,this::showScanEvidence);
        recentEvidence=statusCards.section("最近运行证据");
        showStatusEvidence(List.of(),"尚未收到当前测试快照",false);
        statusCards.action(statusCards.section("诊断"),"导出诊断日志","用于核对运行和失效原因","file",false,this::exportZip);

        CommonDashboardCards tools=new CommonDashboardCards(theme,catalog.content(3));
        LinearLayout version=tools.section("今日头条版本");
        tools.action(version,"当前安装版本",statusInstalledVersion+" · "+(statusHostInstalled?statusCompatibility:"未安装或无法读取"),"file",false,null);
        tools.action(version,"下载正式版","官方站点与应用商店 · 不保证提供参考版本","file",false,this::showHostDownload);
        tools.action(version,"今日头条应用信息","系统应用管理","status",false,this::openHostInfo);
        LinearLayout config=tools.section("配置管理");
        tools.action(config,"备份设置","","file",false,()->chooseBackup(false));
        tools.action(config,"恢复设置","导入前预览差异","refresh",false,()->chooseBackup(true));
        tools.action(config,"恢复默认设置","重置模块功能配置","refresh",true,this::resetSettings);
        LinearLayout diagnostic=tools.section("诊断工具");
        tools.action(diagnostic,"导出诊断日志","ZIP · Hook 与运行日志","file",false,this::exportZip);
        tools.action(diagnostic,"诊断设置","详细命中日志与异常自动修复","tune",false,()->catalog.openCategory("diagnostic"));
        tools.action(diagnostic,"开始新的诊断测试","重置本次检测计数","refresh",false,this::clearDiagnostics);
        LinearLayout support=tools.section("关于与支持");
        tools.action(support,"YToutiao 项目","查看源码、问题反馈及发布信息","file",false,()->openExternal("https://github.com/yagay/YToutiao"));
        tools.action(support,"检查模块更新","公开正式 Release","refresh",false,this::checkModuleUpdate);
        LinearLayout process=tools.section("进程管理");
        tools.action(process,"重新启动今日头条","需要 Root，不清除账号或缓存","refresh",true,this::restartHost);
        tools.action(process,"强制停止今日头条","停止进程，不清除账号或缓存","status",true,()->stopHost(false));
    }
    private void refreshStatus(){
        refreshConnection();
        readScan(false,null);
        readRuntimeEvidence(false);
    }
    private void openExternal(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}
        catch(Exception e){Toast.makeText(this,"无法打开链接",Toast.LENGTH_SHORT).show();}
    }
    private void showHostDownload(){
        com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext())
            .setTitle("下载今日头条正式版")
            .setMessage("参考适配版本：17.6.9（静态分析）。官网和应用商店可能提供更新版本；不保证能够下载指定历史版本。仅打开外部发布渠道，不转存 APK。")
            .setNeutralButton("今日头条官网",(d,w)->openExternal("https://www.toutiao.com/"))
            .setPositiveButton("小米应用商店",(d,w)->openExternal("https://app.mi.com/details?id=com.ss.android.article.news"))
            .setNegativeButton("关闭",null),theme);
    }
    private static String evidenceGroup(String key){
        if(DiagnosticCatalog.POLICIES.contains(key))return "模块与配置";
        if(key.equals("system_media")||key.startsWith("background_")||key.equals("window_all_pages"))return "系统媒体与后台播放";
        if(key.startsWith("gesture_")||key.startsWith("default_speed")||key.equals("video_no_auto_next")||key.equals("search_autoplay"))return "播放与原生接口";
        if(key.startsWith("mine_")||key.startsWith("settings_")||key.equals("tabs_enabled")||key.startsWith("channel"))return "界面与原生菜单";
        if(key.startsWith("read_")||key.equals("search_web_select"))return "阅读与文本选择";
        return "广告与内容过滤";
    }
    private static String evidenceDescription(CommonFeatureReport.Row row){
        var n=row.counters();
        return "注册 "+n.getOrDefault("registered",0L)+" · 未匹配 "+n.getOrDefault("missing",0L)+" · 回调 "+n.getOrDefault("callbacks",0L)+" · 操作证据 "+n.getOrDefault("change_evidence",0L)+" · 异常 "+n.getOrDefault("errors",0L)+" · 隔离 "+n.getOrDefault("isolated",0L);
    }
    private void showStatusEvidence(List<CommonFeatureReport.Row> rows,String stamp,boolean observed){
        if(statusCards==null||statusClient==null||statusCounts==null||recentEvidence==null)return;
        statusClient.removeAllViews();
        statusCards.clientSummary(statusClient,"今日头条",ScanTransport.HOST,statusHostInstalled,statusInstalledVersion,statusCompatibility,
            observed?"有运行记录 · "+stamp:"Hook 待验证",prefs!=null,observed);
        statusCounts.removeAllViews();
        Map<String,Integer> counts=new LinkedHashMap<>();
        Map<String,List<CommonDetailDialogs.Detail>> groups=new LinkedHashMap<>();
        for(String title:List.of("模块与配置","播放与原生接口","系统媒体与后台播放","界面与原生菜单","广告与内容过滤","阅读与文本选择"))groups.put(title,new ArrayList<>());
        for(var row:rows){
            String state=stateTitle(row.state());counts.merge(state,1,Integer::sum);
            groups.get(evidenceGroup(row.key())).add(new CommonDetailDialogs.Detail(state,settingTitles.getOrDefault(row.key(),row.key()),evidenceDescription(row)));
        }
        statusCards.statusCounts(statusCounts,counts,rows.isEmpty()?stamp:"最近记录："+stamp+" · "+rows.size()+" 项");
        List<CommonDashboardCards.EvidenceGroup> sections=new ArrayList<>();
        groups.forEach((title,entries)->sections.add(new CommonDashboardCards.EvidenceGroup(title,entries)));
        statusCards.evidenceGroups(recentEvidence,sections);
    }
    private void label(LinearLayout p,String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(theme.getText());t.setPadding(0,dp(8),0,dp(8));p.addView(t);}
    @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(hasFocus&&catalog!=null)catalog.refreshSystemBars();}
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
    private void renderItems(LinearLayout parent,String group){
        for(var item:SettingsSchema.items(group))switch(item.kind()){
            case TOGGLE->toggle(parent,item.key(),item.title());
            case INPUT->input(parent,item.key(),item.title());
            case RULE->{backing(item.key());settingTitles.put(item.key(),item.title());settingPages.put(item.key(),pageNames.getOrDefault(parent,"导航与频道"));}
        }
    }
    private void toggle(LinearLayout parent,String key,String title){
        String original=title;
        title=title.replace("（实验，重启恢复）","").replace("（实验）","").replace("（重启宿主生效）","");
        settingTitles.put(key,title);settingPages.put(key,pageNames.getOrDefault(parent,"功能设置"));
        String detail=FeatureDescriptions.describe(key);
        String summary=switch(key){
            case "enabled"->"控制今日头条内的功能；保留已保存的各项配置";
            case "ads_master"->"独立启停广告清理，保留各项选择";
            case "feed_ads"->"过滤信息流中的广告卡片";
            case "read_select"->"启用文章正文文字选择";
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
        if(original.contains("实验")||original.contains("重启"))catalog.featureMeta(key,"",original.contains("重启")?"需要重启宿主验证":"实验功能 · 待真机验证");
    }
    private void input(LinearLayout parent,String key,String hint){
        String title=switch(key){
            case "default_speed"->"默认倍速值";case "keywords"->"关键词规则";case "authors"->"作者昵称规则";case "author_ids"->"作者 UID 规则";case "search_selectors"->"网页选择器";case "settings_custom_labels"->"自定义设置项名称";case "home_popup_ids"->"运营弹窗组件 ID";default->hint;
        };
        settingTitles.put(key,title);settingPages.put(key,pageNames.getOrDefault(parent,"功能设置"));
        String stored=initialText(key);
        String initial=key.equals("default_speed")&&stored.isBlank()?"1.0":stored;
        inputs.put(key,catalog.input(parent,key,hint,initial,raw->{
            if(key.equals("default_speed")&&!Float.isFinite(PlaybackPolicy.speed(raw)))throw new IllegalArgumentException("倍速必须为 0.5–3");
            if(key.equals("settings_custom_labels")&&(Rules.lines(raw).size()>60||Rules.lines(raw).stream().anyMatch(v->v.length()>48)))throw new IllegalArgumentException("最多60项，每项不超过48字");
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
    private void refreshHome(){
        refreshConnection();
        readRuntimeEvidence(false);
        updater().checkAutomatic();
    }
    private void checkModuleUpdate(){updater().checkInteractive();}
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
        if(!canEdit())return;
        var owner=catalog;var source=prefs;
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
        CommonDetailDialogs.confirm(theme,heading+" · "+keys.size()+" 项变化","保留账号、缓存、扫描记录、诊断记录和外观；未包含的设置保持不变。",details,()->{if(validEdit(owner,source,null,null)){if(collectDraft().equals(current))applyDraft(values);else Toast.makeText(this,"配置已变化，请重新预览",Toast.LENGTH_SHORT).show();}});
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
        if(!canEdit())return;
        var owner=catalog;var source=prefs;
        if(request==BACKUP_EXPORT){
            Map<String,Object> draft=collectDraft();
            new Thread(()->{try{
                com.yagay.common.BackupTransport.write(this,uri,SettingsTransfer.encode(draft),SettingsTransfer.LIMIT);
                runOnUiThread(()->Toast.makeText(this,"配置备份已保存（包含自定义过滤规则，请妥善保管）",Toast.LENGTH_LONG).show());
            }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"配置备份失败",Toast.LENGTH_LONG).show());}},"YToutiao-backup").start();
        }else new Thread(()->{try{
            Map<String,Object> values=SettingsTransfer.decode(com.yagay.common.BackupTransport.read(this,uri,SettingsTransfer.LIMIT));
            runOnUiThread(()->{if(validEdit(owner,source,null,null))confirmTransfer(values,"恢复备份");});
        }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"备份无效或读取失败",Toast.LENGTH_LONG).show());}},"YToutiao-restore").start();
    }
    private void backing(String key){EditText e=new EditText(this);e.setText(initialText(key));inputs.put(key,e);catalog.seedTypedValue(key,e.getText().toString());}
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
    private void refreshScan(){
        readScan(false,()->com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext())
            .setTitle("扫描记录").setMessage(scanSnapshot==null?"尚无记录。请打开头条首页和频道。":"已读取最近扫描记录；刷新缓存不等于重新扫描宿主。")
            .setNegativeButton("关闭",null).setPositiveButton("读取 Root 缓存",(d,w)->readScan(true,null)),theme));
    }
    private void manageChannels(){
        if(!canEdit())return;
        com.yagay.xhongguo.ui.UiDialogs.INSTANCE.show(new android.app.AlertDialog.Builder(theme.dialogContext()).setTitle("频道管理")
            .setItems(new String[]{"选择隐藏频道","调整频道顺序"},(d,w)->{if(w==0)chooseScan("channels");else chooseOrder();}).setNegativeButton("取消",null),theme);
    }
    private boolean validEdit(Object owner,SharedPreferences source,String key,String original){
        if(catalog!=owner||prefs!=source||!canEdit()||isDestroyed()||isFinishing())return false;
        if(key!=null&&!Objects.equals(original,inputs.get(key).getText().toString())){
            Toast.makeText(this,"配置已变化，请重新打开",Toast.LENGTH_SHORT).show();return false;
        }
        return true;
    }
    private void chooseScan(String group){if(!canEdit())return;
        var owner=catalog;var source=prefs;
        readScan(false,()->{
            if(!validEdit(owner,source,null,null))return;
            if(scanSnapshot==null){Toast.makeText(this,"请先打开今日头条完成扫描",Toast.LENGTH_LONG).show();return;}
            List<ScanInventory.Entry> list=group.equals("tabs")?scanSnapshot.tabs():scanSnapshot.channels();
            if(list.isEmpty()){Toast.makeText(this,"还未发现此类入口，请打开对应页面",Toast.LENGTH_LONG).show();return;}
            String original=inputs.get(group).getText().toString();
            Set<String> blocked=Rules.lines(original);
            List<CommonDetailDialogs.Option> options=new ArrayList<>();
            for(var e:list)options.add(new CommonDetailDialogs.Option(e.id(),scanLabel(e),e.protectedEntry()));
            CommonDetailDialogs.choose(theme,group.equals("tabs")?"底部导航 · 勾选隐藏":"频道 · 勾选隐藏",options,blocked,next->{
                if(!validEdit(owner,source,group,original))return;
                inputs.get(group).setText(String.join("\n",next));save();
                Toast.makeText(this,"规则已更新，下次官方列表刷新或重启生效",Toast.LENGTH_SHORT).show();
            });
        });
    }
    private void chooseOrder(){if(!canEdit())return;
        var owner=catalog;var source=prefs;
        readScan(false,()->{
            if(!validEdit(owner,source,null,null))return;
            if(scanSnapshot==null||scanSnapshot.channels().isEmpty()){Toast.makeText(this,"请先打开头条频道",Toast.LENGTH_LONG).show();return;}
            List<ScanInventory.Entry> movable=new ArrayList<>();
            for(var e:scanSnapshot.channels())if(!e.protectedEntry()&&!e.historical())movable.add(e);
            String original=inputs.get("channel_order").getText().toString();
            List<String> old=new ArrayList<>(Rules.lines(original));
            movable.sort(Comparator.comparingInt(e->{int index=old.indexOf(e.id());return index<0?Integer.MAX_VALUE:index;}));
            List<CommonDetailDialogs.Option> options=new ArrayList<>();
            for(var e:movable)options.add(new CommonDetailDialogs.Option(e.id(),scanLabel(e),false));
            CommonDetailDialogs.order(theme,"频道排序","核心频道位置保持不变。",options,next->{
                if(!validEdit(owner,source,"channel_order",original))return;
                List<String> ids=new ArrayList<>(next);
                for(String id:old)if(!ids.contains(id))ids.add(id);
                inputs.get("channel_order").setText(String.join("\n",ids));save();
            },()->{if(validEdit(owner,source,"channel_order",original)){inputs.get("channel_order").setText("");save();}});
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
                    showStatusEvidence(List.of(),"尚未收到当前测试快照",false);
                    for(String key:Rules.FLAGS){catalog.featureEvidence(key,"");catalog.setAvailability(key,com.yagay.common.CommonSettingRules.Availability.UNKNOWN);}
                    catalog.refreshEvidence();
                    if(show)readRootDiagnostic();
                }
                if(evidencePending){evidencePending=false;readRuntimeEvidence(false);}
            });
        },"YToutiao-evidence-read").start();
    }
    private void showDiagnosticStatus(){if(prefs==null){readRootDiagnostic();return;}readRuntimeEvidence(true);}
    private void presentEvidence(List<CommonFeatureReport.Row> rows,long time,boolean show){
        List<CommonDetailDialogs.Detail> details=new ArrayList<>();
        for(var row:rows){
            String state=stateTitle(row.state());
            catalog.featureEvidence(row.key(),"最近检测："+state);
            // A missing match or disabled feature is not proof of incompatibility.
            catalog.setAvailability(row.key(),switch(row.state()){
                case "ISOLATED","ERROR_NO_CHANGE_EVIDENCE","UNMATCHED_OR_REGISTRATION_FAILED"->com.yagay.common.CommonSettingRules.Availability.PARTIAL;
                default->com.yagay.common.CommonSettingRules.Availability.UNKNOWN;
            });
            details.add(new CommonDetailDialogs.Detail(state,settingTitles.getOrDefault(row.key(),row.key()),evidenceDescription(row)));
        }
        String stamp=time>0?new java.text.SimpleDateFormat("MM-dd HH:mm:ss",Locale.getDefault()).format(new Date(time)):"手动读取";
        showStatusEvidence(rows,stamp,true);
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
                        if(rows.isEmpty()){showStatusEvidence(List.of(),"未取得当前测试快照",false);Toast.makeText(this,"未取得有效诊断快照，请检查 Root 或先打开头条",Toast.LENGTH_LONG).show();return;}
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
            String current=rootLogs?RootLog.snapshot(path,"current.txt",epoch):"Root not requested; host private file not read.";
            String cached="No validated module-side host evidence received for current test epoch.\n";
            try{
                var snapshot=RuntimeEvidence.read(this);
                if(epoch.equals(snapshot.epoch())){
                    StringBuilder b=new StringBuilder("Module-side validated host evidence\ncheckpoint="+snapshot.time()+"\nepoch="+snapshot.epoch()+"\n");
                    for(var row:snapshot.rows())b.append(row.key()).append('\t').append(row.state()).append('\t').append(row.counters()).append('\n');
                    cached=b.toString();
                    StringBuilder trace=new StringBuilder("Chatroom route-specific counters (not visible-effect proof)\n");
                    for(var e:new java.util.TreeMap<>(snapshot.chatroomTrace()).entrySet())trace.append(e.getKey()).append('=').append(e.getValue()).append('\n');
                    report.put("host/chatroom-trace.txt",snapshot.chatroomTrace().isEmpty()?"No route-specific trace in this snapshot.\n":trace.toString());
                    report.put("host/popup-components.txt",snapshot.popupIds().isEmpty()?"No validated Lynx component IDs observed. Enable detailed diagnostics and reproduce.\n":String.join("\n",snapshot.popupIds())+"\n");
                    report.put("host/received-evidence.json",RuntimeEvidence.encode(snapshot));
                }else cached="Received host evidence belongs to a different test epoch.\n";
            }catch(Exception|LinkageError e){cached+="Read status: "+e.getClass().getSimpleName()+"\n";}
            report.put("host/received-evidence.txt",cached);
            report.put("feature-status.txt",current.startsWith("YToutiao structured diagnostics v1")?featuresOnly(current):cached);
            report.put("root-status.txt",rootLogs?RootLog.probe():"Root not requested\n");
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
        StringBuilder b=new StringBuilder("YToutiao 0.22.11-nav-first-frame\nAndroid API "+Build.VERSION.SDK_INT+"\n");
        try{android.content.pm.PackageInfo p=getPackageManager().getPackageInfo("com.ss.android.article.news",0);b.append("Host ").append(p.versionName).append(" / ").append(p.getLongVersionCode()).append('\n');}catch(Exception e){b.append("Host not found\n");}
        Map<String,Object> snapshot=new LinkedHashMap<>(confirmedValues);
        boolean live=false;
        try{if(prefs!=null&&boundService==ToutiaoApp.service){snapshot=readSettings(prefs);live=true;}}catch(Exception|LinkageError ignored){}
        b.append("Config source: ").append(live?"connected":snapshot.isEmpty()?"unavailable":"last confirmed in memory").append('\n');
        for(String k:Rules.FLAGS)b.append(k).append('=').append(snapshot.getOrDefault(k,"unknown")).append('\n');
        return b.toString();
    }

}
