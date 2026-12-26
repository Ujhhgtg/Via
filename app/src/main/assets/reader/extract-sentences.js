(function () {
  try {
    var e = document.getElementsByClassName("via-reader-body"),
      n = e.length > 0 ? e[0].innerText : document.body.innerText;
    return JSON.stringify(n.split("\n"));
  } catch (e) {}
})();
