(function () {
  var e = "via-translate-bridge",
    t = document.getElementById(e);
  if (t)
    if ("undefined" != typeof translate)
      "__VIA_LANGUAGE__" != translate.to &&
        translate.changeLanguage("__VIA_LANGUAGE__");
    else {
      var n = document.createElement("script");
      n.id = e;
      n.src = t.src;
      n.onload = t.onload;
      t.parentNode.replaceChild(n, t);
    }
  else {
    (t = document.createElement("script")).id = e;
    t.src =
      "https://fastly.jsdelivr.net/gh/xnx3/translate@v3.14.0/translate.js/translate.min.js";
    t.onload = function () {
      translate.selectLanguageTag.show = !1;
      translate.service.use("client.edge");
      translate.changeLanguage("__VIA_LANGUAGE__");
    };
    document.head.appendChild(t);
  }
  document.addEventListener("securitypolicyviolation", function e(t) {
    __VIA_FALLBACK__;
    document.removeEventListener("securitypolicyviolation", e);
  });
})();
