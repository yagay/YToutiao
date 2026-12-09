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
        new Page("playback","","播放与阅读增强","播放行为、倍速、手势与文字选择","play","播放体验"),
        new Page("audio","","后台与音频","后台播放、系统媒体与小窗","headphones","播放体验"),
        new Page("interface","","界面清理","首页、导航、评论、搜索、播放及我的页面","eye-off","内容与清理"),
        new Page("ads","","广告清理","信息流、开屏、文章、短视频与搜索广告","shield-off","内容与清理"),
        new Page("content","","内容过滤","内容类型、推荐卡片、关键词与作者","filter","内容与清理"),
        new Page("reading","playback","阅读增强","文章、评论与网页文字选择","book","播放与阅读"),
        new Page("module","","模块设置","外观、入口及诊断设置","settings","模块与工具"),
        new Page("navigation","interface","导航与频道","自动扫描、隐藏及排序","panel-bottom",""),
        new Page("homeCleanup","interface","首页清理","运营图标、节日弹窗与红点","home",""),
        new Page("commentCleanup","interface","文章与评论区清理","文章推荐、评论调查、运营横幅与 AI","message-circle",""),
        new Page("searchCleanup","interface","搜索页面清理","推荐搜索词和引导卡片","search",""),
        new Page("videoCleanup","interface","播放界面清理","问卷、商城、相关推荐与引导","video",""),
        new Page("mine","interface","我的页面","个人资料、快捷入口、动态卡片及作品","user",""),
        new Page("hostSettings","interface","官方设置页面","显示、阅读、播放、通知与其他设置","tune",""),
        new Page("appearance","module","模块外观","主题、配色、界面密度及浏览位置","palette",""),
        new Page("entry","module","模块入口","桌面图标及通知栏快捷入口","bell",""),
        new Page("diagnostic","module","诊断设置","功能检测与自动修复","scan","")
    );
    static final List<Group> GROUPS=List.of(
        new Group("adPolicy","ads","",Layout.DIRECT),
        new Group("ads","ads","广告容器与卡片",Layout.FOLD),
        new Group("searchAds","ads","搜索广告",Layout.FOLD),
        new Group("videoAds","ads","播放广告与推广",Layout.FOLD),
        new Group("adBehavior","ads","广告播放行为",Layout.SECTION),
        new Group("policy","content","过滤策略",Layout.SECTION),
        new Group("content","content","内容类型",Layout.FOLD),
        new Group("cards","content","推荐卡片",Layout.FOLD),
        new Group("keywords","content","关键词与作者",Layout.FOLD),
        new Group("tabs","navigation","底部导航",Layout.SECTION),
        new Group("channels","navigation","频道管理",Layout.SECTION),
        new Group("homeCleanup","homeCleanup","首页信息与引导",Layout.SECTION),
        new Group("homePromotion","homeCleanup","首页运营推广",Layout.FOLD),
        new Group("commentCleanup","commentCleanup","评论区清理",Layout.SECTION),
        new Group("searchCleanup","searchCleanup","搜索页面清理",Layout.SECTION),
        new Group("videoCleanup","videoCleanup","播放界面清理",Layout.SECTION),
        new Group("mine","mine","动态卡片与推广",Layout.FOLD),
        new Group("mineTop","mine","个人资料与顶部",Layout.FOLD),
        new Group("minePromotion","mine","动态业务与推广",Layout.FOLD),
        new Group("mineCards","mine","功能快捷入口",Layout.FOLD),
        new Group("mineContent","mine","作品标签与筛选",Layout.FOLD),
        new Group("hostSettings","hostSettings","显示设置",Layout.FOLD),
        new Group("hostReading","hostSettings","阅读设置",Layout.FOLD),
        new Group("hostInteraction","hostSettings","交互设置",Layout.FOLD),
        new Group("hostPlaybackSettings","hostSettings","播放设置",Layout.FOLD),
        new Group("hostNotification","hostSettings","通知设置",Layout.FOLD),
        new Group("hostNetwork","hostSettings","网络与存储",Layout.FOLD),
        new Group("hostAccountSettings","hostSettings","账号与隐私（仅手动）",Layout.FOLD),
        new Group("hostAppInfo","hostSettings","应用信息（仅手动）",Layout.FOLD),
        new Group("hostSettingsOther","hostSettings","其他与开发调试",Layout.FOLD),
        new Group("hostCustom","hostSettings","自定义清理规则",Layout.FOLD),
        new Group("related","commentCleanup","文章相关推荐",Layout.SECTION),
        new Group("playback","audio","后台与系统媒体",Layout.SECTION),
        new Group("window","audio","小窗",Layout.SECTION),
        new Group("video","playback","播放行为",Layout.SECTION),
        new Group("gestures","playback","播放手势",Layout.SECTION),
        new Group("reading","reading","文字选择",Layout.SECTION),
        new Group("debug","diagnostic","",Layout.DIRECT)
    );
    static final List<Item> ITEMS=List.of(
        new Item("homePromotion","feed_top_banner",Kind.TOGGLE,"首页顶部运营轮播"),
        new Item("homePromotion","feed_concern_banner",Kind.TOGGLE,"关注频道推广横幅"),
        new Item("cards","feed_hotboard",Kind.TOGGLE,"动态热榜与热榜推广"),
        new Item("cards","feed_topic_group",Kind.TOGGLE,"热门话题组合"),
        new Item("cards","feed_microgame",Kind.TOGGLE,"微游戏推荐"),
        new Item("homePromotion","feed_video_banner",Kind.TOGGLE,"短视频活动横幅"),
        new Item("cards","feed_ai_subscribe",Kind.TOGGLE,"AI 订阅推荐"),
        new Item("cards","feed_pic_guide",Kind.TOGGLE,"图文视频引导"),
        new Item("homeCleanup","home_message_bubble",Kind.TOGGLE,"消息推广气泡"),
        new Item("homePromotion","home_lynx_popup",Kind.TOGGLE,"Lynx 运营弹窗（按组件 ID）"),
        new Item("homePromotion","home_popup_ids",Kind.INPUT,"每行一个已确认的运营弹窗组件 ID（诊断 ZIP 可查看）"),
        new Item("mineContent","mine_empty_forums",Kind.TOGGLE,"空作品页论坛推广"),
        new Item("homePromotion","home_promotion",Kind.TOGGLE,"首页推广图标（含红包／金币）"),
        new Item("homeCleanup","home_gpt_entrance",Kind.TOGGLE,"首页豆包 AI 入口"),
        new Item("homePromotion","home_holiday",Kind.TOGGLE,"节日活动弹窗"),
        new Item("homeCleanup","home_tips",Kind.TOGGLE,"首页动态提示"),
        new Item("homeCleanup","home_redtip",Kind.TOGGLE,"频道红点提示"),
        new Item("homePromotion","home_widget_guide",Kind.TOGGLE,"桌面小组件推广引导"),
        new Item("homePromotion","home_exit_guide",Kind.TOGGLE,"AI 首页退出推广"),
        new Item("commentCleanup","comment_survey",Kind.TOGGLE,"评论区满意度调查"),
        new Item("commentCleanup","comment_banner",Kind.TOGGLE,"评论区运营横幅"),
        new Item("commentCleanup","comment_related",Kind.TOGGLE,"评论区推荐文章"),
        new Item("commentCleanup","comment_search_words",Kind.TOGGLE,"评论区推荐搜索词"),
        new Item("commentCleanup","comment_ai",Kind.TOGGLE,"AI 评论分析"),
        new Item("videoCleanup","video_survey",Kind.TOGGLE,"视频调查问卷"),
        new Item("videoCleanup","video_mall_insert",Kind.TOGGLE,"视频插入商城卡片"),
        new Item("videoCleanup","video_related",Kind.TOGGLE,"普通视频相关推荐"),
        new Item("videoCleanup","video_slide_guide",Kind.TOGGLE,"视频滑动操作引导"),
        new Item("searchCleanup","search_guess",Kind.TOGGLE,"猜你想搜"),
        new Item("searchCleanup","search_guide",Kind.TOGGLE,"推荐搜索词"),
        new Item("searchCleanup","search_feed_hint",Kind.TOGGLE,"信息流搜索引导"),
        new Item("mineTop","mine_visitor_guide",Kind.TOGGLE,"访客功能引导弹窗"),
        new Item("root","enabled",Kind.TOGGLE,"模块总开关"),
        new Item("adPolicy","ads_master",Kind.TOGGLE,"广告清理总开关"),
        new Item("ads","feed_ads",Kind.TOGGLE,"信息流广告"),
        new Item("ads","splash_ads",Kind.TOGGLE,"开屏容器隐藏（实验）"),
        new Item("ads","article_ads",Kind.TOGGLE,"文章广告（实验，重启恢复）"),
        new Item("ads","video_ads",Kind.TOGGLE,"短视频广告卡片（实验）"),
        new Item("searchAds","search_ads",Kind.TOGGLE,"搜索页横幅及顶部广告"),
        new Item("searchAds","search_web_ads",Kind.TOGGLE,"搜索网页广告标记过滤（实验）"),
        new Item("searchAds","search_selectors",Kind.INPUT,"每行一个已确认的 CSS 选择器，例如 .ad-card 或 [data-is-ad=\"1\"]"),
        new Item("adBehavior","ad_autoplay",Kind.TOGGLE,"禁止信息流广告自动播放"),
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
        new Item("minePromotion","mine_mall",Kind.TOGGLE,"商城及电商直播卡"),
        new Item("minePromotion","mine_coin",Kind.TOGGLE,"金币／红包卡片"),
        new Item("minePromotion","mine_banner",Kind.TOGGLE,"横幅及入口轮播推广"),
        new Item("minePromotion","mine_brand",Kind.TOGGLE,"顶部品牌广告"),
        new Item("minePromotion","mine_carousel",Kind.TOGGLE,"仅营销轮播"),
        new Item("mine","mine_ai",Kind.TOGGLE,"AI 入口"),
        new Item("mine","mine_audio",Kind.TOGGLE,"听书／音频卡片"),
        new Item("mine","mine_live",Kind.TOGGLE,"直播卡片"),
        new Item("mine","mine_playlet",Kind.TOGGLE,"短剧收藏卡片"),
        new Item("mineTop","mine_avatar",Kind.TOGGLE,"头像（实验）"),
        new Item("mineTop","mine_nickname",Kind.TOGGLE,"昵称（实验）"),
        new Item("mineTop","mine_scan",Kind.TOGGLE,"扫一扫（实验）"),
        new Item("mineTop","mine_privacy_icon",Kind.TOGGLE,"隐私入口（实验）"),
        new Item("mineTop","mine_certification",Kind.TOGGLE,"申请认证（实验）"),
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
        new Item("mineCards","mine_tasks",Kind.TOGGLE,"任务入口及动态任务卡片"),
        new Item("mineCards","mine_bookshelf",Kind.TOGGLE,"书架（实验）"),
        new Item("mineCards","mine_all_functions",Kind.TOGGLE,"全部功能（实验）"),
        new Item("minePromotion","mine_chatroom",Kind.TOGGLE,"动态推荐区域（含聊天室）"),
        new Item("minePromotion","mine_games",Kind.TOGGLE,"游戏推广（动态卡片）"),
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
        new Item("hostSettingsOther","settings_scan",Kind.TOGGLE,"扫一扫（实验）"),
        new Item("hostAccountSettings","settings_edit_profile",Kind.TOGGLE,"编辑资料（实验）"),
        new Item("hostSettings","settings_dark_mode",Kind.TOGGLE,"深色模式（实验）"),
        new Item("hostSettings","settings_smooth",Kind.TOGGLE,"流畅模式（实验）"),
        new Item("hostSettings","settings_elder",Kind.TOGGLE,"长辈模式（实验）"),
        new Item("hostSettings","settings_font",Kind.TOGGLE,"字体大小（实验）"),
        new Item("hostSettings","settings_gold",Kind.TOGGLE,"金币入口展示（实验）"),
        new Item("hostAccountSettings","settings_teen",Kind.TOGGLE,"未成年人模式入口（实验）"),
        new Item("hostSettings","settings_default_page",Kind.TOGGLE,"默认页面（实验）"),
        new Item("hostReading","settings_article_scroll",Kind.TOGGLE,"图文详情滑动方式（实验）"),
        new Item("hostReading","settings_reading_mode",Kind.TOGGLE,"自动开启阅读模式（实验）"),
        new Item("hostPlaybackSettings","settings_audio",Kind.TOGGLE,"音频设置（实验）"),
        new Item("hostPlaybackSettings","settings_continuous_play",Kind.TOGGLE,"连续播放（实验）"),
        new Item("hostNotification","settings_notification_config",Kind.TOGGLE,"推送通知设置（实验）"),
        new Item("hostNetwork","settings_website",Kind.TOGGLE,"网站设置（实验）"),
        new Item("hostNetwork","settings_safe_browser",Kind.TOGGLE,"安全浏览设置（实验）"),
        new Item("hostNotification","settings_sound",Kind.TOGGLE,"提示音开关（实验）"),
        new Item("hostInteraction","settings_back_refresh",Kind.TOGGLE,"点击返回键获取新资讯（实验）"),
        new Item("hostSettings","settings_cover",Kind.TOGGLE,"头条封面（实验）"),
        new Item("hostInteraction","settings_screenshot_share",Kind.TOGGLE,"截屏自动分享（实验）"),
        new Item("hostInteraction","settings_watermark",Kind.TOGGLE,"作品配图自动添加水印（实验）"),
        new Item("hostReading","settings_quick_comment",Kind.TOGGLE,"评论区显示一键发评（实验）"),
        new Item("hostReading","settings_discussion",Kind.TOGGLE,"评论区推荐相关讨论（实验）"),
        new Item("hostReading","settings_emoji",Kind.TOGGLE,"评论时自动匹配表情包（实验）"),
        new Item("hostInteraction","settings_playlet_entry",Kind.TOGGLE,"个人主页短剧入口（实验）"),
        new Item("hostInteraction","settings_refresh_button",Kind.TOGGLE,"列表页显示刷新按钮（实验）"),
        new Item("hostInteraction","settings_refresh_list",Kind.TOGGLE,"列表页刷新（实验）"),
        new Item("hostReading","settings_list_comment",Kind.TOGGLE,"列表页评论（实验）"),
        new Item("hostNotification","settings_resident_notification",Kind.TOGGLE,"常驻通知栏（实验）"),
        new Item("hostInteraction","settings_favorite_repost",Kind.TOGGLE,"收藏时转发（实验）"),
        new Item("hostAppInfo","settings_app_recommend",Kind.TOGGLE,"精彩应用推荐（实验）"),
        new Item("hostNetwork","settings_network_debug",Kind.TOGGLE,"启动网络调试（实验）"),
        new Item("hostSettingsOther","settings_engineering",Kind.TOGGLE,"工程模式（实验）"),
        new Item("hostSettingsOther","settings_upload_log",Kind.TOGGLE,"上传日志（实验）"),
        new Item("hostAccountSettings","settings_account",Kind.TOGGLE,"账号与安全（实验）"),
        new Item("hostAccountSettings","settings_privacy",Kind.TOGGLE,"隐私设置（实验）"),
        new Item("hostNotification","settings_notification",Kind.TOGGLE,"推送通知（实验）"),
        new Item("hostSettingsOther","settings_general",Kind.TOGGLE,"通用设置（实验）"),
        new Item("hostPlaybackSettings","settings_playback",Kind.TOGGLE,"播放与网络设置（实验）"),
        new Item("hostSettings","settings_display",Kind.TOGGLE,"夜间模式（实验）"),
        new Item("hostNetwork","settings_network",Kind.TOGGLE,"网络与流量（实验）"),
        new Item("hostNetwork","settings_cache",Kind.TOGGLE,"清除缓存（实验）"),
        new Item("hostNetwork","settings_download",Kind.TOGGLE,"下载设置（实验）"),
        new Item("hostAccountSettings","settings_recommend",Kind.TOGGLE,"推荐设置（实验）"),
        new Item("hostAccountSettings","settings_ads",Kind.TOGGLE,"广告设置（实验）"),
        new Item("hostAccountSettings","settings_permissions",Kind.TOGGLE,"权限管理（实验）"),
        new Item("hostAccountSettings","settings_blacklist",Kind.TOGGLE,"黑名单（实验）"),
        new Item("hostAppInfo","settings_feedback",Kind.TOGGLE,"用户反馈（实验）"),
        new Item("hostAppInfo","settings_about",Kind.TOGGLE,"关于头条（实验）"),
        new Item("hostAppInfo","settings_update",Kind.TOGGLE,"检查版本（实验）"),
        new Item("hostAppInfo","settings_agreement",Kind.TOGGLE,"用户协议（实验）"),
        new Item("hostAppInfo","settings_privacy_policy",Kind.TOGGLE,"隐私政策及简明版（实验）"),
        new Item("hostAppInfo","settings_personal_info",Kind.TOGGLE,"个人信息收集清单（实验）"),
        new Item("hostAppInfo","settings_third_party",Kind.TOGGLE,"第三方信息共享清单（实验）"),
        new Item("hostAccountSettings","settings_switch_account",Kind.TOGGLE,"切换账号（实验）"),
        new Item("hostAccountSettings","settings_logout",Kind.TOGGLE,"退出登录（实验）"),
        new Item("hostCustom","settings_custom",Kind.TOGGLE,"自定义设置项（实验）"),
        new Item("hostCustom","settings_custom_labels",Kind.INPUT,"每行一个官方设置项完整名称"),
        new Item("playback","background_play",Kind.TOGGLE,"使用官方后台播放（保留官方可用性限制）"),
        new Item("playback","background_avoid_technical_pause",Kind.TOGGLE,"官方后台可用时关闭技术性自动暂停（实验）"),
        new Item("playback","system_media",Kind.TOGGLE,"启用官方系统媒体连接（实验）"),
        new Item("gestures","gesture_speed",Kind.TOGGLE,"开启官方长按倍速手势"),
        new Item("gestures","gesture_half_progress",Kind.TOGGLE,"开启半屏进度手势"),
        new Item("window","window_all_pages",Kind.TOGGLE,"开放官方小窗页面配置（不绕过权限）"),
        new Item("video","search_autoplay",Kind.TOGGLE,"禁止搜索视频自动播放"),
        new Item("video","video_no_auto_next",Kind.TOGGLE,"关闭官方自动播放下一条"),
        new Item("video","default_speed_enabled",Kind.TOGGLE,"默认倍速（传统播放器，实验）"),
        new Item("video","default_speed",Kind.INPUT,"输入 0.5–3，如 1.25"),
        new Item("videoCleanup","video_related_live",Kind.TOGGLE,"隐藏视频相关推荐直播"),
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
    static final List<String> CLEANUP=List.of("home_gpt_entrance","home_message_bubble","home_lynx_popup","mine_empty_forums","feed_top_banner","feed_concern_banner","feed_hotboard","feed_topic_group","feed_microgame","feed_video_banner","feed_ai_subscribe","feed_pic_guide","home_promotion","home_holiday","home_tips","home_redtip","home_widget_guide","home_exit_guide","comment_survey","comment_banner","comment_related","comment_search_words","comment_ai","video_survey","video_mall_insert","video_related","video_slide_guide","search_guess","search_guide","search_feed_hint","mine_visitor_guide","feed_ads","splash_ads","article_ads","video_ads","search_ads","search_web_ads","ad_autoplay","video_related_ads","live","video","wenda","series","novel","short_video","drama","red_packet","follow_cards","commerce_cards","products","mine_mall","mine_coin","mine_banner","mine_brand","mine_carousel","mine_ai","mine_audio","mine_live","mine_playlet","video_related_live","article_related","mine_publish","mine_add_friend","mine_visitors","mine_share_profile","mine_edit_profile","mine_follow_count","mine_fan_count","mine_like_count","mine_medals","mine_expand_profile","mine_orders","mine_messages","mine_comments","mine_creator","mine_history","mine_tasks","mine_bookshelf","mine_all_functions","mine_chatroom","mine_games","mine_work_search","mine_work_audio");
    /** Count all individual cleanup choices, even those deliberately excluded from bulk operations. */
    static List<String> countedCleanup(){
        LinkedHashSet<String> keys=new LinkedHashSet<>(CLEANUP);
        for(Item item:ITEMS)if(item.kind()==Kind.TOGGLE&&(item.group().startsWith("host")||Set.of("mine","mineTop","mineCards","mineContent","minePromotion").contains(item.group())))keys.add(item.key());
        return List.copyOf(keys);
    }
    static List<String> checkboxKeys(){return countedCleanup();}
    static String commonId(String id){return switch(id){case "playback"->"playback";case "audio"->"audio";case "interface"->"cleanup";case "ads"->"ads";case "content"->"filter";case "module"->"module";default->throw new IllegalArgumentException(id);};}
    static String groupIcon(Group group){return switch(group.id()){
        case "adPolicy"->"shield";
        case "ads"->"shield-off";
        case "searchAds"->"search";
        case "videoAds"->"video";
        case "policy"->"filter";
        case "content"->"filter";
        case "cards"->"layers";
        case "keywords"->"text";
        case "tabs"->"panel-bottom";
        case "channels"->"menu";
        case "homeCleanup"->"home";
        case "commentCleanup"->"message-circle";
        case "searchCleanup"->"search";
        case "videoCleanup"->"video";
        case "mine"->"megaphone";
        case "mineTop"->"user";
        case "mineCards"->"grid";
        case "mineContent"->"filter";
        case "hostSettings"->"display";case "hostReading"->"book";case "hostInteraction"->"hand";case "hostNotification"->"bell";case "hostNetwork"->"folder";case "hostAppInfo"->"info";case "hostCustom"->"scan";case "homePromotion","minePromotion"->"megaphone";case "adBehavior"->"play";case "window"->"window";
        case "hostPlaybackSettings"->"play";
        case "hostAccountSettings"->"shield";
        case "hostSettingsOther"->"tune";
        case "related"->"book";
        case "playback"->"headphones";
        case "video"->"play";
        case "gestures"->"hand";
        case "reading"->"text";
        case "debug"->"scan";
        default->"help";
    };}
    static Map<String,List<String>> dependencies(){
        Map<String,List<String>> out=new LinkedHashMap<>();
        for(String key:Rules.AD_FLAGS)out.put(key,List.of("ads_master"));
        out.put("settings_custom_labels",List.of("settings_custom"));
        out.put("keywords",List.of("keywords_enabled"));
        out.put("authors",List.of("authors_enabled"));
        out.put("author_ids",List.of("author_ids_enabled"));
        out.put("default_speed",List.of("default_speed_enabled"));
        out.put("search_selectors",List.of("search_web_ads"));
        out.put("home_popup_ids",List.of("home_lynx_popup"));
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
