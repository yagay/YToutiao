package com.yagay.ytoutiao;

import java.util.*;

/** Static, APK-verified role catalog. No matching arbitrary class names, titles or user data. */
final class ExtraCleanupCatalog {
    static final Set<String> FEED_KEYS=Set.of("feed_top_banner","feed_concern_banner","feed_hotboard","feed_topic_group","feed_microgame","feed_video_banner","feed_ai_subscribe","feed_pic_guide");
    static final Set<String> KEYS=Set.of("home_gpt_entrance","home_message_bubble","home_lynx_popup","mine_empty_forums","feed_top_banner","feed_concern_banner","feed_hotboard","feed_topic_group","feed_microgame","feed_video_banner","feed_ai_subscribe","feed_pic_guide","home_promotion","home_holiday","home_tips","home_redtip","home_widget_guide","home_exit_guide","comment_survey","comment_banner","comment_related","comment_search_words","comment_ai","video_survey","video_mall_insert","video_related","video_slide_guide","search_guess","search_guide","search_feed_hint","mine_visitor_guide");
    static final Map<String,String> MODELS=Map.ofEntries(
        Map.entry("com.ss.android.article.base.feature.feed.provider.TopBannerCellProvider$TopBannerCell","feed_top_banner"),
        Map.entry("com.bytedance.ugc.ugcdockers.provider.ConcernItemBannerCellProvider$ConcernItemBannerCell","feed_concern_banner"),
        Map.entry("com.bytedance.ugc.ugcapi.model.feed.hotboard.HotBoardEntranceCell","feed_hotboard"),
        Map.entry("com.bytedance.ugc.ugcdockers.cell.DynamicHotBoardEntranceCell","feed_hotboard"),
        Map.entry("com.bytedance.ugc.hot.board.card.docker.HotBoardCardCell","feed_hotboard"),
        Map.entry("com.bytedance.ugc.hot.board.banner.docker.HotBoardBannerCell","feed_hotboard"),
        Map.entry("com.bytedance.ugc.ugcdockers.provider.HotTopicGroupProvider$HotTopicGroupCell","feed_topic_group"),
        Map.entry("com.ss.android.article.base.feature.feed.recommend.microgame.MicroGameStreamCard","feed_microgame"),
        Map.entry("com.bytedance.smallvideo.feed.TiktokPartyBannerCell","feed_video_banner"),
        Map.entry("com.bytedance.gpt.subscribe.feed.cell.AISubscribeTagCell","feed_ai_subscribe"),
        Map.entry("com.bytedance.article.common.model.feed.UgcVideoPicGuideFlowCell","feed_pic_guide"),
        Map.entry("com.bytedance.ugc.ugcdockers.provider.NewRecommendUserCellProvider$NewRecommendUserCell","follow_cards"),
        Map.entry("com.ss.android.article.base.feature.feed.provider.AppAdCellProvider$AppAdCell","feed_ads"),
        Map.entry("com.ss.android.ad.cell.DynamicCombinedAdCell","feed_ads"));
    static String modelRole(Class<?> type){
        for(Class<?> c=type;c!=null&&c!=Object.class;c=c.getSuperclass()){
            String k=MODELS.get(c.getName());if(k!=null)return k;
        }
        return null;
    }
    static boolean adRole(String role){return "feed_ads".equals(role)||"video_ads".equals(role);}
    static String popupRole(Class<?> type){
        for(Class<?> c=type;c!=null&&c!=Object.class;c=c.getSuperclass()){
            String name=c.getName();
            if(name.equals("com.ss.android.article.base.feature.ugc.msgbubble.MsgBubbleHolderAgent$MessageBubbleRqst"))return "home_message_bubble";
            if(name.equals("com.android.bytedance.homepage.searchbar.helper.SearchWidgetGuidedDialogAgent$GuidedDialogRqst"))return "home_widget_guide";
            if(name.equals("com.bytedance.minepage.page.profile.view.ProfileVisitorGuideRequest"))return "mine_visitor_guide";
        }
        return null;
    }
    static final String LYNX_REQUEST="com.ss.android.template.lynx.handler.LynxPopupUriHandler$LynxPopupSubWindowRqst";
    static boolean validPopupId(String id){return id!=null&&id.matches("[A-Za-z0-9][A-Za-z0-9_.:-]{0,95}")&&!id.contains("://");}
    static boolean popupSelected(String id,Set<String> selected){return validPopupId(id)&&selected.contains(id);}
}
