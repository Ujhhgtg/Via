package dev.ujhhgtg.via.video

/**
 * Page-side video lookup & control scripts upgraded with Via 7.7.0 (`lm3.java`) visibility-aware
 * `visibleArea()` / `bestVideo()` / `videoFullscreenType()` detection and hold-to-speed-up.
 */
object VideoScripts {
    private const val FIND =
        "function visibleArea(e){if(!e)return 0;var t=e.ownerDocument,n=t.defaultView;if(!t.documentElement||!t.documentElement.contains(e))return 0;for(var i=t.fullscreenElement||t.webkitFullscreenElement,r=e.getBoundingClientRect(),a=Math.max(0,r.left),l=Math.max(0,r.top),o=Math.min(n.innerWidth,r.right),u=Math.min(n.innerHeight,r.bottom),m=e,f=e;f;f=f.parentElement){var s=n.getComputedStyle(f);if(\"none\"===s.display||0===parseFloat(s.opacity))return 0;if(f===e&&(\"hidden\"===s.visibility||\"collapse\"===s.visibility))return 0;var c=f===m;c&&(m=\"absolute\"===s.position||\"fixed\"===s.position?f.offsetParent:f.parentElement);if(f!==e&&c){var v=\"visible\"!==s.overflowX,d=\"visible\"!==s.overflowY;if(v||d){var E=f.getBoundingClientRect();if(v){a=Math.max(a,E.left);o=Math.min(o,E.right)}if(d){l=Math.max(l,E.top);u=Math.min(u,E.bottom)}}}if(o<=a||u<=l)return 0;if(f===i)break}return n.frameElement&&!visibleArea(n.frameElement)?0:(o-a)*(u-l)}" +
        "function bestVideo(e,t,n){for(var i=\"VIDEO\"===e.tagName?[e]:e.getElementsByTagName(\"video\"),r=null,a=0,l=0;l<i.length;l++){var o=i[l];if(!/game/i.test(o.className+\" \"+o.id)){var u=visibleArea(o);if(!(!u||n&&o.paused)){if(o===t)return o;if(!r||!o.paused&&r.paused||o.paused===r.paused&&u>a){r=o;a=u}}}}return r}" +
        "function videoFullscreenType(e){for(var t=e;t;){var n=t.ownerDocument,i=n.fullscreenElement||n.webkitFullscreenElement;if(i&&i.contains(t))return i===e?1:2;try{t=n.defaultView.frameElement}catch(e){return 0}}return 0}" +
        "function findVideoElement(){return function e(t){var n=t.fullscreenElement||t.webkitFullscreenElement||t.mozFullScreenElement||t.msFullscreenElement||t,i=bestVideo(n);if(i)return i;for(var r=\"IFRAME\"===n.tagName?[n]:n.getElementsByTagName(\"iframe\"),a=0;a<r.length;a++)try{var l=r[a].contentDocument;if(l&&visibleArea(r[a])&&(i=e(l)))return i}catch(e){}return null}(document)}"

    fun metadata() =
        "javascript:(function(){__GET_VIDEO_FUNCTION__;var e=findVideoElement();return e?\"VIDEO\"!=e.tagName?\"0,1,16,9\":e.duration+\",\"+e.playbackRate+\",\"+e.videoWidth+\",\"+e.videoHeight+\",\"+videoFullscreenType(e):\"\"})();"
            .replace("__GET_VIDEO_FUNCTION__", FIND)

    fun playbackState() =
        "javascript:(function(){__GET_VIDEO_FUNCTION__;var e=findVideoElement();return e&&\"VIDEO\"==e.tagName?e.paused?1:2:0})();"
            .replace("__GET_VIDEO_FUNCTION__", FIND)

    fun seekBy(seconds: Int) =
        "javascript:(function(){__GET_VIDEO_FUNCTION__;var b=findVideoElement();if(b)try{var a=${seconds}+b.currentTime,c=b.duration;0>a?a=0:isFinite(c)&&a>c&&(a=c);b.currentTime=a}catch(d){}})();"
            .replace("__GET_VIDEO_FUNCTION__", FIND)

    fun togglePlayback() =
        "javascript:(function(){__GET_VIDEO_FUNCTION__;var a=findVideoElement();if(a)try{var b=!a.paused;b?a.pause():a.play();return b?1:2}catch(c){}return 0})();"
            .replace("__GET_VIDEO_FUNCTION__", FIND)

    fun setPlaybackRate(rate: Float) =
        "javascript:(function(){__GET_VIDEO_FUNCTION__;var a=findVideoElement();if(a)try{a.playbackRate=${rate}}catch(b){}})();"
            .replace("__GET_VIDEO_FUNCTION__", FIND)

    /** Temporarily applies [rate] while held (rate > 0), or restores the previous rate when rate <= 0. */
    fun holdPlaybackRate(rate: Float) =
        "javascript:(function(){__GET_VIDEO_FUNCTION__;var e=window.__VIA_HELD_VIDEO;if(e){window.__VIA_HELD_VIDEO=null;window.removeEventListener(\"pagehide\",e.restore);e.restore()}if(!(${rate}<=0)){var v=findVideoElement();if(v){var prev=v.playbackRate;e={restore:function(){try{v.playbackRate=prev}catch(_){}}};window.__VIA_HELD_VIDEO=e;window.addEventListener(\"pagehide\",e.restore);try{v.playbackRate=${rate}}catch(_){e.restore()}}}})();"
            .replace("__GET_VIDEO_FUNCTION__", FIND)
}
