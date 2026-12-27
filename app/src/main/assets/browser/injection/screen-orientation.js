(function () {
  "use strict";
  if (window.__via_orient_patched__) return;
  var proto = window.ScreenOrientation && window.ScreenOrientation.prototype;
  if (!proto) return;
  window.__via_orient_patched__ = true;

  var SECRET = __SECRET__;
  var VIEW = __VIEW__;
  var SUPPORTED = __SUPPORTED__;
  var VALID = {
    any: true,
    natural: true,
    landscape: true,
    portrait: true,
    "portrait-primary": true,
    "portrait-secondary": true,
    "landscape-primary": true,
    "landscape-secondary": true,
  };

  function post(lock) {
    var payload = JSON.stringify({ action: 110, lock: lock, from: VIEW });
    if (window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.viaAndroidBridgeMessageHandler) {
      window.webkit.messageHandlers.viaAndroidBridgeMessageHandler.postMessage({ key: SECRET, msg: payload });
    } else if (window.via && window.via.postMessage) {
      window.via.postMessage(SECRET, payload);
    }
  }

  proto.lock = function (orientation) {
    var value = String(orientation);
    if (!VALID[value]) {
      return Promise.reject(new TypeError("Invalid orientation lock value: " + value));
    }
    if (!SUPPORTED) {
      return Promise.reject(new DOMException("screen.orientation.lock() is not supported on this device.", "NotSupportedError"));
    }
    if (!document.fullscreenElement && !document.webkitFullscreenElement) {
      return Promise.reject(new DOMException("screen.orientation.lock() requires fullscreen.", "SecurityError"));
    }
    try {
      post(value);
      return Promise.resolve();
    } catch (e) {
      return Promise.reject(new DOMException("screen.orientation.lock() failed.", "AbortError"));
    }
  };

  proto.unlock = function () {
    try {
      post(null);
    } catch (_) {}
  };
})();
