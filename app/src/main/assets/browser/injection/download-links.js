(function () {
  let n = "via-dl1";
  if (!window[n]) {
    window[n] = !0;
    (function () {
      "loading" === document.readyState
        ? document.addEventListener("DOMContentLoaded", function () {
            e();
          })
        : e();
      (function () {
        const n = document.createElement;
        document.createElement = function (e, o) {
          if ("string" != typeof e) return n.call(document, e, o);
          const c = o ? n.call(document, e, o) : n.call(document, e);
          "a" === e.toLowerCase() && t(c);
          return c;
        };
      })();
    })();
  }
  function t(n) {
    n &&
      n.addEventListener("click", function () {
        const t = n.getAttribute("download");
        if (!t || "undefined" == t || "null" == t) return;
        const e = n.href;
        if (e && !(e.length > 1048576))
          try {
            window.via.postMessage(
              "__SECRET__",
              JSON.stringify({ action: 104, url: e, name: t }),
            );
          } catch (n) {}
      });
  }
  function e() {
    const n = document.querySelectorAll("a[download]");
    for (let e = 0; e < n.length; e++) t(n[e]);
  }
})();
