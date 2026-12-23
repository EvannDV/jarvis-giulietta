/* Jarvis : lit les affiches de la page d'accueil mewdew (titre, rubrique, lien) et les renvoie à l'appli. */
(function () {
  if (window.__jvScrape) return; window.__jvScrape = 1;
  var txt = function (el) { return ((el && (el.innerText != null ? el.innerText : el.textContent)) || '').replace(/\s+/g, ' ').trim(); };
  var JUNK = /^(top ?\d+|prochainement( disponible)?|ajout r[ée]cent|nouveau|nouveaut[ée]|affiche|poster|image|logo|avatar|profil|vf|vostfr|hd|4k)$/i;
  var n = 0, lastCount = -1, stable = 0;
  var t = setInterval(function () {
    n++;
    if (/qui (regarde|est-ce)|choisi(r|ssez) (un|votre) profil/i.test(txt(document.querySelector('h1,h2,main') || document.body).slice(0, 300))) { if (n > 30) { clearInterval(t); JarvisScrape.done('{"profil":true}'); } return; }
    var heads = [].slice.call(document.querySelectorAll('h1,h2,h3,h4,[class*="title" i],[class*="titre" i]')).filter(function (h) { var x = txt(h); return x && x.length < 60 && !h.querySelector('img'); });
    var items = [], seen = {};
    [].slice.call(document.querySelectorAll('img')).forEach(function (img) {
      var a = img.closest('a'), card = a || img.closest('[role=button],[onclick],[tabindex],[class*=card i],[class*=item i],[class*=poster i],[class*=affiche i],li') || img.parentElement;
      var r = img.getBoundingClientRect(); if (r.height < 70 && card) r = card.getBoundingClientRect(); // affiche pas encore chargée : taille de la carte
      if (r.height < 70 || r.width < 45 || r.height < r.width * 0.9) return; // affiches (portrait)
      var title = (img.getAttribute('alt') || img.getAttribute('title') || (a && a.getAttribute('aria-label')) || '').trim();
      if (!title || JUNK.test(title)) { var ct = (card ? [].slice.call(card.querySelectorAll('*')).filter(function (e) { return !e.children.length; }).map(function (e) { return txt(e); }) : []).map(function (s) { return s.trim(); }).filter(function (s) { return s && !JUNK.test(s) && s.length > 1; }); title = ct[0] || ''; }
      title = title.replace(/^top ?\d+\s*/i, '').replace(/^(affiche|poster)( du film| de la s[ée]rie)?\s*[:\-–]?\s*/i, '').trim();
      if (!title || JUNK.test(title) || seen[title.toLowerCase()] || heads.some(function (h) { return txt(h) === title; })) return;
      seen[title.toLowerCase()] = 1;
      var sec = ''; for (var i = heads.length - 1; i >= 0; i--) if (heads[i].compareDocumentPosition(img) & Node.DOCUMENT_POSITION_FOLLOWING) { sec = txt(heads[i]); break; }
      var soon = /prochainement/i.test(txt(card));
      items.push({ t: title, h: a ? a.getAttribute('href') || '' : '', sec: sec, img: img.currentSrc || img.src || '', soon: soon });
    });
    if (items.length === lastCount && items.length >= 6) stable++; else stable = 0;
    lastCount = items.length;
    if ((stable >= 2) || n >= 20) { clearInterval(t); JarvisScrape.done(JSON.stringify({ items: items.slice(0, 60), path: location.pathname })); }
  }, 1000);
})();
