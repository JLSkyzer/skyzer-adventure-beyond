/* Champs de formulaire de l'éditeur. window.Forms : chaque champ écrit directement dans l'objet brouillon. */
(function () {
  'use strict';
  var Forms = {};

  Forms.clear = function (e) { while (e.firstChild) { e.removeChild(e.firstChild); } };

  Forms.button = function (label, cls, fn) {
    var b = Kit.el('button', { 'class': 'kit-btn ' + cls, text: label });
    b.addEventListener('click', fn);
    return b;
  };

  Forms.row = function (parent, labelKey, control, extra) {
    var key = 'chronicles.editor.' + labelKey;
    var row = Kit.el('div', { 'class': 'row' }, Kit.el('label', { text: Kit.t(key) }), control);
    if (extra) { row.appendChild(extra); }
    parent.appendChild(row);
    return row;
  };

  Forms.section = function (parent, labelKey) {
    var key = 'chronicles.editor.' + labelKey;
    parent.appendChild(Kit.el('div', { 'class': 'section', text: Kit.t(key) }));
  };

  function input(value, onChange, area) {
    var e = Kit.el(area ? 'textarea' : 'input', { 'class': 'kit-input' });
    e.value = value === undefined || value === null ? '' : String(value);
    e.addEventListener('input', function () { onChange(e.value); });
    return e;
  }

  /* Texte : un champ vide retire la propriété facultative. */
  Forms.text = function (parent, labelKey, obj, prop, optional) {
    Forms.row(parent, labelKey, input(obj[prop], function (v) {
      if (optional && v === '') { delete obj[prop]; } else { obj[prop] = v; }
    }));
  };

  Forms.number = function (parent, labelKey, obj, prop) {
    var e = input(obj[prop], function (v) {
      var n = Number(v.replace(',', '.'));
      if (v !== '' && isFinite(n)) { obj[prop] = n; }
    });
    Forms.row(parent, labelKey, e);
  };

  /* Texte bilingue : soit une clé de traduction (chaîne), soit {fr_fr, en_us}. */
  Forms.bilingual = function (parent, obj, prop, keys, area) {
    var value = obj[prop];
    if (typeof value === 'string') {
      Forms.row(parent, 'lang_key', input(value, function (v) { obj[prop] = v; }));
      return;
    }
    if (!value) { value = obj[prop] = { fr_fr: '', en_us: '' }; }
    Forms.row(parent, keys[0], input(value.fr_fr, function (v) { value.fr_fr = v; }, area));
    Forms.row(parent, keys[1], input(value.en_us, function (v) { value.en_us = v; }, area));
  };

  /* Libellé facultatif : vide dans les deux langues, il disparaît. */
  Forms.label = function (parent, obj) {
    var value = obj.label;
    if (typeof value === 'string') {
      Forms.text(parent, 'lang_key', obj, 'label', true);
      return;
    }
    var draft = { fr_fr: (value && value.fr_fr) || '', en_us: (value && value.en_us) || '' };
    function apply(lang, v) {
      draft[lang] = v;
      if (draft.fr_fr === '' && draft.en_us === '') { delete obj.label; } else { obj.label = { fr_fr: draft.fr_fr, en_us: draft.en_us }; }
    }
    Forms.row(parent, 'label_fr', input(draft.fr_fr, function (v) { apply('fr_fr', v); }));
    Forms.row(parent, 'label_en', input(draft.en_us, function (v) { apply('en_us', v); }));
  };

  Forms.toggle = function (parent, labelKey, obj, prop, redraw) {
    var key = 'chronicles.editor.' + labelKey;
    var b = Forms.button(Kit.t(key), obj[prop] ? 'on' : '', function () {
      obj[prop] = !obj[prop];
      b.classList.toggle('on', !!obj[prop]);
      if (redraw) { redraw(); }
    });
    parent.appendChild(Kit.el('div', { 'class': 'row' }, b));
  };

  /* Choix parmi une liste : chaque clic passe au suivant (pas de liste déroulante dans un navigateur de jeu). */
  Forms.cycle = function (parent, labelKey, values, current, onPick) {
    var at = values.indexOf(current);
    var b = Forms.button(String(current || '-'), '', function () {
      if (values.length) { onPick(values[(at + 1) % values.length]); }
    });
    Forms.row(parent, labelKey, b);
  };

  /*
   * L'élément a changé côté serveur pendant que le brouillon était ouvert (lien, mode, déplacement, autre membre du
   * staff) : les champs modifiés ici sont gardés, les autres suivent le serveur. Si le même champ a changé des deux
   * côtés, le brouillon garde son ancienne révision : l'enregistrement sera refusé au lieu d'écraser.
   */
  Forms.merge = function (base, mine, theirs) {
    var out = JSON.parse(JSON.stringify(theirs)), conflict = false, keys = {};
    [base, mine, theirs].forEach(function (o) { Object.keys(o).forEach(function (k) { keys[k] = true; }); });
    Object.keys(keys).forEach(function (k) {
      var was = JSON.stringify(base[k]), kept = JSON.stringify(mine[k]), now = JSON.stringify(theirs[k]);
      if (k === 'revision' || kept === was) { return; }
      if (now !== was && now !== kept) { conflict = true; }
      if (mine[k] === undefined) { delete out[k]; } else { out[k] = mine[k]; }
    });
    if (conflict && base.revision !== undefined) { out.revision = base.revision; }
    return out;
  };

  window.Forms = Forms;
})();
