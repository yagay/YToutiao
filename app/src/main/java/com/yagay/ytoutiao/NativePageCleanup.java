package com.yagay.ytoutiao;
import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;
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
    record Row(String key,String entry,String title){}
    static final List<Row> ROWS=List.of(
        new Row("settings_scan","o6c","扫一扫"),
        new Row("settings_edit_profile","gjj","编辑资料"),
        new Row("settings_account","gic","账号与安全"),
        new Row("settings_privacy","gl0","隐私设置"),
        new Row("settings_display","i7g","夜间模式"),
        new Row("settings_dark_mode","i4i","深色模式"),
        new Row("settings_smooth","h15","流畅模式"),
        new Row("settings_elder","gg_","长辈模式"),
        new Row("settings_font","kuw","字体大小"),
        new Row("settings_gold","qb0","金币入口展示"),
        new Row("settings_teen","o8i","开启未成年人模式"),
        new Row("settings_default_page","kvh","默认页面"),
        new Row("settings_article_scroll","lt1","图文详情滑动方式"),
        new Row("settings_reading_mode","jtb","自动开启阅读模式"),
        new Row("settings_smooth","hsu","流畅模式"),
        new Row("settings_cache","d0p","清除缓存"),
        new Row("settings_audio","bd9","音频设置"),
        new Row("settings_playback","i2o","播放与网络设置"),
        new Row("settings_continuous_play","bfr","连续播放"),
        new Row("settings_notification","iab","推送通知"),
        new Row("settings_notification_config","ia5","推送通知设置"),
        new Row("settings_website","nxq","网站设置"),
        new Row("settings_safe_browser","ke7","安全浏览设置"),
        new Row("settings_sound","es4","提示音开关"),
        new Row("settings_back_refresh","bh5","点击返回键获取新资讯"),
        new Row("settings_cover","l__","头条封面"),
        new Row("settings_screenshot_share","c3r","截屏自动分享"),
        new Row("settings_watermark","nvk","作品配图自动添加水印"),
        new Row("settings_quick_comment","d8q","评论区显示一键发评"),
        new Row("settings_discussion","pw_","评论区推荐相关讨论"),
        new Row("settings_emoji","qdm","评论时自动匹配表情包"),
        new Row("settings_playlet_entry","ome","个人主页「短剧」入口"),
        new Row("settings_privacy_policy","jcf","隐私政策及简明版"),
        new Row("settings_personal_info","fx4","个人信息收集清单"),
        new Row("settings_third_party","jda","第三方信息共享清单"),
        new Row("settings_update","n6h","检查版本"),
        new Row("settings_about","adg","关于头条"),
        new Row("settings_feedback","kbt","用户反馈"),
        new Row("settings_refresh_button","k0h","列表页显示刷新按钮"),
        new Row("settings_refresh_list","kvd","列表页刷新"),
        new Row("settings_list_comment","kv0","列表页评论"),
        new Row("settings_resident_notification","gel","常驻通知栏"),
        new Row("settings_favorite_repost","kxa","收藏时转发"),
        new Row("settings_app_recommend","jxl","精彩应用推荐"),
        new Row("settings_network_debug","liz","启动网络调试"),
        new Row("settings_engineering","jjy","工程模式"),
        new Row("settings_logout","h7l","退出登录"),
        new Row("settings_upload_log","n7f","上传log"));
    // Native class roles present in the 17.6.9 APK. No generic card or label guessing.
    private static final String P="com.bytedance.minepage.page.profile.view.";
    static final Map<String,String> CARD_ROLES=Map.ofEntries(
        Map.entry(P+"MineMallContainerView","mine_mall"),
        Map.entry(P+"MinePageMallLoopDisplayView","mine_mall"),
        Map.entry("com.bytedance.live_ecommerce.tab.story.LiveStoryContainerView","mine_mall"),
        Map.entry(P+"MinePageLuckyCatContainerView","mine_coin"),
        Map.entry(P+"MinePageBannerView","mine_banner"),
        Map.entry(P+"operation.MinePageAutoBanner","mine_banner"),
        Map.entry("com.bytedance.minepage.v2.brand_ad.MineTabTopBrandAdView","mine_brand"),
        Map.entry("com.bytedance.minepage.v2.marketingcarousel.MarketingCarouselContainerView","mine_carousel"),
        Map.entry(P+"MineAiContainerView","mine_ai"),
        Map.entry(P+"MineAiBotsView","mine_ai"),
        Map.entry(P+"AudioProfileCardView","mine_audio"),
        Map.entry(P+"MinePageLiveView","mine_live"),
        Map.entry(P+"PlayletAlbumMinePageBanner","mine_playlet"));
    static String cardRole(View view){
        for(Class<?> c=view.getClass();c!=null;c=c.getSuperclass()){
            String key=CARD_ROLES.get(c.getName());if(key!=null)return key;
        }
        return null;
    }
    private final Predicate<String> enabled;
    private final Predicate<View> dedicated;
    private final BiConsumer<String,String> event;
    private final Consumer<String> observed;
    private final Map<View,Owned> owned=new WeakHashMap<>();
    private final Map<View,String> seen=new WeakHashMap<>();
    private final Map<View,Integer> decorations=new WeakHashMap<>();
    private record Owned(String key,int visibility){}
    private long revision;
    long revision(){return revision;}
    private void visibility(View v,int value){if(v!=null&&v.getVisibility()!=value){v.setVisibility(value);revision++;}}
    NativePageCleanup(Predicate<String> enabled,BiConsumer<String,String> event,Consumer<String> observed,Predicate<View> dedicated){
        this.dedicated=dedicated;this.enabled=enabled;this.event=event;this.observed=observed;
    }
    static Object field(Object owner,String name){return ReflectiveMembers.readField(owner,name);}
    static boolean owner(Object o,String name){if(o==null)return false;for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass())if(c.getName().equals(name))return true;return false;}
    static boolean selfProfile(View v){return owner(v,PROFILE)&&Boolean.TRUE.equals(field(v,"isSelfMode"))&&Boolean.TRUE.equals(field(v,"isTabModel"));}
    static boolean selfBar(View v){return (owner(v,BAR)||owner(v,INNER_BAR))&&Boolean.TRUE.equals(field(v,"isSelfStyle"))&&Boolean.TRUE.equals(field(v,"isTabMode"));}
    private final Map<View,String> dynamicRoots=new WeakHashMap<>();
    void registerDynamicRoot(String key,View v){
        if(v!=null&&Set.of("mine_games","mine_tasks").contains(key))dynamicRoots.put(v,key);
    }
    void forgetDynamicRoots(View root){
        for(View v:new ArrayList<>(dynamicRoots.keySet()))if(v==null||descendant(v,root)){
            if(v!=null){Owned old=owned.remove(v);if(old!=null)restore(v,old);}dynamicRoots.remove(v);
        }
    }
    private boolean active(String key){return "mine_carousel".equals(key)?MineChatroomRules.hideCarousel(enabled.test("mine_chatroom"),enabled.test("mine_carousel")):enabled.test(key);}
    private void apply(String key,View v,Set<View> valid){
        if(v==null)return;
        if(!key.equals(seen.put(v,key)))observed.accept(key);
        if(!active(key))return;
        Owned o=owned.get(v);
        if(o!=null&&!o.key().equals(key))return;
        valid.add(v);
        if(v.getVisibility()!=View.GONE){
            if(o==null)owned.put(v,new Owned(key,v.getVisibility()));
            visibility(v,View.GONE);event.accept(key+":hidden","APK-native view");if("mine_chatroom".equals(key))event.accept("mine:chatroom-native-view-hidden","native scoped view");
        }
    }
    private static boolean descendant(View child,View parent){
        for(View v=child;v!=null;v=v.getParent() instanceof View p?p:null)if(v==parent)return true;
        return false;
    }
    private void fields(Object o,String key,Set<View> valid,String...names){
        for(String n:names){Object v=field(o,n);if(v instanceof View view&&o instanceof View root&&view!=root&&descendant(view,root))apply(key,view,valid);}
    }
    void mine(List<View> nodes,View root){
        Set<View> valid=Collections.newSetFromMap(new IdentityHashMap<>());
        for(View v:nodes)applyMine(v,valid);
        finish(valid,root);
    }
    void bindMine(View v){applyMine(v,Collections.newSetFromMap(new IdentityHashMap<>()));}
    boolean dedicatedAncestor(View v){for(View p=v;p!=null;p=p.getParent() instanceof View parent?parent:null)if(dedicated.test(p))return true;return false;}
    private void applyMine(View v,Set<View> valid){
            if(dedicatedAncestor(v))return;
            String dynamic=dynamicRoots.get(v);if(dynamic!=null){apply(dynamic,v,valid);return;}
            String card=cardRole(v);
            if(card!=null){
                if("mine_carousel".equals(card))observed.accept("mine_chatroom");
                apply(card,v,valid);
            }
            else if(owner(v,MineShortcutCleanup.PREFIX+"WorksTabAuthorRightEmptyForumsView")){
                fields(v,enabled.test("mine_empty_forums")?"mine_empty_forums":"mine_tasks",valid,"postTaskContainer");
                fields(v,"mine_empty_forums",valid,"publishEmptyForumsTitle");
            }else if(owner(v,MineShortcutCleanup.PREFIX+"MinePageTopContainerView")){
                fields(v,"mine_tasks",valid,"postTaskContainer");
            }else if(owner(v,MineShortcutCleanup.COIN)){
                fields(v,"mine_coin",valid,"lynxRowContainer");
            }else if(selfProfile(v)){
                fields(v,"mine_avatar",valid,"userAvatarContainer");
                fields(v,"mine_nickname",valid,"userNameView","userSexIcon");
                fields(v,"mine_edit_profile",valid,"editProfileView","editProfileTextView");
                fields(v,"mine_follow_count",valid,"followingContainer");
                fields(v,"mine_fan_count",valid,"fansContainer");
                fields(v,"mine_like_count",valid,"diggContainer");
                fields(v,"mine_medals",valid,"starInfoContainer","authListContainer");
                fields(v,"mine_certification",valid,"applyForAuthContainer");
                fields(v,"mine_expand_profile",valid,"foldLayout");
            }else if(owner(v,"com.bytedance.minepage.page.profile.view.MineHotBoardBlockView")){
                apply("mine_chatroom",v,valid);
            }else if(selfBar(v)){
                fields(v,"mine_publish",valid,"leftPublishContainer","leftExpandPublishContainer","publishBtn");
                fields(v,"mine_add_friend",valid,"addFriendBtn");
                fields(v,"mine_visitors",valid,"visitorContainer","visitorBtn");
                fields(v,"mine_share_profile",valid,"shareBtn");
                fields(v,"mine_scan",valid,"scanBtn");
                fields(v,"mine_privacy_icon",valid,"privacyBtn");
                fields(v,"mine_coin",valid,"coinEntranceContainer");
                Object combined=field(v,"scanOrAddFriendBtn");
                if(combined instanceof View button&&descendant(button,v)){
                    String role=PageCleanupRules.mine(PageCleanupRules.normalize(button.getContentDescription()));
                    if("mine_scan".equals(role)||"mine_add_friend".equals(role))apply(role,button,valid);
                }
            }
    }
    static String settingRole(CharSequence text){
        String t=PageCleanupRules.normalize(text);String key=null;
        for(Row row:ROWS)if(!row.title().isEmpty()&&row.title().equals(t)){
            if(key!=null&&!key.equals(row.key()))return null;key=row.key();
        }
        return key!=null?key:PageCleanupRules.settings(t,Set.of());
    }
    private static List<View> tree(View root,int max){
        List<View> out=new ArrayList<>();ArrayDeque<View> queue=new ArrayDeque<>();queue.add(root);
        while(!queue.isEmpty()&&out.size()<max){
            View v=queue.removeFirst();out.add(v);
            if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount()&&queue.size()<max;i++)queue.addLast(g.getChildAt(i));
        }
        return out;
    }
    private static String rowRole(View root){
        Set<String> roles=new HashSet<>();
        for(View v:tree(root,160))if(v instanceof TextView t){String k=settingRole(t.getText());if(k!=null)roles.add(k);}
        return roles.size()==1?roles.iterator().next():null;
    }
    private static boolean named(View v,String entry){
        try{return v!=null&&v.getId()!=View.NO_ID&&entry.equals(v.getResources().getResourceEntryName(v.getId()));}catch(RuntimeException e){return false;}
    }
    private static boolean rowControl(View v){
        if(v.isClickable()&&v.isEnabled())return true;
        if(v instanceof ViewGroup)for(View child:tree(v,64))if(child!=v&&child.isClickable()&&child.isEnabled())return true;
        return false;
    }
    private static View dynamicRow(View label,View scroll,String key){
        View best=null;
        for(View v=label;v!=null&&v!=scroll;v=v.getParent() instanceof View p?p:null){
            if(!key.equals(rowRole(v)))break;
            if(v instanceof ViewGroup g&&g.getChildCount()>1&&rowControl(v)){best=v;break;}
            if(v==label&&v.isClickable())best=v;
        }
        return best;
    }
    private static View resourceView(View root,String entry){
        try{int id=root.getResources().getIdentifier(entry,"id",root.getContext().getPackageName());
            return id==0?null:root.findViewById(id);
        }catch(RuntimeException e){return null;}
    }
    private View resolveScroll(View root){
        View exact=resourceView(root,"kc4");
        if(exact instanceof ScrollView&&named(exact,"kc4")&&named(resourceView(root,"glm"),"glm"))return exact;
        // Cross-version discovery: one scroll container with several independent known settings roles.
        View found=null;
        for(View v:tree(root,1800))if(v instanceof ScrollView){
            Set<String> roles=new HashSet<>();
            for(View c:tree(v,1200))if(c instanceof TextView t){String k=settingRole(t.getText());if(k!=null)roles.add(k);}
            if(roles.size()>=4){if(found!=null)return null;found=v;}
        }
        return found;
    }
    boolean settings(Activity a,View root,Set<String> custom){
        if(!owner(a,SETTINGS))return false;
        try{
            View scroll=resolveScroll(root);if(scroll==null)return false;
            Set<View> valid=Collections.newSetFromMap(new IdentityHashMap<>());
            Set<View> identified=Collections.newSetFromMap(new IdentityHashMap<>());
            // Current APK entry name plus exact semantic title; resource IDs are resolved at runtime.
            for(Row row:ROWS){
                View v=resourceView(scroll,row.entry());
                if(named(v,row.entry())&&row.key().equals(rowRole(v))){
                    identified.add(v);apply(row.key(),v,valid);
                }
            }
            Map<String,List<View>> candidates=new LinkedHashMap<>();
            for(View label:tree(scroll,1800))if(label instanceof TextView t){
                String key=settingRole(t.getText());if(key==null)continue;
                View v=dynamicRow(label,scroll,key);if(v!=null&&identified.stream().noneMatch(parent->descendant(v,parent)||descendant(parent,v))){
                    List<View> list=candidates.computeIfAbsent(key,k->new ArrayList<>());if(!list.contains(v))list.add(v);
                }
            }
            for(var e:candidates.entrySet())if(e.getValue().size()==1){
                View v=e.getValue().get(0);identified.add(v);apply(e.getKey(),v,valid);
            }
            // Explicit user labels only, limited to verified scroll body and unique clickable rows.
            Map<String,List<View>> extras=new LinkedHashMap<>();
            for(View label:tree(scroll,1800))if(label instanceof TextView t){
                String title=PageCleanupRules.normalize(t.getText());
                String key=PageCleanupRules.settings(title,custom);
                if(key==null||settingRole(title)!=null||title.length()>48)continue;
                View v=label;
                for(int i=0;i<4&&v!=null&&v!=scroll;i++,v=v.getParent() instanceof View p?p:null){
                    if(rowRole(v)!=null)break;
                    if(v.isClickable()&&v.isEnabled()){
                        if(identified.stream().noneMatch(parent->descendant(label,parent))){
                            List<View> list=extras.computeIfAbsent(title,k->new ArrayList<>());if(!list.contains(v))list.add(v);
                        }break;
                    }
                }
            }
            for(var e:extras.entrySet())if(e.getValue().size()==1){String key=PageCleanupRules.settings(e.getKey(),custom);if(key!=null)apply(key,e.getValue().get(0),valid);}
            finish(valid,root);cleanupGroups(scroll);return true;
        }catch(Exception|LinkageError e){event.accept("page-cleanup:native-error",e.getClass().getSimpleName());releaseRoot(root);return false;}
    }
    private void cleanupGroups(View scroll){
        Set<View> keep=Collections.newSetFromMap(new IdentityHashMap<>());
        for(View v:tree(scroll,1800))if(v instanceof ViewGroup g&&(named(v,"nvl")||named(v,"jch")||named(v,"gkc"))){
            boolean hiddenByUs=false,visibleContent=false;
            for(int i=0;i<g.getChildCount();i++){
                View c=g.getChildAt(i);if(owned.containsKey(c))hiddenByUs=true;
                if(c.getVisibility()==View.VISIBLE&&c.getClass()!=View.class)visibleContent=true;
            }
            if(hiddenByUs&&!visibleContent){
                if(v.getVisibility()==View.VISIBLE){decorations.putIfAbsent(v,View.VISIBLE);visibility(v,View.GONE);}
                if(decorations.containsKey(v))keep.add(v);
            }
        }
        for(var it=decorations.entrySet().iterator();it.hasNext();){var e=it.next();if(e.getKey()==null||descendant(e.getKey(),scroll)&&!keep.contains(e.getKey())){if(e.getKey()!=null&&e.getKey().getVisibility()==View.GONE)visibility(e.getKey(),e.getValue());it.remove();}}
    }
    static String itemRole(Object model){
        if(model==null||!owner(model,ITEM))return null;
        Object text=field(model,"itemText"),id=field(model,"key"),banners=field(model,"bannerList");
        return MineShortcutRules.role(text instanceof String s?s:null,id instanceof String k?k:null,banners instanceof List<?> list&&!list.isEmpty());
    }
    boolean ownsAncestor(View v){for(View p=v;p!=null;p=p.getParent() instanceof View parent?parent:null)if(owned.containsKey(p))return true;return false;}
    private void finish(Set<View> valid,View root){for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();if(e.getKey()==null||descendant(e.getKey(),root)&&!valid.contains(e.getKey())){restore(e.getKey(),e.getValue());it.remove();}}}
    private void restore(View v,Owned o){if(v!=null&&v.getVisibility()==View.GONE)visibility(v,o.visibility());}
    void releaseRoot(View root){if(root==null)return;finish(Set.of(),root);seen.keySet().removeIf(v->v==null||descendant(v,root));
        for(var it=decorations.entrySet().iterator();it.hasNext();){var e=it.next();if(e.getKey()==null||descendant(e.getKey(),root)){if(e.getKey()!=null&&e.getKey().getVisibility()==View.GONE)visibility(e.getKey(),e.getValue());it.remove();}}
    }
    void restoreDisabled(){for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();if(!active(e.getValue().key())){restore(e.getKey(),e.getValue());it.remove();}}
        for(var it=decorations.entrySet().iterator();it.hasNext();){var e=it.next();View v=e.getKey();if(v==null||owned.keySet().stream().noneMatch(child->child!=null&&descendant(child,v))){if(v!=null&&v.getVisibility()==View.GONE)visibility(v,e.getValue());it.remove();}}
    }
    void restoreAll(){owned.forEach(this::restore);owned.clear();seen.clear();decorations.forEach((v,old)->{if(v.getVisibility()==View.GONE)visibility(v,old);});decorations.clear();}
}
