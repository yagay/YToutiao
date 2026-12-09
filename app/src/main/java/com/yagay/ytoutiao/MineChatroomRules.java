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
}
