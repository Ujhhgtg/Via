(function () {
  if (!window["via-fake-clipboard"]) {
    window["via-fake-clipboard"] = !0;
    try {
      var t = function (a) {
          function e(k) {
            return l ? l(k) : z(a, k);
          }
          function g(k) {
            return q(a) ? e(k) : Promise.reject(m());
          }
          function d(k) {
            return q(a)
              ? A(k).then(function (r) {
                  return r ? e(r) : h ? h(k) : Promise.reject(m());
                })
              : Promise.reject(m());
          }
          if (a && a.navigator) {
            var c = a.navigator,
              b = c.clipboard,
              l =
                b && "function" === typeof b.writeText
                  ? b.writeText.bind(b)
                  : null,
              h = b && "function" === typeof b.write ? b.write.bind(b) : null;
            if (b)
              (b.writeText !== g && (b.writeText = g),
                b.write !== d && (b.write = d));
            else {
              b = { writeText: g, write: d };
              try {
                Object.defineProperty(c, "clipboard", {
                  value: b,
                  configurable: !0,
                });
              } catch (k) {
                c.clipboard = b;
              }
            }
          }
        },
        q = function (a) {
          if (2 === f) return ((f = 0), !0);
          if (1 === f) return !1;
          f = 1;
          var e = u(a);
          a = a.confirm(e);
          f = 0;
          return a;
        },
        A = function (a) {
          if (!a || !a.length) return Promise.resolve("");
          for (var e = [], g = 0; g < a.length; g++) {
            var d = a[g];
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
                      : new Promise(function (b, l) {
                          var h = new FileReader();
                          h.onload = function () {
                            b(String(h.result || ""));
                          };
                          h.onerror = l;
                          h.readAsText(c);
                        })
                    : "";
                })
                .catch(function () {
                  return "";
                })),
              e.push(d));
          }
          return e.length
            ? Promise.all(e).then(function (c) {
                return c.filter(Boolean).join("\n");
              })
            : Promise.resolve("");
        },
        z = function (a, e) {
          return new Promise(function (g, d) {
            try {
              var c = a.document,
                b = c.createElement("textarea");
              b.value = String(e);
              b.style.position = "fixed";
              b.style.left = "-9999px";
              b.style.top = "-9999px";
              c.body.appendChild(b);
              b.focus();
              b.select();
              var l = c.execCommand && c.execCommand("copy");
              c.body.removeChild(b);
              if (!l) throw Error("execCommand copy failed");
              g();
            } catch (h) {
              d(h);
            }
          });
        },
        m = function () {
          if ("function" === typeof DOMException)
            return new DOMException("NotAllowedError", "NotAllowedError");
          var a = Error("NotAllowedError");
          a.name = "NotAllowedError";
          return a;
        },
        v = function (a) {
          a &&
            (a.addEventListener("copy", B, { passive: !1, capture: !0 }),
            a.addEventListener(
              "contextmenu",
              function () {
                f = 2;
              },
              { passive: !0 },
            ),
            a.addEventListener(
              "mousedown",
              function () {
                f = 0;
              },
              { passive: !0 },
            ));
        },
        B = function (a) {
          if (2 === f) f = 0;
          else if (1 === f) (a.preventDefault(), a.stopImmediatePropagation());
          else {
            f = 1;
            var e = u(window);
            confirm(e) || (a.preventDefault(), a.stopImmediatePropagation());
            f = 0;
          }
        },
        u = function (a) {
          a = a.location || window.location || {};
          return "%CONFIRM_MESSAGE%".replace(
            "%DOMAIN%",
            a.hostname || a.origin || "",
          );
        },
        f = 0;
      v(document);
      t(window);
      for (
        var w = document.getElementsByTagName("iframe"), n = 0, C = w.length;
        n < C;
        n++
      ) {
        var p = w[n];
        if (p) {
          var x = p.contentDocument,
            y = p.contentWindow;
          x && v(x);
          y && t(y);
        }
      }
    } catch (a) {}
  }
})();
