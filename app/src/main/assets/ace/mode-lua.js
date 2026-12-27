ace.define("ace/mode/lua_highlight_rules",["require","exports","module","ace/lib/oop","ace/mode/text_highlight_rules"],function(require,exports,module){
"use strict";
var oop=require("../lib/oop");
var TextHighlightRules=require("./text_highlight_rules").TextHighlightRules;
var LuaHighlightRules=function(isLuau){
 var keywords="and|break|do|else|elseif|end|false|for|function|if|in|local|nil|not|or|repeat|return|then|true|until|while";
 if(isLuau)keywords+="|continue|export|type|typeof";
 this.$rules={
  start:[
   {token:"comment",regex:"--\\[\\[",next:"long_comment"},
   {token:"comment",regex:"--.*$"},
   {token:"string",regex:"\\[\\[",next:"long_string"},
   {token:"string",regex:'"(?:[^"\\\\]|\\\\.)*?"'},
   {token:"string",regex:"'(?:[^'\\\\]|\\\\.)*?'"},
   {token:"constant.numeric",regex:"\\b(?:0[xX][0-9a-fA-F]+|\\d+(?:\\.\\d*)?(?:[eE][+-]?\\d+)?)\\b"},
   {token:"keyword",regex:"\\b(?:"+keywords+")\\b"},
   {token:"support.function",regex:"\\b(?:assert|collectgarbage|dofile|error|getmetatable|ipairs|load|loadfile|next|pairs|pcall|print|rawequal|rawget|rawlen|rawset|require|select|setmetatable|tonumber|tostring|type|unpack|xpcall|game|workspace|script|Instance|Vector3|Vector2|CFrame|Color3|UDim2|Enum|task|warn)\\b"},
   {token:"identifier",regex:"[a-zA-Z_$][a-zA-Z0-9_$]*"},
   {token:"keyword.operator",regex:"[+\\-*\\/%^#=<>~]+"},
   {token:"paren.lparen",regex:"[({\\[]"},
   {token:"paren.rparen",regex:"[)}\\]]"}
  ],
  long_comment:[{token:"comment",regex:".*?\\]\\]",next:"start"},{token:"comment",regex:".+"}],
  long_string:[{token:"string",regex:".*?\\]\\]",next:"start"},{token:"string",regex:".+"}]
 };
 this.normalizeRules();
};
oop.inherits(LuaHighlightRules,TextHighlightRules);
exports.LuaHighlightRules=LuaHighlightRules;
});
ace.define("ace/mode/lua",["require","exports","module","ace/lib/oop","ace/mode/text","ace/mode/lua_highlight_rules"],function(require,exports,module){
"use strict";
var oop=require("../lib/oop"),TextMode=require("./text").Mode,LuaHighlightRules=require("./lua_highlight_rules").LuaHighlightRules;
var Mode=function(){this.HighlightRules=LuaHighlightRules;this.lineCommentStart="--";this.$id="ace/mode/lua";};
oop.inherits(Mode,TextMode);
exports.Mode=Mode;
});
