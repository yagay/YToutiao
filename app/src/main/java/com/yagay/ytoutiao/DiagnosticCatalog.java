package com.yagay.ytoutiao;
import java.util.*;
final class DiagnosticCatalog {
    static final Set<String> POLICIES=Set.of("enabled","diagnostics","auto_repair","allow_empty","ads_master");
    static final List<String> FEED=List.of("feed_top_banner","feed_concern_banner","feed_hotboard","feed_topic_group","feed_microgame","feed_video_banner","feed_ai_subscribe","feed_pic_guide","feed_ads","video_ads","live","video","wenda","series","novel","short_video","drama","red_packet","follow_cards","commerce_cards","products","keywords_enabled","authors_enabled","author_ids_enabled","allow_empty");
    static List<String> features(String route){
        String key=route.split(":",2)[0];if(ExtraCleanupCatalog.KEYS.contains(key))return List.of(key);
        if(route.equals("extra:popup-gate")||route.startsWith("extra:popup-manager:")||route.startsWith("extra:popup-queue:"))return List.of("home_widget_guide","mine_visitor_guide","home_message_bubble","home_lynx_popup");
        if(route.startsWith("mine:carousel-"))return List.of("mine_chatroom","mine_carousel");
        if(route.startsWith("mine:chatroom-"))return List.of("mine_chatroom");
        if(route.startsWith("mine:shortcut-section:")||route.startsWith("mine:shortcut-enter:")||route.equals("mine:shortcut-coin-refresh"))return List.copyOf(MineShortcutRules.KEYS);
        if(route.equals("scan:settings-context"))return PageCleanupRules.SETTINGS_KEYS;
        if(route.startsWith("mine:scope:")||route.startsWith("mine:view-created:")||route.startsWith("mine:resume:")||route.startsWith("mine:destroy:")||route.equals("mine:profile-bind")||route.startsWith("mine:bar-bind:"))return PageCleanupRules.MINE_KEYS;
        if(route.equals("scan:context")){List<String> keys=new ArrayList<>(PageCleanupRules.MINE_KEYS);keys.addAll(PageCleanupRules.SETTINGS_KEYS);return keys;}
        if(route.startsWith("feed:")||route.startsWith("video:response:")||route.equals("video:feed-scope"))return FEED;
        if(route.startsWith("settings_")||route.startsWith("mine_")||route.startsWith("article_related:")||route.startsWith("video_related_"))return List.of(route.split(":",2)[0]);
        if(route.startsWith("detail:"))return List.of("article_ads");
        if(route.startsWith("splash"))return List.of("splash_ads");
        if(route.startsWith("search-web:"))return List.of("search_web_ads","search_web_select");
        if(route.startsWith("search:banner")||route.startsWith("search:topbar")||route.startsWith("search:word-ad"))return List.of("search_ads");
        if(route.equals("ads:feed-autoplay"))return List.of("ad_autoplay");
        if(route.equals("search:autoplay"))return List.of("search_autoplay");
        if(route.startsWith("tabs"))return List.of("tabs_enabled");
        if(route.startsWith("channels")||route.startsWith("channel:"))return List.of("channels_enabled","channel_sort");
        if(route.startsWith("article-web:"))return List.of("read_select");
        if(route.startsWith("comment:"))return List.of("read_comment_select");
        if(route.startsWith("video-related:"))return List.of("video_related_ads");
        if(route.startsWith("media:"))return List.of("system_media");
        if(route.startsWith("background:native-pause")||route.startsWith("background:technical-pause"))return List.of("background_avoid_technical_pause");
        if(route.startsWith("background:"))return List.of("background_play");
        if(route.startsWith("window:"))return List.of("window_all_pages");
        if(route.startsWith("gesture:half"))return List.of("gesture_half_progress");
        if(route.startsWith("gesture:"))return List.of("gesture_speed");
        if(route.startsWith("video:speed")||route.equals("video:prepare-speed")||route.equals("video:release"))return List.of("default_speed_enabled");
        if(route.equals("video:auto-next"))return List.of("video_no_auto_next");
        if(route.startsWith("video:ad-observe"))return List.of("video_ads");
        return List.of();
    }
    static String state(boolean config,boolean master,boolean policy,long registered,long missing,long hits,long evidence,long errors,long isolated){
        return com.yagay.hook.CommonFeatureDiagnostics.state(config,master,policy,registered,missing,hits,evidence,errors,isolated);
    }
    static String effectFeature(String id){
        if(id.equals("detail:hidden"))return "article_ads";
        if(id.equals("splash:hide"))return "splash_ads";
        if(id.equals("article-web:style"))return "read_select";
        if(id.equals("comment:selection"))return "read_comment_select";
        if(id.equals("search-web:matched"))return "search_web_ads";
        if(id.equals("video:speed-applied"))return "default_speed_enabled";
        if(id.equals("video-related:blocked"))return "video_related_ads";
        if(id.endsWith(":hidden")&&features(id).size()==1)return features(id).get(0);
        return null;
    }
}
