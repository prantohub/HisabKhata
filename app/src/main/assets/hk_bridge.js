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
