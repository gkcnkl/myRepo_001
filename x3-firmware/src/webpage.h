#pragma once
// Transfer page served by the device's hotspot (http://192.168.4.1/).
// "Sabah Brifingi" design system; its fonts are served by the device (the hotspot has no internet).
// On load it sends the browser's local time to /saat, then loads the
// current briefing from /brifing.txt into the editor; "Kaydet" posts it back.

static const char kTransferPage[] = R"HTML(<!doctype html>
<html lang="tr"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="theme-color" content="#f4f3f1">
<title>X3 Aktarım</title>
<style>
/* "Sabah Brifingi" design system as the Dashboard wears it: one column up to
   740px, hairlines, a serif masthead, no boxes (a button is underlined text, a
   field has only its lower line), settings closed until asked for. */
@font-face{font-family:'Playfair Display';font-weight:500;font-display:swap;src:url(/f/p500.woff2) format('woff2')}
@font-face{font-family:'Inter';font-weight:400;font-display:swap;src:url(/f/i400.woff2) format('woff2')}
@font-face{font-family:'Inter';font-weight:500;font-display:swap;src:url(/f/i500.woff2) format('woff2')}
@font-face{font-family:'Inter';font-weight:600;font-display:swap;src:url(/f/i600.woff2) format('woff2')}
:root{color-scheme:light;--bg:#f4f3f1;--sand:#efede9;--line:#d6d3ce;--ink:#1a1a1a;--body:#4a4744;--muted:#5e5a56;--lila:#7a5bb0;--lila-soft:#eae4f7;--mor:#3e2063;
--display:'Playfair Display',Georgia,'Times New Roman',serif;--text:Inter,-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif}
*{box-sizing:border-box}
html,body{margin:0}
body{background:var(--bg);color:var(--body);font-family:var(--text);font-size:15px;font-weight:400;line-height:1.55;-webkit-font-smoothing:antialiased;padding-bottom:72px;overflow-x:hidden}
.wrap{max-width:740px;margin:0 auto;padding:30px max(16px,env(safe-area-inset-right,0px)) 0 max(16px,env(safe-area-inset-left,0px))}
h1{font-family:var(--display);font-weight:500;color:var(--ink);font-size:clamp(34px,9vw,50px);line-height:1.04;margin:0;letter-spacing:-.01em}
.rule{height:2px;background:var(--ink);margin:14px 0 0}
.dateline{display:flex;gap:6px 16px;flex-wrap:wrap;align-items:baseline;padding:11px 0 0;font-size:11px;letter-spacing:.09em;font-weight:500;color:var(--muted);line-height:1.4;font-variant-numeric:tabular-nums}
.dateline .d{color:var(--ink)}
.fixed{margin:10px 0 0;font-size:13.5px;line-height:1.55;color:var(--body)}
.sec{margin-top:38px}
h2{display:flex;align-items:center;gap:10px;font-size:12px;letter-spacing:.14em;text-transform:uppercase;color:var(--ink);font-weight:600;margin:0;line-height:1.3}
h2 svg,summary svg{flex:none;width:22px;height:22px;fill:none;stroke:var(--ink);stroke-width:1.3;stroke-linecap:round;stroke-linejoin:round}
h2 .t,summary .t{fill:#d5c9ec}
.hr{height:1px;background:var(--ink);margin-top:8px}
.subhead{font-size:13px;color:var(--ink);font-weight:500;margin-top:20px;line-height:1.3}
.empty{font-size:13.5px;color:var(--body);padding:14px 0;border-bottom:1px solid var(--line)}
.kaynak{font-size:11px;color:var(--muted);margin-top:10px;line-height:1.55}
code{font:inherit;color:var(--ink)}
/* RowList, without the mark: a book is a row with a title and a meta line. */
.row{display:flex;gap:12px;align-items:flex-start;padding:14px 0;border-bottom:1px solid var(--line)}
.rb{flex:1 1 auto;min-width:0}
.rt{font-size:15px;color:var(--ink);font-weight:500;line-height:1.4;overflow-wrap:anywhere}
.rm{font-size:12px;color:var(--muted);margin-top:4px;line-height:1.55;font-variant-numeric:tabular-nums}
/* StatusLabel: a word, never colour alone. */
.state{font-size:10px;letter-spacing:.1em;text-transform:uppercase;font-weight:600;color:var(--lila);line-height:1.3}
.state.late{color:var(--mor)}
.rt .state{margin-left:8px;white-space:nowrap;display:inline-block}
/* A field is a line to write on. */
.fld{display:block;margin-top:16px}
.fld span{display:block;font-size:13px;color:var(--ink);font-weight:500;line-height:1.3}
.fld input,.fld select,textarea{width:100%;font:16px/1.4 var(--text);color:var(--ink);background-color:var(--bg);border:0;border-bottom:1px solid var(--muted);border-radius:0;padding:10px 0;min-height:44px;touch-action:manipulation;-webkit-tap-highlight-color:transparent}
.fld input::placeholder{color:var(--muted)}
.fld input:focus,.fld select:focus,textarea:focus{outline:none;border-bottom:2px solid var(--lila)}
textarea{min-height:320px;margin-top:6px;font:16px/1.6 var(--text);resize:vertical}
.acts{display:flex;gap:6px 22px;flex-wrap:wrap;margin-top:12px;align-items:center}
button,label.file{font:600 14px/1.3 var(--text);color:var(--ink);background:none;border:0;border-radius:0;padding:0 2px;min-height:44px;display:inline-flex;align-items:center;cursor:pointer;text-decoration:underline;text-decoration-color:var(--lila);text-decoration-thickness:1px;text-underline-offset:6px;touch-action:manipulation;-webkit-tap-highlight-color:transparent}
.pri{color:var(--mor)!important;text-decoration-thickness:2px!important}
button:focus-visible,label.file:focus-within,summary:focus-visible{outline:2px solid var(--lila);outline-offset:2px}
input[type=file]{position:absolute;width:1px;height:1px;opacity:0}
.opt{font-size:14px;color:var(--body);display:inline-flex;gap:8px;align-items:center;min-height:44px}
.opt input{width:20px;height:20px;margin:0;accent-color:var(--lila)}
progress{appearance:none;-webkit-appearance:none;width:100%;height:6px;margin-top:12px;border:0;background:var(--line)}
progress::-webkit-progress-bar{background:var(--line)}
progress::-webkit-progress-value{background:var(--lila)}
progress::-moz-progress-bar{background:var(--lila)}
/* What is not needed every day stays closed. */
details.sec{border-bottom:1px solid var(--line);margin-top:0;padding:6px 0}
.sec+details.sec{margin-top:38px;border-top:1px solid var(--ink)}
summary{cursor:pointer;list-style:none;min-height:48px;display:flex;align-items:center;gap:10px;color:var(--ink);font:500 18px/1.3 var(--display)}
summary::-webkit-details-marker{display:none}
summary i{margin-left:auto;font:400 13px/1.3 var(--text);color:var(--muted);text-align:right}
summary:after{content:'';flex:none;width:7px;height:7px;border:solid var(--ink);border-width:0 1.3px 1.3px 0;transform:rotate(45deg);margin:0 4px 4px 2px}
details[open]>summary:after{transform:rotate(-135deg);margin-bottom:-4px}
details.in summary{font:600 14px/1.3 var(--text)}
details .kaynak{margin-bottom:14px}
/* The shelves as on the Palma: what you add stands and lies as books,
   newsletters are thin files, field scans are binders. */
.grp{display:flex;align-items:center;gap:10px;border-top:1px solid var(--ink);padding-top:9px}
#mail:not(:empty){padding-bottom:22px}#mail .grp{margin-top:30px}
.grp b{font-weight:600;letter-spacing:.06em}
.shelf{position:relative;display:flex;align-items:flex-end;height:188px;padding:0 6px;border-bottom:1.3px solid var(--ink);margin-bottom:8px}
.shelf:after{content:'';position:absolute;left:0;right:0;bottom:-8px;height:6px;background:var(--sand);border:1.3px solid var(--ink)}
.shelf svg{fill:none;stroke:var(--ink);stroke-width:1.3;stroke-linecap:round;stroke-linejoin:round}
.shelf .lit{position:absolute;left:0;top:4px}
.shelf .lamp{margin-left:10px;flex:none}
.shelf button{min-height:0;padding:0;text-decoration:none;font-size:12px;display:block;position:relative;text-align:left;flex:none}
.shelf .bk{border:1.3px solid var(--ink);overflow:hidden}
.shelf .bk:before,.shelf .bk:after{content:'';position:absolute;background:currentColor}
.shelf .up:before,.shelf .up:after{left:0;right:0;height:1.3px}.shelf .up:before{top:6px}.shelf .up:after{bottom:6px}
.pile .bk:before,.pile .bk:after{top:0;bottom:0;width:1.3px}.pile .bk:before{left:6px}.pile .bk:after{right:6px}
.up+.up{margin-left:1.5px}
.turn{position:absolute;transform:translate(-50%,-50%) rotate(-90deg);overflow:hidden}
.up .turn{left:50%;top:50%;white-space:nowrap;text-overflow:ellipsis;text-align:center}
.pile{flex:none;position:relative;margin:0 8px}
.shelf .pile .bk{height:30px;padding:0 13px;white-space:nowrap;text-overflow:ellipsis;margin-top:-1.3px;line-height:27px}
.pile .gl{position:absolute;right:16px;top:-27px}
.tall{height:232px;gap:9px;margin-bottom:38px}.wide{height:176px;gap:10px;margin-bottom:38px}
.tall svg.o,.wide svg.o{position:absolute;left:0;top:0;overflow:visible}
.tall .turn{left:19px;top:91px;width:136px;line-height:15px;display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:2}
.dt{position:absolute;left:0;right:0;text-align:center;font:400 11px/13px var(--text)}
.dt b{display:block;font:500 16px/17px var(--display)}
.tall .dt{bottom:2px}.wide .dt{top:16px;font-size:11.5px;line-height:15px}.wide .dt b{font-size:21px;line-height:24px}
.nm{position:absolute;left:2px;right:2px;top:70px;text-align:center;font:600 10px/13px var(--text);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.pc{position:absolute;left:-8px;right:-8px;bottom:-30px;text-align:center;font:400 12.5px/16px var(--text);color:var(--muted)}.pc.on{color:var(--ink)}
.shelf [aria-pressed=true]{outline:3px solid var(--lila);outline-offset:2px;z-index:1}
.pick{display:flex;gap:16px;align-items:center;padding:16px 0 10px;border-bottom:1px solid var(--line)}
.pick .rt{font:500 19px/1.3 var(--display)}
.pb{height:6px;background:var(--line);margin-top:8px}.pb i{display:block;height:6px;background:var(--lila)}
body.drop .shelf{border-bottom-color:var(--lila)}body.drop #drop{color:var(--mor);font-weight:600}
[hidden]{display:none!important}
/* The briefing as the X3 shows it, in this system's type: its own masthead,
   section headings, rows with a state mark, measures with a hairline bar. */
.bm{margin-top:14px}
.bt{font-family:var(--display);font-weight:500;color:var(--ink);font-size:clamp(28px,7vw,38px);line-height:1.08;margin:6px 0 0}
.bm .rule{margin-top:10px}
.bsec{margin-top:26px}
.bsec .hr{background:var(--line)}
.mk{flex:none;width:18px;height:18px;border:1.5px solid var(--ink);border-radius:50%;margin-top:2px;position:relative;overflow:hidden}
.mk.s:after{content:'';position:absolute;left:0;top:0;bottom:0;width:50%;background:var(--ink)}
.mk.x{background:var(--lila);border-color:var(--lila)}
.mk.x:after{content:'';position:absolute;left:4.5px;top:1.5px;width:4px;height:8px;border:solid #fff;border-width:0 1.6px 1.6px 0;transform:rotate(45deg)}
.mk.c{border-color:var(--muted)}
.mk.c:after{content:'';position:absolute;left:3px;right:3px;top:6.5px;height:1.5px;background:var(--muted)}
.tm{font-family:var(--display);color:var(--ink);font-variant-numeric:tabular-nums;margin-right:10px;white-space:nowrap}
.row.x .rt,.row.c .rt{color:var(--muted);text-decoration:line-through;text-decoration-thickness:1px}
.ms{padding:12px 0;border-bottom:1px solid var(--line)}
.mh{display:flex;justify-content:space-between;gap:12px;align-items:baseline}
.ml{font-size:14px;font-weight:500;color:var(--ink)}
.mv{font-size:13px;color:var(--body);font-variant-numeric:tabular-nums;text-align:right}
.mt{height:6px;background:var(--line);margin-top:8px}
.mt i{display:block;height:6px;background:var(--ink)}
.gs{display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:0 16px}
.gs .ms .mv{font-family:var(--display);font-size:20px;color:var(--ink);text-align:left;margin-top:4px}
/* FooterBar */
.bar{position:fixed;left:0;right:0;bottom:0;background:var(--bg);border-top:1px solid var(--line);padding:12px max(16px,env(safe-area-inset-right,0px)) calc(12px + env(safe-area-inset-bottom,0px)) max(16px,env(safe-area-inset-left,0px));display:flex;justify-content:space-between;align-items:center;font-size:10.5px;letter-spacing:.14em;text-transform:uppercase;color:var(--muted);font-weight:500;line-height:1.3}
.bar b{font-family:var(--display);font-size:14px;font-weight:500;color:var(--ink);letter-spacing:0;font-variant-numeric:tabular-nums;line-height:1.4}
</style></head><body><div class="wrap">
<h1>Aktarım</h1>
<div class="rule"></div>
<div class="dateline"><span class="d" id="clock">Saat ayarlanıyor…</span><span id="dl_books"></span><span id="dl_tasks"></span></div>

<div class="sec" style="margin-top:24px">
<div id="books"><div class="empty">Yükleniyor…</div></div>
<div class="acts">
<label class="file pri">Kitap ekle<input type="file" id="bf" accept=".epub,.txt,application/epub+zip,text/plain" multiple></label>
<label class="opt"><input type="checkbox" id="fit" checked> Cihaza uygun hale getir</label>
<span class="state" id="bst" role="status" hidden></span>
</div>
<progress id="bp" max="100" value="0" aria-label="Yükleme" hidden></progress>
<div class="kaynak" id="drop">EPUB (DRM'siz) ya da TXT. Bilgisayarda dosyayı sayfaya sürükleyip bırakabilirsin. Uygun hale getirme, gömülü fontları siler ve resimleri ekrana göre küçültür.</div>
<div id="mail"></div>
</div>

<div class="sec">
<h2><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="5" y="4.5" width="14" height="16" rx="1"/><path class="t" d="M9 3H15V6H9Z"/><path d="M8.500 10.500H15.500M8.500 13.500H15.500M8.500 16.500H13"/></svg>Bugünün listesi</h2><div class="hr"></div>
<div id="brief"><div class="empty">Yükleniyor…</div></div>
<div class="acts">
<label class="file pri">Dosyadan güncelle<input type="file" id="f" accept=".txt,text/plain"></label>
<span class="state" id="st" role="status" hidden></span>
</div>
<details class="in" id="edit"><summary>Elle düzenle</summary>
<textarea id="t" spellcheck="false" aria-label="brifing.txt" placeholder="Yükleniyor…"></textarea>
<div class="acts"><button id="save" class="pri">Kaydet</button></div>
<div class="kaynak">Biçim: <code>[ ] 09:15-10:00 | Görev</code>, <code>## Bölüm</code>, <code>olcu: Etiket | değer | hedef | birim</code>. Kaydedince cihaz yeni listeyi gösterir.</div>
</details>
</div>

<!--@cihaz--><details class="sec"><summary><svg viewBox="0 0 24 24" aria-hidden="true"><path class="t" d="M3.500 6C7 4.500 10 5 12 7V19.500C10 17.500 7 17 3.500 18.500Z"/><path d="M12 7C14 5 17 4.500 20.500 6V18.500C17 17 14 17.500 12 19.500"/></svg>Okuma görünümü<i id="r_now"></i></summary>
<form id="rf">
<label class="fld"><span>Yazı boyutu</span><select name="size" id="r_size">
<option value="27">Küçük · 27</option><option value="30">Orta · 30</option><option value="34">Büyük · 34</option><option value="38">Daha büyük · 38</option><option value="42">En büyük · 42</option></select></label>
<label class="fld"><span>Satır aralığı</span><select name="space" id="r_space">
<option value="108">Sık</option><option value="118">Normal</option><option value="132">Geniş</option></select></label>
<label class="fld"><span>Kenar boşluğu</span><select name="margin" id="r_margin">
<option value="18">Dar</option><option value="30">Normal</option><option value="42">Geniş</option></select></label>
<div class="subhead">Örnek sayfa</div>
<p id="r_demo" style="margin:8px 0 4px;font-family:Georgia,'Times New Roman',serif;text-align:justify;hyphens:auto;border:solid var(--line);border-width:1px 0;background:#fff;color:#111">Örnek paragraf: ekranda yaklaşık böyle görünür. Kitap okurken TAMAM tuşu da yazı boyutunu sırayla büyütür; okuduğun yer korunur.</p>
<div class="acts"><button type="submit" class="pri">Kaydet</button><span class="state" id="rst" hidden></span></div>
</form>
<div class="kaynak">Bir sonraki kitap açılışında geçerli olur. Her boyut ilk açılışta yeniden sayfalanır (birkaç saniye), sonra hızlıdır.</div>
</details>
<details class="sec"><summary><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 9.500C8 4.800 16 4.800 21 9.500M6 13C9.500 9.700 14.500 9.700 18 13M9 16.300C10.800 14.700 13.200 14.700 15 16.300"/><circle class="t" cx="12" cy="19" r="1.300"/></svg>Wi-Fi ve eşitleme<i id="s_now"></i></summary>
<div class="kaynak" id="syncinfo">Yükleniyor…</div>
<form id="sf">
<label class="fld"><span>Ev Wi-Fi adı</span><input name="ssid" id="s_ssid" autocomplete="off"></label>
<label class="fld"><span>Ev Wi-Fi şifresi</span><input name="pass" type="password" id="s_pass" placeholder="değiştirmek için yaz" autocomplete="new-password"></label>
<label class="fld"><span>İkinci Wi-Fi adı (telefon)</span><input name="ssid2" id="s_ssid2" placeholder="isteğe bağlı" autocomplete="off"></label>
<label class="fld"><span>İkinci Wi-Fi şifresi</span><input name="pass2" type="password" id="s_pass2" placeholder="değiştirmek için yaz" autocomplete="new-password"></label>
<label class="fld"><span>GitHub erişim anahtarı</span><input name="token" type="password" id="s_token" placeholder="değiştirmek için yaz" autocomplete="off"></label>
<label class="fld"><span>Depo</span><input name="repo" id="s_repo" placeholder="gkcnkl/x3-sync" autocomplete="off"></label>
<label class="fld"><span>Dal</span><input name="branch" id="s_branch" placeholder="main" autocomplete="off"></label>
<div class="acts"><button type="submit" class="pri">Kaydet</button><span class="state" id="sst" hidden></span></div>
</form>
<div class="kaynak">Listede sağ yan tuşa kısa basınca cihaz kayıtlı ağa bağlanır, <code>brifing.txt</code>'yi alır, işaretlerini <code>cihaz.txt</code> olarak yazar ve saati ayarlar. Anahtar yalnız bu depoya, yalnız "Contents" izniyle olmalı; cihaz onu hiçbir zaman geri göstermez.</div>
</details>
<details class="sec"><summary><svg viewBox="0 0 24 24" aria-hidden="true"><rect class="t" x="6" y="3" width="12" height="18" rx="1.500"/><path d="M12 7V14M9 11.500 12 14.500 15 11.500M9.500 17.500H14.500"/></svg>Yazılım<i id="v_now"></i></summary>
<div class="acts"><label class="file pri">Güncelleme dosyası seç<input type="file" id="vf" accept=".bin"></label><span class="state" id="vst" role="status" hidden></span></div>
<progress id="vp" max="100" value="0" aria-label="Yazılım yükleme" hidden></progress>
<div class="kaynak">Adı <code>guncelleme.bin</code> ile biten dosyayı seç. Cihaz dosyayı denetler, kurar ve yeniden açılır; kitapların, ayarların ve okuduğun yer kalır. Pil en az %30 olmalı ya da cihaz şarjda durmalı. Yükleme yarıda kesilirse eski sürüm çalışmaya devam eder.</div>
</details>
<div class="kaynak">Bu sayfa, listede sağ yan tuşu basılı tutunca açılır.</div><!--@-->
</div>
<div class="bar"><span><b id="b_done">· / ·</b> tamamlandı</span><span id="b_day"></span></div>
<script>
// EPUB optimizer for the X3, all in the browser (the hotspot has no internet,
// so no libraries): ZIP read/write with the native (De)CompressionStream.
window.x3Optimize = (function(){
  var MAXW = 528, MAXH = 792;
  var crcTable = (function(){var t=new Uint32Array(256);for(var n=0;n<256;n++){var c=n;for(var k=0;k<8;k++)c=c&1?0xEDB88320^(c>>>1):c>>>1;t[n]=c>>>0}return t})();
  function crc32(b){var c=0xFFFFFFFF;for(var i=0;i<b.length;i++)c=crcTable[(c^b[i])&255]^(c>>>8);return (c^0xFFFFFFFF)>>>0}
  function pipe(bytes, stream){return new Response(new Blob([bytes]).stream().pipeThrough(stream)).arrayBuffer().then(function(a){return new Uint8Array(a)})}
  function readZip(buf){
    var d=new DataView(buf), u8=new Uint8Array(buf), e=-1;
    for(var i=buf.byteLength-22;i>=Math.max(0,buf.byteLength-65557);i--){if(d.getUint32(i,true)===0x06054b50){e=i;break}}
    if(e<0)throw new Error('ZIP değil');
    var n=d.getUint16(e+10,true), p=d.getUint32(e+16,true), out=[], dec=new TextDecoder();
    for(var k=0;k<n;k++){
      if(d.getUint32(p,true)!==0x02014b50)throw new Error('ZIP dizini bozuk');
      var method=d.getUint16(p+10,true), csize=d.getUint32(p+20,true), nlen=d.getUint16(p+28,true),
          xlen=d.getUint16(p+30,true), clen=d.getUint16(p+32,true), off=d.getUint32(p+42,true);
      var name=dec.decode(u8.subarray(p+46,p+46+nlen));
      var start=off+30+d.getUint16(off+26,true)+d.getUint16(off+28,true);
      out.push({name:name, method:method, data:u8.subarray(start,start+csize)});
      p+=46+nlen+xlen+clen;
    }
    return out;
  }
  function inflate(en){return en.method===0?Promise.resolve(en.data):pipe(en.data,new DecompressionStream('deflate-raw'))}
  function shrinkImage(bytes, name){
    var png=/\.png$/i.test(name), type=png?'image/png':'image/jpeg';
    return createImageBitmap(new Blob([bytes])).then(function(img){
      var s=Math.min(1, MAXW/img.width, MAXH/img.height), w=Math.max(1,Math.round(img.width*s)), h=Math.max(1,Math.round(img.height*s));
      var c=document.createElement('canvas');c.width=w;c.height=h;
      var g=c.getContext('2d');g.fillStyle='#fff';g.fillRect(0,0,w,h);g.filter='grayscale(1)';g.drawImage(img,0,0,w,h);
      return new Promise(function(res){c.toBlob(res,type,0.75)});
    }).then(function(b){return b.arrayBuffer()}).then(function(a){
      var r=new Uint8Array(a);return r.length<bytes.length?r:bytes;
    }).catch(function(){return bytes});
  }
  var FONT=/\.(ttf|otf|woff2?|eot)$/i, IMG=/\.(jpe?g|png)$/i;
  function writeZip(entries){
    var parts=[], central=[], off=0, enc=new TextEncoder();
    entries.forEach(function(en){
      var name=enc.encode(en.name), h=new DataView(new ArrayBuffer(30));
      h.setUint32(0,0x04034b50,true);h.setUint16(4,20,true);h.setUint16(6,0x0800,true);h.setUint16(8,en.method,true);
      h.setUint16(12,0x21,true);h.setUint32(14,en.crc,true);h.setUint32(18,en.comp.length,true);h.setUint32(22,en.size,true);h.setUint16(26,name.length,true);
      var c=new DataView(new ArrayBuffer(46));
      c.setUint32(0,0x02014b50,true);c.setUint16(4,20,true);c.setUint16(6,20,true);c.setUint16(8,0x0800,true);c.setUint16(10,en.method,true);
      c.setUint16(14,0x21,true);c.setUint32(16,en.crc,true);c.setUint32(20,en.comp.length,true);c.setUint32(24,en.size,true);c.setUint16(28,name.length,true);c.setUint32(42,off,true);
      parts.push(new Uint8Array(h.buffer),name,en.comp);central.push(new Uint8Array(c.buffer),name);
      off+=30+name.length+en.comp.length;
    });
    var csize=central.reduce(function(a,b){return a+b.length},0), e=new DataView(new ArrayBuffer(22));
    e.setUint32(0,0x06054b50,true);e.setUint16(8,entries.length,true);e.setUint16(10,entries.length,true);e.setUint32(12,csize,true);e.setUint32(16,off,true);
    return new Blob(parts.concat(central,[new Uint8Array(e.buffer)]),{type:'application/epub+zip'});
  }
  return function(file, progress){
    if(!('DecompressionStream' in window)||!('CompressionStream' in window))return Promise.reject(new Error('Bu tarayıcı desteklemiyor'));
    return file.arrayBuffer().then(function(buf){
      var list=readZip(buf).filter(function(en){return !/\/$/.test(en.name)&&!FONT.test(en.name)});
      var done=0;
      return Promise.all(list.map(function(en){
        return inflate(en).then(function(raw){
          if(IMG.test(en.name))return shrinkImage(raw,en.name);
          if(/\.css$/i.test(en.name))return new TextEncoder().encode(new TextDecoder().decode(raw).replace(/@font-face\s*\{[^}]*\}/gi,''));
          if(/\.opf$/i.test(en.name))return new TextEncoder().encode(new TextDecoder().decode(raw).replace(/<item\b[^>]*href="[^"]*\.(ttf|otf|woff2?|eot)"[^>]*\/>/gi,''));
          return raw;
        }).then(function(data){
          var store=en.name==='mimetype'||IMG.test(en.name);
          return (store?Promise.resolve(data):pipe(data,new CompressionStream('deflate-raw'))).then(function(comp){
            if(progress)progress(++done/list.length);
            return {name:en.name, method:store?0:8, size:data.length, crc:crc32(data), comp:store?data:comp};
          });
        });
      })).then(function(entries){
        entries.sort(function(a,b){return a.name==='mimetype'?-1:b.name==='mimetype'?1:0});
        return writeZip(entries);
      });
    });
  };
})();
</script>
<script>
(function(){
var t=document.getElementById('t'),st=document.getElementById('st'),ck=document.getElementById('clock');
function mark(el,m){el.textContent=m;el.hidden=false;el.className='state'+(/amad|emedi|hata/i.test(m)?' late':'')}
function show(m){mark(st,m)}
function p2(n){return(n<10?'0':'')+n}
var d=new Date();
var stamp=d.getFullYear()+'-'+p2(d.getMonth()+1)+'-'+p2(d.getDate())+' '+p2(d.getHours())+':'+p2(d.getMinutes())+':'+p2(d.getSeconds());
fetch('/saat',{method:'POST',body:stamp}).then(function(r){return r.text()}).then(function(m){ck.textContent=m}).catch(function(){ck.textContent='Saat ayarlanamadı'});
var DAYS=['Pazar','Pazartesi','Salı','Çarşamba','Perşembe','Cuma','Cumartesi'];
document.getElementById('b_day').textContent=DAYS[d.getDay()];
// FooterBar counter: done tasks / all tasks in the device's list.
function tally(){var all=0,done=0;t.value.split('\n').forEach(function(l){var m=l.match(/^\[(.)\]/);if(m){all++;if(m[1]==='x')done++}});
  document.getElementById('b_done').textContent=done+' / '+all;document.getElementById('dl_tasks').textContent=all+' görev'}
// The briefing view: brifing.txt parsed the way the device parses it.
var WX={gunes:'Güneşli',parcali:'Parçalı bulutlu',bulut:'Bulutlu',yagmur:'Yağmurlu',kar:'Karlı',firtina:'Fırtınalı',sis:'Sisli'};
function grp(n){return String(n).replace(/\B(?=(\d{3})+(?!\d))/g,'.')}
function hm(m){var h=Math.floor(m/60),k=m%60;return h?(k?h+'sa '+k+'dk':h+'sa'):k+'dk'}
function mtext(v,g,u){if(v<0||isNaN(v))return 'veri yok';if(u==='süre')return hm(v)+' / '+hm(g);
  if(u==='₺')return grp(v)+' ₺ / '+grp(g)+' ₺';return grp(v)+' / '+grp(g)+(u?' '+u:'')}
function brief(){
  var head={},secs=[],cur=null,top=[],ind=[];
  function sec(n){cur={name:n,items:[],ms:[]};secs.push(cur)}
  t.value.split('\n').forEach(function(raw){
    var l=raw.trim();if(!l||l[0]==='#'&&l.slice(0,2)!=='##')return;
    if(l.slice(0,2)==='##'){sec(l.replace(/^#+\s*/,''));return}
    var kv=l.match(/^([a-zçğıöşü]+):\s*(.*)$/i);
    if(kv&&!/^\[/.test(l)){var k=kv[1].toLowerCase(),v=kv[2],c=v.split('|').map(function(x){return x.trim()});
      if(k==='ust')head.ust=v;else if(k==='baslik'||k==='başlık')head.baslik=v;else if(k==='alt')head.alt=v;
      else if(k==='hava')head.hava=c;else if(k==='gosterge'||k==='gösterge')ind.push(c);
      else if(k==='olcu'||k==='ölçü')(cur?cur.ms:top).push(c);return}
    var m=l.replace(/^- /,'').match(/^\[(.)\]\s*(.*)$/);if(!m)return;
    var st=m[1].toLowerCase(),rest=m[2],tm='',p=rest.indexOf('|');
    if(p>0&&/^\d/.test(rest)){tm=rest.slice(0,p).trim();rest=rest.slice(p+1).trim()}
    if(!cur)sec('');
    cur.items.push({s:st==='x'?'x':(st==='-'||st==='~')?'c':st==='/'?'s':'',tm:tm,t:rest});
  });
  var h='<div class="bm">';
  h+='<div class="bt">'+esc(head.baslik||'Brifing')+'</div><div class="rule"></div><div class="dateline">';
  if(head.alt)h+='<span class="d">'+esc(head.alt)+'</span>';
  if(head.hava&&head.hava.length>2)h+='<span>'+esc(WX[head.hava[0]]||head.hava[0])+' · '+esc(head.hava[1])+'° / '+esc(head.hava[2])+'°</span>';
  h+='</div></div>';
  function msr(c){var v=c[1]==='-'?-1:+c[1],g=+c[2]||0,u=c[3]||'',w=v>0&&g>0?Math.min(100,v*100/g):0;
    return '<div class="ms"><div class="mh"><span class="ml">'+esc(c[0])+'</span><span class="mv">'+esc(mtext(v,g,u))+'</span></div><div class="mt"><i style="width:'+w.toFixed(1)+'%"></i></div></div>'}
  if(ind.length)h+='<div class="bsec"><div class="gs">'+ind.map(function(c){return '<div class="ms"><div class="ml">'+esc(c[0])+'</div><div class="mv">'+esc(c[1]||'')+'</div>'+(c[2]?'<div class="rm">'+esc(c[2])+'</div>':'')+'</div>'}).join('')+'</div></div>';
  if(top.length)h+='<div class="bsec">'+top.map(msr).join('')+'</div>';
  var LBL={s:'başladı',x:'bitti',c:'iptal'};
  secs.forEach(function(sc){
    if(!sc.items.length&&!sc.ms.length)return;
    h+='<div class="bsec">'+(sc.name?'<h2>'+esc(sc.name)+'</h2><div class="hr"></div>':'');
    h+=sc.ms.map(msr).join('');
    h+=sc.items.map(function(it){return '<div class="row '+it.s+'"><span class="mk '+it.s+'"></span><div class="rb"><div class="rt">'+
      (it.tm?'<span class="tm">'+esc(it.tm)+'</span>':'')+esc(it.t)+(it.s?'<span class="state">'+LBL[it.s]+'</span>':'')+'</div></div></div>'}).join('');
    h+='</div>';
  });
  document.getElementById('brief').innerHTML=h;
}
t.oninput=function(){tally();brief()};
fetch('/brifing.txt').then(function(r){return r.text()}).then(function(x){t.value=x;tally();brief()}).catch(function(){show('Dosya okunamadı');document.getElementById('brief').innerHTML='<div class="empty">Brifing okunamadı.</div>'});
document.getElementById('save').onclick=function(){
  show('Gönderiliyor…');
  fetch('/brifing',{method:'POST',body:t.value}).then(function(r){return r.text()}).then(show).catch(function(){show('Gönderilemedi')});
};
var books=document.getElementById('books'),bst=document.getElementById('bst'),bp=document.getElementById('bp');
function bshow(m){mark(bst,m)}
function esc(x){return x.replace(/[&<>"]/g,function(c){return{'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]})}
var list=[],sel='',mail=document.getElementById('mail');
var CLOTH=[['#3e2063','#fff'],['#d5c9ec','#1a1a1a'],['#efede9','#1a1a1a'],['#7a5bb0','#fff'],['#f4f3f1','#1a1a1a'],['#1a1a1a','#fff']];
var MON=['Ocak','Şubat','Mart','Nisan','Mayıs','Haziran','Temmuz','Ağustos','Eylül','Ekim','Kasım','Aralık'];
function hash(x){for(var h=7,i=0;i<x.length;i++)h=(h*31+x.charCodeAt(i))>>>0;return h}
function lights(w){var n=Math.max(2,Math.round(w/125)),b=w/n,d='M0 2',o='<circle cx="1.8" cy="2" r="1.8" fill="#1a1a1a"/>';
  for(var i=0;i<n;i++){d+='Q'+(b*(i+.5))+' 28 '+(b*(i+1))+' 2';o+='<circle cx="'+Math.min(w-1.8,b*(i+1))+'" cy="2" r="1.8" fill="#1a1a1a"/>';
    for(var j=0;j<5;j++){var k=(j+.5)/5,x=(b*(i+k)).toFixed(1),y=2+52*k*(1-k);o+='<path stroke-width="3" stroke-linecap="butt" d="M'+x+' '+y.toFixed(1)+'v3"/><ellipse cx="'+x+'" cy="'+(y+7).toFixed(1)+'" rx="3.2" ry="4.2" fill="#f6cf5b"/>'}}
  return '<svg class="lit" aria-hidden="true" width="'+w+'" height="34">'+'<path d="'+d+'"/>'+o+'</svg>'}
var LAMP='<svg class="lamp" aria-hidden="true" width="56" height="86" viewBox="0 0 60 86"><path fill="#f4f3f1" d="M29 79V30H32V79Z"/><path fill="#d5c9ec" d="M8 34C8 12 53 12 53 34ZM14 85C14 80 20 79 24 79H37C41 79 47 80 47 85Z"/><path d="M30.5 17.5V13M43 34V45"/><circle cx="30.5" cy="11.5" r="1.5"/><circle cx="43" cy="47" r="1.8"/></svg>';
var GLASS='<svg class="gl" aria-hidden="true" width="74" height="28" viewBox="0 0 74 28"><path d="M2 8C6 2 12 2 15 7M50 8C56 2 66 0 72 5M31 17C33 13 36 13 38 16"/><circle cx="20" cy="17" r="10" fill="#d5c9ec"/><circle cx="48" cy="17" r="10" fill="#d5c9ec"/></svg>';
var IC={o:'<path class="t" d="M3.5 6C7 4.500 10 5 12 7V19.500C10 17.500 7 17 3.500 18.500Z"/><path d="M12 7C14 5 17 4.500 20.500 6V18.500C17 17 14 17.500 12 19.500"/>',
  b:'<path d="M3.500 5H17V19H5.500C4.300 19 3.500 18.200 3.500 17ZM17 9H20.500V17C20.500 18.200 19.700 19 18.700 19C17.700 19 17 18.200 17 17M12 8.500H14.500M12 11.500H14.500M6 14.500H14.500"/><path class="t" d="M6 8.500H10V11.500H6Z"/>',
  s:'<path class="t" d="M4 3.500H11V20.500H4ZM13 3.500H20V20.500H13Z"/><path d="M6 7H9M15 7H18"/><circle cx="7.500" cy="16" r="1.300"/><circle cx="16.500" cy="16" r="1.300"/>'};
// Own books stand in fours and lie in threes; a new board starts when one is full.
function shelve(){
  var W=Math.max(240,books.clientWidth),room=W-12,G={o:[],b:[],s:[]};
  list.forEach(function(b){G[b.k].push(b)});
  function tag(b,cls,css,inner){return '<button type="button" class="'+cls+'" data-b="'+esc(b.n)+'" aria-label="'+esc(b.t)+'" title="'+esc(b.t)+'" aria-pressed="'+(b.n===sel)+'" style="'+css+'">'+inner+'</button>'}
  function cloth(b){var c=CLOTH[hash(b.n)%6];return 'background:'+c[0]+';color:'+c[1]+';'}
  function rows(items,cls){var o='',cur='',x=0,lamp=!cls;
    function end(){o+='<div class="shelf '+cls+'">'+lights(W)+cur+(lamp&&room-x>70?LAMP:'')+'</div>'}
    items.forEach(function(i){if(x&&x+i[1]>room){end();cur='';x=0}cur+=i[0];x+=i[1]});end();return o}
  function head(k,name){return '<h2 class="grp"><svg viewBox="0 0 24 24" aria-hidden="true">'+IC[k]+'</svg>'+name+'<b>· '+G[k].length+'</b></h2>'}
  function info(k){var s=G[k].filter(function(b){return b.n===sel})[0];
    return s?'<div class="pick"><div class="rb"><div class="rt">'+esc(s.t)+'</div><div class="rm">'+esc(s.m)+'</div>'+(s.p>=0?'<div class="pb"><i style="width:'+s.p+'%"></i></div>':'')+'</div><button type="button" data-n="'+esc(s.n)+'">Sil</button></div>':''}
  function read(b){return '<span class="pc'+(b.p>0?' on':'')+'">'+(b.p>=100?'bitti':b.p>0?'%'+b.p:'yeni')+'</span>'}
  var it=[],l=G.o;
  for(var i=0,k=0;i<l.length;k++){
    if(k%2&&l.length-i>2){var p=l.slice(i,i+3),w=Math.min(172,room-16);it.push(['<div class="pile">'+GLASS+p.map(function(b){return tag(b,'bk',cloth(b)+'width:'+(w-hash(b.n)%24)+'px',esc(b.t))}).join('')+'</div>',w+16]);i+=3}
    else for(var j=0;j<4&&i<l.length;j++,i++){var b=l[i],q=hash(b.n),h=118+q%28,bw=32+q%3*4;it.push([tag(b,'bk up',cloth(b)+'width:'+bw+'px;height:'+h+'px','<span class="turn" style="width:'+(h-24)+'px">'+esc(b.t)+'</span>'),bw+1.5])}
  }
  books.innerHTML=head('o','Eklediğim kitaplar')+rows(it,'')+(info('o')||(l.length?'':'<div class="empty">İlk kitabını buradan ekle.</div>'));
  var o='';
  if(G.b.length)o+=head('b','Bültenler')+rows(G.b.map(function(b){var g=b.p>0?'#d5c9ec':hash(b.t)%2?'#f4f3f1':'#efede9';
    return [tag(b,'','width:38px;height:199px','<svg class="o" aria-hidden="true" width="38" height="199"><path fill="'+g+'" d="M.6 199V9L5.500.6H22L27 9H37.400V199Z"/><path d="M.6 15H37.400M.6 163H37.400"/></svg><span class="turn">'+esc(b.t)+'</span><span class="dt"><b>'+b.d[1]+'</b>'+b.d[0].slice(0,3)+'</span>'+read(b)),47]}),'tall')+info('b');
  if(G.s.length)o+=head('s','Alan taramaları')+rows(G.s.map(function(b){
    return [tag(b,'','width:62px;height:140px','<svg class="o" aria-hidden="true" width="62" height="140"><path fill="#d5c9ec" d="M.6.6H61.400V140H.6Z"/><path fill="#f4f3f1" d="M9 11H53V58H9Z"/><circle fill="#f4f3f1" cx="31" cy="116" r="10"/></svg><span class="dt"><b>'+b.d[1]+'</b>'+b.d[0]+'</span><span class="nm">'+esc(b.t.replace(/^Alan Taraması\s*[·-]?\s*/,''))+'</span>'+read(b)),72]}),'wide')+info('s');
  mail.innerHTML=o;
}
var lastW=0;window.addEventListener('resize',function(){if(books.clientWidth!==lastW){lastW=books.clientWidth;if(document.querySelector('.shelf'))shelve()}});
[books,mail].forEach(function(x){x.onclick=function(e){
  var b=e.target.closest('[data-b]'),d=e.target.closest('[data-n]');if(d){drop(d.getAttribute('data-n'));return}if(!b)return;
  var n=b.getAttribute('data-b');sel=sel===n?'':n;shelve();
  [].forEach.call(x.querySelectorAll('[data-b]'),function(y){if(y.getAttribute('data-b')===n)y.focus({preventScroll:true})})}});
// A dated file came with the post; a field scan says so in its name.
function kind(n,t){var d=/^(\d{4})-(\d\d)-(\d\d) /.exec(n);return{k:!d?'o':/Alan Taraması/.test(n+t)?'s':'b',d:d?[MON[d[2]-1]||'',+d[3]]:null}}
function loadBooks(){
  fetch('/kitaplar').then(function(r){return r.text()}).then(function(x){
    var rows=x.split('\n').filter(Boolean);
    document.getElementById('dl_books').textContent=rows.length+' kitap';
    list=rows.map(function(r){var c=r.split('\t'),p=/%(\d+)/.exec(c[2]||'');var q=kind(c[0],c[1]||'');return{n:c[0],t:(c[1]||c[0]).replace(/^\d{4}-\d\d-\d\d /,''),m:c[2]||'',p:p?+p[1]:-1,k:q.k,d:q.d}}).sort(function(a,b){return a.k==='o'||b.k==='o'?0:a.n<b.n?1:-1});
    shelve();
  }).catch(function(){books.innerHTML='<div class="empty">Liste alınamadı.</div>'});
}
function drop(n){
  if(!confirm(n+' silinsin mi?'))return;
  fetch('/kitap-sil',{method:'POST',body:n}).then(function(r){return r.text()}).then(function(m){sel='';bshow(m);loadBooks()}).catch(function(){bshow('Silinemedi, hata')});
};
function kb(n){return n<1048576?Math.round(n/1024)+' KB':(n/1048576).toFixed(1)+' MB'}
function send(blob,name,next){
  var fd=new FormData();fd.append('kitap',blob,name);
  var x=new XMLHttpRequest();x.open('POST','/kitap');
  x.upload.onprogress=function(e){if(e.lengthComputable){bp.value=e.loaded*100/e.total}};
  x.onload=function(){bshow(x.responseText);next()};
  x.onerror=function(){bshow(name+' yüklenemedi');bp.hidden=true};
  x.send(fd);
}
function upload(files,i){
  if(i>=files.length){bp.hidden=true;loadBooks();return}
  var f=files[i],next=function(){upload(files,i+1)};
  bp.hidden=false;bp.value=0;bshow((i+1)+'/'+files.length+' · '+f.name);
  if(!document.getElementById('fit').checked||!/\.epub$/i.test(f.name)){send(f,f.name,next);return}
  bshow('Hazırlanıyor · '+f.name);
  x3Optimize(f,function(p){bp.value=p*100}).then(function(b){
    bshow(f.name+': '+kb(f.size)+' → '+kb(b.size));send(b,f.name,next);
  }).catch(function(err){bshow('Dönüştürülemedi ('+err.message+'), olduğu gibi yükleniyor');send(f,f.name,next)});
}
document.getElementById('bf').onchange=function(e){var l=[].slice.call(e.target.files);e.target.value='';upload(l,0)};
loadBooks();
// Files dropped anywhere on the page go to the shelf.
var drag=0;
['dragenter','dragover','dragleave','drop'].forEach(function(n){document.addEventListener(n,function(e){
  if(!e.dataTransfer||[].indexOf.call(e.dataTransfer.types,'Files')<0)return;e.preventDefault();
  if(n==='dragenter')drag++;if(n==='dragleave')drag--;if(n==='drop')drag=0;document.body.classList.toggle('drop',drag>0);
  if(n==='drop'){var l=[].filter.call(e.dataTransfer.files,function(f){return/\.(epub|txt)$/i.test(f.name)});if(l.length)upload(l,0);else bshow('Eklenemedi: yalnız EPUB ve TXT')}
})});
//@cihaz
var sst=document.getElementById('sst'),si=document.getElementById('syncinfo');
function sshow(m){mark(sst,m)}
function loadSettings(){
  fetch('/ayarlar').then(function(r){return r.text()}).then(function(x){
    var c=x.split('\t');
    document.getElementById('s_ssid').value=c[0]||'';
    document.getElementById('s_repo').value=c[1]||'';
    document.getElementById('s_branch').value=c[2]||'';
    document.getElementById('s_ssid2').value=c[5]||'';
    document.getElementById('s_now').textContent=c[3]?(c[0]||'kayıtlı'):'ayarlanmadı';
    si.textContent=c[3]?('Kayıtlı: anahtar '+c[3]+(c[4]==='1'?' · ev Wi-Fi şifresi':'')+(c[6]==='1'?' · ikinci Wi-Fi şifresi':'')+'. Değiştirmediğin alanlar olduğu gibi kalır; şifre ve anahtar alanlarını boş bırakırsan eskisi korunur.'):'Eşitleme henüz ayarlanmadı.';
  }).catch(function(){si.textContent='Ayarlar okunamadı.'});
}
document.getElementById('sf').onsubmit=function(e){
  e.preventDefault();
  var body=new URLSearchParams(new FormData(e.target));
  sshow('Kaydediliyor…');
  fetch('/ayarlar',{method:'POST',body:body}).then(function(r){return r.text()}).then(function(m){
    sshow(m);['s_pass','s_pass2','s_token'].forEach(function(i){document.getElementById(i).value=''});loadSettings();
  }).catch(function(){sshow('Kaydedilemedi')});
};
loadSettings();
var rf=document.getElementById('rf'),rst=document.getElementById('rst'),demo=document.getElementById('r_demo');
// Preview at the device's scale: the 528 px wide panel shown 300 px wide.
function rdemo(){var k=300/528,sz=+rf.size.value,sp=+rf.space.value,mg=+rf.margin.value;
  demo.style.width='300px';demo.style.boxSizing='border-box';demo.style.fontSize=(sz*k)+'px';
  demo.style.lineHeight=(sp/100)+'';demo.style.padding='10px '+(mg*k)+'px';
  document.getElementById('r_now').textContent=['size','space','margin'].map(function(n){var o=rf[n].options[rf[n].selectedIndex];return o?o.text.split(' · ')[0]:''}).join(', ')}
['size','space','margin'].forEach(function(n){rf[n].onchange=rdemo});
rf.size.value='34';rf.space.value='118';rf.margin.value='30';rdemo();
fetch('/okuma').then(function(r){return r.text()}).then(function(x){var c=x.split('\t');
  rf.size.value=c[0];rf.space.value=c[1];rf.margin.value=c[2];rdemo()}).catch(function(){});
rf.onsubmit=function(e){e.preventDefault();mark(rst,'Kaydediliyor…');
  fetch('/okuma',{method:'POST',body:new URLSearchParams(new FormData(rf))}).then(function(r){return r.text()})
  .then(function(m){mark(rst,m)}).catch(function(){mark(rst,'Kaydedilemedi')})};
var vst=document.getElementById('vst'),vp=document.getElementById('vp'),vn=document.getElementById('v_now');
fetch('/surum').then(function(r){return r.ok?r.text():''}).then(function(v){vn.textContent=v}).catch(function(){});
document.getElementById('vf').onchange=function(e){
  var f=e.target.files[0];e.target.value='';if(!f)return;
  if(!confirm(f.name+' cihaza yüklensin mi?'))return;
  var fd=new FormData();fd.append('yazilim',f,'x3.bin');
  var x=new XMLHttpRequest();x.open('POST','/yazilim');vp.hidden=false;vp.value=0;mark(vst,'Yükleniyor…');
  x.upload.onprogress=function(e){if(e.lengthComputable)vp.value=e.loaded*100/e.total};
  x.onload=function(){vp.hidden=true;mark(vst,x.responseText)};
  x.onerror=function(){vp.hidden=true;mark(vst,'Yüklenemedi, bağlantı kesildi')};
  x.send(fd);
};
//@
document.getElementById('f').onchange=function(e){
  var file=e.target.files[0];if(!file)return;
  var rd=new FileReader();rd.onload=function(){t.value=rd.result;tally();brief();document.getElementById('save').click()};rd.readAsText(file,'utf-8');e.target.value='';
};
})();
</script></body></html>
)HTML";
