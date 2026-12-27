(function () {
  "use strict";
  var SECRET = __SECRET__;
  var VIEW = __VIEW__;
  var RE_COVER = /(?:^|[\s,;])viewport-fit\s*=\s*cover(?:$|[\s,;])/i;
  var RE_TOP = /safe-area-(?:max-)?inset-top/i;

  function hasViewportFitCover() {
    var metas = document.querySelectorAll('meta[name="viewport" i]');
    if (!metas.length) return false;
    var content = metas[metas.length - 1].getAttribute("content") || "";
    return RE_COVER.test(content);
  }

  function rulesUseTopInset(rules, budget) {
    if (!rules) return false;
    for (var i = 0; i < rules.length; i++) {
      if (++budget.n > 8000) return false;
      var rule = rules[i];
      if (!rule) continue;
      if (rule.cssRules && rule.cssRules.length) {
        if (rulesUseTopInset(rule.cssRules, budget)) return true;
      } else if (rule.styleSheet) {
        try {
          if (rulesUseTopInset(rule.styleSheet.cssRules, budget)) return true;
        } catch (_) {}
      } else {
        var text = rule.cssText;
        if (text && RE_TOP.test(text)) return true;
      }
    }
    return false;
  }

  function hasTopSafeAreaCss() {
    try {
      if (document.querySelector('[style*="safe-area-inset-top" i],[style*="safe-area-max-inset-top" i]')) {
        return true;
      }
    } catch (_) {
      try {
        if (document.querySelector('[style*="safe-area-inset-top"],[style*="safe-area-max-inset-top"]')) {
          return true;
        }
      } catch (_) {}
    }
    var styles = document.getElementsByTagName("style");
    for (var s = 0; s < styles.length; s++) {
      if (RE_TOP.test(styles[s].textContent || "")) return true;
    }
    var budget = { n: 0 };
    var sheets = document.styleSheets;
    for (var i = 0; i < sheets.length; i++) {
      try {
        if (rulesUseTopInset(sheets[i].cssRules, budget)) return true;
      } catch (_) {}
    }
    var adopted = document.adoptedStyleSheets;
    if (adopted) {
      for (var j = 0; j < adopted.length; j++) {
        try {
          if (rulesUseTopInset(adopted[j].cssRules, budget)) return true;
        } catch (_) {}
      }
    }
    return false;
  }

  function post(supported) {
    var payload = JSON.stringify({ action: 109, supported: !!supported, from: VIEW });
    if (window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.viaAndroidBridgeMessageHandler) {
      window.webkit.messageHandlers.viaAndroidBridgeMessageHandler.postMessage({ key: SECRET, msg: payload });
    } else if (window.via && window.via.postMessage) {
      window.via.postMessage(SECRET, payload);
    }
  }

  var state = window.__via_top_sa__;
  if (!state) {
    state = { last: false, timer: null, installed: false };
    window.__via_top_sa__ = state;
  }

  function check(forceReportTrue) {
    var supported = false;
    try {
      supported = hasViewportFitCover() && hasTopSafeAreaCss();
    } catch (_) {}
    if (supported !== state.last || (forceReportTrue && supported)) {
      state.last = supported;
      post(supported);
    }
  }

  function schedule() {
    clearTimeout(state.timer);
    state.timer = setTimeout(function () { check(false); }, 80);
  }

  if (!state.installed) {
    state.installed = true;
    try {
      var target = document.head || document.documentElement;
      if (target && typeof MutationObserver !== "undefined") {
        new MutationObserver(function (mutations) {
          for (var i = 0; i < mutations.length; i++) {
            var added = mutations[i].addedNodes;
            if (!added) continue;
            for (var j = 0; j < added.length; j++) {
              var node = added[j];
              if (node && node.tagName === "LINK") {
                node.addEventListener("load", schedule, { once: true });
              }
            }
          }
          schedule();
        }).observe(target, {
          childList: true,
          subtree: true,
          attributes: true,
          attributeFilter: ["content", "name", "rel", "href", "disabled"],
        });
      }
    } catch (_) {}
    if (document.readyState === "loading") {
      document.addEventListener("DOMContentLoaded", schedule, { once: true });
    }
    if (document.readyState !== "complete") {
      window.addEventListener("load", schedule, { once: true });
    }
    window.addEventListener("pageshow", function (event) {
      if (event && event.persisted) check(true);
    });
  }

  check(true);
})();
