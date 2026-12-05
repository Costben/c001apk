/* ---------- SVG App Icons (COUI squircle style) ---------- */

const ICONS = {
  homework: `<svg viewBox="0 0 48 48"><defs><linearGradient id="ghw" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#FF9642"/><stop offset="1" stop-color="#F2621B"/></linearGradient></defs><rect width="48" height="48" fill="url(#ghw)"/><path d="M15 16.5c0-1.4 1.1-2.5 2.5-2.5h13c1.4 0 2.5 1.1 2.5 2.5v15c0 1.4-1.1 2.5-2.5 2.5h-13a2.5 2.5 0 0 1-2.5-2.5v-15Z" fill="#fff" opacity=".22"/><path d="M19 20h10M19 25h10M19 30h6" stroke="#fff" stroke-width="2.6" stroke-linecap="round"/></svg>`,
  bili: `<svg viewBox="0 0 48 48"><rect width="48" height="48" fill="#FB7299"/><path d="M17.5 13 21 16.8M30.5 13 27 16.8" stroke="#fff" stroke-width="2.4" stroke-linecap="round"/><rect x="12" y="16.8" width="24" height="17.2" rx="4.6" fill="none" stroke="#fff" stroke-width="2.4"/><path d="M19.5 23.5v3.2M28.5 23.5v3.2" stroke="#fff" stroke-width="2.6" stroke-linecap="round"/></svg>`,
  keyverifier: `<svg viewBox="0 0 48 48"><defs><linearGradient id="gkv" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#4A8BFF"/><stop offset="1" stop-color="#2858D6"/></linearGradient></defs><rect width="48" height="48" fill="url(#gkv)"/><path d="M24 11.5 34.5 16v7.8c0 6.5-4.4 11.7-10.5 13.7-6.1-2-10.5-7.2-10.5-13.7V16L24 11.5Z" fill="#fff" opacity=".2"/><circle cx="21.5" cy="23.5" r="3.6" fill="none" stroke="#fff" stroke-width="2.4"/><path d="M25 23.5h6.5M29.5 23.5v2.6" stroke="#fff" stroke-width="2.4" stroke-linecap="round"/></svg>`,
  installerx: `<svg viewBox="0 0 48 48"><defs><linearGradient id="gix" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#22C58B"/><stop offset="1" stop-color="#0E9368"/></linearGradient></defs><rect width="48" height="48" fill="url(#gix)"/><path d="M24 13.5 33.5 19v10L24 34.5 14.5 29V19L24 13.5Z" fill="none" stroke="#fff" stroke-width="2.3" stroke-linejoin="round"/><path d="M24 19v9.5M20 25l4 4 4-4" stroke="#fff" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"/></svg>`,
  coolapk: `<svg viewBox="0 0 48 48"><defs><linearGradient id="gca" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#19BE6B"/><stop offset="1" stop-color="#0C9953"/></linearGradient></defs><rect width="48" height="48" fill="url(#gca)"/><path d="M30.5 18.2a8.8 8.8 0 1 0 0 11.6" fill="none" stroke="#fff" stroke-width="3.6" stroke-linecap="round"/></svg>`,
  mihomo: `<svg viewBox="0 0 48 48"><defs><linearGradient id="gmh" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#7B6CFF"/><stop offset="1" stop-color="#4A3ED9"/></linearGradient></defs><rect width="48" height="48" fill="url(#gmh)"/><circle cx="24" cy="24" r="9.5" fill="none" stroke="#fff" stroke-width="2.3"/><path d="M18.5 21.5 24 16l5.5 5.5M18.5 26.5 24 32l5.5-5.5" stroke="#fff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg>`,
  wechat: `<svg viewBox="0 0 48 48"><rect width="48" height="48" fill="#07C160"/><ellipse cx="21" cy="22" rx="8.5" ry="7" fill="#fff"/><ellipse cx="29" cy="27.5" rx="7" ry="5.6" fill="#fff" opacity=".92"/><circle cx="18.5" cy="21" r="1.2" fill="#07C160"/><circle cx="23.5" cy="21" r="1.2" fill="#07C160"/></svg>`,
  termux: `<svg viewBox="0 0 48 48"><rect width="48" height="48" fill="#1F242D"/><path d="m14.5 18 6.5 5.5-6.5 5.5M23.5 29.5h10" stroke="#fff" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round"/></svg>`,
};

/* ---------- Dataset ---------- */

const IGNORED_SEED = [
  {
    pkg: 'com.baidu.homework',
    name: '作业帮',
    icon: 'homework',
    permanent: false,
    shortVer: '14.57.0',
    longVer: '14.57.0 (2890)',
  },
  {
    pkg: 'tv.danmaku.bili',
    name: '哔哩哔哩',
    icon: 'bili',
    permanent: true,
    shortVer: '',
    longVer: '',
  },
  {
    pkg: 'com.google.android.contactkeys',
    name: 'Android System Key Verifier',
    shortName: 'Key Verifier',
    icon: 'keyverifier',
    permanent: false,
    shortVer: '1.492.103',
    longVer: '1.492.1032819311',
  },
  {
    pkg: 'com.rosan.installer.x.revived',
    name: 'InstallerX Revived',
    icon: 'installerx',
    permanent: true,
    shortVer: '',
    longVer: '',
  },
];

const INSTALLED_APPS = [
  {
    pkg: 'com.google.android.contactkeys',
    name: 'Android System Key Verifier',
    icon: 'keyverifier',
    shortVer: '1.492.103',
    longVer: '1.492.1032819311',
    size: '18.4 MB',
    updated: '2天前',
  },
  {
    pkg: 'com.coolapk.market',
    name: '酷安',
    icon: 'coolapk',
    shortVer: '14.6.2',
    longVer: '14.6.2-2411281-beta',
    size: '64.2 MB',
    updated: '今天',
  },
  {
    pkg: 'com.rosan.installer.x.revived',
    name: 'InstallerX Revived (Material Expressive)',
    shortName: 'InstallerX Revived',
    icon: 'installerx',
    shortVer: '2.3.1',
    longVer: '2.3.1-canary.20261205+g8f3a21d.arm64',
    size: '12.6 MB',
    updated: '昨天',
  },
  {
    pkg: 'tv.danmaku.bili',
    name: '哔哩哔哩',
    icon: 'bili',
    shortVer: '8.24.0',
    longVer: '8.24.0',
    size: '158 MB',
    updated: '5天前',
  },
  {
    pkg: 'com.tencent.mm',
    name: '微信',
    icon: 'wechat',
    shortVer: '8.0.54',
    longVer: '8.0.54.2760_r2849102-arm64',
    size: '274 MB',
    updated: '1周前',
  },
  {
    pkg: 'com.termux',
    name: 'Termux',
    icon: 'termux',
    shortVer: '0.119.0',
    longVer: '0.119.0-beta.2+github.arm64-v8a',
    size: '104 MB',
    updated: '2周前',
  },
  {
    pkg: 'com.baidu.homework',
    name: '作业帮',
    icon: 'homework',
    shortVer: '14.57.0',
    longVer: '14.57.0 (2890)',
    size: '112 MB',
    updated: '3周前',
  },
];

/* ---------- Variants & Notes ---------- */

const VARIANTS = {
  ignored: [
    {
      id: 'a',
      badge: 'A',
      name: '三元同行 · 副行去重',
      sub: '名称 + 状态标签 + 右侧固定按钮，去重第二行',
      points: [
        '第一行固定三元素：左「应用名」+ 柔和「永久忽略 / 忽略本次」胶囊 + 最右侧「取消忽略」。',
        '去掉旧版“标签写一次、第二行又写一遍”的重复文字：永久忽略只留包名；忽略本次第二行写「已屏蔽 v1.492…」。',
        '按钮通过 margin-left: auto 钉死最右，不会再贴在短名称后面。',
      ],
    },
    {
      id: 'b',
      badge: 'B',
      name: '按类型分组卡片（推荐）',
      sub: '永久忽略与忽略本次分卡展示，零行内挤压',
      points: [
        '按「永久忽略」和「仅忽略当前版本」分成两组 COUI 圆角卡，直接省掉每行重复的状态标签。',
        '像 Android System Key Verifier 这类长名字不再跟状态标签抢宽度，整行最干净。',
        '右侧「取消忽略」统一竖向对齐，视觉秩序接近原生系统设置页。',
      ],
    },
    {
      id: 'c',
      badge: 'C',
      name: '独立卡片 · 底部状态条',
      sub: '名称包名与状态/版本上下分离，长文本零截断',
      points: [
        '每条用独立微卡片：上半区专注「图标 + 应用名 + 包名 + 右侧取消忽略」。',
        '下半区状态脚条清晰给出「永久忽略 / 忽略本次」与完整版本号，互不抢占水平空间。',
        '切换顶部「容器形态」可对比底部弹窗 (Sheet) 与独立子页面 (Page)。',
      ],
    },
  ],
  apps: [
    {
      id: '1',
      badge: '1',
      name: '名称 · 版本 · 包名固定分行（推荐）',
      sub: '三行固定结构，短长版本一律不拼行、不互相挤压',
      points: [
        '彻底避开 BasicComponent 右侧 60% 抢宽限制：右侧只留箭头，名称拥有 100% 标题宽度并可自然换行。',
        '版本号独立一行（轻量灰底徽章），包名稳居下一行——无论版本号与包名长短，一律严格拆行、节奏统一。',
        '无需改动 coui 共享库，改 AppListPage 一处即可落地。',
      ],
    },
    {
      id: '2',
      badge: '2',
      name: '右侧版本严格限宽',
      sub: '保留经典右对齐，版本号上限 32% 优先保左',
      points: [
        '保留「左名称包名 + 右版本号」经典阅读习惯，但把宽度优先级反转过来。',
        '右侧版本号最多占 104px（约 32%），超长版本号单行尾部省略，不再反客为主压折左边文字。',
        '可打开右侧「对比旧版挤压问题」开关，直观对比现在线上版的 60% 挤压惨状。',
      ],
    },
    {
      id: '3',
      badge: '3',
      name: '元信息规格条下沉',
      sub: '名称 + 包名双行齐整，底部展示版本 · 体积 · 更新',
      points: [
        '主区只放「应用名 + 包名 + 箭头」，行与行节奏最稳定。',
        '底部规格条完整展示版本号（不截断）以及 APK 体积 / 更新时间，正好呼应底栏按「大小 / 最近更新」排序。',
        '行高略增约 18dp，但信息密度与可读性最好。',
      ],
    },
  ],
};

/* ---------- State ---------- */

const state = {
  page: 'ignored', // 'ignored' | 'apps'
  ignoredVariant: 'a', // 'a' | 'b' | 'c'
  appsVariant: '1', // '1' | '2' | '3'
  longVersion: true,
  sheetMode: true, // for ignored page: true = OverlayBottomSheet, false = Full Page
  legacyCompare: false, // for apps page: simulate BasicComponent 60% squeeze
  theme: 'light',
  removedPkgs: new Set(),
};

/* ---------- SVG UI Chrome Icons ---------- */

const svgChevBack = `<svg width="22" height="22" viewBox="0 0 22 22" fill="none"><path d="m13.5 5.5-5.5 5.5 5.5 5.5" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>`;
const svgChevFwd = `<svg class="chev-end" width="16" height="16" viewBox="0 0 16 16" fill="none"><path d="m6 3.5 4.5 4.5L6 12.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>`;
const svgDownload = `<svg width="21" height="21" viewBox="0 0 22 22" fill="none"><path d="M11 4v9.5M7.2 10.2 11 14l3.8-3.8M5 17.5h12" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round"/></svg>`;
const svgMore = `<svg width="21" height="21" viewBox="0 0 22 22" fill="none"><circle cx="11" cy="5.5" r="1.5" fill="currentColor"/><circle cx="11" cy="11" r="1.5" fill="currentColor"/><circle cx="11" cy="16.5" r="1.5" fill="currentColor"/></svg>`;
const svgSearch = `<svg width="21" height="21" viewBox="0 0 22 22" fill="none"><circle cx="9.8" cy="9.8" r="6.2" stroke="currentColor" stroke-width="1.9"/><path d="m14.5 14.5 4 4" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"/></svg>`;
const svgBell = `<svg width="21" height="21" viewBox="0 0 22 22" fill="none"><path d="M11 3.4a5.4 5.4 0 0 0-5.4 5.4v2.8l-1.2 2.5c-.3.7.2 1.4.9 1.4h11.4c.7 0 1.2-.7.9-1.4l-1.2-2.5V8.8A5.4 5.4 0 0 0 11 3.4Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/><path d="M9.3 18.3a1.9 1.9 0 0 0 3.4 0" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>`;
const svgUpdate = `<svg width="21" height="21" viewBox="0 0 22 22" fill="none"><path d="M18 11a7 7 0 1 1-2.05-4.95" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"/><path d="M18 4.2v3.3h-3.3" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"/><path d="M11 7.6v4.6M8.8 10l2.2 2.2L13.2 10" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>`;

function appIconHtml(key, small = false) {
  return `<div class="app-icon${small ? ' sm' : ''}">${ICONS[key] || ICONS.coolapk}</div>`;
}

/* ---------- Page 1 Renderer: Ignored Updates ---------- */

function getIgnoredItems() {
  return IGNORED_SEED.filter((it) => !state.removedPkgs.has(it.pkg));
}

function renderIgnoredListContent(items) {
  if (items.length === 0) {
    return `<div class="empty-ignored">暂无已忽略的应用<br><button class="unignore-btn tinted" style="margin-top:12px" data-reset-ignored>恢复示例条目</button></div>`;
  }

  const v = state.ignoredVariant;
  const pickName = (it) => (state.longVersion ? it.name : it.shortName || it.name);
  const pickVer = (it) => (state.longVersion ? it.longVer : it.shortVer);

  if (v === 'a') {
    const rows = items
      .map((it, idx) => {
        const kindLabel = it.permanent ? '永久忽略' : '忽略本次';
        const kindCls = it.permanent ? 'forever' : 'once';
        const ver = pickVer(it);
        const sep = idx > 0 ? `<div class="row-sep"></div>` : '';
        return `${sep}<div class="ign-a-row">
          ${appIconHtml(it.icon, true)}
          <div class="ign-a-body">
            <div class="ign-a-top">
              <span class="ign-a-name">${pickName(it)}</span>
              <span class="kind-tag ${kindCls}">${kindLabel}</span>
            </div>
            <div class="ign-a-meta">
              ${it.permanent ? '' : `<div class="ign-ver-line">已屏蔽 v${ver}</div>`}
              <div class="ign-pkg">${it.pkg}</div>
            </div>
          </div>
          <button class="unignore-btn" data-unignore="${it.pkg}">取消忽略</button>
        </div>`;
      })
      .join('');
    return `<div class="group-card">${rows}</div>`;
  }

  if (v === 'b') {
    const foreverList = items.filter((it) => it.permanent);
    const onceList = items.filter((it) => !it.permanent);

    const renderGroup = (title, list, isOnce) => {
      if (!list.length) return '';
      const rows = list
        .map((it, idx) => {
          const sep = idx > 0 ? `<div class="row-sep"></div>` : '';
          const ver = pickVer(it);
          return `${sep}<div class="ign-b-row">
            ${appIconHtml(it.icon, true)}
            <div class="ign-b-body">
              <div class="ign-b-name">${pickName(it)}</div>
              ${isOnce ? `<div class="ign-ver-line">已忽略 v${ver}</div>` : ''}
              <div class="ign-pkg">${it.pkg}</div>
            </div>
            <button class="unignore-btn" data-unignore="${it.pkg}">取消忽略</button>
          </div>`;
        })
        .join('');
      return `<div class="small-title"><span>${title} · ${list.length}</span></div><div class="group-card">${rows}</div>`;
    };

    return `${renderGroup('永久忽略', foreverList, false)}${renderGroup('仅忽略当前版本', onceList, true)}`;
  }

  // Variant C: Individual cards with dedicated footer strip
  return `<div class="ign-c-list">${items
    .map((it) => {
      const kindCls = it.permanent ? 'forever' : 'once';
      const kindText = it.permanent ? '永久忽略' : '忽略本次';
      const rightText = it.permanent ? '所有新版本均不再提示' : `v${pickVer(it)}`;
      return `<div class="ign-c-card">
        <div class="ign-c-main">
          ${appIconHtml(it.icon, true)}
          <div class="ign-c-info">
            <div class="ign-b-name">${pickName(it)}</div>
            <div class="ign-pkg">${it.pkg}</div>
          </div>
          <button class="unignore-btn tinted" data-unignore="${it.pkg}">取消忽略</button>
        </div>
        <div class="ign-c-foot">
          <span class="ign-c-status"><i class="kind-dot ${kindCls}"></i>${kindText}</span>
          <span class="ign-c-ver">${rightText}</span>
        </div>
      </div>`;
    })
    .join('')}</div>`;
}

function renderIgnoredPage() {
  const items = getIgnoredItems();
  const listHtml = renderIgnoredListContent(items);

  if (!state.sheetMode) {
    return `<div class="page-mode" style="display:flex;flex-direction:column;flex:1;min-height:0">
      <div class="small-topbar">
        <button class="iconbtn" aria-label="返回">${svgChevBack}</button>
        <div class="tb-title">已忽略的更新</div>
        ${items.length ? `<button class="tb-action" data-clear-all>全部恢复</button>` : `<button class="tb-action" data-reset-ignored>重置</button>`}
      </div>
      <div class="scroll-area">
        <div class="small-title" style="padding-top:4px"><span>出现更高版本时自动恢复提示 · 共 ${items.length} 项</span></div>
        ${listHtml}
      </div>
    </div>`;
  }

  return `
    <div class="small-topbar">
      <button class="iconbtn" aria-label="返回">${svgChevBack}</button>
      <div class="tb-title">更新：4</div>
      <button class="iconbtn" aria-label="下载管理">${svgDownload}</button>
      <button class="iconbtn" aria-label="菜单">${svgMore}</button>
    </div>
    <div class="bg-updates">
      <div class="mock-update-card">
        <div class="mock-uc-head">
          ${appIconHtml('mihomo', true)}
          <div><div class="mock-uc-title">Mihomo Party</div><div class="mock-uc-ver">v1.5.10 → v1.6.2</div></div>
          <button class="mock-uc-btn">更新</button>
        </div>
        <div class="mock-uc-log">修复 Android 16 后台保活与内核日志流式刷新卡顿问题。</div>
      </div>
      <div class="mock-update-card">
        <div class="mock-uc-head">
          ${appIconHtml('coolapk', true)}
          <div><div class="mock-uc-title">酷安</div><div class="mock-uc-ver">14.6.2 → 14.7.0</div></div>
          <button class="mock-uc-btn">更新</button>
        </div>
        <div class="mock-uc-log">优化动态详情页图片查看与评论区折叠体验。</div>
      </div>
    </div>
    <div class="scrim">
      <div class="sheet">
        <div class="sheet-head">
          <div class="sheet-handle"></div>
          <div class="sheet-title">已忽略的更新</div>
          <div class="sheet-sub">出现更高版本时自动恢复提示</div>
        </div>
        <div class="sheet-body">
          ${listHtml}
        </div>
      </div>
    </div>
  `;
}

/* ---------- Page 2 Renderer: Home Installed Apps ---------- */

function renderAppsPage() {
  const v = state.appsVariant;
  const legacy = state.legacyCompare;

  const rowsHtml = INSTALLED_APPS.map((app, idx) => {
    const sep = idx > 0 ? `<div class="row-sep"></div>` : '';
    const name = state.longVersion ? app.name : app.shortName || app.name;
    const ver = state.longVersion ? app.longVer : app.shortVer;

    if (legacy) {
      return `${sep}<div class="app-row is-legacy">
        ${appIconHtml(app.icon)}
        <div class="legacy-left">
          <div class="legacy-title">${name}</div>
          <div class="legacy-pkg">${app.pkg}</div>
        </div>
        <div class="legacy-ver">${ver}</div>
        ${svgChevFwd}
      </div>`;
    }

    if (v === '1') {
      return `${sep}<div class="app-row">
        ${appIconHtml(app.icon)}
        <div class="app-row-body">
          <div class="app-row-title">${name}</div>
          <div class="app-row-ver-row"><span class="ver-pill">v${ver}</span></div>
          <div class="app-row-sub">${app.pkg}</div>
        </div>
        ${svgChevFwd}
      </div>`;
    }

    if (v === '2') {
      return `${sep}<div class="app-row">
        ${appIconHtml(app.icon)}
        <div class="app-row-body">
          <div class="app-row-s2-top">
            <div class="app-row-title">${name}</div>
            <div class="app-row-s2-ver" title="${ver}">${ver}</div>
          </div>
          <div class="app-row-sub">${app.pkg}</div>
        </div>
        ${svgChevFwd}
      </div>`;
    }

    // Variant 3: Clean name + pkg, bottom spec strip with full version + size + date
    return `${sep}<div class="app-row" style="align-items:flex-start">
      ${appIconHtml(app.icon)}
      <div class="app-row-body">
        <div class="app-row-title">${name}</div>
        <div class="app-row-sub">${app.pkg}</div>
        <div class="app-row-s3-specs">
          <span class="spec-chip">v${ver}</span>
          <span class="spec-meta">${app.size} · ${app.updated}</span>
        </div>
      </div>
      <div style="padding-top:12px">${svgChevFwd}</div>
    </div>`;
  }).join('');

  return `
    <div class="home-topbar">
      <div class="home-toprow">
        <div class="avatar">E</div>
        <div class="spacer"></div>
        <button class="iconbtn" aria-label="搜索">${svgSearch}</button>
        <button class="iconbtn" aria-label="消息">${svgBell}<i class="badge"></i></button>
      </div>
      <div class="tabcapsule">
        <button class="seg on">应用</button>
        <button class="seg">动态</button>
        <button class="seg">热门</button>
        <button class="seg">话题</button>
        <button class="seg">数码</button>
        <button class="seg">酷图</button>
      </div>
    </div>

    <div class="scroll-area">
      ${
        legacy
          ? `<div class="legacy-banner">⚠ 当前模拟旧版 BasicComponent：右侧版本号最多抢占 60% 宽度，导致「Android System Key Verifier」等左列被折成多行。</div>`
          : ''
      }
      <div class="small-title">
        <span>已安装应用 · 142</span>
        <span class="sort-pill">按名称 ↓</span>
      </div>
      <div class="group-card">${rowsHtml}</div>
    </div>

    <div class="floating-bottom">
      <button class="acc-ball" aria-label="筛选应用">${svgSearch}</button>
      <div class="nav-capsule">
        <button class="nav-item on">
          <svg width="20" height="20" viewBox="0 0 22 22" fill="none"><path d="M3.4 9.3 11 3.2l7.6 6.1v8.1a1.6 1.6 0 0 1-1.6 1.6H5a1.6 1.6 0 0 1-1.6-1.6V9.3Z" stroke="currentColor" stroke-width="1.9" stroke-linejoin="round"/><path d="M8.8 19v-5.2h4.4V19" stroke="currentColor" stroke-width="1.9" stroke-linejoin="round"/></svg>
          <span>主页</span>
        </button>
        <button class="nav-item">
          <svg width="20" height="20" viewBox="0 0 22 22" fill="none"><path d="M11 18.4S3.6 14 3.6 8.9A4 4 0 0 1 11 6.7a4 4 0 0 1 7.4 2.2c0 5.1-7.4 9.5-7.4 9.5Z" stroke="currentColor" stroke-width="1.9" stroke-linejoin="round"/></svg>
          <span>关注</span>
        </button>
        <button class="nav-item">
          <svg width="20" height="20" viewBox="0 0 22 22" fill="none"><circle cx="11" cy="8" r="3.6" stroke="currentColor" stroke-width="1.9"/><path d="M4.4 19c.5-3.4 3.2-5.6 6.6-5.6s6.1 2.2 6.6 5.6" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"/></svg>
          <span>我的</span>
        </button>
      </div>
      <button class="acc-ball has-update" aria-label="应用更新">${svgUpdate}<i class="dot"></i></button>
    </div>
  `;
}

/* ---------- Chrome & Controls Sync ---------- */

const screenRoot = document.getElementById('screenRoot');
const variantList = document.getElementById('variantList');
const dockVariants = document.getElementById('dockVariants');
const sideNote = document.getElementById('sideNote');

const longToggle = document.getElementById('longToggle');
const containerToggle = document.getElementById('containerToggle');
const legacyToggle = document.getElementById('legacyToggle');
const resetToggle = document.getElementById('resetToggle');
const themeToggle = document.getElementById('themeToggle');

const dockLong = document.getElementById('dockLong');
const dockExtra = document.getElementById('dockExtra');

function currentVariantId() {
  return state.page === 'ignored' ? state.ignoredVariant : state.appsVariant;
}

function renderControls() {
  // Page switch buttons
  document.querySelectorAll('[data-page]').forEach((btn) => {
    btn.classList.toggle('on', btn.dataset.page === state.page);
  });

  const list = VARIANTS[state.page];
  const cur = currentVariantId();

  document.getElementById('variantTitle').textContent =
    state.page === 'ignored' ? '已忽略更新 · 排版方案' : '已安装应用 · 排版方案';

  variantList.innerHTML = list
    .map(
      (item) => `<button class="side-item${item.id === cur ? ' on' : ''}" data-variant="${item.id}">
        <b>${item.badge}</b>
        <span>${item.name}<em>${item.sub}</em></span>
      </button>`,
    )
    .join('');

  dockVariants.innerHTML = list
    .map(
      (item) =>
        `<button class="${item.id === cur ? 'on' : ''}" data-variant="${item.id}">${item.badge}</button>`,
    )
    .join('');

  // Toggles visibility & text
  longToggle.classList.toggle('on', state.longVersion);
  longToggle.textContent = `超长版本号 & 长名称：${state.longVersion ? '开' : '关'}`;
  dockLong.classList.toggle('on', state.longVersion);

  const isIgnored = state.page === 'ignored';
  containerToggle.hidden = !isIgnored;
  legacyToggle.hidden = isIgnored;
  resetToggle.hidden = !isIgnored || state.removedPkgs.size === 0;

  if (isIgnored) {
    containerToggle.classList.toggle('on', !state.sheetMode);
    containerToggle.textContent = `容器形态：${state.sheetMode ? '底部弹窗 (Sheet)' : '独立页面 (Page)'}`;
    dockExtra.textContent = state.sheetMode ? '弹窗' : '整页';
    dockExtra.classList.toggle('on', !state.sheetMode);
  } else {
    legacyToggle.classList.toggle('on', state.legacyCompare);
    legacyToggle.textContent = `对比旧版挤压问题：${state.legacyCompare ? '开' : '关'}`;
    dockExtra.textContent = state.legacyCompare ? '旧版' : '对比';
    dockExtra.classList.toggle('on', state.legacyCompare);
  }

  themeToggle.textContent = `当前主题：${state.theme === 'dark' ? '深色' : '浅色'}（点击切换）`;

  const info = list.find((x) => x.id === cur) || list[0];
  sideNote.innerHTML = `<strong>${info.name}</strong><ul>${info.points
    .map((p) => `<li>${p}</li>`)
    .join('')}</ul>`;
}

function renderAll() {
  screenRoot.innerHTML = state.page === 'ignored' ? renderIgnoredPage() : renderAppsPage();
  renderControls();
}

/* ---------- Events ---------- */

document.addEventListener('click', (e) => {
  const pageBtn = e.target.closest('[data-page]');
  if (pageBtn) {
    state.page = pageBtn.dataset.page;
    renderAll();
    return;
  }

  const varBtn = e.target.closest('[data-variant]');
  if (varBtn) {
    if (state.page === 'ignored') {
      state.ignoredVariant = varBtn.dataset.variant;
    } else {
      state.appsVariant = varBtn.dataset.variant;
      state.legacyCompare = false;
    }
    renderAll();
    return;
  }

  const unignoreBtn = e.target.closest('[data-unignore]');
  if (unignoreBtn) {
    state.removedPkgs.add(unignoreBtn.dataset.unignore);
    renderAll();
    return;
  }

  if (e.target.closest('[data-clear-all]')) {
    IGNORED_SEED.forEach((it) => state.removedPkgs.add(it.pkg));
    renderAll();
    return;
  }

  if (e.target.closest('[data-reset-ignored]')) {
    state.removedPkgs.clear();
    renderAll();
  }
});

longToggle.addEventListener('click', () => {
  state.longVersion = !state.longVersion;
  renderAll();
});

dockLong.addEventListener('click', () => {
  state.longVersion = !state.longVersion;
  renderAll();
});

containerToggle.addEventListener('click', () => {
  state.sheetMode = !state.sheetMode;
  renderAll();
});

legacyToggle.addEventListener('click', () => {
  state.legacyCompare = !state.legacyCompare;
  renderAll();
});

dockExtra.addEventListener('click', () => {
  if (state.page === 'ignored') {
    state.sheetMode = !state.sheetMode;
  } else {
    state.legacyCompare = !state.legacyCompare;
  }
  renderAll();
});

resetToggle.addEventListener('click', () => {
  state.removedPkgs.clear();
  renderAll();
});

function toggleTheme() {
  state.theme = state.theme === 'dark' ? 'light' : 'dark';
  document.documentElement.dataset.theme = state.theme;
  renderControls();
}

themeToggle.addEventListener('click', toggleTheme);
document.getElementById('dockTheme').addEventListener('click', toggleTheme);

/* ---------- Responsive phone stage scaling ---------- */

function fitPhone() {
  const frame = document.getElementById('frame');
  const phone = document.getElementById('phone');
  if (window.innerWidth <= 480) {
    frame.style.width = '';
    frame.style.height = '';
    phone.style.transform = '';
    return;
  }
  const reserveRight = window.innerWidth <= 920 ? 24 : 350;
  const reserveY = window.innerWidth <= 920 ? 84 : 36;
  const scaleX = (window.innerWidth - reserveRight) / 412;
  const scaleY = (window.innerHeight - reserveY) / 892;
  const scale = Math.min(1, Math.max(0.55, Math.min(scaleX, scaleY)));
  frame.style.width = `${Math.round(412 * scale)}px`;
  frame.style.height = `${Math.round(892 * scale)}px`;
  phone.style.transform = `scale(${scale})`;
}

window.addEventListener('resize', fitPhone);
fitPhone();
renderAll();
