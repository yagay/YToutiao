package com.yagay.ytoutiao;
import java.util.*;
/** Exact labels are runtime candidates, not claims of APK-level verification. */
final class PageCleanupRules {
    static final List<String> MINE_KEYS=List.of("mine_publish","mine_add_friend","mine_visitors","mine_share_profile","mine_edit_profile","mine_follow_count","mine_fan_count","mine_like_count","mine_medals","mine_expand_profile","mine_orders","mine_messages","mine_comments","mine_creator","mine_history","mine_tasks","mine_bookshelf","mine_all_functions","mine_chatroom","mine_games","mine_empty_forums","mine_works","mine_favorites","mine_liked","mine_drafts","mine_filter_all","mine_filter_album","mine_filter_video","mine_filter_thread","mine_filter_repost","mine_work_search","mine_work_audio","mine_avatar","mine_nickname","mine_scan","mine_privacy_icon","mine_certification");
    static final List<String> SETTINGS_KEYS=List.of("settings_account","settings_privacy","settings_notification","settings_general","settings_playback","settings_display","settings_network","settings_cache","settings_download","settings_recommend","settings_ads","settings_permissions","settings_blacklist","settings_feedback","settings_about","settings_update","settings_agreement","settings_privacy_policy","settings_personal_info","settings_third_party","settings_switch_account","settings_logout","settings_custom","settings_scan","settings_edit_profile","settings_dark_mode","settings_smooth","settings_elder","settings_font","settings_gold","settings_teen","settings_default_page","settings_article_scroll","settings_reading_mode","settings_audio","settings_continuous_play","settings_notification_config","settings_website","settings_safe_browser","settings_sound","settings_back_refresh","settings_cover","settings_screenshot_share","settings_watermark","settings_quick_comment","settings_discussion","settings_emoji","settings_playlet_entry","settings_refresh_button","settings_refresh_list","settings_list_comment","settings_resident_notification","settings_favorite_repost","settings_app_recommend","settings_network_debug","settings_engineering","settings_upload_log");
    private static final Map<String,String> MINE=Map.ofEntries(
        Map.entry("发布","mine_publish"),
        Map.entry("添加好友","mine_add_friend"),
        Map.entry("找好友","mine_add_friend"),
        Map.entry("访客","mine_visitors"),
        Map.entry("主页访客","mine_visitors"),
        Map.entry("访问记录","mine_visitors"),
        Map.entry("分享主页","mine_share_profile"),
        Map.entry("分享个人主页","mine_share_profile"),
        Map.entry("编辑资料","mine_edit_profile"),
        Map.entry("编辑个人资料","mine_edit_profile"),
        Map.entry("关注","mine_follow_count"),
        Map.entry("粉丝","mine_fan_count"),
        Map.entry("获赞","mine_like_count"),
        Map.entry("申请认证","mine_medals"),
        Map.entry("我的勋章","mine_medals"),
        Map.entry("已获得勋章","mine_medals"),
        Map.entry("展开","mine_expand_profile"),
        Map.entry("收起","mine_expand_profile"),
        Map.entry("购物/订单","mine_orders"),
        Map.entry("购物／订单","mine_orders"),
        Map.entry("购物订单","mine_orders"),
        Map.entry("我的订单","mine_orders"),
        Map.entry("购物 / 订单","mine_orders"),
        Map.entry("消息私信","mine_messages"),
        Map.entry("消息/私信","mine_messages"),
        Map.entry("私信","mine_messages"),
        Map.entry("消息通知","mine_messages"),
        Map.entry("消息 私信","mine_messages"),
        Map.entry("评论","mine_comments"),
        Map.entry("我的评论","mine_comments"),
        Map.entry("创作中心","mine_creator"),
        Map.entry("创作者中心","mine_creator"),
        Map.entry("浏览历史","mine_history"),
        Map.entry("最近浏览","mine_history"),
        Map.entry("历史记录","mine_history"),
        Map.entry("任务","mine_tasks"),
        Map.entry("任务中心","mine_tasks"),
        Map.entry("书架","mine_bookshelf"),
        Map.entry("我的书架","mine_bookshelf"),
        Map.entry("全部功能","mine_all_functions"),
        Map.entry("更多功能","mine_all_functions"),
        Map.entry("头条聊天室","mine_chatroom"),
        Map.entry("头条聊天室 >","mine_chatroom"),
        Map.entry("头条聊天室 ›","mine_chatroom"),
        Map.entry("头条聊天室 正在热聊中>","mine_chatroom"),
        Map.entry("作品","mine_works"),
        Map.entry("收藏","mine_favorites"),
        Map.entry("赞过","mine_liked"),
        Map.entry("草稿","mine_drafts"),
        Map.entry("全部","mine_filter_all"),
        Map.entry("相册","mine_filter_album"),
        Map.entry("视频","mine_filter_video"),
        Map.entry("微头条","mine_filter_thread"),
        Map.entry("转发","mine_filter_repost"),
        Map.entry("搜索作品","mine_work_search"),
        Map.entry("作品搜索","mine_work_search"),
        Map.entry("听作品","mine_work_audio"),
        Map.entry("听读作品","mine_work_audio"));
    private static final Map<String,String> SETTINGS=Map.ofEntries(
        Map.entry("账号与安全","settings_account"),
        Map.entry("帐号与安全","settings_account"),
        Map.entry("账号安全","settings_account"),
        Map.entry("帐号安全","settings_account"),
        Map.entry("账号管理","settings_account"),
        Map.entry("隐私设置","settings_privacy"),
        Map.entry("隐私","settings_privacy"),
        Map.entry("消息通知","settings_notification"),
        Map.entry("通知设置","settings_notification"),
        Map.entry("消息通知设置","settings_notification"),
        Map.entry("推送通知","settings_notification"),
        Map.entry("通用设置","settings_general"),
        Map.entry("通用","settings_general"),
        Map.entry("播放设置","settings_playback"),
        Map.entry("视频播放设置","settings_playback"),
        Map.entry("显示设置","settings_display"),
        Map.entry("字体大小","settings_display"),
        Map.entry("字体设置","settings_display"),
        Map.entry("深色模式","settings_display"),
        Map.entry("夜间模式","settings_display"),
        Map.entry("网络设置","settings_network"),
        Map.entry("流量设置","settings_network"),
        Map.entry("非Wi-Fi环境","settings_network"),
        Map.entry("非WiFi网络","settings_network"),
        Map.entry("清理缓存","settings_cache"),
        Map.entry("清除缓存","settings_cache"),
        Map.entry("存储空间","settings_cache"),
        Map.entry("下载设置","settings_download"),
        Map.entry("离线下载","settings_download"),
        Map.entry("推荐设置","settings_recommend"),
        Map.entry("个性化推荐","settings_recommend"),
        Map.entry("个性化推荐设置","settings_recommend"),
        Map.entry("内容偏好","settings_recommend"),
        Map.entry("广告设置","settings_ads"),
        Map.entry("个性化广告","settings_ads"),
        Map.entry("个性化广告设置","settings_ads"),
        Map.entry("权限管理","settings_permissions"),
        Map.entry("系统权限管理","settings_permissions"),
        Map.entry("个人信息权限管理","settings_permissions"),
        Map.entry("黑名单","settings_blacklist"),
        Map.entry("黑名单管理","settings_blacklist"),
        Map.entry("反馈与帮助","settings_feedback"),
        Map.entry("帮助与反馈","settings_feedback"),
        Map.entry("意见反馈","settings_feedback"),
        Map.entry("客服与帮助","settings_feedback"),
        Map.entry("关于头条","settings_about"),
        Map.entry("关于今日头条","settings_about"),
        Map.entry("关于我们","settings_about"),
        Map.entry("检查更新","settings_update"),
        Map.entry("版本更新","settings_update"),
        Map.entry("用户协议","settings_agreement"),
        Map.entry("服务协议","settings_agreement"),
        Map.entry("用户服务协议","settings_agreement"),
        Map.entry("隐私政策","settings_privacy_policy"),
        Map.entry("隐私协议","settings_privacy_policy"),
        Map.entry("个人信息收集清单","settings_personal_info"),
        Map.entry("个人信息清单","settings_personal_info"),
        Map.entry("第三方信息共享清单","settings_third_party"),
        Map.entry("第三方共享清单","settings_third_party"),
        Map.entry("切换账号","settings_switch_account"),
        Map.entry("切换帐号","settings_switch_account"),
        Map.entry("退出登录","settings_logout"),
        Map.entry("退出账号","settings_logout"),
        Map.entry("退出帐号","settings_logout"));
    static final Set<String> MINE_MARKERS=Set.of("购物/订单","购物／订单","消息私信","创作中心","浏览历史","全部功能","草稿","赞过");
    static final Set<String> SETTING_TITLES=Set.of("设置","系统设置","账号与安全","帐号与安全","隐私设置","通用设置","消息通知设置","播放设置","推荐设置","广告设置","权限管理","下载设置");
    static String normalize(CharSequence text){return text==null?"":text.toString().trim().replaceAll("\\s+"," ");}
    static String mine(String text){
        String direct=MINE.get(text);if(direct!=null)return direct;
        if(MineChatroomRules.matches(text))return "mine_chatroom";
        if(text.matches("[0-9.,万亿wW+ ]{1,20}关注"))return "mine_follow_count";
        if(text.matches("[0-9.,万亿wW+ ]{1,20}粉丝"))return "mine_fan_count";
        if(text.matches("[0-9.,万亿wW+ ]{1,20}获赞"))return "mine_like_count";
        if(text.matches("已获得[0-9]+枚勋章"))return "mine_medals";
        return null;
    }
    static String settings(String text,Set<String> custom){
        if(text.isEmpty()||SETTING_TITLES.contains(text)&&!SETTINGS.containsKey(text)||Set.of("返回","关闭","保存","确定","取消","Y头条","YToutiao","模块设置","设置").contains(text))return null;
        String key=SETTINGS.get(text);if(key!=null)return key;
        return text.length()<=48&&custom.contains(text)?"settings_custom":null;
    }
    static boolean selection(String k){return Set.of("mine_works","mine_favorites","mine_liked","mine_drafts","mine_filter_all","mine_filter_album","mine_filter_video","mine_filter_thread","mine_filter_repost").contains(k);}
}
