'use strict';
const $ = (s) => document.querySelector(s);
let store = { items: [], emulators: [] };
let filter = 'all'; // all | fav | recent | steam | exe | rom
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
function toast(msg) {
  const t = $('#toast');
  t.textContent = msg;
  t.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.remove('show'), 3400);
}
function esc(s) {
  return String(s == null ? '' : s).replace(/[&<>"']/g,
    c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}
function typeLabel(item) {
  if (item.type === 'steam') return 'Steam';
  if (item.type === 'rom') return item.system || 'Emulador';
  return 'PC';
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
function visibleItems() {
  let items = [...store.items];
  if (filter === 'fav') items = items.filter(i => i.favorite);
  else if (filter === 'recent') items = items.filter(i => i.lastPlayed > 0)
    .sort((a, b) => b.lastPlayed - a.lastPlayed);
  else if (['steam', 'exe', 'rom'].includes(filter)) items = items.filter(i => i.type === filter);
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
    const fallback = item.type === 'steam'
      ? ` onerror="this.onerror=null;this.src='https://cdn.cloudflare.steamstatic.com/steam/apps/${item.steamAppId}/header.jpg'"`
      : '';
    return `<img class="${isIcon ? 'icon' : ''}" src="${esc(item.cover)}" alt=""${fallback}>`;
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
    card.addEventListener('click', () => launch(id));
    card.addEventListener('contextmenu', (e) => {
      e.preventDefault();
      itemMenu(id, e.clientX, e.clientY);
    });
  });
}

async function refresh() {
  store = await window.mark.getStore();
  render();
}

async function launch(id) {
  const item = store.items.find(i => i.id === id);
  toast('Abrindo ' + (item ? item.name : 'jogo') + '...');
  const res = await window.mark.launch(id);
  if (!res.ok) toast('Não consegui abrir: ' + res.error);
  else refresh();
}

/* ---------------- game menu ---------------- */
function itemMenu(id, x, y) {
  const item = store.items.find(i => i.id === id);
  if (!item) return;
  showMenu(x, y, item.name, [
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
    }],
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
  ]);
}

/* ---------------- floating ball ---------------- */
const FILTERS = [
  ['all', 'Todos'], ['fav', 'Favoritos'], ['recent', 'Recentes'],
  ['steam', 'Steam'], ['exe', 'PC (.exe)'], ['rom', 'Emuladores']
];
$('#ball').addEventListener('click', (e) => {
  e.stopPropagation();
  const r = $('#ball').getBoundingClientRect();
  const filterLabel = (FILTERS.find(f => f[0] === filter) || FILTERS[0])[1];
  showMenu(r.right - 262, r.top - 430, 'M.A.R.K', [
    ['Buscar', () => {
      const bar = $('#topbar');
      bar.classList.toggle('open');
      if (bar.classList.contains('open')) $('#search').focus();
      else { query = ''; $('#search').value = ''; render(); }
    }],
    ['Mostrar: ' + filterLabel, () => {
      showMenu(r.right - 262, r.top - 330, 'Mostrar',
        FILTERS.map(([value, label]) => [
          (filter === value ? '✓ ' : '') + label,
          () => { filter = value; render(); }
        ]));
    }],
    ['Adicionar jogos da Steam', addSteamFlow],
    ['Adicionar jogo (.exe / atalho)', async () => {
      const item = await window.mark.addExe();
      if (item) { await refresh(); toast('"' + item.name + '" entrou no Hub, senhor Stark.'); }
    }],
    ['Pasta de ROMs (emulador)', romFlow],
    ['Emuladores', emulatorsFlow],
    ['Restaurar capas originais', async () => {
      for (const item of store.items) {
        if (item.cover !== (item.originalCover || null)) {
          await window.mark.updateItem(item.id, { cover: item.originalCover || null });
        }
      }
      refresh();
      toast('Capas originais restauradas.');
    }]
  ]);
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

/* ---------------- emulators / ROMs ---------------- */
function emulatorsFlow() {
  const list = store.emulators.length
    ? store.emulators.map(e =>
        `<label class="row" style="justify-content:space-between">
           <span><b>${esc(e.system)}</b><br><span class="muted">${esc(e.exe)}</span></span>
           <button class="btn" data-remove="${esc(e.system)}">Remover</button>
         </label>`).join('')
    : '<div class="muted">Nenhum emulador cadastrado ainda.</div>';
  modal('Emuladores',
    `${list}
     <div style="margin-top:14px">
       <input type="text" id="emusystem" placeholder="Sistema (ex.: PS2, PSP, 3DS, Switch...)">
       <div class="muted" style="margin-top:6px">Escreva o sistema e toque em "Escolher emulador" para apontar o .exe dele (PCSX2, PPSSPP, Azahar...).</div>
     </div>`,
    [{ label: 'Fechar' },
     { label: 'Escolher emulador', primary: true, onClick: async () => {
         const system = $('#emusystem').value.trim();
         if (!system) { toast('Escreva o sistema primeiro (ex.: PS2).'); return true; }
         const entry = await window.mark.addEmulator(system);
         if (entry) { await refresh(); toast('Emulador de ' + entry.system + ' cadastrado.'); }
       } }]);
  document.querySelectorAll('[data-remove]').forEach(btn => {
    btn.addEventListener('click', async () => {
      await window.mark.removeEmulator(btn.dataset.remove);
      await refresh();
      emulatorsFlow();
    });
  });
}

async function romFlow() {
  if (!store.emulators.length) {
    modal('Pasta de ROMs',
      'Primeiro cadastre um emulador (bolinha → Emuladores), senhor Stark.<br>' +
      '<span class="muted">Depois é só apontar a pasta das ROMs que elas entram na grade e abrem direto no emulador.</span>',
      [{ label: 'Entendi', primary: true }]);
    return;
  }
  const rows = store.emulators.map((e, idx) => `
    <label class="row">
      <input type="radio" name="emu" data-idx="${idx}" ${idx === 0 ? 'checked' : ''}>
      <span><b>${esc(e.system)}</b> <span class="muted">${esc(e.exe.split(/[\\/]/).pop())}</span></span>
    </label>`).join('');
  modal('Pasta de ROMs',
    `<div class="muted" style="margin-bottom:8px">De qual sistema é a pasta?</div>${rows}`,
    [{ label: 'Cancelar' },
     { label: 'Escolher pasta', primary: true, onClick: async () => {
         const sel = document.querySelector('#modalbody input[name=emu]:checked');
         if (!sel) return;
         const emu = store.emulators[Number(sel.dataset.idx)];
         const res = await window.mark.addRomFolder(emu.system, emu.exe);
         if (res && res.added > 0) {
           await refresh();
           toast(res.added + ' ROM(s) de ' + emu.system + ' entraram no Hub.');
         } else if (res && res.error) {
           toast('Não consegui ler a pasta: ' + res.error);
         } else if (res) {
           toast('Nenhuma ROM nova nessa pasta.');
         }
       } }]);
}

refresh();
