package com.yagay.ytoutiao;
import java.util.*;
import java.util.function.Predicate;

final class Rules {
    static final String GROUP="ytoutiao";
    static final String[] FLAGS={"home_gpt_entrance","home_message_bubble","home_lynx_popup","mine_empty_forums","feed_top_banner","feed_concern_banner","feed_hotboard","feed_topic_group","feed_microgame","feed_video_banner","feed_ai_subscribe","feed_pic_guide","home_promotion","home_holiday","home_tips","home_redtip","home_widget_guide","home_exit_guide","comment_survey","comment_banner","comment_related","comment_search_words","comment_ai","video_survey","video_mall_insert","video_related","video_slide_guide","search_guess","search_guide","search_feed_hint","mine_visitor_guide","enabled","feed_ads","live","video","wenda","keywords_enabled","authors_enabled","allow_empty","article_ads","tabs_enabled","diagnostics","splash_ads","video_ads","series","novel","short_video","drama","red_packet","follow_cards","channels_enabled","read_select","commerce_cards","auto_repair","search_ads","ad_autoplay","search_autoplay","background_play","mine_mall","mine_coin","mine_banner","mine_brand","mine_carousel","mine_ai","mine_audio","mine_live","mine_playlet","products","author_ids_enabled","read_comment_select","channel_sort","article_related","video_related_ads","video_related_live","default_speed_enabled","video_no_auto_next","search_web_ads","search_web_select","gesture_speed","gesture_half_progress","window_all_pages","system_media","background_avoid_technical_pause","ads_master","mine_publish","mine_add_friend","mine_visitors","mine_share_profile","mine_edit_profile","mine_follow_count","mine_fan_count","mine_like_count","mine_medals","mine_expand_profile","mine_orders","mine_messages","mine_comments","mine_creator","mine_history","mine_tasks","mine_bookshelf","mine_all_functions","mine_chatroom","mine_games","mine_works","mine_favorites","mine_liked","mine_drafts","mine_filter_all","mine_filter_album","mine_filter_video","mine_filter_thread","mine_filter_repost","mine_work_search","mine_work_audio","settings_account","settings_privacy","settings_notification","settings_general","settings_playback","settings_display","settings_network","settings_cache","settings_download","settings_recommend","settings_ads","settings_permissions","settings_blacklist","settings_feedback","settings_about","settings_update","settings_agreement","settings_privacy_policy","settings_personal_info","settings_third_party","settings_switch_account","settings_logout","settings_custom","mine_avatar","mine_nickname","mine_scan","mine_privacy_icon","mine_certification","settings_scan","settings_edit_profile","settings_dark_mode","settings_smooth","settings_elder","settings_font","settings_gold","settings_teen","settings_default_page","settings_article_scroll","settings_reading_mode","settings_audio","settings_continuous_play","settings_notification_config","settings_website","settings_safe_browser","settings_sound","settings_back_refresh","settings_cover","settings_screenshot_share","settings_watermark","settings_quick_comment","settings_discussion","settings_emoji","settings_playlet_entry","settings_refresh_button","settings_refresh_list","settings_list_comment","settings_resident_notification","settings_favorite_repost","settings_app_recommend","settings_network_debug","settings_engineering","settings_upload_log"};
    // Default-on policy preserves the behaviour of already saved individual ad flags.
    static boolean defaultFlag(String key){return "ads_master".equals(key);}
    static final Set<String> AD_FLAGS=Set.of("feed_ads","video_ads","splash_ads","article_ads","search_ads","search_web_ads","ad_autoplay","video_related_ads");
    static boolean effectiveFlag(String key,boolean master,boolean configured,boolean adsMaster){
        return master&&configured&&(!AD_FLAGS.contains(key)||adsMaster);
    }
    static final Set<String> TEXT_KEYS=Set.of("home_popup_ids","keywords","authors","author_ids","tabs","channels","channel_order","search_selectors","default_speed","settings_custom_labels");
    static String defaultText(String key){return "default_speed".equals(key)?"1.0":"";}
    record Item(boolean recognized, boolean ad, boolean live, boolean video, boolean wenda, String title, String author, Set<String> types, String authorId) {
        Item(boolean recognized,boolean ad,boolean live,boolean video,boolean wenda,String title,String author){this(recognized,ad,live,video,wenda,title,author,Set.of(),"");}
    }
    record Config(boolean enabled, boolean ads, boolean live, boolean video, boolean wenda, String keywords, String authors, boolean allowEmpty) {
        boolean matches(Item i) {
            if (!enabled || !i.recognized()) return false;
            return (ads && i.ad()) || (live && i.live()) || (video && i.video()) ||
                (wenda && i.wenda()) || contains(i.title(),keywords) || contains(i.author(),authors);
        }
    }
    static final Set<String> CONTENT_TYPES=Set.of("feed_top_banner","feed_concern_banner","feed_hotboard","feed_topic_group","feed_microgame","feed_video_banner","feed_ai_subscribe","feed_pic_guide","video_ads","live","series","novel","short_video","drama","red_packet","follow_cards","commerce_cards","products");
    record Snapshot(Config config,Set<String> contentTypes,Set<String> authorIds,Set<String> keywords,Set<String> authors){
        boolean active(){return config.enabled()&&(config.ads()||config.live()||config.video()||config.wenda()||!contentTypes.isEmpty()||!authorIds.isEmpty()||!keywords.isEmpty()||!authors.isEmpty());}
        Set<String> matchKeys(Item i){
            if(!active()||!i.recognized())return Set.of();
            Set<String> out=new LinkedHashSet<>();
            if(config.ads()&&i.ad())out.add("feed_ads");
            if(config.live()&&i.live())out.add("live");
            if(config.video()&&i.video())out.add("video");
            if(config.wenda()&&i.wenda())out.add("wenda");
            for(String type:i.types())if(contentTypes.contains(type))out.add(type);
            if(!i.authorId().isEmpty()&&authorIds.contains(i.authorId()))out.add("author_ids_enabled");
            if(containsCompiled(i.title(),keywords))out.add("keywords_enabled");
            if(containsCompiled(i.author(),authors))out.add("authors_enabled");
            return out;
        }
        boolean matches(Item i){
            if(!active()||!i.recognized())return false;
            return (config.ads()&&i.ad())||(config.live()&&i.live())||(config.video()&&i.video())||(config.wenda()&&i.wenda())||
              !Collections.disjoint(contentTypes,i.types())||(!i.authorId().isEmpty()&&authorIds.contains(i.authorId()))||
              containsCompiled(i.title(),keywords)||containsCompiled(i.author(),authors);
        }
    }
    static Set<String> folded(String text){
        LinkedHashSet<String> result=new LinkedHashSet<>();for(String line:lines(text))result.add(line.toLowerCase(Locale.ROOT));return Set.copyOf(result);
    }
    static boolean containsCompiled(String text,Set<String> terms){
        if(text==null||terms.isEmpty())return false;String v=text.toLowerCase(Locale.ROOT);
        for(String term:terms)if(v.contains(term))return true;return false;
    }
    static Set<String> lines(String text){Set<String> out=new LinkedHashSet<>();if(text!=null)for(String s:text.split("\\R"))if(!s.trim().isEmpty())out.add(s.trim());return out;}
    static boolean contains(String value,String lines) {
        if(value==null || lines==null) return false;
        String v=value.toLowerCase(Locale.ROOT);
        for(String line:lines.split("\\R")) {
            String k=line.trim().toLowerCase(Locale.ROOT);
            if(!k.isEmpty() && v.contains(k)) return true;
        }
        return false;
    }
    static <T> List<T> filtered(List<T> original,Predicate<T> drop,boolean allowEmpty) {
        if(original.isEmpty()) return original;
        ArrayList<T> kept=new ArrayList<>(original.size());
        for(T element:original) {
            // An unexpected model shape is not evidence that the item is unwanted.
            boolean remove;
            try{remove=drop.test(element);}catch(RuntimeException|LinkageError ex){remove=false;}
            if(!remove)kept.add(element);
        }
        if(kept.size()==original.size() || (kept.isEmpty() && !allowEmpty)) return original;
        return kept;
    }
}
