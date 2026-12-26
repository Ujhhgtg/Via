(function () {
  function e() {
    var b = document.getElementsByTagName("head")[0];
    if (null != b) {
      var f = __WIDTH__,
        a = document.createElement("meta"),
        g = [];
      a.setAttribute("name", "viewport");
      document.querySelectorAll('meta[name="viewport"]').forEach(function (c) {
        var m = (c.getAttribute("content") || "").split(",");
        for (var i = 0; i < m.length; i++) {
          var p = m[i].trim(),
            k = p.toLowerCase();
          if (
            (k.startsWith("viewport-fit") ||
              k.startsWith("interactive-widget")) &&
            g.indexOf(p) < 0
          )
            g.push(p);
        }
        c.hasAttribute("data-width") ? (a = c) : c.remove();
      });
      var d = window.innerWidth;
      a.hasAttribute("data-width") && (d = a.getAttribute("data-width"));
      var v =
        "width=" +
        Math.max(f, d) +
        ", user-scalable=1" +
        (g.length ? ", " + g.join(", ") : "");
      a.setAttribute("content", v);
      a.setAttribute("data-width", d);
      b.appendChild(a);
    }
  }
  e();
  window.addEventListener("load", function (b) {
    e();
  });
})();
