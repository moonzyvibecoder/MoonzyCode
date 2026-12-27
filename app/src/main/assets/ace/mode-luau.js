ace.define("ace/mode/luau",["require","exports","module","ace/lib/oop","ace/mode/text","ace/mode/lua_highlight_rules"],function(require,exports,module){
"use strict";
var oop=require("../lib/oop"),TextMode=require("./text").Mode,LuaHighlightRules=require("./lua_highlight_rules").LuaHighlightRules;
var LuauHighlightRules=function(){LuaHighlightRules.call(this,true);};
oop.inherits(LuauHighlightRules,LuaHighlightRules);
var Mode=function(){this.HighlightRules=LuauHighlightRules;this.lineCommentStart="--";this.$id="ace/mode/luau";};
oop.inherits(Mode,TextMode);
exports.Mode=Mode;
});
