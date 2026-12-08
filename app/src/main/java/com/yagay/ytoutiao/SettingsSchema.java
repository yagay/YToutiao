package com.yagay.ytoutiao;
import java.util.*;
/** Presentation schema only. Rules owns persisted keys, defaults and host behavior. */
final class SettingsSchema {
    enum Kind {TOGGLE,INPUT,RULE}
    enum Layout {DIRECT,SECTION,FOLD}
    record Page(String id,String parent,String title,String summary,String icon,String section){}
    record Group(String id,String page,String title,Layout layout){}
    record Item(String group,String key,Kind kind,String title){}
    static final List<Page> PAGES=List.of(
        new Page("ads","","广告清理","信息流、开屏、文章、短视频与搜索广告","shield","内容与清理"),
        new Page("content","","内容过滤","内容类型、推荐卡片、关键词与作者","filter","内容与清理"),
        new Page("interface","","界面清理","底部导航、频道、我的页面及相关推荐","grid","内容与清理"),
        new Page("playback","","播放增强","后台、系统媒体、手势、倍速与小窗","play","播放与阅读"),
        new Page("reading","","阅读增强","文章、评论与搜索网页文本选择","text","播放与阅读"),
        new Page("module","","模块设置","外观、入口及诊断设置","settings","模块与工具"),
        new Page("navigation","interface","导航与频道","自动扫描、隐藏及排序","panel-bottom",""),
        new Page("mine","interface","我的页面","推广、直播、音频及收藏入口","grid",""),
        new Page("hostSettings","interface","官方设置页面","隐藏官方设置入口；实际菜单需运行验证","settings",""),
        new Page("related","interface","相关推荐","文章原生相关推荐容器","grid",""),
        new Page("appearance","module","模块外观","主题、配色、界面密度及浏览位置","display",""),
        new Page("entry","module","模块入口","桌面图标及通知栏快捷入口","grid",""),
        new Page("diagnostic","module","诊断设置","功能检测与自动修复","status","")
    );
    static final List<Group> GROUPS=List.of(
        new Group("adPolicy","ads","",Layout.DIRECT),
        new Group("ads","ads","广告容器与卡片",Layout.FOLD),
        new Group("searchAds","ads","搜索广告",Layout.FOLD),
        new Group("videoAds","ads","播放广告与推广",Layout.FOLD),
        new Group("policy","content","过滤策略",Layout.SECTION),
        new Group("content","content","内容类型",Layout.FOLD),
        new Group("cards","content","推荐卡片",Layout.FOLD),
        new Group("keywords","content","关键词与作者",Layout.FOLD),
        new Group("tabs","navigation","底部导航",Layout.SECTION),
        new Group("channels","navigation","频道管理",Layout.SECTION),
        new Group("mine","mine","入口与推广",Layout.SECTION),
        new Group("mineTop","mine","个人资料与顶部",Layout.SECTION),
        new Group("mineCards","mine","功能卡片与快捷入口",Layout.SECTION),
        new Group("mineContent","mine","作品标签与筛选",Layout.SECTION),
        new Group("hostSettings","hostSettings","官方设置项目",Layout.SECTION),
        new Group("related","related","",Layout.DIRECT),
        new Group("playback","playback","后台与系统媒体",Layout.SECTION),
        new Group("video","playback","播放行为",Layout.SECTION),
        new Group("gestures","playback","手势与小窗",Layout.SECTION),
        new Group("reading","reading","文字选择",Layout.SECTION),
        new Group("debug","diagnostic","",Layout.DIRECT)
    );
    static final List<Item> ITEMS=List.of(
        new Item("root","enabled",Kind.TOGGLE,"模块总开关"),
        new Item("adPolicy","ads_master",Kind.TOGGLE,"广告清理总开关"),
        new Item("ads","feed_ads",Kind.TOGGLE,"信息流广告"),
        new Item("ads","splash_ads",Kind.TOGGLE,"开屏容器隐藏（实验）"),
        new Item("ads","article_ads",Kind.TOGGLE,"文章广告（实验，重启恢复）"),
        new Item("ads","video_ads",Kind.TOGGLE,"短视频广告卡片（实验）"),
        new Item("searchAds","search_ads",Kind.TOGGLE,"搜索页横幅及顶部广告"),
        new Item("searchAds","search_web_ads",Kind.TOGGLE,"搜索网页广告标记过滤（实验）"),
        new Item("searchAds","search_selectors",Kind.INPUT,"每行一个已确认的 CSS 选择器，例如 .ad-card 或 [data-is-ad=\"1\"]"),
        new Item("videoAds","ad_autoplay",Kind.TOGGLE,"禁止信息流广告自动播放"),
        new Item("videoAds","video_related_ads",Kind.TOGGLE,"视频相关推荐广告"),
        new Item("content","live",Kind.TOGGLE,"直播"),
        new Item("content","video",Kind.TOGGLE,"视频"),
        new Item("content","wenda",Kind.TOGGLE,"问答"),
        new Item("content","series",Kind.TOGGLE,"系列视频（包含短剧，不保证仅短剧）"),
        new Item("content","novel",Kind.TOGGLE,"小说历史卡片"),
        new Item("content","short_video",Kind.TOGGLE,"短视频"),
        new Item("content","drama",Kind.TOGGLE,"热门短剧卡片"),
        new Item("cards","red_packet",Kind.TOGGLE,"红包卡片"),
        new Item("cards","follow_cards",Kind.TOGGLE,"推荐关注卡片（实验）"),
        new Item("cards","commerce_cards",Kind.TOGGLE,"电商组合及问卷卡片（实验）"),
        new Item("cards","products",Kind.TOGGLE,"含商品列表的微头条"),
        new Item("keywords","keywords_enabled",Kind.TOGGLE,"标题关键词"),
        new Item("keywords","keywords",Kind.INPUT,"每行一个关键词"),
        new Item("keywords","authors_enabled",Kind.TOGGLE,"作者昵称关键词"),
        new Item("keywords","authors",Kind.INPUT,"每行一个昵称关键词"),
        new Item("keywords","author_ids_enabled",Kind.TOGGLE,"作者 UID 精确过滤"),
        new Item("keywords","author_ids",Kind.INPUT,"每行一个 UID"),
        new Item("policy","allow_empty",Kind.TOGGLE,"允许整页过滤为空"),
        new Item("tabs","tabs_enabled",Kind.TOGGLE,"底部导航过滤（实验）"),
        new Item("channels","channels_enabled",Kind.TOGGLE,"频道过滤（实验）"),
        new Item("channels","channel_sort",Kind.TOGGLE,"自定义频道顺序（实验）"),
        new Item("mine","mine_mall",Kind.TOGGLE,"商城及电商直播卡"),
        new Item("mine","mine_coin",Kind.TOGGLE,"金币／红包卡片"),
        new Item("mine","mine_banner",Kind.TOGGLE,"横幅推广"),
        new Item("mine","mine_brand",Kind.TOGGLE,"顶部品牌广告"),
        new Item("mine","mine_carousel",Kind.TOGGLE,"营销轮播"),
        new Item("mine","mine_ai",Kind.TOGGLE,"AI 入口"),
        new Item("mine","mine_audio",Kind.TOGGLE,"听书／音频卡片"),
        new Item("mine","mine_live",Kind.TOGGLE,"直播卡片"),
        new Item("mine","mine_playlet",Kind.TOGGLE,"短剧收藏卡片"),
        new Item("mineTop","mine_publish",Kind.TOGGLE,"发布（实验）"),
        new Item("mineTop","mine_add_friend",Kind.TOGGLE,"添加好友（实验）"),
        new Item("mineTop","mine_visitors",Kind.TOGGLE,"访客／访问记录（实验）"),
        new Item("mineTop","mine_share_profile",Kind.TOGGLE,"分享主页（实验）"),
        new Item("mineTop","mine_edit_profile",Kind.TOGGLE,"编辑资料（实验）"),
        new Item("mineTop","mine_follow_count",Kind.TOGGLE,"关注（实验）"),
        new Item("mineTop","mine_fan_count",Kind.TOGGLE,"粉丝（实验）"),
        new Item("mineTop","mine_like_count",Kind.TOGGLE,"获赞（实验）"),
        new Item("mineTop","mine_medals",Kind.TOGGLE,"勋章与认证（实验）"),
        new Item("mineTop","mine_expand_profile",Kind.TOGGLE,"展开资料（实验）"),
        new Item("mineCards","mine_orders",Kind.TOGGLE,"购物／订单（实验）"),
        new Item("mineCards","mine_messages",Kind.TOGGLE,"消息私信（实验）"),
        new Item("mineCards","mine_comments",Kind.TOGGLE,"评论（实验）"),
        new Item("mineCards","mine_creator",Kind.TOGGLE,"创作中心（实验）"),
        new Item("mineCards","mine_history",Kind.TOGGLE,"浏览历史（实验）"),
        new Item("mineCards","mine_tasks",Kind.TOGGLE,"任务（实验）"),
        new Item("mineCards","mine_bookshelf",Kind.TOGGLE,"书架（实验）"),
        new Item("mineCards","mine_all_functions",Kind.TOGGLE,"全部功能（实验）"),
        new Item("mineCards","mine_chatroom",Kind.TOGGLE,"头条聊天室（实验）"),
        new Item("mineContent","mine_works",Kind.TOGGLE,"作品（实验）"),
        new Item("mineContent","mine_favorites",Kind.TOGGLE,"收藏（实验）"),
        new Item("mineContent","mine_liked",Kind.TOGGLE,"赞过（实验）"),
        new Item("mineContent","mine_drafts",Kind.TOGGLE,"草稿（实验）"),
        new Item("mineContent","mine_filter_all",Kind.TOGGLE,"全部筛选（实验）"),
        new Item("mineContent","mine_filter_album",Kind.TOGGLE,"相册筛选（实验）"),
        new Item("mineContent","mine_filter_video",Kind.TOGGLE,"视频筛选（实验）"),
        new Item("mineContent","mine_filter_thread",Kind.TOGGLE,"微头条筛选（实验）"),
        new Item("mineContent","mine_filter_repost",Kind.TOGGLE,"转发筛选（实验）"),
        new Item("mineContent","mine_work_search",Kind.TOGGLE,"作品搜索（实验）"),
        new Item("mineContent","mine_work_audio",Kind.TOGGLE,"作品听读（实验）"),
        new Item("hostSettings","settings_account",Kind.TOGGLE,"账号与安全（实验）"),
        new Item("hostSettings","settings_privacy",Kind.TOGGLE,"隐私设置（实验）"),
        new Item("hostSettings","settings_notification",Kind.TOGGLE,"消息通知（实验）"),
        new Item("hostSettings","settings_general",Kind.TOGGLE,"通用设置（实验）"),
        new Item("hostSettings","settings_playback",Kind.TOGGLE,"播放设置（实验）"),
        new Item("hostSettings","settings_display",Kind.TOGGLE,"显示设置（实验）"),
        new Item("hostSettings","settings_network",Kind.TOGGLE,"网络与流量（实验）"),
        new Item("hostSettings","settings_cache",Kind.TOGGLE,"清理缓存（实验）"),
        new Item("hostSettings","settings_download",Kind.TOGGLE,"下载设置（实验）"),
        new Item("hostSettings","settings_recommend",Kind.TOGGLE,"推荐设置（实验）"),
        new Item("hostSettings","settings_ads",Kind.TOGGLE,"广告设置（实验）"),
        new Item("hostSettings","settings_permissions",Kind.TOGGLE,"权限管理（实验）"),
        new Item("hostSettings","settings_blacklist",Kind.TOGGLE,"黑名单（实验）"),
        new Item("hostSettings","settings_feedback",Kind.TOGGLE,"反馈与帮助（实验）"),
        new Item("hostSettings","settings_about",Kind.TOGGLE,"关于头条（实验）"),
        new Item("hostSettings","settings_update",Kind.TOGGLE,"检查更新（实验）"),
        new Item("hostSettings","settings_agreement",Kind.TOGGLE,"用户协议（实验）"),
        new Item("hostSettings","settings_privacy_policy",Kind.TOGGLE,"隐私政策（实验）"),
        new Item("hostSettings","settings_personal_info",Kind.TOGGLE,"个人信息清单（实验）"),
        new Item("hostSettings","settings_third_party",Kind.TOGGLE,"第三方共享清单（实验）"),
        new Item("hostSettings","settings_switch_account",Kind.TOGGLE,"切换账号（实验）"),
        new Item("hostSettings","settings_logout",Kind.TOGGLE,"退出登录（实验）"),
        new Item("hostSettings","settings_custom",Kind.TOGGLE,"自定义设置项（实验）"),
        new Item("hostSettings","settings_custom_labels",Kind.INPUT,"每行一个官方设置项完整名称"),
        new Item("playback","background_play",Kind.TOGGLE,"使用官方后台播放（保留官方可用性限制）"),
        new Item("playback","background_avoid_technical_pause",Kind.TOGGLE,"官方后台可用时关闭技术性自动暂停（实验）"),
        new Item("playback","system_media",Kind.TOGGLE,"启用官方系统媒体连接（实验）"),
        new Item("gestures","gesture_speed",Kind.TOGGLE,"开启官方长按倍速手势"),
        new Item("gestures","gesture_half_progress",Kind.TOGGLE,"开启半屏进度手势"),
        new Item("gestures","window_all_pages",Kind.TOGGLE,"开放官方小窗页面配置（不绕过权限）"),
        new Item("video","search_autoplay",Kind.TOGGLE,"禁止搜索视频自动播放"),
        new Item("video","video_no_auto_next",Kind.TOGGLE,"关闭官方自动播放下一条"),
        new Item("video","default_speed_enabled",Kind.TOGGLE,"默认倍速（传统播放器，实验）"),
        new Item("video","default_speed",Kind.INPUT,"输入 0.5–3，如 1.25"),
        new Item("content","video_related_live",Kind.TOGGLE,"隐藏视频相关推荐直播"),
        new Item("reading","read_select",Kind.TOGGLE,"原生文章文本选择（实验）"),
        new Item("reading","read_comment_select",Kind.TOGGLE,"评论／回复文字选择（原生绑定，实验）"),
        new Item("reading","search_web_select",Kind.TOGGLE,"搜索网页系统文字选择（实验）"),
        new Item("related","article_related",Kind.TOGGLE,"隐藏文章相关推荐（原生组件）"),
        new Item("debug","diagnostics",Kind.TOGGLE,"详细命中日志"),
        new Item("debug","auto_repair",Kind.TOGGLE,"异常后尝试自动修复（重启宿主生效）"),
        new Item("tabs","tabs",Kind.RULE,"底部导航隐藏规则"),
        new Item("channels","channels",Kind.RULE,"频道隐藏规则"),
        new Item("channels","channel_order",Kind.RULE,"频道排序规则")
    );
    static final List<String> CLEANUP=List.of("feed_ads","splash_ads","article_ads","video_ads","search_ads","search_web_ads","ad_autoplay","video_related_ads","live","video","wenda","series","novel","short_video","drama","red_packet","follow_cards","commerce_cards","products","mine_mall","mine_coin","mine_banner","mine_brand","mine_carousel","mine_ai","mine_audio","mine_live","mine_playlet","video_related_live","article_related","mine_publish","mine_add_friend","mine_visitors","mine_share_profile","mine_edit_profile","mine_follow_count","mine_fan_count","mine_like_count","mine_medals","mine_expand_profile","mine_orders","mine_messages","mine_comments","mine_creator","mine_history","mine_tasks","mine_bookshelf","mine_all_functions","mine_chatroom","mine_work_search","mine_work_audio");
    static Map<String,List<String>> dependencies(){
        Map<String,List<String>> out=new LinkedHashMap<>();
        for(String key:Rules.AD_FLAGS)out.put(key,List.of("ads_master"));
        out.put("settings_custom_labels",List.of("settings_custom"));
        out.put("keywords",List.of("keywords_enabled"));
        out.put("authors",List.of("authors_enabled"));
        out.put("author_ids",List.of("author_ids_enabled"));
        out.put("default_speed",List.of("default_speed_enabled"));
        out.put("search_selectors",List.of("search_web_ads"));
        out.put("background_avoid_technical_pause",List.of("background_play"));
        return out;
    }
    static List<Item> items(String group){List<Item> out=new ArrayList<>();for(Item i:ITEMS)if(i.group().equals(group))out.add(i);return out;}
    static Set<String> visibleKeys(){Set<String> out=new LinkedHashSet<>();for(Item i:ITEMS)if(i.kind()!=Kind.RULE)out.add(i.key());return out;}
    static void validate(){
        Set<String> pages=new HashSet<>(),groups=new HashSet<>(Set.of("root")),keys=new HashSet<>(),flags=new HashSet<>(Arrays.asList(Rules.FLAGS)),texts=new HashSet<>(Rules.TEXT_KEYS);
        for(Page p:PAGES){if(!pages.add(p.id())||(!p.parent().isEmpty()&&(!pages.contains(p.parent())||p.parent().equals(p.id()))))throw new IllegalStateException("Invalid page "+p.id());}
        for(Group g:GROUPS)if(!groups.add(g.id())||!pages.contains(g.page()))throw new IllegalStateException("Invalid group "+g.id());
        for(Item i:ITEMS)if(!keys.add(i.key())||!groups.contains(i.group())||!(i.kind()==Kind.TOGGLE?flags.remove(i.key()):texts.remove(i.key())))throw new IllegalStateException("Invalid setting "+i.key());
        if(!flags.isEmpty()||!texts.isEmpty())throw new IllegalStateException("Missing keys "+flags+texts);
        for(Group g:GROUPS)if(items(g.id()).isEmpty())throw new IllegalStateException("Empty group "+g.id());
        for(var e:dependencies().entrySet()){if(!keys.contains(e.getKey())||e.getValue().stream().anyMatch(k->!keys.contains(k)||k.equals(e.getKey())))throw new IllegalStateException("Invalid dependency");}
    }
}
