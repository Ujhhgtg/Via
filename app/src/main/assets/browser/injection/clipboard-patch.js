(function () {
  if (navigator && "clipboard" in navigator && navigator.clipboard) return;
  const t = "__via_clipboard_patch__";
  if (window[t]) return;
  window[t] = !0;
  const e = (t) =>
      new Promise((e, n) => {
        try {
          if (!document.hasFocus()) return n(new Error("Document not focused"));
          const o = document.createElement("textarea");
          o.value = t;
          Object.assign(o.style, {
            position: "fixed",
            top: 0,
            left: 0,
            width: "1px",
            height: "1px",
            opacity: 0,
          });
          document.body.appendChild(o);
          o.select();
          const i = document.execCommand("copy");
          document.body.removeChild(o);
          i ? e() : n(new Error("execCommand failed"));
        } catch (t) {
          n(t);
        }
      }),
    n = {
      writeText: (t) => e(t),
      write(t) {
        const n = Array.isArray(t) ? t : [t];
        return Promise.all(
          n.flatMap((t) =>
            (t.types || []).includes("text/plain")
              ? [t.getType("text/plain").then((t) => t.text())]
              : [],
          ),
        ).then((t) => e(t.join("\n")));
      },
    };
  navigator.clipboard = Object.assign(navigator.clipboard || {}, n);
})();
