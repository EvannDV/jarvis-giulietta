/* Jarvis : pilote automatique de mewdew dans le lecteur (profil → résultat → lecture). Injecté à chaque page. */
(function () {
  var C = window.__jvCfg || {};
  if (window.__jvAuto) { window.__jvAuto.cfg = C; return; }
  var A = window.__jvAuto = { cfg: C, clickedResult: 0, clickedPlay: 0, lastPath: '', reported: '' };
  // Pubs « avant la lecture » : mewdew ouvre un onglet vide, l'envoie sur /publicite/N puis demande aussitôt au serveur
  // si c'est compté. On fait nous-mêmes la visite (requête synchrone : elle est finie avant la vérification),
  // puis la pub se charge dans une fenêtre invisible côté Android.
  var abs = function (u) { try { return new URL(u, location.href).href; } catch (e) { return u; } };
  var hit = function (u) { u = abs(String(u || '')); if (!u || u === 'about:blank') return;
    // vraie visite de la page (comme un onglet de navigateur) dans une fenêtre invisible ;
    // la vérification de mewdew attend le moment où sa page redirige vers la pub (≈ 0,3 s)
    var tok = 'a' + Date.now() + Math.random().toString(36).slice(2, 6);
    if (/\/publicite\//.test(u)) A.adPending = new Promise(function (r) { (window.__jvAdWait = window.__jvAdWait || {})[tok] = r; setTimeout(r, 5000); });
    try { JarvisAuto.openAd2(u, tok); } catch (e) { try { JarvisAuto.openAd(u); } catch (e2) {} } };
  window.__jvAdDone = function (tok) { var w = window.__jvAdWait || {}; if (w[tok]) { w[tok](); delete w[tok]; } };
  var _fetch = window.fetch.bind(window);
  window.fetch = function (input, init) { // la vérification de mewdew attend que la visite soit enregistrée
    var url = typeof input === 'string' ? input : (input && input.url) || '';
    if (A.adPending && /adfree\/harmonic-(open|count)/.test(url)) { var p = A.adPending; return p.then(function () { return _fetch(input, init); }); }
    return _fetch(input, init);
  };
  window.open = function (u) {
    if (u && u !== 'about:blank') hit(u);
    var w = { closed: false, opener: null, close: function () { w.closed = true; }, focus: function () {}, blur: function () {}, postMessage: function () {},
      document: { write: function () {}, close: function () {} },
      location: { replace: hit, assign: hit, reload: function () {}, toString: function () { return 'about:blank'; } } };
    try { Object.defineProperty(w.location, 'href', { set: hit, get: function () { return 'about:blank'; } }); } catch (e) {}
    return w;
  };
  var txt = function (el) { return ((el && (el.innerText != null ? el.innerText : el.textContent)) || '').replace(/\s+/g, ' ').trim(); };
  var clickable = function (el) { while (el && el !== document.body) { var t = el.tagName; if (t === 'A' || t === 'BUTTON' || el.getAttribute('role') === 'button' || el.onclick || el.getAttribute('tabindex') != null) return el; el = el.parentElement; } return null; };
  var tap = function (el) { if (!el) return false; try { el.scrollIntoView({ block: 'center' }); } catch (e) {}
    ['pointerdown', 'mousedown', 'pointerup', 'mouseup'].forEach(function (n) { try { el.dispatchEvent(new MouseEvent(n, { bubbles: true, cancelable: true, view: window })); } catch (e) {} });
    el.click(); return true; };
  var profilePage = function () { return /qui (regarde|est-ce)|choisi(r|ssez) (un|votre) profil|profils?\b/i.test(txt(document.querySelector('h1,h2,main') || document.body).slice(0, 300)); };
  // on retient le profil touché la première fois
  document.addEventListener('click', function (e) { if (!profilePage()) return; var c = clickable(e.target) || e.target; var n = txt(c).slice(0, 40);
    if (n && !/ajouter|g[ée]rer|modifier/i.test(n)) try { localStorage.setItem('jarvisProfil', n); } catch (x) {} }, true);

  setInterval(function () {
    var cfg = A.cfg, path = location.pathname + location.search;
    if (path !== A.lastPath) { A.lastPath = path; A.clickedPlay = 0; }
    // 1. profil
    if (profilePage()) { var want = ''; try { want = localStorage.getItem('jarvisProfil') || ''; } catch (e) {}
      if (want) { var els = document.querySelectorAll('a,button,[role=button],[tabindex],li,div'); for (var i = 0; i < els.length; i++) if (txt(els[i]) === want) { tap(clickable(els[i]) || els[i]); break; } }
      return; }
    // 1 bis. « Avant la lecture » : on ouvre les 3 publicités l'une après l'autre, puis la vidéo démarre seule
    var ads = document.querySelectorAll('a,button,[role=button]'), adBtn = null;
    for (var z = 0; z < ads.length; z++) if (/ouvrir la publicit|v[ée]rifier les publicit/i.test(txt(ads[z]))) { adBtn = ads[z]; break; }
    if (adBtn) {
      var now = Date.now(), lbl = txt(adBtn);
      if (lbl !== A.adLabel || now - (A.adAt || 0) > 3500) { // un clic par publicité (nouveau numéro), ou nouvel essai après 9 s
        if (A.adTries == null || lbl !== A.adLabel) A.adTries = 0;
        if (A.adTries < 4) { A.adTries++; A.adLabel = lbl; A.adAt = now; tap(adBtn);
          setTimeout(function () { // comme si l'on revenait de l'onglet de pub
            try { window.dispatchEvent(new Event('blur')); } catch (e) {}
            setTimeout(function () { try { document.dispatchEvent(new Event('visibilitychange')); window.dispatchEvent(new Event('focus')); window.dispatchEvent(new Event('pageshow')); } catch (e) {} }, 1200);
          }, 1500); }
      }
      return;
    }
    // 2. page de lecture : on signale le numéro, on complète saison/épisode, on lance la vidéo
    var m = location.pathname.match(/\/lecture\/(m|s)-(\d+)/);
    if (m) {
      if (m[1] === 's' && !/[?&]s=\d+/.test(location.search) && cfg.s) { location.replace(location.pathname + '?s=' + cfg.s + '&e=' + (cfg.e || 1)); return; }
      if (A.reported !== m[1] + m[2]) { A.reported = m[1] + m[2]; try { JarvisAuto.found(m[1], m[2]); } catch (e) {} }
      var v = document.querySelector('video'); if (v && v.paused && A.clickedPlay < 6) { A.clickedPlay++; v.play().catch(function () {}); }
      if ((!v || v.paused) && A.clickedPlay < 6) { var b = document.querySelector('[aria-label*="lay" i],[aria-label*="lecture" i],[class*="play" i],[title*="lay" i]'); if (b) { A.clickedPlay++; tap(clickable(b) || b); } }
      return;
    }
    // 3. page de recherche : on ouvre le premier résultat
    if (cfg.want && /\/recherche/.test(location.pathname) && A.clickedResult < 3) {
      var as = document.querySelectorAll('a[href]'), first = null;
      for (var j = 0; j < as.length; j++) { var h = as[j].getAttribute('href') || '', mm = h.match(/(?:^|\/)(m|s|film|films|movie|serie|series|tv)[-\/](\d+)/); if (!mm) continue;
        var k = /^(s|serie|series|tv)$/.test(mm[1]) ? 's' : 'm'; if (!first) first = as[j]; if (k === cfg.want) { first = as[j]; break; } }
      if (!first) { // cartes sans lien : première affiche sous « Meilleurs résultats »
        var heads = document.querySelectorAll('h1,h2,h3,h4,p,span,div'), start = null;
        for (var q = 0; q < heads.length; q++) if (/^meilleurs r[ée]sultats$/i.test(txt(heads[q]))) { start = heads[q]; break; }
        var imgs = document.querySelectorAll('img');
        for (var r = 0; r < imgs.length; r++) { var im = imgs[r], bx = im.getBoundingClientRect();
          if (bx.width < 60 || bx.height < 80) continue;
          if (start && !(start.compareDocumentPosition(im) & Node.DOCUMENT_POSITION_FOLLOWING)) continue;
          first = clickable(im) || im; break; }
      }
      if (first) { A.clickedResult++; tap(first); }
      return;
    }
    // 4. fiche du film / de la série : bouton « Regarder »
    if (cfg.want && !/\/recherche/.test(location.pathname) && A.clickedPlay < 4) {
      var bs = document.querySelectorAll('a,button,[role=button]');
      for (var u = 0; u < bs.length; u++) { var t = txt(bs[u]); if (/^[^a-z0-9]*(regarder|lecture|lire|reprendre|commencer|play|voir le film|regarder maintenant)\b/i.test(t) && t.length < 40) { A.clickedPlay++; tap(bs[u]); break; } }
    }
  }, 400);
})();
