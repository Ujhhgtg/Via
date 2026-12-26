(function () {
  "use strict";
  function e(e) {
    var t = __SECRET__,
      n = JSON.stringify({ action: 101, runAt: e, from: __VIEW__ });
    window && window.webkit
      ? webkit.messageHandlers.viaAndroidBridgeMessageHandler.postMessage({
          key: t,
          msg: n,
        })
      : window && window.via && window.via.postMessage(t, n);
  }
  try {
    (function () {
      function t() {
        if (document.head) {
          e(1);
          return !0;
        }
        return !1;
      }
      if (!t()) {
        const e = new MutationObserver((e, n) => {
            t() && n.disconnect();
          }),
          n = document.documentElement || document;
        e.observe(n, { childList: !0, subtree: !0 });
      }
    })();
  } catch (e) {}
  try {
    "loading" === document.readyState
      ? document.addEventListener("DOMContentLoaded", function () {
          e(2);
        })
      : e(2);
  } catch (e) {}
  try {
    "complete" !== document.readyState
      ? window.addEventListener("load", function () {
          e(4);
        })
      : e(4);
  } catch (e) {}
})();
