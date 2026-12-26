(function () {
  function e() {
    if (
      "undefined" != typeof Readability &&
      document.body &&
      !(document.getElementsByClassName("via-reader-body").length > 0)
    ) {
      localStorage.__via_reader_enabled__ = null;
      var e = "via-reader-data",
        t = document.cloneNode(!0),
        a = new Readability(t, {
          classesToPreserve: [
            "caption",
            "emoji",
            "hidden",
            "invisible",
            "sr-only",
            "visually-hidden",
            "visuallyhidden",
            "wp-caption",
            "wp-caption-text",
            "wp-smiley",
          ],
          keepIds: !1,
        }).parse();
      a.pageDownHref = (function () {
        for (
          var e = document.getElementsByTagName("a"),
            t = /下一章|下一篇|下一页|navigation-next/,
            a = 0;
          a < e.length;
          a++
        ) {
          var r = e[a].outerHTML,
            n =
              (e[a].attributes.href && e[a].attributes.href.value) ||
              (e[a].dataset && e[a].dataset.url);
          if (
            r &&
            t.test(r.trim()) &&
            n &&
            "#" != n &&
            0 !== n.indexOf("javascript:")
          )
            return n;
        }
      })();
      a.pageUpHref = (function () {
        for (
          var e = document.getElementsByTagName("a"),
            t = /上一章|上一篇|上一页|navigation-prev/,
            a = 0;
          a < e.length;
          a++
        ) {
          var r = e[a].outerHTML,
            n =
              (e[a].attributes.href && e[a].attributes.href.value) ||
              (e[a].dataset && e[a].dataset.url);
          if (
            r &&
            t.test(r.trim()) &&
            n &&
            "#" != n &&
            0 !== n.indexOf("javascript:")
          )
            return n;
        }
      })();
      a.pageIndexHref = (function () {
        for (
          var e = document.getElementsByTagName("a"), t = /目录/, a = 0;
          a < e.length;
          a++
        ) {
          var r = e[a].innerText,
            n = e[a].attributes.href && e[a].attributes.href.value;
          if (
            r &&
            r.length <= 10 &&
            t.test(r.trim()) &&
            n &&
            "#" != n &&
            0 !== n.indexOf("javascript:")
          )
            return n;
        }
      })();
      var r = document.body;
      r.insertAdjacentHTML(
        "afterbegin",
        (function (e) {
          var t = (e = e || {}).title || "",
            a = e.content || "",
            r = e.pageDownHref || "",
            n = e.pageUpHref || "",
            i = e.pageIndexHref || "",
            o = "";
          r && (o = ' | <a href="#" _href="' + r + '">下一页</a>');
          var d = "";
          n && (d = ' | <a href="#" _href="' + n + '">上一页</a>');
          var l = "";
          i && (l = ' | <a href="' + i + '">目录</a>');
          var s,
            v = l + d + o,
            c = "";
          v.length > 2 &&
            (c = '<p style="text-align:center">' + v.substring(2) + "</p>");
          return (
            '<div class="via-reader-body"><div><div class="via-reader-header"><h1>' +
            ((s = t)
              ? s
                  .replace(/\&/g, "&amp;")
                  .replace(/\</g, "&lt;")
                  .replace(/\>/g, "&gt;")
                  .replace(/\"/g, "&quot;")
                  .replace(/\'/g, "&#039;")
              : "") +
            "</h1><div>" +
            (window.location && window.location.host
              ? window.location.host
              : "") +
            v +
            '</div></div><div class="via-reader-content">' +
            a +
            c +
            "<br/></div></div></div>"
          );
        })(a),
      );
      var n = document.getElementsByClassName("via-reader-body")[0];
      if (n) {
        n.addEventListener("touchmove", function (e) {
          e.stopPropagation();
        });
        for (var i = n.querySelectorAll("a[_href]"), o = 0; o < i.length; o++)
          i[o].addEventListener("click", function (e) {
            e.preventDefault();
            var t = e.target.getAttribute("_href");
            if (t) {
              localStorage.__via_reader_enabled__ = "2";
              location.href = t;
            }
          });
      }
      if (!r.hasAttribute(e)) {
        r.setAttribute(e, r.style.overflow);
        r.style.overflow = "hidden";
      }
      var d = document.getElementsByName("viewport")[0];
      if (d && !d.hasAttribute(e)) {
        var vc = d.getAttribute("content") || "";
        d.setAttribute(e, vc);
        var vf = vc
          .split(",")
          .map(function (x) {
            return x.trim();
          })
          .filter(function (x) {
            var k = x.toLowerCase();
            return (
              k.startsWith("viewport-fit") || k.startsWith("interactive-widget")
            );
          });
        d.setAttribute(
          "content",
          "width=device-width" + (vf.length ? ", " + vf.join(", ") : ""),
        );
      }
    }
  }
  "loading" === document.readyState
    ? document.addEventListener("DOMContentLoaded", function () {
        e();
      })
    : e();
})();
