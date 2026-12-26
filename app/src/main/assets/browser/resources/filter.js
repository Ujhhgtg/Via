function filterChange() {
  var filter = document.getElementById("filter");
  var filterValue = filter.options[filter.selectedIndex].value;
  var inverted = filterValue.length > 0 && filterValue.charAt(0) == "~";
  if (inverted) {
    filterValue = filterValue.substring(1);
  }
  var rules = filterValue.split("|");
  var es = document.getElementsByClassName("box");
  var temp;
  var show;
  for (var i = 0, size = es.length; i < size; i++) {
    temp = es[i].getElementsByClassName("title")[0].innerHTML;
    show = rules.length < 1;
    for (var j = 0, jsize = rules.length; j < jsize; j++) {
      if (temp.indexOf(rules[j]) >= 0) {
        show = true;
        break;
      }
    }
    es[i].style.display = inverted != show ? "block" : "none";
  }
  filter.blur();
}
