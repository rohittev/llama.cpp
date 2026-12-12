package com.example.llama

object ZzHtml {
    val PAGE: String = """<!DOCTYPE html>
<html lang="hi">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<title>ZZ</title>
<style>
  :root{--bg:#0b0d12;--panel:#141821;--line:#232a38;--text:#e8ecf3;--dim:#8b94a7;--accent:#5b8cff;--user:#1d2a4a;}
  *{box-sizing:border-box;margin:0;padding:0}
  html,body{height:100%}
  body{background:var(--bg);color:var(--text);font-family:system-ui,-apple-system,"Noto Sans Devanagari",sans-serif;display:flex;flex-direction:column;overflow:hidden}
  header{display:flex;align-items:center;justify-content:space-between;gap:8px;padding:10px 12px;background:var(--panel);border-bottom:1px solid var(--line)}
  .left{min-width:0;flex:1}
  .brand{font-weight:700;font-size:20px;letter-spacing:2px}
  .brand small{font-weight:400;font-size:12px;color:var(--dim);letter-spacing:0;margin-left:8px}
  .status{font-size:12px;color:var(--dim);display:flex;align-items:center;gap:6px;margin-top:2px}
  .status span#stxt{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
  .dot{width:8px;height:8px;border-radius:50%;background:#888;flex-shrink:0}
  .dot.ready{background:#3ddc84}.dot.error{background:#ff5b5b}.dot.busy{background:#ffb84d}.dot.need_model{background:#ffb84d}
  .btns{display:flex;gap:6px;flex-shrink:0}
  .btns button{background:none;border:1px solid var(--line);color:var(--text);padding:7px 10px;border-radius:8px;font-size:13px}
  #chat{flex:1;overflow-y:auto;padding:14px 12px;display:flex;flex-direction:column;gap:10px}
  .msg{max-width:88%;padding:10px 13px;border-radius:14px;line-height:1.5;font-size:15px;white-space:pre-wrap;word-wrap:break-word}
  .msg.user{align-self:flex-end;background:var(--user);border-bottom-right-radius:4px}
  .msg.ai{align-self:flex-start;background:var(--panel);border:1px solid var(--line);border-bottom-left-radius:4px}
  .msg.sys{align-self:center;color:var(--dim);font-size:13px;text-align:center}
  .meta{font-size:11px;color:var(--dim);margin-top:6px}
  form{display:flex;gap:8px;padding:10px;background:var(--panel);border-top:1px solid var(--line)}
  textarea{flex:1;resize:none;max-height:120px;background:var(--bg);color:var(--text);border:1px solid var(--line);border-radius:12px;padding:10px 12px;font-size:15px;font-family:inherit;outline:none}
  textarea:focus{border-color:var(--accent)}
  #send,#stop{background:var(--accent);color:#fff;border:none;border-radius:12px;padding:0 16px;font-size:15px;font-weight:600}
  #send:disabled{opacity:.4}
  #stop{display:none;background:#ff5b5b}
  .overlay{position:fixed;inset:0;background:rgba(0,0,0,.6);display:none;align-items:flex-end;z-index:5}
  .overlay.open{display:flex}
  .sheet{background:var(--panel);width:100%;max-height:92%;border-radius:18px 18px 0 0;padding:16px;display:flex;flex-direction:column;gap:10px;overflow-y:auto}
  .sheet h2{font-size:17px}
  .sheet h3{font-size:14px;margin-top:6px;color:var(--accent)}
  .sheet p{font-size:12px;color:var(--dim)}
  .list{display:flex;flex-direction:column;gap:6px;min-height:30px}
  .item{display:flex;gap:8px;align-items:center;background:var(--bg);border:1px solid var(--line);border-radius:10px;padding:8px 10px;font-size:14px}
  .item .grow{flex:1;min-width:0;word-wrap:break-word}
  .item .sub{font-size:11px;color:var(--dim);margin-top:2px}
  .item.active{border-color:var(--accent)}
  .item button{background:var(--line);border:none;color:var(--text);font-size:12px;padding:6px 9px;border-radius:8px}
  .item button.del{background:none;color:#ff7b7b}
  .row{display:flex;gap:6px}
  .row input{flex:1;background:var(--bg);border:1px solid var(--line);color:var(--text);border-radius:10px;padding:9px 11px;font-size:14px;outline:none}
  .row button,.act button{background:var(--accent);color:#fff;border:none;border-radius:10px;padding:9px 12px;font-size:13px}
  .act{display:flex;gap:6px;flex-wrap:wrap}
  .act button.alt{background:var(--line)}
  label.chk{display:flex;gap:8px;align-items:center;font-size:14px}
  .okline{color:#3ddc84}.badline{color:#ffb84d}
</style>
</head>
<body>

<header>
  <div class="left">
    <div class="brand">ZZ<small>personal AI</small></div>
    <div class="status"><span class="dot" id="dot"></span><span id="stxt">शुरू हो रहा है...</span></div>
  </div>
  <div class="btns">
    <button id="bchats" type="button">Chats</button>
    <button id="bnew" type="button">नई</button>
    <button id="bdev" type="button">बनाओ</button>
    <button id="bset" type="button">Settings</button>
  </div>
</header>

<div id="chat"></div>

<form id="form">
  <textarea id="inp" rows="1" placeholder="ZZ से बात करो..."></textarea>
  <button type="submit" id="send" disabled>Send</button>
  <button type="button" id="stop">Stop</button>
</form>

<div id="chats" class="overlay">
  <div class="sheet">
    <h2>पुरानी चैट</h2>
    <p>किसी चैट पर tap करो, ZZ वहीं से बात आगे बढ़ाएगा।</p>
    <div id="chatlist" class="list"></div>
    <div class="act"><button id="cclose" type="button">बंद करो</button></div>
  </div>
</div>

<div id="dev" class="overlay">
  <div class="sheet">
    <h2>ZZ से feature बनवाओ</h2>
    <h3>ZZ अभी क्या कर सकता है</h3>
    <div id="caps" class="list"></div>
    <h3>नया feature माँगो</h3>
    <p>बताओ क्या चाहिए (जैसे: calculator, to-do list, timer)। ZZ code लिखेगा, तुम देखकर approve करोगे।</p>
    <textarea id="devreq" rows="3" style="width:100%" placeholder="मुझे एक simple calculator चाहिए"></textarea>
    <div class="act"><button id="devgo" type="button">ZZ से बनवाओ</button></div>
    <p id="devstate"></p>
    <textarea id="devcode" rows="7" style="width:100%" placeholder="ZZ का बनाया code यहाँ आएगा (तुम बदल भी सकते हो)"></textarea>
    <div class="act">
      <button id="devprev" class="alt" type="button">Preview</button>
      <button id="devinst" type="button">Install करो</button>
    </div>
    <h3>बने हुए features</h3>
    <div id="featlist" class="list"></div>
    <div class="act"><button id="devclose" type="button">बंद करो</button></div>
  </div>
</div>

<div id="fview" class="overlay">
  <div class="sheet" style="height:92%">
    <h2 id="ftitle">Feature</h2>
    <iframe id="fframe" sandbox="allow-scripts" style="flex:1;width:100%;border:1px solid var(--line);border-radius:10px;background:#fff"></iframe>
    <div class="act"><button id="fclose" type="button">बंद करो</button></div>
  </div>
</div>

<div id="set" class="overlay">
  <div class="sheet">
    <h2>ZZ Settings</h2>

    <h3>Models</h3>
    <p>एक से ज़्यादा .gguf model जोड़ सकते हो। जो चुना है वही चलेगा।</p>
    <div id="modellist" class="list"></div>
    <div class="act"><button id="bmodel" class="alt" type="button">Model जोड़ो (.gguf)</button></div>

    <h3>Memory (ZZ को याद रखवाओ)</h3>
    <p>यहाँ लिखी बातें ZZ हर नई चैट में याद रखेगा। बदली हुई memory अगली नई चैट से लागू होती है।</p>
    <div class="row">
      <input id="minp" placeholder="जैसे: मेरा नाम Zhavor है">
      <button id="madd" type="button">Add</button>
    </div>
    <div id="memlist" class="list"></div>

    <h3>Pendrive memory</h3>
    <p id="folder">Memory folder: अभी phone के अंदर</p>
    <p>Pendrive लगाकर उसमें ZZ/memory जैसा folder चुनो। Memory और chats वहाँ भी save होंगी।</p>
    <div class="act"><button id="bfolder" class="alt" type="button">Pendrive folder चुनो</button></div>

    <h3>App update (zip / files / code)</h3>
    <p id="pkginfo">अभी: Built-in UI</p>
    <p>Zip, files या code दो। ZZ पहले तुमसे permission पूछेगा, फिर खुद update लगा लेगा।</p>
    <div class="act">
      <button id="pzip" class="alt" type="button">Zip चुनो</button>
      <button id="pfiles" class="alt" type="button">Files चुनो</button>
    </div>
    <textarea id="pcode" rows="4" style="width:100%;margin-top:8px" placeholder="यहाँ पूरा HTML code paste करो"></textarea>
    <div class="act"><button id="pcodebtn" class="alt" type="button">Code लगाओ</button></div>
    <div class="act">
      <button id="pback" class="alt" type="button">पिछला version वापस</button>
      <button id="pbuiltin" class="alt" type="button">Built-in UI पर लौटो</button>
    </div>
    <p>Emergency: नया UI अटक जाए तो Back बटन 3 बार जल्दी दबाओ, Built-in UI वापस आ जाएगा।</p>

    <div class="act"><button id="sclose" type="button">बंद करो</button></div>
  </div>
</div>

<script>
var chat = document.getElementById('chat');
var inp = document.getElementById('inp');
var sendBtn = document.getElementById('send');
var stopBtn = document.getElementById('stop');
var memory = [];
var chats = [];
var curId = null;
var models = [];
var ready = false;
var busy = false;
var cur = null, out = '', tokens = 0, t0 = 0;

function addMsg(role, text){
  var d = document.createElement('div');
  d.className = 'msg ' + role;
  d.textContent = text;
  chat.appendChild(d);
  chat.scrollTop = chat.scrollHeight;
  return d;
}
function welcome(){
  chat.innerHTML = '';
  addMsg('sys', 'ZZ तैयार है। कुछ भी पूछो।');
}
function refreshButtons(){
  sendBtn.style.display = busy ? 'none' : 'block';
  stopBtn.style.display = busy ? 'block' : 'none';
  sendBtn.disabled = !ready;
}
function openSheet(id){ document.getElementById(id).classList.add('open'); }
function closeSheet(id){ document.getElementById(id).classList.remove('open'); }

/* ---- calls from the app ---- */
function zzStatus(s){
  if (s.state){
    ready = (s.state === 'ready');
    document.getElementById('dot').className = 'dot ' + s.state;
    if (s.state === 'need_model'){ openSheet('set'); }
  }
  document.getElementById('stxt').textContent = s.text;
  refreshButtons();
}
function zzToken(t){
  if (devMode){
    devOut += t;
    var dc = document.getElementById('devcode');
    dc.value = devOut;
    return;
  }
  if (!cur) return;
  out += t; tokens++;
  cur.textContent = out;
  chat.scrollTop = chat.scrollHeight;
}
function zzDone(){
  if (devMode){
    devMode = false; busy = false;
    var code = extractHtml(devOut);
    document.getElementById('devcode').value = code;
    document.getElementById('devstate').textContent = code ? 'Code तैयार है। Preview देखो, ठीक लगे तो Install करो।' : 'ZZ से code नहीं बना। फिर कोशिश करो या माँग और साफ लिखो।';
    refreshButtons();
    return;
  }
  var reply = out;
  if (cur){
    if (!out){ cur.textContent = '(कोई जवाब नहीं आया)'; }
    else {
      var sec = (performance.now() - t0) / 1000;
      var m = document.createElement('div');
      m.className = 'meta';
      m.textContent = tokens + ' tokens, ' + (tokens / sec).toFixed(1) + ' t/s';
      cur.appendChild(m);
      var c = curConv();
      if (c){
        c.msgs.push({r: 'ai', t: reply});
        c.ts = Date.now();
        saveChats();
      }
    }
  }
  cur = null; busy = false; out = '';
  refreshButtons();
}
function zzMemoryLoaded(text){
  try {
    var j = JSON.parse(text);
    if (Array.isArray(j.zz_memory)) memory = j.zz_memory;
  } catch (e) {}
  renderMem();
}
function zzChatsLoaded(text, persist){
  try {
    var j = JSON.parse(text);
    var inc = Array.isArray(j.chats) ? j.chats : [];
    var map = {};
    chats.forEach(function(c){ map[c.id] = c; });
    inc.forEach(function(c){
      var o = map[c.id];
      if (!o || (c.ts || 0) > (o.ts || 0)) map[c.id] = c;
    });
    chats = Object.keys(map).map(function(k){ return map[k]; });
    chats.sort(function(a, b){ return (b.ts || 0) - (a.ts || 0); });
    if (persist) saveChats();
  } catch (e) {}
  renderChats();
}
function zzFolder(name, ok){
  var el = document.getElementById('folder');
  if (!name){
    el.textContent = 'Pendrive memory: अभी चुना नहीं गया (memory phone के अंदर है)';
    el.className = '';
  } else if (ok){
    el.textContent = 'Pendrive memory: जुड़ा है (' + name + ')';
    el.className = 'okline';
  } else {
    el.textContent = 'Pendrive memory: folder नहीं मिल रहा, pendrive लगाओ (' + name + ')';
    el.className = 'badline';
  }
}
function zzModels(arr){
  models = arr || [];
  renderModels();
}

/* ---- chats ---- */
function saveChats(){ ZZ.saveChats(JSON.stringify({chats: chats})); }
function curConv(){
  for (var i = 0; i < chats.length; i++){ if (chats[i].id === curId) return chats[i]; }
  return null;
}
function renderConv(c){
  chat.innerHTML = '';
  if (!c || !c.msgs || !c.msgs.length){ welcome(); return; }
  c.msgs.forEach(function(m){ addMsg(m.r === 'user' ? 'user' : 'ai', m.t); });
}
function contextFor(c){
  var msgs = c.msgs.slice(-10);
  var s = '';
  msgs.forEach(function(m){
    var t = m.t.length > 500 ? m.t.slice(0, 500) + '...' : m.t;
    s += (m.r === 'user' ? 'यूज़र: ' : 'ZZ: ') + t + '\n';
  });
  return s;
}
function resetBusy(){
  if (busy){ ZZ.stop(); }
  busy = false; cur = null; out = '';
}
function newConversation(){
  resetBusy();
  curId = null;
  ZZ.newChat('');
  welcome(); refreshButtons();
}
function openConversation(id){
  var c = null;
  for (var i = 0; i < chats.length; i++){ if (chats[i].id === id) c = chats[i]; }
  if (!c) return;
  resetBusy();
  curId = id;
  renderConv(c);
  ZZ.newChat(contextFor(c));
  refreshButtons();
  closeSheet('chats');
}
function renderChats(){
  var box = document.getElementById('chatlist');
  box.innerHTML = '';
  if (!chats.length){
    var p = document.createElement('p');
    p.textContent = 'अभी कोई चैट save नहीं है।';
    box.appendChild(p);
    return;
  }
  chats.forEach(function(c){
    var d = document.createElement('div'); d.className = 'item' + (c.id === curId ? ' active' : '');
    var g = document.createElement('div'); g.className = 'grow';
    var t = document.createElement('div'); t.textContent = c.title || 'चैट';
    var s = document.createElement('div'); s.className = 'sub';
    s.textContent = new Date(c.ts || c.id).toLocaleDateString() + ' · ' + (c.msgs ? c.msgs.length : 0) + ' संदेश';
    g.appendChild(t); g.appendChild(s);
    g.onclick = function(){ openConversation(c.id); };
    var b = document.createElement('button'); b.className = 'del'; b.textContent = 'Delete';
    b.onclick = function(){
      chats = chats.filter(function(x){ return x.id !== c.id; });
      if (curId === c.id){ curId = null; welcome(); }
      saveChats(); renderChats();
    };
    d.appendChild(g); d.appendChild(b); box.appendChild(d);
  });
}

/* ---- models ---- */
function fmtSize(n){
  if (n >= 1073741824) return (n / 1073741824).toFixed(2) + ' GB';
  return (n / 1048576).toFixed(0) + ' MB';
}
function renderModels(){
  var box = document.getElementById('modellist');
  box.innerHTML = '';
  if (!models.length){
    var p = document.createElement('p');
    p.textContent = 'अभी कोई model नहीं है। नीचे से जोड़ो।';
    box.appendChild(p);
    return;
  }
  models.forEach(function(m){
    var d = document.createElement('div'); d.className = 'item' + (m.active ? ' active' : '');
    var g = document.createElement('div'); g.className = 'grow';
    var t = document.createElement('div'); t.textContent = m.name;
    var s = document.createElement('div'); s.className = 'sub';
    s.textContent = fmtSize(m.size) + (m.active ? ' · चालू' : '');
    g.appendChild(t); g.appendChild(s);
    d.appendChild(g);
    if (!m.active){
      var b = document.createElement('button'); b.textContent = 'चुनो';
      b.onclick = function(){ ZZ.selectModel(m.name); closeSheet('set'); };
      d.appendChild(b);
    }
    var x = document.createElement('button'); x.className = 'del'; x.textContent = 'Delete';
    x.onclick = function(){
      if (x.getAttribute('data-sure') === '1'){ ZZ.deleteModel(m.name); return; }
      x.setAttribute('data-sure', '1');
      x.textContent = 'पक्का हटाएँ?';
    };
    d.appendChild(x);
    box.appendChild(d);
  });
}

/* ---- memory UI ---- */
function saveMem(){ ZZ.saveMemory(JSON.stringify({zz_memory: memory})); }
function renderMem(){
  var box = document.getElementById('memlist');
  box.innerHTML = '';
  if (!memory.length){
    var p = document.createElement('p');
    p.textContent = 'अभी कोई memory नहीं है।';
    box.appendChild(p);
    return;
  }
  memory.forEach(function(m, i){
    var d = document.createElement('div'); d.className = 'item';
    var s = document.createElement('div'); s.className = 'grow'; s.textContent = m;
    var b = document.createElement('button'); b.className = 'del'; b.textContent = 'Delete';
    b.onclick = function(){ memory.splice(i, 1); saveMem(); renderMem(); };
    d.appendChild(s); d.appendChild(b); box.appendChild(d);
  });
}

document.getElementById('bchats').onclick = function(){ renderChats(); openSheet('chats'); };
document.getElementById('cclose').onclick = function(){ closeSheet('chats'); };
document.getElementById('bset').onclick = function(){ renderMem(); renderModels(); openSheet('set'); };
document.getElementById('sclose').onclick = function(){ closeSheet('set'); };
document.getElementById('bnew').onclick = newConversation;
document.getElementById('madd').onclick = function(){
  var el = document.getElementById('minp');
  var v = el.value.trim();
  if (!v) return;
  memory.push(v); el.value = ''; saveMem(); renderMem();
};
document.getElementById('minp').addEventListener('keydown', function(e){
  if (e.key === 'Enter'){ e.preventDefault(); document.getElementById('madd').click(); }
});
document.getElementById('bfolder').onclick = function(){ ZZ.pickMemoryFolder(); };
document.getElementById('bmodel').onclick = function(){ ZZ.pickModel(); };
document.getElementById('pzip').onclick = function(){ ZZ.pickPackageZip(); };
document.getElementById('pfiles').onclick = function(){ ZZ.pickPackageFiles(); };
document.getElementById('pcodebtn').onclick = function(){
  var v = document.getElementById('pcode').value;
  if (!v.trim()) return;
  ZZ.applyCode(v);
};
document.getElementById('pback').onclick = function(){ ZZ.rollbackPackage(); };
document.getElementById('pbuiltin').onclick = function(){ ZZ.resetBuiltin(); };
function zzPackageInfo(o){
  var el = document.getElementById('pkginfo');
  if (!el) return;
  el.textContent = o.active ? ('अभी: ' + (o.name || 'custom') + ' ' + (o.version || '')) : 'अभी: Built-in UI';
}
function zzPackageError(t){ addMsg('ai', t); }
function zzPackageMsg(t){ addMsg('ai', t); }

/* ---- send ---- */
inp.addEventListener('input', function(){
  inp.style.height = 'auto';
  inp.style.height = Math.min(inp.scrollHeight, 120) + 'px';
});
stopBtn.onclick = function(){ ZZ.stop(); };
function sendNow(){
  var text = inp.value.trim();
  if (!text || !ready || busy) return;
  inp.value = ''; inp.style.height = 'auto';
  var c = curConv();
  if (!c){
    c = {id: Date.now(), title: text.slice(0, 40), ts: Date.now(), msgs: []};
    chats.unshift(c);
    curId = c.id;
    chat.innerHTML = '';
  }
  c.msgs.push({r: 'user', t: text});
  c.ts = Date.now();
  saveChats();
  addMsg('user', text);
  cur = addMsg('ai', '...');
  out = ''; tokens = 0; t0 = performance.now(); busy = true;
  refreshButtons();
  ZZ.send(text);
}
document.getElementById('form').addEventListener('submit', function(e){
  e.preventDefault();
  sendNow();
});

/* ---- features (ZZ builds, user approves) ---- */
var devMode = false, devOut = '';
var features = [];
try { features = JSON.parse(ZZ.readData('features.json') || '[]'); } catch (e) { features = []; }
function saveFeatures(){ ZZ.writeData('features.json', JSON.stringify(features)); }
function extractHtml(s){
  var fence = String.fromCharCode(96, 96, 96);
  var a = s.indexOf(fence);
  if (a >= 0){
    var b = s.indexOf('\n', a);
    var c = s.indexOf(fence, b + 1);
    if (b >= 0) return s.slice(b + 1, c >= 0 ? c : s.length).trim();
  }
  var d = s.toLowerCase().indexOf('<!doctype');
  if (d < 0) d = s.toLowerCase().indexOf('<html');
  return d >= 0 ? s.slice(d).trim() : '';
}
function renderCaps(){
  var box = document.getElementById('caps');
  box.innerHTML = '';
  var base = [
    ['Chat (offline)', true], ['Memory और pendrive memory', true], ['Model manager', true],
    ['App update (zip, files, code)', true], ['Features बनवाना', true],
    ['Voice', false], ['USB lock और encryption', false], ['Autolearning (model training)', false], ['Internet research', false]
  ];
  features.forEach(function(f){ base.push(['Feature: ' + f.name, true]); });
  base.forEach(function(c){
    var d = document.createElement('div'); d.className = 'item';
    var g = document.createElement('div'); g.className = 'grow'; g.textContent = c[0];
    var s = document.createElement('div'); s.className = 'sub'; s.textContent = c[1] ? 'उपलब्ध' : 'अभी नहीं';
    d.appendChild(g); d.appendChild(s); box.appendChild(d);
  });
}
function openFeature(code, title){
  document.getElementById('ftitle').textContent = title;
  document.getElementById('fframe').srcdoc = code;
  openSheet('fview');
}
function renderFeatures(){
  var box = document.getElementById('featlist');
  box.innerHTML = '';
  if (!features.length){
    var p = document.createElement('p'); p.textContent = 'अभी कोई feature नहीं बना।'; box.appendChild(p); return;
  }
  features.forEach(function(f, i){
    var d = document.createElement('div'); d.className = 'item';
    var g = document.createElement('div'); g.className = 'grow'; g.textContent = f.name;
    var o = document.createElement('button'); o.textContent = 'खोलो';
    o.onclick = function(){ openFeature(f.code, f.name); };
    var x = document.createElement('button'); x.className = 'del'; x.textContent = 'Delete';
    x.onclick = function(){
      if (x.getAttribute('data-sure') === '1'){ features.splice(i, 1); saveFeatures(); renderFeatures(); renderCaps(); return; }
      x.setAttribute('data-sure', '1'); x.textContent = 'पक्का हटाएँ?';
    };
    d.appendChild(g); d.appendChild(o); d.appendChild(x); box.appendChild(d);
  });
}
document.getElementById('bdev').onclick = function(){ renderCaps(); renderFeatures(); openSheet('dev'); };
document.getElementById('devclose').onclick = function(){ closeSheet('dev'); };
document.getElementById('fclose').onclick = function(){ closeSheet('fview'); document.getElementById('fframe').srcdoc = ''; };
document.getElementById('devgo').onclick = function(){
  var req = document.getElementById('devreq').value.trim();
  if (!req) return;
  if (!ready || busy){ document.getElementById('devstate').textContent = 'ZZ अभी तैयार नहीं है, थोड़ा रुको।'; return; }
  devMode = true; devOut = ''; busy = true; refreshButtons();
  document.getElementById('devcode').value = '';
  document.getElementById('devstate').textContent = 'ZZ code लिख रहा है...';
  var prompt = 'You are a web developer. Write ONE complete single-file HTML page (CSS and JavaScript inside the file, no external links, must work offline, mobile friendly, dark background) for this request. Reply with only the code inside a html code block, no explanation. Request: ' + req;
  ZZ.send(prompt);
};
document.getElementById('devprev').onclick = function(){
  var code = document.getElementById('devcode').value.trim();
  if (!code) return;
  openFeature(code, 'Preview');
};
document.getElementById('devinst').onclick = function(){
  var code = document.getElementById('devcode').value.trim();
  var btn = document.getElementById('devinst');
  if (!code) return;
  if (btn.getAttribute('data-sure') !== '1'){
    btn.setAttribute('data-sure', '1'); btn.textContent = 'पक्का install करूँ?';
    setTimeout(function(){ btn.setAttribute('data-sure', '0'); btn.textContent = 'Install करो'; }, 4000);
    return;
  }
  btn.setAttribute('data-sure', '0'); btn.textContent = 'Install करो';
  var name = document.getElementById('devreq').value.trim().slice(0, 30) || 'feature';
  features.push({name: name, code: code, ts: Date.now()});
  saveFeatures(); renderFeatures(); renderCaps();
  document.getElementById('devstate').textContent = 'Feature install हो गया: ' + name;
};

welcome();
refreshButtons();
ZZ.start();
</script>
</body>
</html>
"""
}
