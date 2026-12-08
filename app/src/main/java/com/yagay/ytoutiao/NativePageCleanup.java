package com.yagay.ytoutiao;
import android.app.Activity;
import android.view.View;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.*;

/** Native fields and layout IDs verified in official 17.6.9 APK. */
final class NativePageCleanup {
    static final String SETTINGS="com.ss.android.mine.BaseSettingActivity";
    static final String PROFILE="com.bytedance.minepage.page.profile.view.MinePageProfileBlockView";
    static final String BAR="com.bytedance.minepage.page.profile.view.MinePageTopBarWrapper";
    static final String INNER_BAR="com.bytedance.minepage.page.profile.view.MinePageTopBar";
    static final String ITEM="com.bytedance.minepage.model.mine.ItemBean";
    static final Set<String> MINE_KEYS=Set.of("mine_publish","mine_add_friend","mine_visitors","mine_share_profile","mine_edit_profile","mine_follow_count","mine_fan_count","mine_like_count","mine_medals","mine_expand_profile","mine_avatar","mine_nickname","mine_scan","mine_privacy_icon","mine_certification");
    static final Set<String> SETTING_KEYS=Set.of("settings_scan","settings_edit_profile","settings_account","settings_privacy","settings_display","settings_dark_mode","settings_smooth","settings_elder","settings_font","settings_gold","settings_teen","settings_default_page","settings_article_scroll","settings_reading_mode","settings_cache","settings_audio","settings_playback","settings_continuous_play","settings_notification","settings_notification_config","settings_website","settings_safe_browser","settings_sound","settings_back_refresh","settings_cover","settings_screenshot_share","settings_watermark","settings_quick_comment","settings_discussion","settings_emoji","settings_playlet_entry","settings_privacy_policy","settings_personal_info","settings_third_party","settings_update","settings_about","settings_feedback","settings_refresh_button","settings_refresh_list","settings_list_comment","settings_resident_notification","settings_favorite_repost","settings_app_recommend","settings_network_debug","settings_engineering","settings_logout","settings_upload_log");
    record Row(String key,int id,String entry){}
    static final List<Row> ROWS=List.of(
        new Row("settings_scan",0x7f0e2f37,"o6c"),
        new Row("settings_edit_profile",0x7f0e2edf,"gjj"),
        new Row("settings_account",0x7f0e2eb1,"gic"),
        new Row("settings_privacy",0x7f0e2f1e,"gl0"),
        new Row("settings_display",0x7f0e3970,"i7g"),
        new Row("settings_dark_mode",0x7f0e38fc,"i4i"),
        new Row("settings_smooth",0x7f0e31c3,"h15"),
        new Row("settings_elder",0x7f0e2e49,"gg_"),
        new Row("settings_font",0x7f0e49b6,"kuw"),
        new Row("settings_gold",0x7f0e49b8,"qb0"),
        new Row("settings_teen",0x7f0e49e5,"o8i"),
        new Row("settings_default_page",0x7f0e49e1,"kvh"),
        new Row("settings_article_scroll",0x7f0e4fb6,"lt1"),
        new Row("settings_reading_mode",0x7f0e436f,"jtb"),
        new Row("settings_smooth",0x7f0e36db,"hsu"),
        new Row("settings_cache",0x7f0e0616,"d0p"),
        new Row("settings_audio",0x7f0e0d56,"bd9"),
        new Row("settings_playback",0x7f0e38b1,"i2o"),
        new Row("settings_continuous_play",0x7f0e0dee,"bfr"),
        new Row("settings_notification",0x7f0e3a1c,"iab"),
        new Row("settings_notification_config",0x7f0e3a15,"ia5"),
        new Row("settings_website",0x7f0e5cd6,"nxq"),
        new Row("settings_safe_browser",0x7f0e4730,"ke7"),
        new Row("settings_sound",0x7f0e2361,"es4"),
        new Row("settings_back_refresh",0x7f0e0e3b,"bh5"),
        new Row("settings_cover",0x7f0e4c78,"l__"),
        new Row("settings_screenshot_share",0x7f0e1267,"c3r"),
        new Row("settings_watermark",0x7f0e5ca9,"nvk"),
        new Row("settings_quick_comment",0x7f0e198d,"d8q"),
        new Row("settings_discussion",0x7f0e1998,"pw_"),
        new Row("settings_emoji",0x7f0e195a,"qdm"),
        new Row("settings_playlet_entry",0x7f0e3656,"ome"),
        new Row("settings_privacy_policy",0x7f0e40d7,"jcf"),
        new Row("settings_personal_info",0x7f0e2ac2,"fx4"),
        new Row("settings_third_party",0x7f0e40f8,"jda"),
        new Row("settings_update",0x7f0e5855,"n6h"),
        new Row("settings_about",0x7f0e0753,"adg"),
        new Row("settings_feedback",0x7f0e46c6,"kbt"),
        new Row("settings_refresh_button",0x7f0e449d,"k0h"),
        new Row("settings_refresh_list",0x7f0e49dc,"kvd"),
        new Row("settings_list_comment",0x7f0e49c6,"kv0"),
        new Row("settings_resident_notification",0x7f0e2e0e,"gel"),
        new Row("settings_favorite_repost",0x7f0e4a33,"kxa"),
        new Row("settings_app_recommend",0x7f0e4432,"jxl"),
        new Row("settings_network_debug",0x7f0e4e27,"liz"),
        new Row("settings_engineering",0x7f0e420c,"jjy"),
        new Row("settings_logout",0x7f0e32e7,"h7l"),
        new Row("settings_upload_log",0x7f0e5874,"n7f"));
    private final Predicate<String> enabled;
    private final BiConsumer<String,String> event;
    private final Consumer<String> observed;
    private final Map<View,Owned> owned=new WeakHashMap<>();
    private final Map<View,String> seen=new WeakHashMap<>();
    private record Owned(String key,int visibility){}
    NativePageCleanup(Predicate<String> enabled,BiConsumer<String,String> event,Consumer<String> observed){
        this.enabled=enabled;this.event=event;this.observed=observed;
    }
    static Object field(Object owner,String name){
        if(owner==null)return null;
        for(Class<?> c=owner.getClass();c!=null;c=c.getSuperclass())try{
            Field f=c.getDeclaredField(name);f.setAccessible(true);return f.get(owner);
        }catch(NoSuchFieldException ignored){}catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
        return null;
    }
    static boolean owner(Object o,String name){if(o==null)return false;for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass())if(c.getName().equals(name))return true;return false;}
    static boolean selfProfile(View v){return owner(v,PROFILE)&&Boolean.TRUE.equals(field(v,"isSelfMode"))&&Boolean.TRUE.equals(field(v,"isTabModel"));}
    static boolean selfBar(View v){return (owner(v,BAR)||owner(v,INNER_BAR))&&Boolean.TRUE.equals(field(v,"isSelfStyle"))&&Boolean.TRUE.equals(field(v,"isTabMode"));}
    private void apply(String key,View v,Set<View> valid){
        if(v==null)return;
        if(!key.equals(seen.put(v,key)))observed.accept(key);
        if(!enabled.test(key))return;
        Owned o=owned.get(v);
        if(o!=null&&!o.key().equals(key))return;
        valid.add(v);
        if(v.getVisibility()==View.VISIBLE){
            if(o==null)owned.put(v,new Owned(key,View.VISIBLE));
            v.setVisibility(View.GONE);event(key+":hidden","APK-native view");
        }
    }
    private void fields(Object o,String key,Set<View> valid,String...names){for(String n:names){Object v=field(o,n);if(v instanceof View view)apply(key,view,valid);}}
    void mine(List<View> nodes){
        Set<View> valid=Collections.newSetFromMap(new IdentityHashMap<>());
        for(View v:nodes){
            if(selfProfile(v)){
                fields(v,"mine_avatar",valid,"userAvatarContainer");
                fields(v,"mine_nickname",valid,"userNameView","userSexIcon");
                fields(v,"mine_edit_profile",valid,"editProfileView","editProfileTextView");
                fields(v,"mine_follow_count",valid,"followingContainer");
                fields(v,"mine_fan_count",valid,"fansContainer");
                fields(v,"mine_like_count",valid,"diggContainer");
                fields(v,"mine_medals",valid,"starInfoContainer","authListContainer");
                fields(v,"mine_certification",valid,"applyForAuthContainer");
                fields(v,"mine_expand_profile",valid,"foldLayout");
            }else if(selfBar(v)){
                fields(v,"mine_publish",valid,"leftPublishContainer","leftExpandPublishContainer","publishBtn");
                fields(v,"mine_add_friend",valid,"addFriendBtn");
                fields(v,"mine_visitors",valid,"visitorContainer","visitorBtn");
                fields(v,"mine_share_profile",valid,"shareBtn");
                fields(v,"mine_scan",valid,"scanBtn");
                fields(v,"mine_privacy_icon",valid,"privacyBtn");
                // Combined scan/add-friend button is not identified by field name alone.
            }
        }
        finish(valid);
    }
    boolean settings(Activity a,View root){
        if(!owner(a,SETTINGS))return false;
        try{
            String version=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;
            if(!"17.6.9".equals(version))return false;
            View page=root.findViewById(0x7f0e141f);
            if(page==null||!"cyt".equals(page.getResources().getResourceEntryName(page.getId())))return false;
            if(page.findViewById(0x7f0e46d3)==null||page.findViewById(0x7f0e2f3a)==null)return false;
            Set<View> valid=Collections.newSetFromMap(new IdentityHashMap<>());
            for(Row row:ROWS){
                View v=page.findViewById(row.id());
                if(v!=null&&row.entry().equals(v.getResources().getResourceEntryName(v.getId())))apply(row.key(),v,valid);
            }
            finish(valid);return true;
        }catch(Exception|LinkageError e){event("page-cleanup:native-error",e.getClass().getSimpleName());return false;}
    }
    static String itemRole(Object model){
        if(model==null||!model.getClass().getName().equals(ITEM))return null;
        Object text=field(model,"itemText");
        if(!(text instanceof String s))return null;
        String k=PageCleanupRules.mine(PageCleanupRules.normalize(s));
        return k!=null&&Set.of("mine_orders","mine_messages","mine_comments","mine_creator","mine_history","mine_tasks","mine_bookshelf","mine_all_functions","mine_chatroom").contains(k)?k:null;
    }
    private void finish(Set<View> valid){for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();if(!valid.contains(e.getKey())){restore(e.getKey(),e.getValue());it.remove();}}}
    private static void restore(View v,Owned o){if(v!=null&&v.getVisibility()==View.GONE)v.setVisibility(o.visibility());}
    void restoreDisabled(){for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();if(!enabled.test(e.getValue().key())){restore(e.getKey(),e.getValue());it.remove();}}}
    void restoreAll(){owned.forEach(NativePageCleanup::restore);owned.clear();seen.clear();}
}
