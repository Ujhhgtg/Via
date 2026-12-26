(function () {
  if (window.__via_translator__) window.__via_translator__.showBanner(!0);
  else {
    window.googleTranslateElementInit = function () {
      window.__via_translator__ ||
        (window.__via_translator__ = new google.translate.TranslateElement({
          autoDisplay: !1,
          floatPosition: 0,
          multilanguagePage: !0,
          includedLanguages: "__VIA_LANGUAGES__",
          pageLanguage: "auto",
        }));
      window.__via_translator__.showBanner(!0);
    };
    var e = document.createElement("script");
    e.src =
      "https://translate.google.com/translate_a/element.js?cb=googleTranslateElementInit";
    document.getElementsByTagName("head")[0].appendChild(e);
  }
  document.addEventListener("securitypolicyviolation", function e(n) {
    __VIA_FALLBACK__;
    document.removeEventListener("securitypolicyviolation", e);
  });
})();
