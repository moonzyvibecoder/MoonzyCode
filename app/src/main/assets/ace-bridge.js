(function(){
  var editor=ace.edit('aceEditor');
  editor.setTheme('ace/theme/tomorrow_night');
  editor.setOptions({
    fontSize:'15px',showPrintMargin:false,highlightActiveLine:true,
    highlightSelectedWord:true,scrollPastEnd:0.15,tabSize:4,useSoftTabs:true,
    enableBasicAutocompletion:true,enableLiveAutocompletion:true,
    enableSnippets:true,animatedScroll:false,displayIndentGuides:true,
    showFoldWidgets:true,wrap:false
  });
  editor.session.setUseWorker(false);
  editor.session.setTabSize(4);
  editor.renderer.setPadding(12);
  var Range=ace.require('ace/range').Range;
  window.__aceSyncing=false;
  function indexOf(pos){return editor.session.doc.positionToIndex(pos);}
  function posOf(index){return editor.session.doc.indexToPosition(Math.max(0,index));}
  window.aceEditor=editor;
  window.src={
    get value(){return editor.getValue();},
    set value(value){
      window.__aceSyncing=true;
      editor.setValue(String(value==null?'':value),-1);
      window.__aceSyncing=false;
    },
    get selectionStart(){return indexOf(editor.getSelectionRange().start);},
    get selectionEnd(){return indexOf(editor.getSelectionRange().end);},
    focus:function(){editor.focus();},
    setSelectionRange:function(start,end){
      var a=posOf(start),b=posOf(end);
      editor.selection.setRange(new Range(a.row,a.column,b.row,b.column));
    },
    setRangeText:function(text,start,end,mode){
      var a=posOf(start),b=posOf(end),insert=String(text);
      window.__aceSyncing=true;
      editor.session.replace(new Range(a.row,a.column,b.row,b.column),insert);
      window.__aceSyncing=false;
      var finish=posOf(start+insert.length);
      if(mode==='select')editor.selection.setRange(new Range(a.row,a.column,finish.row,finish.column));
      else editor.moveCursorToPosition(finish);
    }
  };
  editor.commands.addCommand({
    name:'insertTabSpaces',bindKey:{win:'Tab',mac:'Tab'},
    exec:function(ed){ed.insert('    ');}
  });
  editor.commands.addCommand({
    name:'closePreview',bindKey:{win:'Esc',mac:'Esc'},
    exec:function(){if(window.hidePreview)window.hidePreview();}
  });
  window.addEventListener('resize',function(){editor.resize();});
})();