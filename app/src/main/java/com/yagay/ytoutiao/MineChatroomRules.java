package com.yagay.ytoutiao;

/** The hot-board section can contain unrelated topics. Match only explicit chatroom headings. */
final class MineChatroomRules {
    private MineChatroomRules(){}
    static boolean matches(CharSequence value){
        if(value==null)return false;
        String title=value.toString().replaceAll("[\\p{Z}\\s\\u200B\\u200C\\u200D\\uFEFF]+","");
        // Accept the native title, arrow decorations and the explicit status suffix, not arbitrary articles.
        return title.matches("头条聊天室(?:正在热聊中)?[>＞›»»→❯〉》\\uE000-\\uF8FF]*");
    }
    /** Preserve unknown cards and order; only the independent whole-carousel switch removes all. */
    static <T> java.util.List<T> filter(java.util.List<T> source,java.util.function.Predicate<T> matches,boolean chatroom,boolean all){
        if(source.isEmpty()||!chatroom&&!all)return source;
        java.util.List<T> result=new java.util.ArrayList<>(source.size());
        for(T item:source)if(!all&&!(chatroom&&matches.test(item)))result.add(item);
        return result.size()==source.size()?source:result;
    }
}
