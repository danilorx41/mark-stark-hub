'use strict';
const $ = (s) => document.querySelector(s);
const CATALOG = window.MARK_CATALOG || [];
const catalogById = (id) => CATALOG.find(s => s.id === id) || null;
let store = { items: [], emulators: [] };
let filter = 'all'; // all | fav | recent | steam | exe | rom | sys:<id> | syslabel:<name>
let query = '';

/* ---------------- splash ---------------- */
(function splash() {
  const el = $('#splash');
  let fading = false;
  const dismiss = (fast) => {
    if (!el.parentNode) return;
    if (fading && !fast) return;
    fading = true;
    el.style.transitionDuration = fast ? '.12s' : '.72s';
    el.classList.add('fade-out');
    setTimeout(() => el.remove(), fast ? 160 : 780);
  };
  el.addEventListener('click', () => dismiss(fading));
  setTimeout(() => dismiss(false), 3050);
})();

/* ---------------- util ---------------- */
let toastTimer = null;
function toast(msg, ms) {
  const t = $('#toast');
  t.textContent = msg;
  t.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.remove('show'), ms || 3400);
}
function esc(s) {
  return String(s == null ? '' : s).replace(/[&<>"']/g,
    c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}
function systemLabel(item) {
  const sys = catalogById(item.systemId);
  return sys ? sys.short : (item.system || 'Emulador');
}
function typeLabel(item) {
  if (item.type === 'steam') return 'Steam';
  if (item.type === 'rom') return systemLabel(item);
  return 'PC';
}
function emulatorEntry(systemId) {
  return store.emulators.find(e => e.systemId === systemId) || null;
}
function closeMenus() { document.querySelectorAll('.menu').forEach(m => m.remove()); }
document.addEventListener('click', (e) => {
  if (!e.target.closest('.menu') && e.target.id !== 'ball') closeMenus();
});

function showMenu(x, y, title, entries) {
  closeMenus();
  const menu = document.createElement('div');
  menu.className = 'menu';
  if (title) {
    const h = document.createElement('h4');
    h.textContent = title;
    menu.appendChild(h);
  }
  for (const [label, fn, cls] of entries) {
    const b = document.createElement('button');
    b.textContent = label;
    if (cls) b.className = cls;
    b.addEventListener('click', () => { closeMenus(); fn(); });
    menu.appendChild(b);
  }
  document.body.appendChild(menu);
  const r = menu.getBoundingClientRect();
  menu.style.left = Math.max(8, Math.min(x, innerWidth - r.width - 8)) + 'px';
  menu.style.top = Math.max(8, Math.min(y, innerHeight - r.height - 8)) + 'px';
}

/* ---------------- modal ---------------- */
function modal(title, bodyHtml, buttons) {
  $('#modaltitle').textContent = title;
  $('#modalbody').innerHTML = bodyHtml;
  const foot = $('#modalfoot');
  foot.innerHTML = '';
  const close = () => $('#modalback').classList.remove('open');
  for (const btn of buttons) {
    const b = document.createElement('button');
    b.className = 'btn' + (btn.primary ? ' primary' : '');
    b.textContent = btn.label;
    b.addEventListener('click', async () => {
      const keep = btn.onClick ? await btn.onClick() : false;
      if (!keep) close();
    });
    foot.appendChild(b);
  }
  $('#modalback').classList.add('open');
  const input = $('#modalbody input[type=text]');
  if (input) { input.focus(); input.select(); }
  return close;
}
$('#modalback').addEventListener('click', (e) => {
  if (e.target.id === 'modalback') $('#modalback').classList.remove('open');
});

/* ---------------- grid ---------------- */
/* Filters built from what exists in the library:
 * one per system present, plus the usual ones. */
function buildFilters() {
  const filters = [['all', 'Todos'], ['fav', 'Favoritos'], ['recent', 'Recentes']];
  if (store.items.some(i => i.type === 'steam')) filters.push(['steam', 'Steam']);
  if (store.items.some(i => i.type === 'exe')) filters.push(['exe', 'PC (.exe)']);
  const roms = store.items.filter(i => i.type === 'rom');
  if (roms.length) filters.push(['rom', 'Emuladores']);
  const present = new Map(); // value -> {label, order}
  for (const item of roms) {
    if (item.systemId && catalogById(item.systemId)) {
      present.set('sys:' + item.systemId, {
        label: catalogById(item.systemId).short,
        order: CATALOG.findIndex(s => s.id === item.systemId)
      });
    } else {
      present.set('syslabel:' + systemLabel(item),
        { label: systemLabel(item), order: 1000 });
    }
  }
  [...present.entries()]
    .sort((a, b) => a[1].order - b[1].order || a[1].label.localeCompare(b[1].label))
    .forEach(([value, info]) => {
      const count = roms.filter(i => filterValueOf(i) === value).length;
      filters.push([value, info.label + ' (' + count + ')']);
    });
  return filters;
}
function filterValueOf(item) {
  return item.systemId && catalogById(item.systemId)
    ? 'sys:' + item.systemId
    : 'syslabel:' + systemLabel(item);
}

function visibleItems() {
  let items = [...store.items];
  if (filter === 'fav') items = items.filter(i => i.favorite);
  else if (filter === 'recent') items = items.filter(i => i.lastPlayed > 0)
    .sort((a, b) => b.lastPlayed - a.lastPlayed);
  else if (['steam', 'exe', 'rom'].includes(filter)) items = items.filter(i => i.type === filter);
  else if (filter.startsWith('sys:') || filter.startsWith('syslabel:')) {
    items = items.filter(i => i.type === 'rom' && filterValueOf(i) === filter);
  }
  if (filter !== 'recent') {
    items.sort((a, b) =>
      (b.favorite - a.favorite) || a.name.localeCompare(b.name, 'pt-BR'));
  }
  if (query) {
    const q = query.toLowerCase();
    items = items.filter(i => i.name.toLowerCase().includes(q));
  }
  return items;
}

function coverHtml(item) {
  if (item.cover) {
    const isIcon = item.cover.startsWith('data:') && item.type === 'exe' && item.cover === item.originalCover;
    return `<img class="${isIcon ? 'icon' : ''}" src="${esc(item.cover)}" alt="">`;
  }
  return `<div class="initial">${esc((item.name || '?').trim().charAt(0).toUpperCase())}</div>`;
}

function render() {
  const grid = $('#grid');
  const items = visibleItems();
  $('#empty').style.display = items.length ? 'none' : 'block';
  grid.innerHTML = items.map(item => `
    <div class="card" data-id="${item.id}" title="${esc(item.name)}">
      <div class="cover">
        ${coverHtml(item)}
        <span class="badge">${esc(typeLabel(item))}</span>
        ${item.favorite ? '<span class="fav">★</span>' : ''}
      </div>
      <div class="name">${esc(item.name)}</div>
    </div>`).join('');
  grid.querySelectorAll('.card').forEach(card => {
    const id = card.dataset.id;
    const item = store.items.find(i => i.id === id);
    card.addEventListener('click', () => launch(id));
    card.addEventListener('contextmenu', (e) => {
      e.preventDefault();
      itemMenu(id, e.clientX, e.clientY);
    });
    const img = card.querySelector('img');
    if (img) img.addEventListener('error', () => {
      if (item && item.type === 'steam' && !img.dataset.fallback) {
        img.dataset.fallback = '1';
        img.src = 'https://cdn.cloudflare.steamstatic.com/steam/apps/' +
          item.steamAppId + '/header.jpg';
        return;
      }
      const div = document.createElement('div');
      div.className = 'initial';
      div.textContent = (item && item.name || '?').trim().charAt(0).toUpperCase();
      img.replaceWith(div);
    });
  });
}

async function refresh() {
  store = await window.mark.getStore();
  render();
}

async function fetchCovers(ids, announce) {
  try {
    const res = await window.mark.fetchCovers(ids || []);
    if (res && res.checked) await refresh();
    if (announce && res && res.found) toast('Capas achadas: ' + res.found + '.');
    return res;
  } catch (e) { return null; }
}

async function launch(id) {
  const item = store.items.find(i => i.id === id);
  toast('Abrindo ' + (item ? item.name : 'jogo') + '...');
  const res = await window.mark.launch(id);
  if (res.ok) { refresh(); return; }
  if (res.needsEmulator) {
    const sys = catalogById(res.needsEmulator);
    modal('Emulador de ' + (sys ? sys.short : 'emulador'),
      esc(res.error) + '<br><span class="muted">Escolha o .exe do emulador uma vez; ' +
      'depois todos os jogos de ' + esc(sys ? sys.short : 'esse sistema') +
      ' abrem direto nele. O M.A.R.K não baixa emulador, ROM nem BIOS.</span>',
      [{ label: 'Agora não' },
       { label: 'Escolher .exe', primary: true, onClick: async () => {
           const entry = await window.mark.chooseEmulator(res.needsEmulator);
           if (entry) { await refresh(); launch(id); }
         } }]);
    return;
  }
  toast('Não consegui abrir: ' + res.error);
}

/* ---------------- game menu ---------------- */
function itemMenu(id, x, y) {
  const item = store.items.find(i => i.id === id);
  if (!item) return;
  const entries = [
    ['Abrir', () => launch(id)],
    [item.favorite ? '★ Remover dos favoritos' : '☆ Favoritar', async () => {
      await window.mark.updateItem(id, { favorite: !item.favorite });
      refresh();
    }],
    ['Renomear', () => {
      modal('Renomear jogo',
        `<input type="text" id="rename" value="${esc(item.name)}">`,
        [{ label: 'Cancelar' },
         { label: 'Salvar', primary: true, onClick: async () => {
             const name = $('#rename').value.trim();
             if (name) { await window.mark.updateItem(id, { name }); refresh(); }
           } }]);
    }]
  ];
  if (item.type === 'rom') {
    entries.push(['Sistema: ' + systemLabel(item) + ' (corrigir)', () => {
      showMenu(x, y, 'Qual é o sistema?', CATALOG.map(sys => [
        (item.systemId === sys.id ? '✓ ' : '') + sys.short + ' — ' + sys.name,
        async () => {
          if (item.systemId === sys.id) return;
          await window.mark.setRomSystem(id, sys.id);
          await refresh();
          toast('Agora é ' + sys.short + '. Buscando a capa...');
          fetchCovers([id], true);
        }
      ]));
    }]);
    if (item.systemId) {
      entries.push(['Buscar capa (Libretro)', async () => {
        toast('Buscando capa...');
        const res = await fetchCovers([id], false);
        toast(res && res.found ? 'Capa atualizada.' : 'Não achei capa para esse nome.');
      }]);
    }
  }
  entries.push(
    ['Trocar capa', async () => {
      const updated = await window.mark.changeCover(id);
      if (updated) refresh();
    }],
    ['Voltar capa original', async () => {
      await window.mark.updateItem(id, { cover: item.originalCover || null });
      refresh();
    }],
    ['Remover do Hub', () => {
      modal('Remover do Hub',
        `Remover <b>${esc(item.name)}</b> da biblioteca?<br><span class="muted">O jogo em si não é apagado do PC.</span>`,
        [{ label: 'Cancelar' },
         { label: 'Remover', primary: true, onClick: async () => {
             await window.mark.removeItem(id); refresh();
           } }]);
    }, 'danger']
  );
  showMenu(x, y, item.name, entries);
}

/* ---------------- console mode ---------------- */
let consoleState = { enabled: false, fullscreen: false, loginOk: false, loginWarning: null };
async function refreshConsoleState() {
  try { consoleState = await window.mark.getConsoleState(); } catch (e) { /* keep */ }
  return consoleState;
}
async function toggleConsoleMode() {
  const turningOn = !consoleState.enabled;
  let state;
  try {
    state = await window.mark.setConsoleMode(turningOn);
  } catch (e) {
    toast('Não consegui ' + (turningOn ? 'ligar' : 'desligar') + ' o modo console.');
    return;
  }
  consoleState = state;
  if (turningOn) {
    const loginLine = state.loginOk
      ? 'Ele abre em tela cheia e junto com o Windows, como um mini console.'
      : (state.loginWarning
        ? esc(state.loginWarning)
        : 'Ele abre em tela cheia, como um mini console. ' +
          '<span class="muted">(A inicialização junto com o Windows só funciona no Windows.)</span>');
    modal('Modo console ligado',
      loginLine + '<br><br>' +
      '<b>Sair da tela cheia:</b> Esc ou F11 (o app continua aberto).<br>' +
      '<b>Desligar de vez:</b> bolinha ⚙ → "Modo console" (desmarcar) — sai da tela ' +
      'cheia e da inicialização do Windows.<br>' +
      '<b>Fechar o app:</b> Alt+F4 ou bolinha ⚙ → "Fechar o M.A.R.K".',
      [{ label: 'Entendi', primary: true }]);
  } else if (state.loginWarning) {
    modal('Modo console desligado', esc(state.loginWarning),
      [{ label: 'Entendi', primary: true }]);
  } else {
    toast('Modo console desligado: saiu da tela cheia e da inicialização do Windows.', 5200);
  }
}
window.mark.onConsoleState((state) => {
  const wasFullscreen = consoleState.fullscreen;
  consoleState = state;
  if (state.fullscreen) $('#toast').classList.remove('show');
  // Left full screen by hand (Esc/F11) with the mode still on: remind of the way back.
  if (wasFullscreen && !state.fullscreen && state.enabled && !$('#splash')) {
    toast('Saiu da tela cheia. F11 volta · bolinha ⚙ → Modo console desmarca de vez.', 5200);
  }
});

/* ---------------- floating ball ---------------- */
$('#ball').addEventListener('click', async (e) => {
  e.stopPropagation();
  await refreshConsoleState();
  const r = $('#ball').getBoundingClientRect();
  const filters = buildFilters();
  if (!filters.some(f => f[0] === filter)) filter = 'all';
  const filterLabel = (filters.find(f => f[0] === filter) || filters[0])[1];
  const entries = [
    ['Buscar', () => {
      const bar = $('#topbar');
      bar.classList.toggle('open');
      if (bar.classList.contains('open')) $('#search').focus();
      else { query = ''; $('#search').value = ''; render(); }
    }],
    ['Mostrar: ' + filterLabel, () => {
      showMenu(r.right - 262, r.top - 430, 'Mostrar',
        filters.map(([value, label]) => [
          (filter === value ? '✓ ' : '') + label,
          () => { filter = value; render(); }
        ]));
    }],
    ['Adicionar jogos da Steam', addSteamFlow],
    ['Adicionar jogo (.exe / atalho)', async () => {
      const item = await window.mark.addExe();
      if (item) { await refresh(); toast('"' + item.name + '" entrou no Hub, senhor Stark.'); }
    }],
    ['Pasta de ROMs', romFlow],
    ['Emuladores', emulatorsFlow],
    [consoleState.enabled
      ? '✓ Modo console: ligado (desmarcar)'
      : 'Modo console: desligado (ligar)', toggleConsoleMode]
  ];
  if (store.items.some(i => i.type === 'rom' && i.systemId && !i.originalCover)) {
    entries.push(['Buscar capas que faltam', async () => {
      toast('Buscando capas no Libretro...');
      const res = await fetchCovers([], false);
      toast(res && res.found ? 'Capas achadas: ' + res.found + '.'
        : 'Nenhuma capa nova achada (confira a internet).');
    }]);
  }
  entries.push(['Restaurar capas originais', async () => {
    for (const item of store.items) {
      if (item.cover !== (item.originalCover || null)) {
        await window.mark.updateItem(item.id, { cover: item.originalCover || null });
      }
    }
    refresh();
    toast('Capas originais restauradas.');
  }]);
  entries.push(['Fechar o M.A.R.K', () => window.mark.closeApp()]);
  showMenu(r.right - 262, r.top - 430, 'M.A.R.K', entries);
});
$('#search').addEventListener('input', (e) => { query = e.target.value; render(); });

/* ---------------- Steam ---------------- */
async function addSteamFlow() {
  toast('Procurando jogos da Steam instalados...');
  const games = await window.mark.detectSteam();
  if (!games.length) {
    modal('Jogos da Steam',
      'Não achei nenhum jogo da Steam instalado neste PC.<br>' +
      '<span class="muted">Ele procura nas pastas padrão da Steam e nas bibliotecas dela. ' +
      'Se a Steam estiver em outro lugar, adicione o jogo pelo .exe.</span>',
      [{ label: 'Entendi', primary: true }]);
    return;
  }
  const rows = games.map((g, idx) => `
    <label class="row">
      <input type="checkbox" data-idx="${idx}" ${g.already ? 'disabled' : 'checked'}>
      <span>${esc(g.name)}${g.already ? ' <span class="muted">(já está no Hub)</span>' : ''}</span>
    </label>`).join('');
  modal('Jogos da Steam instalados',
    `<div class="muted" style="margin-bottom:8px">Marque os que quer no Hub. A capa oficial e a abertura vêm da própria Steam.</div>${rows}`,
    [{ label: 'Cancelar' },
     { label: 'Adicionar', primary: true, onClick: async () => {
         const chosen = [...document.querySelectorAll('#modalbody input[type=checkbox]:checked')]
           .map(cb => games[Number(cb.dataset.idx)]);
         if (!chosen.length) return;
         const added = await window.mark.addSteam(chosen);
         await refresh();
         toast(added.length + ' jogo(s) da Steam entraram no Hub.');
       } }]);
}

/* ---------------- emulators ---------------- */
function emulatorsFlow() {
  const rows = CATALOG.map(sys => {
    const entry = emulatorEntry(sys.id);
    const games = store.items.filter(i => i.type === 'rom' && i.systemId === sys.id).length;
    return `<div class="sysrow">
      <span class="sysinfo"><b>${esc(sys.short)}</b>
        <span class="muted">sugerido: ${esc(sys.emulator)}${games ? ' · ' + games + ' jogo(s)' : ''}</span><br>
        <span class="muted">${entry ? esc(entry.exe) : 'emulador não escolhido'}</span></span>
      <button class="btn" data-choose="${sys.id}">${entry ? 'Trocar' : 'Escolher'}</button>
      ${entry ? `<button class="btn" data-remove="${sys.id}">Remover</button>` : ''}
    </div>`;
  }).join('');
  const legacy = store.emulators.filter(e => !e.systemId);
  const legacyRows = legacy.length
    ? '<div class="muted" style="margin:12px 0 4px">De versões anteriores:</div>' +
      legacy.map(e => `<div class="sysrow">
        <span class="sysinfo"><b>${esc(e.system)}</b><br><span class="muted">${esc(e.exe)}</span></span>
        <button class="btn" data-remove-legacy="${esc(e.system)}">Remover</button>
      </div>`).join('')
    : '';
  modal('Emuladores',
    `<div class="muted" style="margin-bottom:8px">Um emulador por sistema, escolhido uma vez. ` +
    `Na primeira abertura de um jogo sem emulador, o M.A.R.K pede o .exe.</div>${rows}${legacyRows}`,
    [{ label: 'Fechar', primary: true }]);
  document.querySelectorAll('[data-choose]').forEach(btn => {
    btn.addEventListener('click', async () => {
      const entry = await window.mark.chooseEmulator(btn.dataset.choose);
      if (entry) {
        await refresh();
        toast('Emulador de ' + entry.system + ' cadastrado.');
        emulatorsFlow();
      }
    });
  });
  document.querySelectorAll('[data-remove]').forEach(btn => {
    btn.addEventListener('click', async () => {
      await window.mark.removeEmulator(btn.dataset.remove, null);
      await refresh();
      emulatorsFlow();
    });
  });
  document.querySelectorAll('[data-remove-legacy]').forEach(btn => {
    btn.addEventListener('click', async () => {
      await window.mark.removeEmulator(null, btn.dataset.removeLegacy);
      await refresh();
      emulatorsFlow();
    });
  });
}

/* ---------------- ROM folder ---------------- */
async function romFlow() {
  toast('Escolha a pasta das ROMs...');
  const scan = await window.mark.scanRomFolder();
  if (!scan) return;
  if (scan.error) {
    modal('Pasta de ROMs', 'Não consegui ler a pasta: ' + esc(scan.error),
      [{ label: 'Entendi', primary: true }]);
    return;
  }
  const entries = scan.entries || [];
  if (!entries.length) {
    modal('Pasta de ROMs',
      'Nenhum jogo reconhecido nessa pasta, senhor Stark.<br>' +
      '<span class="muted">Ele procura nas subpastas também e reconhece os sistemas pelo ' +
      'arquivo e pelo nome da pasta (PS2, SNES, PSP...). BIOS não entra na grade.</span>',
      [{ label: 'Entendi', primary: true }]);
    return;
  }
  const fresh = entries.filter(e => !e.already);
  const alreadyCount = entries.length - fresh.length;
  if (!fresh.length) {
    modal('Pasta de ROMs',
      'Os ' + alreadyCount + ' jogo(s) dessa pasta já estão no Hub.',
      [{ label: 'Entendi', primary: true }]);
    return;
  }
  const decided = fresh.filter(e => e.systemId);
  const ambiguous = fresh.filter(e => !e.systemId);
  const counts = new Map();
  decided.forEach(e => counts.set(e.systemId, (counts.get(e.systemId) || 0) + 1));
  const summary = [...counts.entries()]
    .sort((a, b) => CATALOG.findIndex(s => s.id === a[0]) - CATALOG.findIndex(s => s.id === b[0]))
    .map(([id, n]) => {
      const sys = catalogById(id);
      const needs = emulatorEntry(id) ? '' :
        ' <span class="muted">(emulador sugerido: ' + esc(sys.emulator) + ')</span>';
      return `<div><b>${esc(sys.short)}</b>: ${n} jogo(s)${needs}</div>`;
    }).join('');

  const groups = new Map(); // ext -> entries
  ambiguous.forEach(e => {
    if (!groups.has(e.ext)) groups.set(e.ext, []);
    groups.get(e.ext).push(e);
  });
  const ambiguousHtml = [...groups.entries()].map(([ext, list]) => {
    const candidates = [...new Set(list.flatMap(e => e.candidates))];
    const examples = list.slice(0, 3).map(e => e.name).join(', ') +
      (list.length > 3 ? '...' : '');
    const options = ['<option value="">Escolher o sistema...</option>']
      .concat(candidates.map(id => {
        const sys = catalogById(id);
        return `<option value="${id}">${esc(sys.short)} — ${esc(sys.name)}</option>`;
      }))
      .concat(['<option value="skip">Pular estes</option>']).join('');
    return `<div class="ambrow">
      <div><b>.${esc(ext)}</b> — ${list.length} jogo(s)
        <span class="muted">(${esc(examples)})</span><br>
        <span class="muted">Essa extensão serve para vários sistemas e a pasta não diz qual é.</span></div>
      <select data-amb="${esc(ext)}">${options}</select>
    </div>`;
  }).join('');

  modal('Pasta de ROMs',
    `<div class="muted" style="margin-bottom:8px">${esc(scan.folder)}</div>` +
    (summary || '') +
    (alreadyCount ? `<div class="muted">${alreadyCount} já estava(m) no Hub.</div>` : '') +
    (ambiguousHtml ? '<div style="margin-top:12px">' + ambiguousHtml + '</div>' : '') +
    '<div class="muted" style="margin-top:12px">As capas vêm do Libretro. ' +
    'Se algum sistema sair errado, corrija no botão direito do jogo.</div>',
    [{ label: 'Cancelar' },
     { label: 'Adicionar', primary: true, onClick: async () => {
         const choices = {};
         document.querySelectorAll('[data-amb]').forEach(sel => {
           if (sel.value && sel.value !== 'skip') choices[sel.dataset.amb] = sel.value;
         });
         const res = await window.mark.commitRoms(fresh, choices);
         await refresh();
         let msg = res.added.length + ' jogo(s) entraram no Hub.';
         if (res.skippedAmbiguous) {
           msg += ' ' + res.skippedAmbiguous + ' ficaram de fora (sem sistema escolhido).';
         }
         toast(msg);
         if (res.added.length) fetchCovers(res.added.map(i => i.id), true);
       } }]);
}

/* ---------------- startup ---------------- */
(async () => {
  await refresh();
  await refreshConsoleState();
  if (consoleState.enabled) {
    // After the animated opening: how to exit, briefly. If Windows startup
    // was not confirmed on this opening, the warning appears in full.
    setTimeout(() => {
      if (consoleState.loginWarning) {
        modal('Modo console', esc(consoleState.loginWarning) + '<br><br>' +
          '<b>Sair da tela cheia:</b> Esc ou F11. <b>Desligar:</b> bolinha ⚙ → Modo console.',
          [{ label: 'Entendi', primary: true }]);
      } else {
        toast('Modo console: Esc ou F11 sai da tela cheia · bolinha ⚙ desmarca.', 6000);
      }
    }, 3400);
  }
  // Covers still missing (without repeating ones already searched).
  const missing = store.items
    .filter(i => i.type === 'rom' && i.systemId && !i.originalCover && !i.coverChecked)
    .map(i => i.id);
  if (missing.length) fetchCovers(missing, false);
})();
