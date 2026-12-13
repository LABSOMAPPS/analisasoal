/*
 * Jembatan aplikasi Android "Analisa Soal" untuk halaman web Labsoma PPS.
 * Disuntikkan oleh MainActivity setelah halaman selesai dimuat. Tidak mengubah file index.html.
 *  1. Tombol KEMBALI: tutup jendela/menu yang terbuka -> kembali ke menu sebelumnya -> Dashboard -> keluar
 *  2. Cetak: window.print() diarahkan ke layanan cetak Android (printer / Simpan sebagai PDF)
 *  3. Notifikasi: data nilai baru, pesan penting saat aplikasi di latar belakang, pembaruan versi
 *  4. Unduhan blob:/data: disimpan ke folder Download
 */
(function () {
  'use strict';
  if (window.__asBridge) return;
  var A = window.AndroidApp;
  if (!A) return;
  window.__asBridge = true;

  // ---------- gaya khusus aplikasi ----------
  try {
    document.documentElement.classList.add('in-android-app');
    var st = document.createElement('style');
    st.textContent =
      '.in-android-app #btn-fullscreen{display:none!important}' +
      '.in-android-app body{-webkit-tap-highlight-color:transparent}';
    document.head.appendChild(st);
  } catch (e) {}

  function isVisible(el) {
    if (!el || !el.isConnected) return false;
    if (el.classList.contains('hidden')) return false;
    var cs = getComputedStyle(el);
    if (cs.display === 'none' || cs.visibility === 'hidden' || cs.opacity === '0') return false;
    var r = el.getBoundingClientRect();
    return r.width > 0 && r.height > 0;
  }

  // ---------- 1. Riwayat menu (untuk tombol kembali) ----------
  var stack = [];
  var lastTab = null;
  var goingBack = false;
  function curTab() {
    try { return (typeof state !== 'undefined' && state && state.currentTab) || null; } catch (e) { return null; }
  }
  setInterval(function () {
    var c = curTab();
    if (!c || c === lastTab) return;
    if (lastTab && !goingBack) {
      stack.push(lastTab);
      if (stack.length > 60) stack.shift();
    }
    lastTab = c;
  }, 200);

  function goTab(t) {
    if (typeof window.switchTab !== 'function') return false;
    goingBack = true;
    lastTab = t;
    try { window.switchTab(t); } catch (e) {}
    setTimeout(function () { goingBack = false; lastTab = curTab() || t; }, 250);
    return true;
  }

  // Tutup jendela (modal) teratas yang sedang terbuka
  var CLOSE_RE = /(close|tutup|batal|hide|cancel|dismiss)/i;
  var CLOSE_TXT = /^(×|✕|✖|x|tutup|batal|kembali|selesai|ok|oke)$/i;
  function closeTopModal() {
    var nodes = document.querySelectorAll('[id^="modal-"], [id$="-modal"], [role="dialog"], .fixed.inset-0');
    var open = [];
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (el.id === 'login-overlay' || el.id === 'sidebar-backdrop' || el.id === 'app-sidebar') continue;
      if (el.closest && el.closest('#login-overlay')) continue;
      if (el.id && /print/i.test(el.id)) continue;
      if (getComputedStyle(el).position !== 'fixed' && !/^modal-|-modal$/.test(el.id || '')) continue;
      if (isVisible(el)) open.push(el);
    }
    if (!open.length) return false;
    open.sort(function (a, b) {
      return (parseInt(getComputedStyle(a).zIndex, 10) || 0) - (parseInt(getComputedStyle(b).zIndex, 10) || 0);
    });
    var top = open[open.length - 1];
    var btns = top.querySelectorAll('button, [role="button"], a');
    var target = null;
    for (var j = 0; j < btns.length && !target; j++) {
      var b = btns[j];
      var oc = b.getAttribute('onclick') || '';
      var lbl = (b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '') + ' ' + (b.id || '');
      if (CLOSE_RE.test(oc) || CLOSE_RE.test(lbl)) target = b;
    }
    for (var k = 0; k < btns.length && !target; k++) {
      if (CLOSE_TXT.test((btns[k].textContent || '').trim())) target = btns[k];
    }
    if (target) { try { target.click(); } catch (e) {} }
    if (isVisible(top)) top.classList.add('hidden');
    return true;
  }

  // Tutup menu tarik-turun (mis. menu Cetak)
  function closeOpenMenu() {
    var menus = document.querySelectorAll('[role="menu"], [id$="-menu"]');
    for (var i = 0; i < menus.length; i++) {
      var m = menus[i];
      if (m.id === 'main-nav-tabs') continue;
      if (isVisible(m) && getComputedStyle(m).position === 'absolute') {
        if (m.id === 'rekapfan-print-menu' && typeof window.closeRekapFanPrintMenu === 'function') {
          try { window.closeRekapFanPrintMenu(); } catch (e) {}
        }
        if (isVisible(m)) m.classList.add('hidden');
        return true;
      }
    }
    return false;
  }

  // Tutup sidebar di HP
  function closeSidebar() {
    var sb = document.getElementById('app-sidebar');
    if (sb && sb.classList.contains('mobile-open')) {
      var bd = document.getElementById('sidebar-backdrop');
      if (bd && isVisible(bd)) bd.click();
      if (sb.classList.contains('mobile-open')) {
        sb.classList.remove('mobile-open');
        if (bd) bd.classList.add('hidden');
      }
      return true;
    }
    return false;
  }

  // Dipanggil MainActivity saat tombol kembali ditekan. true = sudah ditangani.
  window.__asBack = function () {
    try {
      var login = document.getElementById('login-overlay');
      if (login && isVisible(login)) return false;          // belum login: keluar aplikasi
      if (closeTopModal()) return true;
      if (closeOpenMenu()) return true;
      if (closeSidebar()) return true;
      var c = curTab();
      while (stack.length) {
        var t = stack.pop();
        if (t && t !== c) return goTab(t);
      }
      if (c && c !== 'dashboard') return goTab('dashboard');
    } catch (e) {}
    return false;
  };

  // ---------- 2. Cetak ----------
  window.print = function () {
    try { window.dispatchEvent(new Event('beforeprint')); } catch (e) {}
    var ps = document.getElementById('print-page-style');
    var landscape = /landscape/i.test(ps ? ps.textContent : '');
    A.print(document.title || 'Analisa Soal', landscape);
  };
  window.__asAfterPrint = function () {
    try { window.dispatchEvent(new Event('afterprint')); } catch (e) {}
  };

  // ---------- 3. Notifikasi ----------
  function plain(s) {
    var d = document.createElement('div');
    d.innerHTML = String(s == null ? '' : s);
    return (d.textContent || '').replace(/\s+/g, ' ').trim();
  }

  // a) pesan penting (berhasil simpan / gagal / peringatan) saat aplikasi tidak sedang dibuka
  (function hookToast() {
    var orig = window.showToast;
    if (typeof orig !== 'function') { setTimeout(hookToast, 500); return; }
    if (orig.__as) return;
    var w = function (msg, type) {
      var r = orig.apply(this, arguments);
      try {
        if (type === 'success' || type === 'error' || type === 'warning') {
          var title = type === 'success' ? 'Berhasil' : type === 'error' ? 'Gagal' : 'Perhatian';
          A.notify('Analisa Soal • ' + title, plain(msg), true);
        }
      } catch (e) {}
      return r;
    };
    w.__as = true;
    window.showToast = w;
  })();

  // b) data nilai berubah (ada input nilai baru dari perangkat lain / Spreadsheet)
  function dataSig() {
    try {
      var D = (typeof APP_DATA !== 'undefined') ? APP_DATA : null;
      if (!D || !D.fans) return null;
      var fans = Object.keys(D.fans), abjad = {}, santri = 0, terisi = 0, total = 0;
      fans.forEach(function (f) {
        var cl = (D.fans[f] && D.fans[f].classes) || {};
        Object.keys(cl).forEach(function (r) {
          abjad[r] = Math.max(abjad[r] || 0, Number(cl[r].n) || 0);
          (cl[r].scores || []).forEach(function (v) {
            if (v !== null && v !== undefined && v !== '') { terisi++; total += Number(v) || 0; }
          });
        });
      });
      Object.keys(abjad).forEach(function (r) { santri += abjad[r]; });
      if (!fans.length) return null;
      return { key: fans.length + '|' + Object.keys(abjad).length + '|' + terisi + '|' + total,
               fan: fans.length, abjad: Object.keys(abjad).length, santri: santri };
    } catch (e) { return null; }
  }
  function ctxKey() {
    try { return 'AS_SIG_' + ((typeof CTX !== 'undefined' && CTX) ? (CTX.tingkat + '_' + CTX.tahap) : 'default'); } catch (e) { return 'AS_SIG_default'; }
  }
  setInterval(function () {
    var s = dataSig();
    if (!s) return;
    var k = ctxKey(), prev = null;
    try { prev = localStorage.getItem(k); } catch (e) {}
    if (prev === s.key) return;
    try { localStorage.setItem(k, s.key); } catch (e) {}
    if (prev) {
      var lbl = '';
      try { lbl = CTX.tingkat + ' • ' + CTX.tahap + ': '; } catch (e) {}
      A.notify('Data nilai diperbarui', lbl + s.fan + ' fan, ' + s.abjad + ' abjad, ' + s.santri + ' santri.', false);
    }
  }, 15000);

  // c) peringatan versi (Code.gs belum diperbarui) - sekali per sesi
  var versiDikabari = false;
  setInterval(function () {
    if (versiDikabari) return;
    var b = document.getElementById('version-mismatch-banner');
    if (b && isVisible(b)) {
      versiDikabari = true;
      A.notify('Analisa Soal perlu pembaruan', plain(b.textContent).slice(0, 240), false);
    }
  }, 5000);

  // ---------- 4. Unduhan blob:/data: ----------
  function saveHref(href, name) {
    fetch(href).then(function (r) { return r.blob(); }).then(function (blob) {
      var fr = new FileReader();
      fr.onload = function () {
        var s = String(fr.result || '');
        A.saveFile(name || 'unduhan', blob.type || 'application/octet-stream', s.slice(s.indexOf(',') + 1));
      };
      fr.readAsDataURL(blob);
    }).catch(function () { A.toast('Gagal mengunduh file'); });
  }
  function handleAnchor(a) {
    var href = a && a.getAttribute && a.getAttribute('href');
    if (!href || !/^(blob:|data:)/i.test(href)) return false;
    saveHref(a.href, a.getAttribute('download') || 'unduhan');
    return true;
  }
  document.addEventListener('click', function (e) {
    var a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
    if (a && handleAnchor(a)) { e.preventDefault(); e.stopPropagation(); }
  }, true);
  var origClick = HTMLAnchorElement.prototype.click;
  HTMLAnchorElement.prototype.click = function () {
    if (handleAnchor(this)) return;
    return origClick.apply(this, arguments);
  };
})();
