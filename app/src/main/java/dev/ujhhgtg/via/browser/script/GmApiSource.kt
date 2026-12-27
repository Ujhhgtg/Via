package dev.ujhhgtg.via.browser.script

import java.util.UUID
import org.json.JSONObject



/** Userscript API source and native bridge message format. */
object GmApiSource {

    fun request(str: String, str2: String, str3: String, str4: String, str5: String?): String {
        var str5 = str5
        val sb2: StringBuilder = StringBuilder()
        sb2.append("window.")
        sb2.append(str2)
        sb2.append("(JSON.stringify({secret:'")
        sb2.append(str)
        sb2.append("', identifier:'")
        sb2.append(str3)
        sb2.append("', name:'")
        sb2.append(str4)
        sb2.append("', 'arguments':")
        if (str5 == null) {
            str5 = "{}"
        }
        sb2.append(str5)
        sb2.append("}), '")
        sb2.append(str)
        sb2.append("')")
        return sb2.toString()
    }

    fun installationRequest(str: String, str2: String, str3: String, str4: String?): String {
        var str4 = str4
        val sb2: StringBuilder = StringBuilder()
        sb2.append("window.")
        sb2.append(str2)
        sb2.append("(JSON.stringify({secret:'")
        sb2.append(str)
        sb2.append("', name:'")
        sb2.append(str3)
        sb2.append("', 'arguments':")
        if (str4 == null) {
            str4 = "{}"
        }
        sb2.append(str4)
        sb2.append("}), '")
        sb2.append(str)
        sb2.append("')")
        return sb2.toString()
    }

    fun scriptApi(scriptId: String, secret: String, grantMask: Int): String {
        var str: String
        var str2: String
        var j0Var: GmApiSource
        var str3: String
        var str4: String
        var str5: String
        val apiPrefix: String = identifier("GM_" + secret + '_')
        val bridgeName: String = identifier("NP_$secret")
        var str6: String = ((("var unsafeWindow = window;\nconst GM = {};\n" + captureBridge(bridgeName)) + "const " + apiPrefix + "info = function() {let cached; const obj = {}; Object.defineProperty(obj, 'VALUE', {get: function() {if (cached == undefined) {cached = JSON.parse(" + request(secret, bridgeName, scriptId, "info", null) + ");} return cached;}, configurable: false, enumerable: true}); return obj;}();\n") + "const GM_info = " + apiPrefix + "info.VALUE;\n") + "GM.info = " + apiPrefix + "info.VALUE;\n"
        if (grantMask == 0) {
            return str6
        }
        val anyValueCodec = GmGrant.GM_SET_VALUE or GmGrant.GM_GET_VALUE or GmGrant.GM_DOT_GET_VALUE or GmGrant.GM_DOT_SET_VALUE
        if ((anyValueCodec and grantMask) != 0) {
            str = apiPrefix + "JSONStringify"
            str2 = apiPrefix + "JSONParse"
            str6 = (str6 + function(str, "v", "return JSON.stringify(v,function(k,v){if(typeof v==='bigint'){return undefined}if(v instanceof Number){return '{}';}if(v!==v){return 'NaN'}if(v===Infinity){return 'Infinity'}if(v===-Infinity){return '-Infinity'}return v});")) + function(str2, "v", "return JSON.parse(v,function(k,v){if(v==='{}'){return {}}if(v==='NaN'){return NaN}if(v==='Infinity'){return Infinity}if(v==='-Infinity'){return -Infinity}return v});")
        } else {
            str = "JSON.stringify"
            str2 = "JSON.parse"
        }
        var string: String = str6
        val str7: String = str
        val str8: String = str2
        if (((GmGrant.GM_SET_VALUE or GmGrant.GM_DOT_SET_VALUE) and grantMask) != 0) {
            val str9: String = apiPrefix + "setValue"
            var str10: String = string + function(str9, "name, value", "v = value; try {v = " + str7 + "(v);} catch(e) {};" + request(secret, bridgeName, scriptId, "setValue", "{name: name, value: v}") + ';')
            if ((grantMask and GmGrant.GM_SET_VALUE) != 0) {
                str10 = (str10 + legacyAlias(str9, "setValue")) + "var GM_setValues=function(a){if(a)for(var b in a)GM_setValue(b,a[b])};\n"
            }
            string = str10
            if ((grantMask and GmGrant.GM_DOT_SET_VALUE) != 0) {
                string = (string + modernAlias(str9, "setValue", "name, value", true)) + "GM.setValues=function(a){return new Promise(function(c,d){if(a){for(var b in a)" + str9 + "(b,a[b]);c()}else d(\"No data\")})};\n"
            }
        }
        if (((GmGrant.GM_GET_VALUE or GmGrant.GM_DOT_GET_VALUE) and grantMask) != 0) {
            val str11: String = apiPrefix + "getValue"
            var str12: String = string + function(str11, "name, defaultValue", "var dv = defaultValue;try {dv = " + str7 + "(defaultValue);} catch(e) {};var v = " + request(secret, bridgeName, scriptId, "getValue", "{name: name, value: dv}") + ";if(v == 'undefined') { return undefined; };try {v = " + str8 + "(v);} catch(e) {};return v;")
            if ((grantMask and GmGrant.GM_GET_VALUE) != 0) {
                str12 = (str12 + legacyAlias(str11, "getValue")) + "var GM_getValues=function(b){var c={};if(!b)return c;if(Array.isArray(b))for(var a in b)c[a]=GM_getValue(a);else for(a in b)c[a]=GM_getValue(a,b[a]);return c};\n"
            }
            string = str12
            if ((grantMask and GmGrant.GM_DOT_GET_VALUE) != 0) {
                string = (string + modernAlias(str11, "getValue", "name, defaultValue", true)) + "GM.getValues=function(a){return new Promise(function(d,c){if(a){c={};if(!a)return d({});if(Array.isArray(a))for(var b in a)c[b]=" + str11 + "(b);else for(b in a)c[b]=" + str11 + "(b,a[b]);d(c)}else c(\"No data\")})};\n"
            }
        }
        if (((GmGrant.GM_DELETE_VALUE or GmGrant.GM_DOT_DELETE_VALUE) and grantMask) != 0) {
            val str13: String = apiPrefix + "deleteValue"
            var str14: String = string + function(str13, "name", request(secret, bridgeName, scriptId, "deleteValue", "{name: name}") + ';')
            if ((grantMask and GmGrant.GM_DELETE_VALUE) != 0) {
                str14 = (str14 + legacyAlias(str13, "deleteValue")) + "var GM_deleteValues=function(a){if(a&&\"number\"===typeof a.length)for(var b=0,c=a.length;b<c;b++)try{GM_deleteValue(a[b])}catch(d){}};\n"
            }
            string = str14
            if ((grantMask and GmGrant.GM_DOT_DELETE_VALUE) != 0) {
                string = (string + modernAlias(str13, "deleteValue", "name", true)) + "GM.deleteValues=function(b){return new Promise(function(c,a){if(b&&\"number\"===typeof b.length){a=0;for(var d=b.length;a<d;a++)try{" + str13 + "(b[a])}catch(e){}c()}else a(\"No array\")})};\n"
            }
        }
        if (((GmGrant.GM_LIST_VALUES or GmGrant.GM_DOT_LIST_VALUES) and grantMask) != 0) {
            val str15: String = apiPrefix + "listValues"
            var str16: String = string + function(str15, "", "var s = " + request(secret, bridgeName, scriptId, "listValues", null) + ";return s.split(\",\");")
            if ((grantMask and GmGrant.GM_LIST_VALUES) != 0) {
                str16 += legacyAlias(str15, "listValues")
            }
            string = str16
            if ((grantMask and GmGrant.GM_DOT_LIST_VALUES) != 0) {
                string += modernAlias(str15, "listValues", "", true)
            }
        }
        if (((GmGrant.GM_ADD_ELEMENT or GmGrant.GM_DOT_ADD_ELEMENT) and grantMask) != 0) {
            val str17: String = apiPrefix + "addElement"
            var str18: String = string + function(str17, "parent, tag, attrs, callback", "if (typeof parent === 'string') { return $str17(undefined, parent, tag || {}, attrs); }var e = document.createElement(tag);if (attrs) {for (var k in attrs) { if (k == 'textContent') { e.textContent = attrs[k]; continue; }; try{e.setAttribute(k, attrs[k]);}catch(e){} };};if (parent == undefined && document) { parent = document.head || document.documentElement; }if (parent) { parent.appendChild(e); };if (callback) { callback() }return e;")
            if ((grantMask and GmGrant.GM_ADD_ELEMENT) != 0) {
                str18 += legacyAlias(str17, "addElement")
            }
            string = str18
            if ((grantMask and GmGrant.GM_DOT_ADD_ELEMENT) != 0) {
                string += modernAlias(str17, "addElement", "parent, tag, attrs, callback", true)
            }
        }
        if (((GmGrant.GM_ADD_STYLE or GmGrant.GM_DOT_ADD_STYLE) and grantMask) != 0) {
            val str19: String = apiPrefix + "addStyle"
            var str20: String = string + function(str19, "css, callback", "if (!css) { return; };var h = document.head || document.documentElement;if (!h) { return; };var e = document.createElement('style');e.type = 'text/css';e.textContent = css;h.appendChild(e);if (callback) { callback() }return e;")
            if ((grantMask and GmGrant.GM_ADD_STYLE) != 0) {
                str20 += legacyAlias(str19, "addStyle")
            }
            string = str20
            if ((grantMask and GmGrant.GM_DOT_ADD_STYLE) != 0) {
                string += modernAlias(str19, "addStyle", "css, callback", true)
            }
        }
        if ((grantMask and GmGrant.GM_LOG) != 0) {
            string = string + "var GM_log = function(message) {" + request(secret, bridgeName, scriptId, "log", "{message: message}") + "};\n"
        }
        if (((GmGrant.GM_GET_RESOURCE_URL or GmGrant.GM_DOT_GET_RESOURCE_URL) and grantMask) != 0) {
            val str21: String = apiPrefix + "getResourceURL"
            val sb2: StringBuilder = StringBuilder()
            sb2.append("var r = ")
            j0Var = this
            sb2.append(j0Var.request(secret, bridgeName, scriptId, "getResourceURL", "{resource: resourceName}"))
            sb2.append(";if (r === 'undefined') {return null} return r;")
            var str22: String = string + j0Var.function(str21, "resourceName", sb2.toString())
            if ((grantMask and GmGrant.GM_GET_RESOURCE_URL) != 0) {
                str22 += j0Var.legacyAlias(str21, "getResourceURL")
            }
            string = str22
            if ((GmGrant.GM_DOT_GET_RESOURCE_URL and grantMask) != 0) {
                string += j0Var.modernAlias(str21, "getResourceUrl", "resourceName", true)
            }
        } else {
            j0Var = this
        }
        if ((grantMask and GmGrant.GM_GET_RESOURCE_TEXT) != 0) {
            val str23: String = apiPrefix + "getResourceText"
            string += j0Var.function(str23, "resourceName", "var r = " + j0Var.request(secret, bridgeName, scriptId, "getResourceText", "{resource: resourceName}") + ";if (r === 'undefined') {return null} return r;")
            string += j0Var.legacyAlias(str23, "getResourceText")
        }
        if (((GmGrant.GM_SET_CLIPBOARD or GmGrant.GM_DOT_SET_CLIPBOARD) and grantMask) != 0) {
            val str24: String = apiPrefix + "setClipboard"
            var str25: String = string + j0Var.function(str24, "data, type", j0Var.request(secret, bridgeName, scriptId, "setClipboard", "{data: data, type: type}") + ';')
            if ((grantMask and GmGrant.GM_SET_CLIPBOARD) != 0) {
                str25 += j0Var.legacyAlias(str24, "setClipboard")
            }
            string = str25
            if ((GmGrant.GM_DOT_SET_CLIPBOARD and grantMask) != 0) {
                string += j0Var.modernAlias(str24, "setClipboard", "data, type", false)
            }
        }
        if ((grantMask and GmGrant.GM_DOWNLOAD) != 0) {
            val sb3: StringBuilder = StringBuilder()
            sb3.append(string)
            sb3.append("var GM_download = function(url, name) {if ((typeof url) == 'object') {name = url.name;url = url.url;};if (!name) { name = ''; };")
            str3 = scriptId
            sb3.append(j0Var.request(secret, bridgeName, str3, "download", "{url: url, name: name}"))
            sb3.append(";};\n")
            string = sb3.toString()
        } else {
            str3 = scriptId
        }
        if (((GmGrant.GM_XHR or GmGrant.GM_DOT_XHR) and grantMask) != 0) {
            val str26: String = string + "var generateRandomString=function(c){for(var a=\"\",b=0;b<c;b++)a+=\"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz\".charAt(Math.floor(62*Math.random()));return a};\n"
            val str27: String = apiPrefix + "xmlhttpRequest"
            val strK3: String = j0Var.identifier("V_" + str3 + UUID.randomUUID().toString() + '_')
            var str28: String = ((str26 + j0Var.function(str27, "details", "if(window.via_gm && window!==window.top)return;var identifier = generateRandomString(8);var reg = function(fn, suffix){if(!fn)return undefined;var k = identifier + '" + strK3 + "' + suffix;Object.defineProperty(window, k, {value: fn, configurable: true, writable: false, enumerable: false});return k;};var d = Object.assign({}, details);if (d.onabort) d.onabort = reg(d.onabort, 'GM_onAbortCallback');if (d.onerror) d.onerror = reg(d.onerror, 'GM_onErrorCallback');if (d.onload) d.onload = reg(d.onload, 'GM_onLoadCallback');if (d.onloadstart) d.onloadstart = reg(d.onloadstart, 'GM_onLoadStartCallback');if (d.onprogress) d.onprogress = reg(d.onprogress, 'GM_onProgressCallback');if (d.onreadystatechange) d.onreadystatechange = reg(d.onreadystatechange, 'GM_onReadyStateChange');if (d.ontimeout) d.ontimeout = reg(d.ontimeout, 'GM_onTimeoutCallback');if (d.upload && d.upload.onprogress) { d.upload = Object.assign({}, d.upload, {onprogress: reg(d.upload.onprogress, 'GM_uploadOnProgressCallback')}); }if (d.data instanceof FormData) { d.data = new URLSearchParams(d.data).toString(); }if (d.data instanceof Array) { d.data = d.data.join(','); }if (d.data instanceof URLSearchParams) { d.data = d.data.toString(); }d.v_ua = navigator.userAgent;" + j0Var.request(secret, bridgeName, str3, "xmlhttpRequest", "{details: JSON.stringify(d)}") + ';')) + str27 + ".UNSENT=0;" + str27 + ".OPENED=1;" + str27 + ".HEADERS_RECEIVED=2;" + str27 + ".LOADING=3;" + str27 + ".DONE=4;\n") + str27 + ".RESPONSE_TYPE_ARRAYBUFFER='arraybuffer';" + str27 + ".RESPONSE_TYPE_BLOB='blob';" + str27 + ".RESPONSE_TYPE_DOCUMENT='document';" + str27 + ".RESPONSE_TYPE_JSON='json';" + str27 + ".RESPONSE_TYPE_STREAM='stream';" + str27 + ".RESPONSE_TYPE_TEXT='text';\n"
            if ((grantMask and GmGrant.GM_XHR) != 0) {
                str28 += j0Var.legacyAlias(str27, "xmlhttpRequest")
            }
            string = str28
            if ((GmGrant.GM_DOT_XHR and grantMask) != 0) {
                string += j0Var.modernAlias(str27, "xmlHttpRequest", "details", false)
            }
        }
        if ((grantMask and (GmGrant.GM_ADD_VALUE_CHANGE_LISTENER or GmGrant.GM_REMOVE_VALUE_CHANGE_LISTENER)) != 0) {
            val notify = notifyName(scriptId, secret)
            string += "var ${apiPrefix}valueListeners = Object.create(null), ${apiPrefix}nextValueListener = 0;\n"
            string += "Object.defineProperty(window, ${JSONObject.quote(notify)}, {configurable: true, value: function(name, newRaw, oldRaw, remote) { var decode = function(v) { if (v === null || v === 'undefined') return undefined; try { return " + str8 + "(v); } catch(e) { return v; } }; var n = decode(newRaw), o = decode(oldRaw); for (var id in ${apiPrefix}valueListeners) { var item = ${apiPrefix}valueListeners[id]; if (item && item.name === name) { try { item.callback(name, o, n, !!remote); } catch(e) {} } } }});\n"
            if ((grantMask and GmGrant.GM_ADD_VALUE_CHANGE_LISTENER) != 0) {
                string += "var GM_addValueChangeListener = function(name, callback) { if (typeof callback !== 'function') return 0; var id = ++${apiPrefix}nextValueListener; ${apiPrefix}valueListeners[id] = {name: name, callback: callback}; return id; };\n"
            }
        }
        if ((grantMask and GmGrant.GM_REMOVE_VALUE_CHANGE_LISTENER) != 0) {
            string += "var GM_removeValueChangeListener = function(listenerId) { delete ${apiPrefix}valueListeners[listenerId]; return true; };\n"
        }
        if (((GmGrant.GM_OPEN_IN_TAB or GmGrant.GM_DOT_OPEN_IN_TAB) and grantMask) != 0) {
            val str29: String = apiPrefix + "openInTab"
            val sb4: StringBuilder = StringBuilder()
            sb4.append("if ((typeof options) != 'object') { options = { active: (!options ? false : true) }}; ")
            str4 = scriptId
            str5 = secret
            sb4.append(j0Var.request(str5, bridgeName, str4, "openInTab", "{url: url, options: JSON.stringify(options)}"))
            sb4.append(';')
            var str30: String = string + j0Var.function(str29, "url, options", sb4.toString())
            if ((GmGrant.GM_OPEN_IN_TAB and grantMask) != 0) {
                str30 += j0Var.legacyAlias(str29, "openInTab")
            }
            string = str30
            if ((GmGrant.GM_DOT_OPEN_IN_TAB and grantMask) != 0) {
                string += j0Var.modernAlias(str29, "openInTab", "url, options", false)
            }
        } else {
            str4 = scriptId
            str5 = secret
        }
        if (((GmGrant.GM_REGISTER_MENU_COMMAND or GmGrant.GM_DOT_REGISTER_MENU_COMMAND) and grantMask) != 0) {
            val str31: String = apiPrefix + "registerMenuCommand"
            var str32: String = string + j0Var.function(str31, "name, func, key",
                "if (!func) { return; };if (!window['$str5']) window['$str5'] = {};if (!window['$str5']['gm_menus']) window['$str5']['gm_menus'] = {};if (!window['$str5']['gm_menus']['$str4']) window['$str5']['gm_menus']['$str4'] = {};window['$str5']['gm_menus']['$str4'][name] = func;return name;"
            )
            if ((GmGrant.GM_REGISTER_MENU_COMMAND and grantMask) != 0) {
                str32 += j0Var.legacyAlias(str31, "registerMenuCommand")
            }
            string = if ((grantMask and GmGrant.GM_DOT_REGISTER_MENU_COMMAND) != 0) {
                str32 + j0Var.modernAlias(str31, "registerMenuCommand", "name, func, key", false)
            } else {
                str32
            }
        }
        if (((GmGrant.GM_UNREGISTER_MENU_COMMAND or GmGrant.GM_DOT_REGISTER_MENU_COMMAND) and grantMask) != 0) {
            val str33: String = apiPrefix + "unregisterMenuCommand"
            string = (string + j0Var.function(str33, "name",
                "if (!name) { return; };if (!window['$str5']) { return; }if (!window['$str5']['gm_menus']) { return; }if (!window['$str5']['gm_menus']['$str4']) { return; }delete window['$str5']['gm_menus']['$str4'][name];"
            )) + j0Var.legacyAlias(str33, "unregisterMenuCommand")
            if ((grantMask and GmGrant.GM_DOT_REGISTER_MENU_COMMAND) != 0) {
                string += j0Var.modernAlias(str33, "unregisterMenuCommand", "name", false)
            }
        }
        if (((GmGrant.GM_NOTIFICATION or GmGrant.GM_DOT_NOTIFICATION) and grantMask) != 0) {
            if ((GmGrant.GM_NOTIFICATION and grantMask) != 0) {
                string += "var GM_notification = function() {};\n"
            }
            if ((GmGrant.GM_DOT_NOTIFICATION and grantMask) != 0) {
                return string + "GM.notification = function() {};\n"
            }
        }
        return string
    }

    fun installationApi(secret: String): String {
        val strK: String = identifier("NP_$secret")
        return "(function () {let key = 'via-fake-tampermonkey';if (window[key]) {return;};" + captureBridge(strK) + "try {window[key] = true;window.external.Tampermonkey = {getVersion: function(e) {e({version:'4.5.1', id: 'Via'});},openOptions: function(e, t) {" + installationRequest(secret, strK, "openOptions", "{name: e, namespace: t}") + ";},isInstalled: function(e, t, n) {var v = " + installationRequest(secret, strK, "isInstalled", "{name: e, namespace: t}") + ";if(v === 'undefined') { return; };try {v = JSON.parse(v);} catch(e) {};n(v);}}} catch (err) {}})();"
    }

    fun legacyAlias(str: String, str2: String): String {
        return "var GM_$str2 = $str;\n"
    }

    fun modernAlias(str: String, str2: String, str3: String, z10: Boolean): String {
        if (!z10) {
            return "GM.$str2 = $str;\n"
        }
        return "GM.$str2 = function($str3) { return new Promise(function(resolve, reject) { resolve($str($str3));});};\n"
    }

    fun function(str: String?, str2: String?, str3: String?): String {
        var str3 = str3
        var str2 = str2
        if (str.isNullOrEmpty()) {
            return ""
        }
        if (str2 == null) {
            str2 = ""
        }
        if (str3 == null) {
            str3 = ""
        }
        return "var $str = function($str2) { $str3 };\n"
    }

    fun captureBridge(str: String): String {
        return "if(!window.$str) {const nativePrompt = window.via_gm && window.via_gm.call ? window.via_gm.call.bind(window.via_gm) : window.prompt;Object.defineProperty(window, '$str', {value: nativePrompt,writable: false,configurable: false,enumerable: true});}"
    }

    fun deliverCallbacks(
        strArr: Array<out String?>?,
        str: String?,
        cleanupNames: Array<out String?>? = null,
    ): String? {
        if (strArr.isNullOrEmpty()) {
            return null
        }
        val calls = StringBuilder()
        for (str4 in strArr) {
            if (!str4.isNullOrEmpty()) {
                val q = dev.ujhhgtg.via.browser.DocumentScripts.jsString(str4)
                calls.append("if(typeof window[").append(q).append("]==='function'){try{window[").append(q).append("](obj);}catch(e){}}")
            }
        }
        if (calls.isEmpty()) {
            return null
        }
        val cleanup = StringBuilder()
        if (!cleanupNames.isNullOrEmpty()) {
            for (name in cleanupNames) {
                if (!name.isNullOrEmpty()) {
                    cleanup.append("try{delete window[").append(dev.ujhhgtg.via.browser.DocumentScripts.jsString(name)).append("];}catch(e){}")
                }
            }
        }
        val sb2 = StringBuilder()
        sb2.append("javascript:(function(){var obj=")
        sb2.append(if (str.isNullOrEmpty()) "undefined" else "JSON.parse($str)")
        sb2.append(";if(obj&&obj.responseType){var type=obj.responseType;if(type=='undefined'){obj.responseType=undefined;obj.response=obj.responseText;}else if(type=='json'){try{obj.response=JSON.parse(obj.responseText);}catch(e){}}else if(type=='document'){try{obj.response=new DOMParser().parseFromString(obj.responseText,'text/html');}catch(e){}}else if(type=='blob'||type=='arraybuffer'||type=='stream'){if(obj.responseDataUrl){const [metadata,data]=obj.responseDataUrl.split(',');const mime=(metadata.match(/data:([^;]+)/)||[,'application/octet-stream'])[1];const decodedData=atob(data);delete obj.responseDataUrl;obj.responseText=decodedData;const bytes=new Uint8Array(decodedData.length);for(let i=0;i<decodedData.length;i++){bytes[i]=decodedData.charCodeAt(i);}if('blob'==type){obj.response=new Blob([bytes],{type:mime});}else if('stream'==type){obj.response=new ReadableStream({start(controller){controller.enqueue(bytes);},pull(controller){controller.close();},cancel(){}});}else{obj.response=bytes.buffer;}}}else{obj.response=obj.responseText;}}")
        sb2.append(calls)
        sb2.append(cleanup)
        sb2.append("})();")
        return sb2.toString()
    }

    fun menuState(secret: String): String {
        return "javascript:var es = window['$secret']['gm_menus'];result = {};for (var k in es) {var items = es[k];var list = [];for (var i in items) {list.push(i);}result[k] = list;}JSON.stringify(result);"
    }

    fun identifier(str: String): String {
        val sb2: StringBuilder = StringBuilder()
        val length: Int = str.length
        for (i10 in 0 until length) {
            val cCharAt: Char = str[i10]
            if ((cCharAt in 'A'..<'[') || ((cCharAt in 'a'..<'{') || ((cCharAt in '0'..<':') || cCharAt == '_'))) {
                sb2.append(cCharAt)
            }
        }
        val string: String = sb2.toString()
        return string
    }

    /** A page-visible global, so it is derived from the bridge secret without revealing it. */
    fun notifyName(scriptId: String, secret: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest("$secret:$scriptId".toByteArray(Charsets.UTF_8))
        return "VIA_GM_NOTIFY_" + digest.take(16).joinToString("") { "%02x".format(it) }
    }
}
