var REGEXPS = {
  unlikelyCandidates:
    /-ad-|ai2html|banner|breadcrumbs|combx|comment|community|cover-wrap|disqus|extra|footer|gdpr|header|legends|menu|related|remark|replies|rss|shoutbox|sidebar|skyscraper|social|sponsor|supplemental|ad-break|agegate|pagination|pager|popup|yom-remote/i,
  okMaybeItsACandidate: /and|article|body|column|content|main|mathjax|shadow/i,
};
function isNodeVisible(e) {
  return (
    (!e.style || "none" != e.style.display) &&
    !e.hasAttribute("hidden") &&
    (!e.hasAttribute("aria-hidden") ||
      "true" != e.getAttribute("aria-hidden") ||
      (e.className &&
        e.className.includes &&
        e.className.includes("fallback-image")))
  );
}
function isProbablyReaderable(e, t = {}) {
  "function" == typeof t && (t = { visibilityChecker: t });
  var a = {
    minScore: 20,
    minContentLength: 140,
    visibilityChecker: isNodeVisible,
  };
  t = Object.assign(a, t);
  var i = e.querySelectorAll("p, pre, blockquote, article"),
    r = e.querySelectorAll("div > br");
  if (r.length) {
    var n = new Set(i);
    [].forEach.call(r, function (e) {
      n.add(e.parentNode);
    });
    i = Array.from(n);
  }
  var s = 0;
  return [].some.call(i, function (e) {
    if (!t.visibilityChecker(e)) return !1;
    var a = e.className + " " + e.id;
    if (
      REGEXPS.unlikelyCandidates.test(a) &&
      !REGEXPS.okMaybeItsACandidate.test(a)
    )
      return !1;
    if (e.matches("li p")) return !1;
    var i = e.textContent.trim().length;
    return (
      !(i < t.minContentLength) &&
      (s += Math.sqrt(i - t.minContentLength)) > t.minScore
    );
  });
}
if ("object" == typeof module) module.exports = isProbablyReaderable;
