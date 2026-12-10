/* Avatar d'un joueur dans une page (F12) : construit par createElement seulement, jamais par innerHTML.
 * Forme attendue : {uuid, frame, name} (M8, contracts.profile.AvatarJson.of). Chargé après kit.js. */
(function () {
  'use strict';
  var UUID_RE = /^[0-9a-f]{32}$/;
  // Liste blanche des cadres (chacun a sa règle .frame-<id> dans frames.css) ; M8 y ajoute ses cadres.
  Kit.AVATAR_FRAMES = ['none', 'seve', 'engrenage', 'etoiles'];

  Kit.renderAvatar = function (avatar, size) {
    if (!avatar || typeof avatar.uuid !== 'string') { return null; }
    var hex = avatar.uuid.replace(/-/g, '').toLowerCase();
    if (!UUID_RE.test(hex)) { return null; }
    var px = Math.max(16, Math.min(256, size | 0 || 32));
    var frame = document.createElement('div');
    frame.className = 'avatar-frame';
    var id = typeof avatar.frame === 'string' ? avatar.frame : 'none';
    if (Kit.AVATAR_FRAMES.indexOf(id) >= 0) { frame.className += ' frame-' + id; }
    var img = document.createElement('img');
    img.className = 'avatar';
    img.src = 'mod://skyzer_beyond/avatar/' + hex + '.png';
    img.width = px; img.height = px;
    var name = typeof avatar.name === 'string' ? avatar.name : '';
    img.alt = name; img.title = name;
    frame.appendChild(img);
    return frame;
  };
})();
