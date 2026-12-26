var $jscomp = $jscomp || {};
$jscomp.scope = {};
$jscomp.arrayIteratorImpl = function (e) {
  var f = 0;
  return function () {
    return f < e.length ? { done: !1, value: e[f++] } : { done: !0 };
  };
};
$jscomp.arrayIterator = function (e) {
  return { next: $jscomp.arrayIteratorImpl(e) };
};
$jscomp.makeIterator = function (e) {
  var f = "undefined" != typeof Symbol && Symbol.iterator && e[Symbol.iterator];
  if (f) return f.call(e);
  if ("number" == typeof e.length) return $jscomp.arrayIterator(e);
  throw Error(String(e) + " is not an iterable or ArrayLike");
};
(function () {
  var e = [
      {
        name: "CSDN",
        url: "blog.csdn.net",
        handles: [
          { type: "click", item: ".hide-preCode-bt" },
          { type: "display", item: ".hide-article-box" },
          { type: "display", item: ".btn_mod" },
          { type: "height", item: ".article_content" },
          { type: "display", item: ".readall_box" },
          { type: "click", item: ".btn_comment_readmore" },
        ],
      },
      {
        name: "CSDN\u95ee\u7b54",
        url: "ask.csdn.net/questions",
        handles: [
          { type: "display", item: ".expandBtn" },
          { type: "height", item: ".normal-style" },
          { type: "click", item: ".ic_ask_down_reeow" },
        ],
      },
      {
        name: "CSDN\u4e0b\u8f7d",
        url: "download.csdn.net/download",
        handles: [
          { type: "click", item: ".fl" },
          { type: "click", item: ".unfold-font" },
          { type: "click", item: ".el-button--text" },
        ],
      },
      {
        name: "CSDN\u6587\u5e93",
        url: "wenku.csdn.net/answer/",
        handles: [{ type: "click", item: ".text-all" }],
      },
      {
        name: "it1352",
        url: "it1352.com",
        handles: [
          { type: "display", item: ".arc-body-main-more" },
          { type: "height", item: ".arc-body-main" },
        ],
      },
      {
        name: "\u7f16\u7a0b\u4e4b\u5bb6",
        url: "jb51.cc",
        handles: [
          { type: "display", item: "#read-more-wrap" },
          { type: "height", item: "#container" },
          { type: "height", item: ".read-more-hidden" },
        ],
      },
      {
        name: "\u7b80\u4e66",
        url: "jianshu.com/p",
        handles: [
          { type: "display", item: ".collapse-tips" },
          { type: "height", item: ".collapse-free-content" },
          { type: "overflow", item: "body" },
        ],
        fun: function () {
          var c = document.createElement("style");
          c.innerText =
            ".collapse-free-content::after {height: 0px !important}";
          document.head.appendChild(c);
        },
      },
      {
        name: "\u77e5\u4e4e",
        url: "www.zhihu.com/question",
        handles: [
          { type: "display", item: ".ContentItem-rightButton" },
          { type: "height", item: ".RichContent-inner--collapsed" },
        ],
        fun: function () {
          var c = document.createElement("style");
          c.innerText +=
            ".RichContent--unescapable.is-collapsed .RichContent-inner {mask-image: unset !important;}";
          c.innerText +=
            ".RichContent.is-collapsed {cursor: unset !important;}";
          document.head.append(c);
        },
      },
      {
        name: "\u767e\u5ea6\u7ecf\u9a8c",
        url: "jingyan.baidu.com/article",
        handles: [
          { type: "display", item: ".read-whole-mask" },
          { type: "height", item: ".exp-content-container" },
          { type: "click", item: ".more-img-opt" },
        ],
      },
      {
        name: "\u767e\u5ea6\u77e5\u9053",
        url: "zhidao.baidu.com/question",
        handles: [
          { type: "display", item: ".w-detail-display-btn" },
          { type: "height", item: ".w-detail-container" },
          { type: "display", item: ".wgt-best-mask" },
          { type: "height", item: ".best-text" },
          { type: "display", item: ".wgt-answers-mask" },
          { type: "height", item: ".answer-text" },
          { type: "display", item: "#show-hide-container" },
          { type: "classList", item: ".answer", remove: "answer-hide" },
          { type: "display", item: ".show-answer-dispute" },
          { type: "classList", item: ".answer", remove: "answer-dispute-hide" },
        ],
      },
      {
        name: "\u767e\u5ea6\u767e\u79d1",
        url: "baike.baidu.com/item",
        handles: [
          { type: "click", item: ".layout-icons_down-arrow" },
          { type: "display", item: "#ui_refresh_down" },
        ],
        fun: function () {
          document
            .querySelector(".yx-load-more-inner")
            .dispatchEvent(new Event("tap"));
        },
      },
      {
        name: "\u767e\u5ea6\u8d34\u5427",
        url: "tieba.baidu.com/p",
        handles: [
          { type: "display", item: ".replace_tip" },
          { type: "height", item: ".replace_div" },
          { type: "click", item: ".j_lzl_m" },
        ],
      },
      {
        name: "\u767e\u5ea6\u6587\u5e93\u624b\u673a\u72481",
        url: "wk.baidu.com/view",
        handles: [
          { type: "height", item: ".reader-copy" },
          { type: "display", item: ".blur-bg" },
        ],
        fun: function () {
          var c = document.querySelector(".fold-pager");
          c && c.style.setProperty("margin-top", "0px");
        },
      },
      {
        name: "\u767e\u5ea6\u6587\u5e93\u624b\u673a\u72482",
        url: "tanbi.baidu.com/h5apptopic/browse/",
        handles: [{ type: "display", item: ".continue-read-wrap" }],
        fun: function () {
          document.querySelector("#read-view").setAttribute("scrolling", "yes");
        },
      },
      {
        name: "\u767e\u5bb6\u9898\u5e93",
        url: "easylearn.baidu.com/edu-page/",
        handles: [
          { type: "display", item: ".shiti-answer .mask" },
          { type: "height", item: ".shiti-answer .analysis-text" },
          { type: "height", item: ".question-cont .tigan" },
          { type: "height", item: ".question-cont .tigan .mask" },
        ],
      },
      {
        name: "\u767e\u5bb6\u53f7",
        url: "baijiahao.baidu.com/s",
        handles: [
          { type: "display", item: ".oPadding" },
          { type: "height", item: ".mainContent" },
          { type: "height", item: "#mainContentContainer" },
          { type: "display", item: ".foldMaskWrapper" },
        ],
      },
      {
        name: "\u767e\u5ea6\u65b0\u95fb",
        url: "mbd.baidu.com/newspage/data",
        handles: [
          { type: "display", item: "[class^=foldMaskWrapper-]" },
          { type: "height", item: "#dynamicItem" },
          { type: "display", item: ".foldMaskWrapper" },
          { type: "height", item: "#mainContentContainer" },
        ],
      },
      {
        name: "\u65b0\u6d6a\u65b0\u95fb",
        url: "sina.cn",
        handles: [
          { type: "display", item: ".look_more" },
          { type: "height", item: ".s_card" },
        ],
      },
      {
        name: "\u7f51\u6613\u65b0\u95fb",
        url: "3g.163.com",
        handles: [
          { type: "display", item: ".show_article" },
          { type: "height", item: "article" },
        ],
      },
      {
        name: "\u641c\u72d0\u65b0\u95fb",
        url: "sohu.com/a",
        handles: [
          { type: "display", item: ".lookall-box" },
          { type: "height", item: "#mp-editor" },
        ],
        fun: function () {
          onload = function () {
            document.querySelector("#artLookAll").click();
            clearInterval(g);
          };
        },
      },
      {
        name: "\u817e\u8baf\u65b0\u95fb",
        url: "view.inews.qq.com/",
        handles: [
          { type: "display", item: "[class^=show-more_outer__]" },
          { type: "display", item: "[class^=show-more-article_cover__]" },
          { type: "height", item: "[class^=show-more_height-not-full__]" },
        ],
      },
      {
        name: "\u51e4\u51f0\u65b0\u95fb",
        url: "ifeng.com/",
        handles: [
          { type: "display", item: "[class^=index_more_]" },
          { type: "display", item: "[class^=index_tip_" },
          { type: "height", item: "[class^=index_main_content_]" },
          { type: "display", item: ".showall" },
          { type: "height", item: ".article" },
          { type: "display", item: "[class^=more]" },
          { type: "height", item: "[class^=main_content]" },
          { type: "click", item: "[class^=index_videoBrefTextBtn_]" },
          { type: "click", item: ".yxqw" },
          { type: "click", item: "[class^=index_shadow_]" },
        ],
      },
      {
        name: "\u6f8e\u6e43\u65b0\u95fb",
        url: "m.thepaper.cn/newsDetail_forward",
        handles: [
          { type: "display", item: "#clickForMore" },
          { type: "height", item: ".newsdetail_body" },
        ],
      },
      {
        name: "\u65b0\u4eac\u62a5",
        url: "m.bjnews.com.cn/detail/",
        handles: [
          { type: "display", item: ".shade" },
          { type: "height", item: ".article" },
        ],
      },
      {
        name: "\u592e\u5e7f\u7f51",
        url: "cnr.cn",
        handles: [
          { type: "display", item: "#readmore" },
          { type: "height", item: "#perny-main" },
        ],
      },
      {
        name: "\u73af\u7403\u7f511",
        url: "huanqiu.com/article/",
        handles: [{ type: "click", item: ".unfold-btn" }],
      },
      {
        name: "\u73af\u7403\u7f512",
        url: "3w.huanqiu.com/a/",
        handles: [{ type: "click", item: "#more" }],
      },
      {
        name: "\u4e2d\u534e\u7f51",
        url: "china.com/",
        handles: [
          { type: "click", item: ".nextPage" },
          { type: "display", item: "#js-continue-reading" },
          { type: "display", item: "#js_continue_read_btn" },
          { type: "height", item: "#artiCon" },
        ],
      },
      {
        name: "\u4eca\u65e5\u5934\u6761:\u79fb\u52a8\u7248",
        url: "m.toutiao.com/article/",
        handles: [
          { type: "display", item: ".toggle-button-container" },
          { type: "display", item: ".arrow-container" },
          { type: "display", item: ".content-shadow.style-3" },
          { type: "height", item: ".content" },
        ],
      },
      {
        name: "\u4eca\u65e5\u5934\u6761:PC\u7248",
        url: "www.toutiao.com/article/",
        handles: [
          { type: "display", item: ".expand-button-wrapper" },
          { type: "height", item: ".expand-container" },
        ],
      },
      {
        name: "\u4e1c\u65b9\u8d44\u8baf",
        url: "mini.eastday.com/",
        handles: [
          { type: "display", item: ".Unfolded-btn" },
          { type: "height", item: ".article-content" },
        ],
      },
      {
        name: "\u4e01\u9999\u56ed",
        url: "dxy.cn",
        handles: [
          { type: "height", item: ".dicussion-text" },
          { type: "display", item: "[class^=contentWrapBottom___]" },
          { type: "height", item: "[class^=contentWrap___]" },
          { type: "display", item: ".show-all" },
          { type: "height", item: ".article__content" },
        ],
      },
      {
        name: "\u5065\u5eb7\u754c",
        url: "www.cn-healthcare.com/",
        handles: [
          { type: "display", item: ".mask" },
          { type: "height", item: "#artbody" },
        ],
      },
      {
        name: "\u6709\u6765\u533b\u751f",
        url: "m.youlai.cn/",
        handles: [
          { type: "display", item: ".showBtn--nqouA" },
          { type: "height", item: ".show-more" },
        ],
      },
      {
        name: "B\u7ad9\u52a8\u6001",
        url: "space.bilibili.com/",
        handles: [],
        fun: function () {
          var c = document.querySelectorAll(".folded");
          c = $jscomp.makeIterator(c);
          for (var d = c.next(); !d.done; d = c.next())
            d.value.className = "bili-rich-text__content";
          c = document.querySelectorAll(".bili-rich-text__action");
          c = $jscomp.makeIterator(c);
          for (d = c.next(); !d.done; d = c.next())
            d.value.innerText = "\u6536\u8d77";
        },
      },
      {
        name: "B\u7ad9\u4e13\u680f",
        url: "m.bilibili.com/opus/",
        handles: [
          { type: "display", item: ".opus-read-more" },
          { type: "classList", item: ".opus-module-content", remove: "limit" },
          {
            type: "classList",
            item: ".opus-module-content",
            remove: "show-read-text",
          },
        ],
      },
      {
        name: "\u5fae\u535a\u6587\u7ae0PC\u7248",
        url: "weibo.com/ttarticle/p/show?id=",
        handles: [
          { type: "height", item: ".WB_editor_iframe_new" },
          { type: "display", item: ".btn_line" },
        ],
      },
      {
        name: "\u8c46\u74e3",
        url: "douban.com",
        handles: [
          { type: "display", item: ".oia-readall" },
          { type: "height", item: ".note-content" },
        ],
        fun: function () {
          var c = document.querySelector(".subject-intro p");
          try {
            var d = c.getAttribute("data-content");
            d && (c.innerText = d);
          } catch (b) {}
          onload = function () {
            var b = document.querySelectorAll(".LinesEllipsis-readmore");
            b = $jscomp.makeIterator(b);
            for (var a = b.next(); !a.done; a = b.next()) a.value.click();
            b = document.querySelectorAll(".expand,.a_show_full,.fold-switch");
            b = $jscomp.makeIterator(b);
            for (a = b.next(); !a.done; a = b.next()) a.value.click();
          };
        },
      },
      {
        name: "\u5f00\u6e90\u4e2d\u56fd",
        url: "www.oschina.net/p/",
        handles: [
          { type: "display", item: ".collapse-bar" },
          { type: "height", item: ".article-detail" },
        ],
      },
      {
        name: "\u963f\u91cc\u4e91\u5f00\u53d1\u8005\u793e\u533a",
        url: "developer.aliyun.com/article",
        handles: [
          { type: "height", item: ".article-hide-content" },
          { type: "display", item: ".article-hide-box" },
        ],
      },
      {
        name: "\u817e\u8baf\u4e91\u5f00\u53d1\u8005\u793e\u533a",
        url: "cloud.tencent.com/developer/article/",
        handles: [
          { type: "height", item: ".com-markdown-collpase-main" },
          { type: "display", item: ".com-markdown-collpase-toggle" },
          { type: "height", item: ".cdc-expand-area__main" },
          { type: "display", item: ".cdc-expand-area__toggle" },
        ],
      },
      {
        name: "\u534e\u4e3a\u4e91\u5f00\u53d1\u8005\u793e\u533a",
        url: "huaweicloud.csdn.net/",
        handles: [
          { type: "height", item: ".user-article" },
          { type: "display", item: ".article-show-more" },
        ],
      },
      {
        name: "360\u56fe\u4e66\u9986\u624b\u673a\u7248",
        url: "www.360doc.cn/article/",
        handles: [
          { type: "display", item: ".article_showall" },
          { type: "height", item: ".article" },
        ],
      },
      {
        name: "360\u56fe\u4e66\u9986PC\u7248",
        url: "www.360doc.com/content/",
        handles: [{ type: "classList", item: "body", remove: "articleMaxH" }],
      },
      {
        name: "\u592a\u5e73\u6d0b\u7535\u8111\u7f51",
        url: "g.pconline.com.cn/x/",
        handles: [
          { type: "display", item: ".show_article" },
          { type: "height", item: ".art-content" },
        ],
      },
      {
        name: "\u4e2d\u5173\u6751\u5728\u7ebf",
        url: "m.zol.com.cn/article/",
        handles: [
          { type: "display", item: ".unfold-article-btn" },
          { type: "height", item: ".article-content" },
        ],
      },
      {
        name: "\u6c7d\u8f66\u4e4b\u5bb6:\u65b0\u95fb",
        url: "m.autohome.com.cn/news/",
        handles: [
          { type: "display", item: "#continue_reading" },
          { type: "classList", item: "#content .fn-hide", remove: "fn-hide" },
        ],
      },
      {
        name: "\u6c7d\u8f66\u4e4b\u5bb6:\u8f66\u5bb6\u53f7",
        url: "chejiahao.m.autohome.com.cn/info/",
        handles: [
          { type: "display", item: "#continue_reading_new" },
          {
            type: "classList",
            item: ".pgc-details .fn-hide",
            remove: "fn-hide",
          },
        ],
      },
      {
        name: "\u6c7d\u8f66\u4e4b\u5bb6:\u8bba\u575b",
        url: "club.m.autohome.com.cn/bbs/",
        handles: [
          { type: "display", item: "#continue_reading" },
          { type: "height", item: "#topicContentSection" },
          {
            type: "classList",
            item: "#topicContentSection .fn-hide",
            remove: "fn-hide",
          },
        ],
      },
      {
        name: "\u6e38\u4fa0\u7f51",
        url: "3g.ali213.net",
        handles: [
          { type: "display", item: ".read-all-con" },
          { type: "display", item: ".read-all-con2" },
          { type: "height", item: ".detail-content" },
        ],
      },
      {
        name: "\u6e38\u6c11\u661f\u7a7a",
        url: "wap.gamersky.com/",
        handles: [
          { type: "display", item: ".gsAreaContextOpen" },
          { type: "height", item: "#gsAreaContext" },
        ],
      },
      {
        name: "\u7f51\u6613\u5927\u795e",
        url: "m.ds.163.com/",
        handles: [
          { type: "display", item: ".feed-page-main-controller" },
          { type: "height", item: ".feed-page__main-content" },
        ],
      },
      {
        name: "360\u6587\u6863",
        url: "wenda.so.com/q/",
        handles: [
          { type: "display", item: ".answer-part__has-folder__btn" },
          { type: "height", item: ".answer-part__has-folder" },
          { type: "display", item: ".js-unfold-page" },
          {
            type: "classList",
            item: ".hide.js-unfold-answer.answer-fold-box",
            remove: "hide",
          },
          { type: "display", item: ".overflow-cover" },
          { type: "height", item: ".max-height" },
          { type: "display", item: ".js-rest-icon" },
          { type: "classList", item: ".ans-box.hide", remove: "hide" },
        ],
      },
      {
        name: "\u5929\u773c\u67e5",
        url: "n.tianyancha.com/content",
        handles: [
          { type: "display", item: "[class^=index_other-content-more__]" },
          { type: "height", item: "[class^=index_other-content-container__]" },
        ],
      },
      {
        name: "\u5929\u6daf\u793e\u533a",
        url: "bbs.tianya.cn/m/",
        handles: [
          { type: "display", item: ".openFullPost" },
          { type: "height", item: ".onhide" },
        ],
        fun: function () {
          var c = document.createElement("style");
          c.innerHTML = ".item-lz .bd.onhide:before{content:none}";
          document.head.append(c);
        },
      },
      {
        name: "\u65b0\u6d6a\u8d22\u7ecf",
        url: "cj.sina.cn/article",
        handles: [
          { type: "display", item: ".read-unfold-box" },
          { type: "height", item: ".main-article-body" },
        ],
      },
      {
        name: "\u4e1c\u65b9\u8d22\u5bcc\u7f51",
        url: "wap.eastmoney.com/a/",
        handles: [
          { type: "display", item: ".fold-btn" },
          { type: "display", item: ".fold-arrow" },
          { type: "height", item: "#articleContent" },
          { type: "display", item: ".fold-mask" },
        ],
      },
      {
        name: "\u4e1c\u65b9\u8d22\u5bcc\u7f51:\u793e\u533a",
        url: "emcreative.eastmoney.com/",
        handles: [
          { type: "display", item: ".my_ad_wrap" },
          { type: "height", item: "#text-content" },
        ],
      },
      {
        name: "\u4e1c\u65b9\u8d22\u5bcc\u7f51:\u80a1\u5427",
        url: "mguba.eastmoney.com/",
        handles: [
          { type: "display", item: "#foldup_box" },
          { type: "height", item: "#content" },
        ],
      },
      {
        name: "\u559c\u9a6c\u62c9\u96c5",
        url: "www.ximalaya.com/",
        handles: [
          { type: "display", item: ".more-intro-wrapper" },
          { type: "height", item: ".layout-main div>article" },
        ],
      },
      {
        name: "\u559c\u9a6c\u62c9\u96c5",
        url: "m.ximalaya.com/",
        handles: [{ type: "height", item: ".stretch-box" }],
        fun: function () {
          onload = function () {
            document.querySelector(".stretch-more").parentElement.remove();
          };
        },
      },
      {
        name: "\u53e4\u8bd7\u6587\u7f51",
        url: "www.gushiwen.cn/",
        handles: [],
        fun: function () {
          for (
            var c = document.evaluate(
                "//a[contains(text(), '\u9605\u8bfb\u5168\u6587')]",
                document,
                null,
                XPathResult.ORDERED_NODE_SNAPSHOT_TYPE,
                null,
              ),
              d = 0;
            d < c.snapshotLength;
            d++
          )
            c.snapshotItem(d).click();
          clearInterval(g);
        },
      },
      {
        name: "\u6dd8\u561f\u561f",
        url: "www.taodudu.cc/news/",
        handles: [
          { type: "display", item: "#vip" },
          { type: "height", item: "#article_content" },
        ],
      },
      {
        name: "\u4ee3\u7801\u968f\u60f3\u5f55",
        url: "programmercarl.com/",
        handles: [
          { type: "display", item: "#read-more-wrap" },
          { type: "height", item: "#container" },
        ],
      },
      {
        name: "\u7a0b\u5e8f\u733fDD",
        url: "blog.didispace.com",
        handles: [
          { type: "display", item: "#read-more-wrap" },
          { type: "height", item: ".article" },
        ],
      },
      {
        name: "\u597d\u7f51\u89d2\u6536\u85cf\u5939",
        url: "wang1314.com/doc",
        handles: [
          { type: "display", item: "#show_content_bar" },
          { type: "height", item: "#art_body" },
          { type: "display", item: "#show_content_bar" },
          { type: "height", item: "#body_content" },
        ],
      },
      {
        name: "\u89c2\u5bdf\u8005\u7f51",
        url: "www.guancha.cn/economy/",
        handles: [{ type: "click", item: ".module-page-right>.last" }],
      },
    ],
    f = 0,
    g = setInterval(function () {
      100 === ++f && clearInterval(g);
      for (var c = $jscomp.makeIterator(e), d = c.next(); !d.done; d = c.next())
        if (((d = d.value), -1 !== location.href.indexOf(d.url))) {
          d.fun && d.fun();
          d = $jscomp.makeIterator(d.handles);
          for (var b = d.next(); !b.done; b = d.next()) {
            b = b.value;
            var a = document.querySelectorAll(b.item);
            if (0 !== a.length)
              if ("display" === b.type)
                for (
                  b = $jscomp.makeIterator(a), a = b.next();
                  !a.done;
                  a = b.next()
                )
                  a.value.style.display = "none";
              else if ("height" === b.type)
                for (
                  b = $jscomp.makeIterator(a), a = b.next();
                  !a.done;
                  a = b.next()
                )
                  ((a = a.value),
                    a.style.setProperty("height", "unset", "important"),
                    a.style.setProperty("min-height", "unset", "important"),
                    a.style.setProperty("max-height", "unset", "important"));
              else if ("overflow" === b.type)
                for (
                  b = $jscomp.makeIterator(a), a = b.next();
                  !a.done;
                  a = b.next()
                )
                  a.value.style.setProperty("overflow", "unset", "important");
              else if ("classList" === b.type) {
                a = $jscomp.makeIterator(a);
                for (var h = a.next(); !h.done; h = a.next())
                  h.value.classList.remove(b.remove);
              } else if ("click" === b.type)
                for (
                  b = $jscomp.makeIterator(a), a = b.next();
                  !a.done;
                  a = b.next()
                )
                  ((a = a.value),
                    null != a &&
                      "yes" !== a.getAttribute("opened") &&
                      (a.click(), a.setAttribute("opened", "yes")));
              else
                for (
                  b = $jscomp.makeIterator(a), a = b.next();
                  !a.done;
                  a = b.next()
                )
                  (a = a.value) && a.click();
          }
        }
    }, 100);
})();
