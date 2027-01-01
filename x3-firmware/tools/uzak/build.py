#!/usr/bin/env python3
"""Makes web/aktarim.html, the transfer page for use away from home, from the
device's own page (src/webpage.h). Run from x3-firmware/: python3 tools/uzak/build.py"""
import base64, hashlib, re

page = open('src/webpage.h', encoding='utf-8').read().split('R"HTML(', 1)[1].rsplit(')HTML"', 1)[0]

def swap(old, new):
    global page
    assert page.count(old) == 1, (page.count(old), old[:80])
    page = page.replace(old, new)

def cut(pattern, new=''):
    global page
    page, n = re.subn(pattern, lambda m: new, page, flags=re.S)
    assert n == 1, (n, pattern)

ICON = '<svg viewBox="0 0 24 24" aria-hidden="true">'
KEY = '<circle class="t" cx="8" cy="15" r="4"/><path d="M11 12 19.500 3.500M16 7 18.500 9.500"/></svg>'
SOFT = '<rect class="t" x="6" y="3" width="12" height="18" rx="1.500"/><path d="M12 7V14M9 11.500 12 14.500 15 11.500M9.500 17.500H14.500"/></svg>'

cut(r'<!--@cihaz-->.*?<!--@-->', f'''<details class="sec" id="sw"><summary>{ICON}{SOFT}Yazılım<i id="v_now"></i></summary>
<div class="row"><div class="rb"><div class="rt">Xteink X3</div><div class="rm" id="v_x3">Yükleniyor…</div></div><button type="button" id="v_go" class="pri" hidden>X3'e yükle</button><button type="button" id="v_no" hidden>Vazgeç</button></div>
<div class="row"><div class="rb"><div class="rt">Palma</div><div class="rm" id="v_pal">Yükleniyor…</div></div><button type="button" id="v_apk" hidden>APK'yı indir</button></div>
<span class="state" id="v_st" role="status" hidden></span>
<div class="kaynak">X3 yeni sürümü, sen onayladıktan sonraki ilk eşitlemede kurar; pil en az %30 olmalı ya da cihaz şarjda durmalı. Palma'da kurulumu cihazın kendisi sorar.</div>
</details>
<details class="sec"><summary>{ICON}{KEY}Erişim</summary>
<div class="kaynak">Erişim anahtarın yalnız bu tarayıcıda durur ve yalnız GitHub'a gönderilir.</div>
<div class="acts"><button type="button" id="k_out">Anahtarı bu tarayıcıdan sil</button></div>
</details>''')
cut(r'//@cihaz\n.*?//@\n')
swap('<div class="sec" style="margin-top:24px">\n', f'''<form class="sec" id="kf">
<h2>{ICON}{KEY}Erişim</h2><div class="hr"></div>
<label class="fld"><span>GitHub erişim anahtarı</span><input id="k" type="password" autocomplete="current-password"></label>
<div class="acts"><button type="submit" class="pri">Aç</button><span class="state" id="k_st" role="status" hidden></span></div>
<div class="kaynak">Yalnız x3-sync deposuna, yalnız "Contents: Read and write" izni olan bir anahtar. Bu tarayıcıda durur, yalnız GitHub'a gönderilir. <a href="https://github.com/settings/personal-access-tokens/new" target="_blank" rel="noopener noreferrer">Anahtar oluştur</a></div>
</form>
<div class="sec" style="margin-top:24px">
''')
swap('</style>', '''a{color:var(--mor);text-underline-offset:3px}
.row button{flex:none}
body:not(.kilit) #kf,.kilit .sec:not(#kf),.kilit .dateline,.kilit .bar{display:none}
</style>''')
swap('<title>X3 Aktarım</title>', '<title>Aktarım</title>\n<meta name="robots" content="noindex,nofollow">\n<meta name="referrer" content="no-referrer">')
swap('<body>', '<body class="kilit">')
swap("(function(){\nvar t=document.getElementById('t')", "window.x3Basla=function(){\nvar t=document.getElementById('t')")
assert page.rstrip().endswith('})();\n</script></body></html>')
page = page.rstrip()[:-len('})();\n</script></body></html>')] + '};\n</script></body></html>\n'
cut(r"  var fd=new FormData\(\);fd\.append\('kitap'.*?  x\.send\(fd\);\n",
    "  x3Kitap(blob,name,function(v){bp.value=v}).then(bshow).catch(function(e){bshow(name+' yüklenemedi: '+e.message)}).then(next);\n")
swap('<script>\n// EPUB optimizer', '<script>\n' + open('tools/uzak/uzak.js', encoding='utf-8').read() + '</script>\n<script>\n// EPUB optimizer')
for name in ('p500', 'i400', 'i500', 'i600'):
    header = open(f'src/web/font_{name}.h').read()
    data = bytes(int(x, 0) for x in re.findall(r'0x[0-9a-fA-F]+|\b\d+\b', header[header.index('{'):header.rindex('}')]))
    swap(f'url(/f/{name}.woff2)', 'url(data:font/woff2;base64,' + base64.b64encode(data).decode() + ')')
# Only these scripts run, and they may talk to GitHub alone.
hashes = ' '.join("'sha256-" + base64.b64encode(hashlib.sha256(x.encode()).digest()).decode() + "'" for x in re.findall(r'<script>(.*?)</script>', page, re.S))
swap('<meta charset="utf-8">', f'''<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src {hashes}; style-src 'unsafe-inline'; font-src data:; img-src blob: data:; connect-src https://api.github.com; form-action 'none'; base-uri 'none'">''')
open('web/aktarim.html', 'w', encoding='utf-8').write(page)
print(len(page.encode()), 'bytes')
