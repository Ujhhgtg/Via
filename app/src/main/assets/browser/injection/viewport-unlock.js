(function () {
  var b = document.querySelector("meta[name=viewport]");
  if (b) {
    for (
      var d = b.getAttribute("content").split(","), e = [], c = 0;
      c < d.length;
      c++
    ) {
      var a = d[c].trim(),
        k = a.toLowerCase();
      (k.startsWith("width") ||
        k.startsWith("initial-scale") ||
        k.startsWith("minimum-scale") ||
        k.startsWith("viewport-fit") ||
        k.startsWith("interactive-widget")) &&
        e.push(a);
    }
    b.setAttribute("content", e.join(",").trim());
  }
})();
