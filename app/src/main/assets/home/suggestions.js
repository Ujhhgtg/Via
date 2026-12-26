var OpenSuggestion = (function () {
  function m(b) {
    function a(c) {
      c = c.target.value;
      try {
        window.via.postMessage(
          __VIA_SECRET__,
          JSON.stringify({ action: 106, text: c }),
        );
      } catch (g) {}
    }
    b.addEventListener("input", a);
    b.addEventListener("focus", a);
    document.addEventListener(
      "click",
      function (c) {
        b.contains(c.target) || k();
      },
      !1,
    );
  }
  function n(b) {
    e.innerHTML = "";
    if (b && 0 !== b.length) {
      d.style.display = "block";
      f.classList.add(h);
      for (var a = 0; a < b.length; a++) {
        var c = document.createElement("tr"),
          g = document.createElement("td");
        g.appendChild(document.createTextNode(b[a].toString()));
        c.onclick = function () {
          l(this.getElementsByTagName("td")[0].textContent);
        };
        c.className = "sug-item";
        c.appendChild(g);
        e.appendChild(c);
      }
    } else k();
  }
  function k() {
    "none" !== d.style.display &&
      ((d.style.display = "none"), f.classList.remove(h));
  }
  var f, d, e, l, h;
  return {
    bind: function (b, a, c) {
      if ((b = document.getElementById(b))) {
        l = c;
        h = a.formActiveClassName || "sug-form-active";
        for (a = b; a && "FORM" !== a.tagName;) a = a.parentElement;
        a &&
          ((f = a),
          d ||
            ((d = document.createElement("div")),
            (d.className = "opSug_wpr"),
            (d.style.display = "none"),
            (a = document.createElement("table")),
            (e = document.createElement("tbody")),
            (e.id = "sug_tbody"),
            a.appendChild(e),
            d.appendChild(a),
            f.parentNode.insertBefore(d, f.nextSibling)),
          m(b));
      }
    },
    pushSuggestions: function (b) {
      n(b);
    },
  };
})();
