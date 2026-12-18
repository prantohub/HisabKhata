/* Hisab Khata Android bridge.
   Makes browser features that a WebView lacks work inside the app:
   - window.print() (main page and report/invoice pop-ups) opens Android's print dialog (also "Save as PDF")
   - downloads made in the page (Excel export, backup .zip, attached documents) are saved to Downloads */
(function () {
  if (window.__hkAndroid) return;
  var B = window.HKAndroid;
  if (!B) return;
  window.__hkAndroid = 1;

  function save(href, name) {
    name = name || 'download';
    if (/^data:/i.test(href)) { B.saveDataUrl(href, name); return; }
    fetch(href).then(function (r) { return r.blob(); }).then(function (b) {
      var fr = new FileReader();
      fr.onload = function () { B.saveDataUrl(String(fr.result), name); };
      fr.onerror = function () { B.toast('Could not save ' + name); };
      fr.readAsDataURL(b);
    }).catch(function () { B.toast('Could not save ' + name); });
  }

  // true when this link is a page-made download that the app must save itself
  function grab(a) {
    var h = a.href || '';
    var isLocal = /^(blob|data):/i.test(h);
    if (!isLocal) return false; // normal web links and server downloads are handled by Android
    if (!a.hasAttribute('download') && !/^data:/i.test(h) && a.target !== '_blank') return false;
    save(h, a.getAttribute('download') || '');
    return true;
  }

  function onClick(e) {
    var t = e.target, a = t && t.closest ? t.closest('a[href]') : null;
    if (a && grab(a)) { e.preventDefault(); e.stopImmediatePropagation(); }
  }

  function listen(win) {
    try {
      // adding the same listener twice is a no-op, so this is safe to repeat
      if (win.document) win.document.addEventListener('click', onClick, true);
    } catch (e) {}
  }

  function patch(win) {
    try {
      win.print = function () { B.print(); };
      var AP = win.HTMLAnchorElement.prototype;
      if (!AP.__hkClick) {
        var orig = AP.click;
        AP.__hkClick = 1;
        AP.click = function () {
          // links not placed in the page never reach the document listener
          if (!this.isConnected && grab(this)) return;
          return orig.apply(this, arguments);
        };
      }
    } catch (e) {}
    listen(win);
  }

  patch(window);

  /* ----- app version + "Check for update" under the login card (app only) ----- */
  if (B.appVersion && B.checkUpdate) {
    var addVersion = function () {
      var foot = document.querySelector('.login-foot');
      if (!foot || foot.querySelector('.hk-ver')) return;
      var p = document.createElement('span');
      p.className = 'hk-ver';
      p.style.cssText = 'display:block;margin-top:6px;font-size:12px;opacity:.85';
      p.appendChild(document.createTextNode('App version ' + B.appVersion() + ' · '));
      var a = document.createElement('a');
      a.href = '#'; a.textContent = 'Check for update';
      a.style.cssText = 'color:inherit;text-decoration:underline';
      a.addEventListener('click', function (e) { e.preventDefault(); B.checkUpdate(); });
      p.appendChild(a);
      var w = document.createElement('span');
      w.style.cssText = 'display:block;margin-top:4px';
      w.appendChild(document.createTextNode('Website: '));
      var wl = document.createElement('a');
      wl.href = 'https://hisabkhatabd.site.je/'; wl.textContent = 'hisabkhatabd.site.je';
      wl.rel = 'noopener';
      wl.style.cssText = 'color:inherit;text-decoration:underline;font-weight:700';
      w.appendChild(wl);
      p.appendChild(w);
      foot.appendChild(p);
    };
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', addVersion); else addVersion();
  }

  /* ----- camera barcode scanning (app only) -----
     A camera button next to the Serial/IMEI No. fields of every invoice, the Stock Transfer serial
     field and the Serial History search. The scanned code is typed in and Enter is pressed, the
     same as a USB/Bluetooth barcode scanner would do. */
  if (B.scanBarcode) {
    var SCAN_IDS = ['x_serial', 'stSerial', 'shSerial'], waiting = {}, sn = 0, queued = false;
    var css = document.createElement('style');
    css.textContent = '.hk-scan{display:inline-flex;align-items:center;justify-content:center;width:34px;height:30px;margin-left:4px;padding:0;' +
      'border:1px solid #8c0e24;border-radius:4px;background:#b3122e;color:#fff;cursor:pointer;vertical-align:middle;flex:0 0 auto}' +
      '.hk-scan:active{background:#8c0e24}.hk-scan svg{width:19px;height:19px;fill:currentColor}';
    (document.head || document.documentElement).appendChild(css);
    var ICON = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 3 7.2 5H4a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-3.2L15 3H9zm3 5a5 5 0 1 1 0 10 5 5 0 0 1 0-10zm0 2a3 3 0 1 0 0 6 3 3 0 0 0 0-6z"/></svg>';
    var addScan = function (inp) {
      if (inp.__hkScan) return;
      inp.__hkScan = 1;
      var b = document.createElement('button');
      b.type = 'button'; b.className = 'hk-scan'; b.title = 'Scan barcode'; b.innerHTML = ICON;
      b.setAttribute('aria-label', 'Scan barcode or serial with the camera');
      b.addEventListener('click', function (e) {
        e.preventDefault(); e.stopPropagation();
        if (inp.disabled || inp.readOnly) return;
        var id = 's' + (++sn); waiting[id] = inp;
        B.scanBarcode(id);
      });
      inp.insertAdjacentElement('afterend', b);
    };
    var findInputs = function () {
      queued = false;
      for (var i = 0; i < SCAN_IDS.length; i++) {
        var el = document.getElementById(SCAN_IDS[i]);
        if (el && el.tagName === 'INPUT') addScan(el);
      }
    };
    window.__hkScanned = function (id, value, err) {
      var inp = waiting[id]; delete waiting[id];
      if (!inp || !document.contains(inp)) return;
      if (err) { if (err !== 'cancel') B.toast(err); return; }
      inp.focus();
      inp.value = String(value || '').trim();
      inp.dispatchEvent(new Event('input', { bubbles: true }));
      inp.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
    };
    new MutationObserver(function () {
      if (!queued) { queued = true; setTimeout(findInputs, 50); }
    }).observe(document.documentElement, { childList: true, subtree: true });
    findInputs();
  }

  // Reports, vouchers and invoices are written into window.open('') pop-ups.
  var origOpen = window.open;
  window.open = function () {
    var w = origOpen.apply(window, arguments);
    if (w) {
      patch(w);
      // document.open() inside the pop-up drops event listeners, so add them again after it is written
      setTimeout(function () { patch(w); }, 0);
      setTimeout(function () { patch(w); }, 600);
    }
    return w;
  };
})();

/* pull to refresh: allowed only at the top of the page and not inside a scrolled list, menu or dialog */
(function () {
  if (!window.HKAndroid || !HKAndroid.setPull) return;
  function scrolledInside(el) {
    for (; el && el !== document.body && el !== document.documentElement; el = el.parentElement) {
      if (el.id === 'nav' || el.getAttribute && el.getAttribute('role') === 'dialog') return true;
      var oy = getComputedStyle(el).overflowY;
      if ((oy === 'auto' || oy === 'scroll') && el.scrollHeight > el.clientHeight + 2 && el.scrollTop > 0) return true;
    }
    return false;
  }
  function navOpen() { var n = document.getElementById('nav'); return !!(n && n.classList.contains('m-open')); }
  document.addEventListener('touchstart', function (e) {
    var ok = (window.scrollY || document.documentElement.scrollTop || 0) <= 0 && !navOpen() && !scrolledInside(e.target);
    try { HKAndroid.setPull(ok); } catch (x) {}
  }, { passive: true, capture: true });
})();
