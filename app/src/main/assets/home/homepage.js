function openAddressInput() {
  try {
    window.via.cmd(514);
  } catch (e) {}
}
function isGestureDisabled() {
  return window.via && !window.via.cmd(515)
    ? true
    : (document.scrollingElement || document.documentElement).scrollTop > 0;
}
function initGesture() {
  var startTouch = null,
    dragY = null,
    content = document.getElementById("content");
  function reset(event) {
    var shouldSearch = event.type === "touchend" && dragY !== null && dragY > 88.2;
    if (dragY !== null && content) {
      content.style.transition = "";
      content.style.transform = "";
      content.style.opacity = "";
    }
    startTouch = null;
    dragY = null;
    if (shouldSearch) openAddressInput();
  }
  document.body.addEventListener("touchstart", function (event) {
    reset(event);
    if (event.touches.length === 1 && !isGestureDisabled()) {
      startTouch = event.touches[0];
    }
  });
  document.body.addEventListener(
    "touchmove",
    function (event) {
      if (!startTouch || !content) return;
      var touch = event.touches[0],
        dy = touch.screenY - startTouch.screenY;
      if (dragY === null) {
        var dx = touch.screenX - startTouch.screenX;
        if (!dx && !dy) return;
        if (Math.abs(dx) >= Math.abs(dy) && event.cancelable) {
          event.preventDefault();
        }
        if (dy <= Math.abs(dx) || !event.cancelable) {
          startTouch = null;
          return;
        }
        content.style.transition = "none";
      }
      if (event.cancelable) event.preventDefault();
      dragY = Math.max(0, Math.min(98, dy));
      content.style.transform = "translateY(" + dragY + "px)";
      content.style.opacity = Math.max(0.1, 1 - dragY / 98);
    },
    { passive: false },
  );
  document.body.addEventListener("touchend", reset);
  document.body.addEventListener("touchcancel", reset);
}
initGesture();
