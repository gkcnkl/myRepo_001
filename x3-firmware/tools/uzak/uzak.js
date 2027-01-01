// The transfer page away from home: answers the page's device requests from the
// private sync repository. The access key stays in this browser.
(function () {
  var API = 'https://api.github.com/', KEY = 'x3-anahtar', $ = function (i) { return document.getElementById(i); };
  var key = '', repo = '', sha = {}, real = window.fetch.bind(window);
  try { key = localStorage.getItem(KEY) || ''; } catch (e) { /* asked for each time */ }

  function gh(method, path, body, raw) {
    var h = { Authorization: 'Bearer ' + key, Accept: raw ? 'application/vnd.github.raw+json' : 'application/vnd.github+json' };
    return real(API + path, { method: method, headers: h, body: body ? JSON.stringify(body) : undefined, cache: 'no-store' }).then(function (r) {
      if (r.ok) return r;
      var e = new Error('GitHub ' + r.status); e.code = r.status;
      if (r.status === 401) lock('Anahtar geçersiz ya da süresi dolmuş.');
      throw e;
    });
  }
  function at(path) { return 'repos/' + repo + '/contents/' + path.split('/').map(encodeURIComponent).join('/'); }
  function json(path) { return gh('GET', path).then(function (r) { return r.json(); }); }
  // A file that is not there yet is empty.
  function text(path) { return gh('GET', at(path), null, true).then(function (r) { return r.text(); }).catch(function (e) { if (e.code === 404) return ''; throw e; }); }
  function none(e) { if (e.code === 404) return null; throw e; }
  function b64(blob) { return new Promise(function (ok, no) { var f = new FileReader(); f.onload = function () { ok(f.result.split(',')[1] || ''); }; f.onerror = no; f.readAsDataURL(blob); }); }
  function put(path, blob, message, progress) {
    return Promise.all([b64(blob), json(at(path)).catch(none)]).then(function (a) {
      var o = { message: message, content: a[0] }; if (a[1]) o.sha = a[1].sha;
      return new Promise(function (ok, no) {                  // XMLHttpRequest, for the progress
        var x = new XMLHttpRequest(); x.open('PUT', API + at(path)); x.setRequestHeader('Authorization', 'Bearer ' + key);
        x.upload.onprogress = function (e) { if (progress && e.lengthComputable) progress(e.loaded * 100 / e.total); };
        x.onload = function () { if (x.status < 300) ok(); else no(new Error('GitHub ' + x.status)); };
        x.onerror = function () { no(new Error('bağlantı yok')); }; x.send(JSON.stringify(o));
      });
    });
  }
  function remove(path, message) { return json(at(path)).then(function (f) { return gh('DELETE', at(path), { message: message, sha: f.sha }); }); }

  function when(iso) { return new Date(iso).toLocaleString('tr-TR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }); }
  function last(path) { return json('repos/' + repo + '/commits?per_page=1&path=' + path).then(function (l) { return l.length ? when(l[0].commit.committer.date) : 'henüz eşitlenmedi'; }); }
  function size(n) { return n < 1048576 ? Math.max(1, Math.round(n / 1024)) + ' KB' : (n / 1048576).toFixed(1).replace('.', ',') + ' MB'; }
  function shelf() {
    return Promise.all([json(at('kitaplar')).catch(none), text('cihaz.txt')]).then(function (a) {
      var on = {};
      a[1].split('\n').forEach(function (l) { var c = l.split('|').map(function (x) { return x.trim(); }); if (c[0] === '# kitap' && c.length === 5) on[c[4]] = c[1]; });
      sha = {};
      return (a[0] || []).filter(function (f) { return f.type === 'file' && /\.(epub|txt)$/i.test(f.name); }).map(function (f) {
        sha[f.name] = f.sha; var d = /^(\d{4}-\d\d-\d\d) /.exec(f.name), m = [size(f.size)];
        if (d) m.unshift(new Date(d[1] + 'T12:00').toLocaleDateString('tr-TR', { day: 'numeric', month: 'short' }));
        m.push(f.name in on ? 'X3\'te ' + on[f.name] : 'X3\'e sonraki eşitlemede iner');
        if (f.size > 4e6) m.push('Palma için büyük (sınır 4 MB)');
        return [f.name, f.name.replace(/\.(epub|txt)$/i, '').replace(/^\d{4}-\d\d-\d\d /, ''), m.join(' · ')].join('\t');
      }).join('\n');
    });
  }
  // The name both devices accept: no reserved characters, at most 79 bytes.
  function clean(name) {
    var m = /^(.*)(\.(?:epub|txt))$/i.exec(name.normalize('NFC').replace(/[\/\\:*?"<>|\x00-\x1f\x7f]/g, '-')), b = m[1].replace(/^[. ]+/, '').trim() || 'kitap', e = new TextEncoder();
    while (e.encode(b + m[2]).length > 79) b = Array.from(b).slice(0, -1).join('').trim();
    return b + m[2].toLowerCase();
  }

  var routes = {
    '/saat': function () { return Promise.all([last('cihaz.txt'), last('palma.txt')]).then(function (a) { return 'X3: ' + a[0] + ' · Palma: ' + a[1]; }); },
    '/brifing.txt': function () { return text('brifing.txt'); },
    '/brifing': function (o) { return put('brifing.txt', new Blob([o.body]), 'Aktarım sayfası: liste').then(function () { return 'Kaydedildi. Cihazlar sonraki eşitlemede alır.'; }); },
    '/kitaplar': shelf,
    '/kitap-sil': function (o) { return gh('DELETE', at('kitaplar/' + o.body), { message: 'Aktarım sayfası: kitap silindi', sha: sha[o.body] }).then(function () { return 'Silindi. Cihazlardan sonraki eşitlemede kalkar.'; }); }
  };
  window.fetch = function (u, o) { return routes[u] ? routes[u](o || {}).then(function (t) { return new Response(t); }) : real(u, o); };
  window.x3Kitap = function (blob, name, progress) {
    if (blob.size > 8388608) return Promise.reject(new Error('8 MB sınırını aşıyor'));
    name = clean(name);
    return put('kitaplar/' + name, blob, 'Aktarım sayfası: kitap eklendi', progress).then(function () { return 'Eklendi. Cihazlara sonraki eşitlemede iner.'; });
  };

  /* software */
  function newer(a, b) { a = a.split('.'); b = b.split('.'); for (var i = 0; i < 3; i++) { var d = (+a[i] || 0) - (+b[i] || 0); if (d) return d > 0; } return false; }
  function ver(t) { return (/^\s*([\d.]+)\s/.exec(t) || [])[1] || ''; }
  function has(t) { return (/^# surum \| ([\d.]+)/m.exec(t) || [])[1] || ''; }
  function software() {
    return Promise.all(['yazilim/x3.txt', 'yazilim/x3-kur.txt', 'cihaz.txt', 'yazilim/palma.txt', 'palma.txt'].map(text)).then(function (a) {
      var x = ver(a[0]), go = ver(a[1]), on = has(a[2]), p = ver(a[3]), pon = has(a[4]), wait = on && go && newer(go, on), up = on && x && newer(x, on) && !(wait && go === x), pup = p && pon && newer(p, pon);
      $('v_x3').textContent = !x ? 'Hazır sürüm yok.' : !on ? 'Hazır sürüm ' + x + '. Cihaz sürümünü henüz bildirmedi: uzaktan güncelleme, bu sürüm bir kez USB ile yüklendikten sonra çalışır.'
        : wait ? 'Cihazda ' + on + '. ' + go + ' onaylandı, sonraki eşitlemede kurulur.' : up ? 'Cihazda ' + on + ', yeni sürüm ' + x + '.' : 'Cihazda ' + on + ', güncel.';
      $('v_go').hidden = !up; $('v_no').hidden = !wait; $('v_go').onclick = function () { act(put('yazilim/x3-kur.txt', new Blob([a[0]]), 'Aktarım sayfası: X3 ' + x + ' onaylandı')); };
      $('v_no').onclick = function () { act(remove('yazilim/x3-kur.txt', 'Aktarım sayfası: X3 güncellemesinden vazgeçildi')); };
      $('v_pal').textContent = !p ? 'Hazır sürüm yok.' : !pon ? 'Hazır sürüm ' + p + '. İlk kurulum için APK\'yı Palma\'nın tarayıcısından indir.' : pup ? 'Cihazda ' + pon + ', yeni sürüm ' + p + '. Uygulama sonraki eşitlemede kurmayı önerir.' : 'Cihazda ' + pon + ', güncel.';
      $('v_apk').hidden = !p; $('v_apk').onclick = function () {
        mark('İndiriliyor…');
        gh('GET', at('yazilim/palma.apk'), null, true).then(function (r) { return r.arrayBuffer(); }).then(function (b) {
          var l = document.createElement('a'); l.href = URL.createObjectURL(new Blob([b], { type: 'application/vnd.android.package-archive' })); l.download = 'bugun-' + p + '.apk'; l.click(); mark('İndirildi');
          setTimeout(function () { URL.revokeObjectURL(l.href); }, 60000);
        }).catch(function () { mark('İndirilemedi'); });
      };
      $('v_now').textContent = up || pup ? 'yeni sürüm var' : wait ? 'kurulmayı bekliyor' : ''; if (up) $('sw').open = true;
    }).catch(function () { $('v_x3').textContent = 'Sürümler okunamadı.'; });
  }
  function mark(m) { $('v_st').textContent = m; $('v_st').hidden = !m; }
  function act(p) { mark('Kaydediliyor…'); p.then(function () { mark(''); return software(); }).catch(function () { mark('Kaydedilemedi'); }); }

  /* the key */
  function lock(m) { document.body.classList.add('kilit'); $('k_st').textContent = m || ''; $('k_st').hidden = !m; }
  function enter() {
    return json('user').then(function (u) { repo = u.login + '/x3-sync'; return json('repos/' + repo); }).then(function () {
      try { localStorage.setItem(KEY, key); } catch (e) { /* works until the page closes */ }
      document.body.classList.remove('kilit'); window.x3Basla(); software();
    }).catch(function (e) { lock(e.code === 401 ? 'Anahtar geçersiz ya da süresi dolmuş.' : e.code === 404 || e.code === 403 ? 'Bu anahtar x3-sync deposunu açamıyor.' : 'Bağlantı kurulamadı.'); });
  }
  window.addEventListener('DOMContentLoaded', function () {
    $('kf').onsubmit = function (e) { e.preventDefault(); key = $('k').value.trim(); $('k').value = ''; if (key) { lock('Deneniyor…'); enter(); } };
    $('k_out').onclick = function () { try { localStorage.removeItem(KEY); } catch (e) { /* nothing kept */ } location.reload(); };
    if (key) enter(); else lock();
  });
})();
