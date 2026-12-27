(function () {
  "use strict";
  var key = "via-blob-test";
  if (window[key]) return;
  var cache = (window[key] = Object.create(null));
  var origCreate = URL.createObjectURL;
  URL.createObjectURL = function (obj) {
    var url = origCreate.call(URL, obj);
    if (typeof MediaSource === "undefined" || !(obj instanceof MediaSource)) {
      cache[url] = obj;
    }
    return url;
  };
  var origRevoke = URL.revokeObjectURL;
  URL.revokeObjectURL = function (url) {
    origRevoke.call(URL, url);
    if (cache[url]) {
      setTimeout(function () {
        delete cache[url];
      }, 60000);
    }
  };
})();
