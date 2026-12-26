(function () {
  if (document.getElementsByClassName("via-reader-body").length > 0) return 3;
  if ("undefined" == typeof isProbablyReaderable) return 0;
  for (
    var e = 140,
      r = document.title || "",
      a = 0,
      n = 0,
      t = Math.min(r.length, 50);
    n < t;
    n++
  ) {
    var l = r.charCodeAt(n);
    l > 19968 && l < 40869 && a++;
  }
  a > 0 && (e = Math.max(e / 3, 50));
  var o = isProbablyReaderable(document, { minScore: 20, minContentLength: e }),
    i = localStorage.__via_reader_enabled__;
  if (i && "null" != i) {
    if (!o) {
      localStorage.__via_reader_enabled__ = "2" == i ? "1" : null;
      return 0;
    }
    return 5;
  }
  return o ? 1 : 0;
})();
