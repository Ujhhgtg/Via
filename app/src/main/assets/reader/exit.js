(function () {
  var e = document.getElementsByClassName("via-reader-body");
  if (0 != e.length && document.body) {
    for (var t = 0, r = e.length; t < r; t++) e[0].remove();
    var a = "via-reader-data",
      o = document.body;
    if (o.hasAttribute(a)) {
      o.style.overflow = o.getAttribute(a);
      o.removeAttribute(a);
    }
    var m = document.getElementById("__via_reader_custom__");
    m && m.remove();
    var v = document.getElementById("__via_reader__");
    v && v.remove();
    var i = document.getElementsByName("viewport")[0];
    if (i && i.hasAttribute(a)) {
      var d = i.getAttribute(a);
      if (d) {
        i.setAttribute("content", d);
        i.removeAttribute(a);
      }
    }
  }
})();
