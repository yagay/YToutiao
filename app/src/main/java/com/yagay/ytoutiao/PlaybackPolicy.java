package com.yagay.ytoutiao;
final class PlaybackPolicy {
    static float speed(String value){
        if(value==null)return Float.NaN;
        try{float x=Float.parseFloat(value.trim());return Float.isFinite(x)&&x>=0.5f&&x<=3f?x:Float.NaN;}catch(NumberFormatException e){return Float.NaN;}
    }
    static boolean normalSpeed(float value){return Float.isFinite(value)&&Math.abs(value-1f)<0.001f;}
}
