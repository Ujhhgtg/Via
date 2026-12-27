package dev.ujhhgtg.via.tools

import android.content.Context
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.DocumentScripts
import dev.ujhhgtg.via.engine.EnginePage

/** Collects the page's images into a responsive gallery with lazy-loaded Viewer.js 1.15.2 (SRI-verified). */
object PictureMode {
    private const val VIEWER_BASE_URL = "https://fastly.jsdelivr.net/npm/viewerjs@1.15.2/dist/viewer.min."
    private const val VIEWER_CSS_INTEGRITY = "sha384-BSBuKICRQ2XNfYlPRYkFjFP6NUWgmM8f2CtD4N71dVMc2o1OE0vyD3Aqsy7fuB4j"
    private const val VIEWER_JS_INTEGRITY = "sha384-59EfRojZgdfp9RBZ6XG8oNLPZrUi/M5VSZOJRMiVzE3Nace4pbWfz8qwpCDRgl3o"

    private const val COLLECT_URLS_JS = """(function () {
    var urls = [], seen = Object.create(null);
    for (var i = 0; i < document.images.length; i++) {
        var image = document.images[i], url = image.currentSrc || image.src;
        if (url && !seen[url] && image.width >= 100 && image.height >= 100) {
            seen[url] = true;
            urls.push(url);
        }
    }
    return urls;
})()"""

    fun open(view: EnginePage, context: Context) {
        val script = buildScript(
            title = context.getString(R.string.picture_mode),
            noImagesMessage = context.getString(R.string.no_images),
        )
        view.evaluate(script, null)
    }

    internal fun buildScript(title: String, noImagesMessage: String): String {
        val header = buildHeaderHtml(title)
        val footer = buildFooterHtml()
        return """(function () {
    var urls = $COLLECT_URLS_JS;
    if (!urls.length) { alert(${DocumentScripts.jsString(noImagesMessage)}); return; }
    var tab = window.open('');
    if (!tab) return;
    var data = urls.map(function (url, index) {
        return '<figure><img ' + (index === 0 ? "fetchpriority='high'" : "loading='lazy'") + ' src="' + url.replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;') + '"/></figure>';
    }).join('');
    tab.document.write(${DocumentScripts.jsString(header)} + data + ${DocumentScripts.jsString(footer)});
    tab.document.close();
    tab.focus();
})();"""
    }

    private fun buildHeaderHtml(title: String): String {
        val escapedTitle = title
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        return """<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="color-scheme" content="light dark"><title>$escapedTitle</title>
<style>
body{margin:0;background:#fff;color:#58606a}
figure{margin:0;text-align:center;background:#f2f3f5}
figure.pending,figure.failed{min-height:120px;position:relative}
.pending:before{content:"";position:absolute;top:50%;left:50%;margin:-12px;border:2px solid currentColor;
  border-right-color:transparent;border-radius:50%;width:20px;height:20px;animation:spin 1s linear infinite}
@keyframes spin{to{transform:rotate(360deg)}}
@media(prefers-reduced-motion:reduce){.pending:before{animation:none}}
#images img{display:block;max-width:100%;margin:auto}
.failed{display:flex;align-items:center;justify-content:center}
@media(prefers-color-scheme:dark){body{background:#111;color:#bec4cc}figure{background:#202124}}
.viewer-backdrop{background-color:rgba(0,0,0,.9)}
.viewer-toolbar>ul>li{width:32px;height:32px;padding:4px;box-sizing:border-box}
</style></head><body><main id="images">"""
    }

    private fun buildFooterHtml(): String = """</main><script>
var gallery = document.getElementById('images');
function update(image) {
    image.parentNode.className = image.complete ? (image.naturalWidth ? '' : 'failed') : 'pending';
}
for (var i = 0; i < gallery.children.length; i++) {
    var image = gallery.children[i].firstElementChild;
    image.onload = image.onerror = function () { update(this); };
    update(image);
}
var requestedImage;
gallery.onclick = function (event) {
    if (event.target.tagName !== 'IMG') return;
    var loading = !!requestedImage;
    requestedImage = event.target;
    if (loading) return;
    var base = '$VIEWER_BASE_URL';
    var style = document.createElement('link'), script = document.createElement('script');
    style.rel = 'stylesheet';
    style.href = base + 'css';
    script.src = base + 'js';
    style.crossOrigin = script.crossOrigin = 'anonymous';
    style.integrity = '$VIEWER_CSS_INTEGRITY';
    script.integrity = '$VIEWER_JS_INTEGRITY';
    var ready = 0;
    style.onload = script.onload = function () {
        if (++ready !== 2) return;
        gallery.onclick = null;
        var viewer = new Viewer(gallery, {toolbar:{zoomIn:true,zoomOut:true,oneToOne:true,reset:true,prev:true,next:true,rotateLeft:true}});
        viewer.view(Array.prototype.indexOf.call(gallery.children, requestedImage.parentNode));
        requestedImage = null;
    };
    style.onerror = script.onerror = function () {
        style.onload = script.onload = style.onerror = script.onerror = null;
        style.remove();
        script.remove();
        requestedImage = null;
    };
    document.head.insertBefore(style, document.head.querySelector('style'));
    document.head.appendChild(script);
};
</script></body></html>"""
}
