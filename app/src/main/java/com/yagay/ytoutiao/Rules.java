package com.yagay.ytoutiao;
import java.util.*;
import java.util.function.Predicate;

final class Rules {
    static final String GROUP="ytoutiao";
    static final String[] FLAGS={"enabled","feed_ads","live","video","wenda","keywords_enabled","authors_enabled","allow_empty","article_ads","tabs_enabled","diagnostics","splash_ads","video_ads","series","novel","short_video","drama","red_packet","follow_cards","channels_enabled","read_select","commerce_cards","auto_repair","search_ads","ad_autoplay","search_autoplay","background_play","mine_mall","mine_coin","mine_banner","mine_brand","mine_carousel","mine_ai","mine_audio","mine_live","mine_playlet","products","author_ids_enabled","read_comment_select","channel_sort","article_related","video_related_ads","video_related_live","default_speed_enabled","video_no_auto_next","search_web_ads","search_web_select","gesture_speed","gesture_half_progress","window_all_pages","system_media","background_avoid_technical_pause"};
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
        for(T element:original) if(!drop.test(element)) kept.add(element);
        if(kept.size()==original.size() || (kept.isEmpty() && !allowEmpty)) return original;
        return kept;
    }
}
