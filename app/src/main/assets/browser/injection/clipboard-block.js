(function () {
  if (!window["via-fake-clipboard"]) {
    window["via-fake-clipboard"] = !0;
    try {
      var r = function (b) {
          function g(h) {
            return l ? l(h) : x(b, h);
          }
          function e(h) {
            if (!k) return Promise.reject(m());
            k = !1;
            return g(h);
          }
          function d(h) {
            if (!k) return Promise.reject(m());
            k = !1;
            return y(h).then(function (q) {
              return q ? g(q) : f ? f(h) : Promise.reject(m());
            });
          }
          if (b && b.navigator) {
            var c = b.navigator,
              a = c.clipboard,
              l =
                a && "function" === typeof a.writeText
                  ? a.writeText.bind(a)
                  : null,
              f = a && "function" === typeof a.write ? a.write.bind(a) : null;
            if (a)
              (a.writeText !== e && (a.writeText = e),
                a.write !== d && (a.write = d));
            else {
              a = { writeText: e, write: d };
              try {
                Object.defineProperty(c, "clipboard", {
                  value: a,
                  configurable: !0,
                });
              } catch (h) {
                c.clipboard = a;
              }
            }
          }
        },
        y = function (b) {
          if (!b || !b.length) return Promise.resolve("");
          for (var g = [], e = 0; e < b.length; e++) {
            var d = b[e];
            d &&
              d.types &&
              d.getType &&
              -1 !== d.types.indexOf("text/plain") &&
              ((d = d
                .getType("text/plain")
                .then(function (c) {
                  return c
                    ? "function" === typeof c.text
                      ? c.text()
                      : new Promise(function (a, l) {
                          var f = new FileReader();
                          f.onload = function () {
                            a(String(f.result || ""));
                          };
                          f.onerror = l;
                          f.readAsText(c);
                        })
                    : "";
                })
                .catch(function () {
                  return "";
                })),
              g.push(d));
          }
          return g.length
            ? Promise.all(g).then(function (c) {
                return c.filter(Boolean).join("\n");
              })
            : Promise.resolve("");
        },
        x = function (b, g) {
          return new Promise(function (e, d) {
            try {
              var c = b.document,
                a = c.createElement("textarea");
              a.value = String(g);
              a.style.position = "fixed";
              a.style.left = "-9999px";
              a.style.top = "-9999px";
              c.body.appendChild(a);
              a.focus();
              a.select();
              var l = c.execCommand && c.execCommand("copy");
              c.body.removeChild(a);
              if (!l) throw Error("execCommand copy failed");
              e();
            } catch (f) {
              d(f);
            }
          });
        },
        m = function () {
          if ("function" === typeof DOMException)
            return new DOMException("NotAllowedError", "NotAllowedError");
          var b = Error("NotAllowedError");
          b.name = "NotAllowedError";
          return b;
        },
        t = function (b) {
          b &&
            (b.addEventListener("copy", z, { passive: !1, capture: !0 }),
            b.addEventListener(
              "contextmenu",
              function () {
                k = !0;
              },
              { passive: !0 },
            ),
            b.addEventListener(
              "mousedown",
              function () {
                k = !1;
              },
              { passive: !0 },
            ));
        },
        z = function (b) {
          k ? (k = !1) : (b.preventDefault(), b.stopImmediatePropagation());
        },
        k = !1;
      t(document);
      r(window);
      for (
        var u = document.getElementsByTagName("iframe"), n = 0, A = u.length;
        n < A;
        n++
      ) {
        var p = u[n];
        if (p) {
          var v = p.contentDocument,
            w = p.contentWindow;
          v && t(v);
          w && r(w);
        }
      }
    } catch (b) {}
  }
})();
