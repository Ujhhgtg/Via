(function (rx, ry) {
  var viewport = window.visualViewport;
  var x = viewport ? viewport.offsetLeft + rx * viewport.width : rx * window.innerWidth;
  var y = viewport ? viewport.offsetTop + ry * viewport.height : ry * window.innerHeight;
  var hit = document.elementFromPoint(x, y);
  if (!hit) return "";

  function inline(element) {
    var display = getComputedStyle(element).display;
    return display === "inline" || display === "contents";
  }

  function nearby(node) {
    var range = document.createRange();
    range.selectNodeContents(node);
    var rects = range.getClientRects();
    for (var i = 0; i < rects.length; i++) {
      var rect = rects[i];
      if (rect.width > 0 && rect.height > 0 &&
          x >= rect.left - 16 && x <= rect.right + 16 &&
          y >= rect.top - 16 && y <= rect.bottom + 16) return true;
    }
    return false;
  }

  var target = hit.closest("a, button, [role=button], [role=link]");
  if (target) return (target.innerText || "").trim();

  var node;
  if (document.caretPositionFromPoint) {
    var position = document.caretPositionFromPoint(x, y);
    node = position && position.offsetNode;
  } else if (document.caretRangeFromPoint) {
    var caret = document.caretRangeFromPoint(x, y);
    node = caret && caret.startContainer;
  }
  if (!node || node.nodeType !== Node.TEXT_NODE || !hit.contains(node) || !nearby(node)) {
    // Non-selectable text can have no caret. Check just the tapped element's text.
    node = Array.prototype.find.call(hit.childNodes, function (child) {
      return child.nodeType === Node.TEXT_NODE && /\S/.test(child.data) && nearby(child);
    });
  }
  if (!node) return "";

  var block = node.parentElement;
  if (block === document.body || block === document.documentElement) return node.data.trim();
  while (inline(block) && block.parentElement && block.parentElement !== document.body) {
    block = block.parentElement;
  }
  // Keep inline formatting together without pulling in unrelated sections of the page.
  for (var i = 0; i < block.children.length; i++) {
    var child = block.children[i];
    if (!inline(child) && getComputedStyle(child).display !== "none") return node.data.trim();
  }
  return (block.innerText || "").trim();
})(__X__, __Y__);
