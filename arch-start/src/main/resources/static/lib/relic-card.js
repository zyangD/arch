/**
 * 器物卡片 —— 遗迹编辑页前端模块（一行=一张卡片，21字段，分页20条/页）
 * ① 三态对话框（empty 空态 / data 分页清单 / preview 解析预览）
 * ② 点击单元格编辑（失焦/回车存整条） ③ docx 导入预览 ④ 下载 docx（与导入格式一致）
 * 按钮风格与陶片重量导入对话框一致：无数据只显示「导入文件」，有数据显示「下载统计表」。
 */
(function (global) {
  'use strict';

  var PAGE_SIZE = 20;
  // [字段key, 表头] —— 与后端 RelicArtifactCardDO 字段一致
  var COLS = [
    ['regNo','登记号'], ['itemName','器名'], ['itemCode','器物号'], ['recorder','记录者'],
    ['unitName','出土单位'], ['eraName','时代'], ['mouthInnerD','口内径'], ['mouthOuterD','口外径'],
    ['baseInnerD','底内径'], ['baseOuterD','底外径'], ['maxBellyD','最大腹径'], ['maxBellyH','最大腹径高'],
    ['totalHeight','通高'], ['otherSize','其他尺寸'], ['potteryType','陶质'], ['description','器物描述'],
    ['makingTrace','制作痕迹'], ['useTrace','使用痕迹'], ['other','其他'],
    ['excavYear','发掘年度'], ['trenchNo','探方号']
  ];
  var state = {
    relicCode: '', canEdit: false, pageNum: 1, pageSize: PAGE_SIZE, total: 0, pages: 0,
    rows: [], parsed: null, dialogRoot: null, importMode: 'append'
  };

  function $(id) { return document.getElementById(id); }
  function q(sel) { return state.dialogRoot ? state.dialogRoot.querySelector(sel) : null; }
  function esc(s) {
    return String(s === null || s === undefined ? '' : s).replace(/[&<>"']/g, function (c) {
      return ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c];
    });
  }
  function api(path) { return '/ncyz/relic/' + path; }
  function msg(text, icon) {
    if (global.layer && global.layer.msg) global.layer.msg(text, { icon: icon === undefined ? 0 : icon });
    else console.log(text);
  }
  function showError(text) {
    var box = q('[data-card-errors]'); if (!box) return;
    box.innerHTML = '<div style="background:#fff9ec;border:1px solid #e8d5a8;color:#8a6d1f;padding:9px 12px;'
      + 'border-radius:8px;font-size:13px;">' + esc(text) + '</div>';
  }
  function clearError() { var box = q('[data-card-errors]'); if (box) box.innerHTML = ''; }

  function loadPage(cb) {
    var url = api('listCardPage') + '?relicCode=' + encodeURIComponent(state.relicCode)
      + '&pageNum=' + state.pageNum + '&pageSize=' + state.pageSize;
    fetch(url, { credentials: 'include' })
      .then(function (r) { return r.json(); })
      .then(function (res) {
        var d = res && res.data ? res.data : res;
        state.rows = d.list || []; state.total = d.total || 0; state.pages = d.pages || 0;
        if (cb) cb(); render();
      })
      .catch(function (e) { msg('加载卡片数据失败：' + e.message, 5); });
  }

  /** 操作按钮显隐：导入文件在数据态/空态均显示（预览态隐藏）；下载统计表仅在有数据时显示 */
  function updateDownloadButtons(preview) {
    var importBtn = q('[data-card-import]');
    var statBtn = q('[data-card-dl-stat]');
    var hasData = state.total > 0;
    if (importBtn) importBtn.style.display = preview ? 'none' : 'inline-flex';
    if (statBtn) statBtn.style.display = (preview || !hasData) ? 'none' : 'inline-flex';
  }

  /** 三态切换：empty / data / preview */
  function setDialogMode(mode) {
    var empty = q('[data-card-empty]');
    var data = q('[data-card-data]');
    var preview = q('[data-card-preview-wrap]');
    var submit = q('[data-card-submit]');
    var tip = q('[data-card-tip]');
    if (empty) empty.style.display = mode === 'empty' ? 'block' : 'none';
    if (data) data.style.display = mode === 'data' ? 'flex' : 'none';
    if (preview) preview.style.display = mode === 'preview' ? 'block' : 'none';
    if (submit) submit.style.display = mode === 'preview' ? 'inline-flex' : 'none';
    if (tip) {
      if (mode === 'empty') tip.textContent = '尚未录入数据';
      else if (mode === 'data') tip.textContent = '共 ' + state.total + ' 张卡片，可直接编辑单元格';
      else tip.textContent = '解析结果预览，确认后写入';
    }
    updateDownloadButtons(mode === 'preview');
  }

  function render() {
    var tbody = q('[data-card-tbody]'); if (!tbody) return;
    var html = '';
    if (!state.rows.length) {
      html = '<tr><td colspan="' + (COLS.length + 2) + '" class="nc-art-empty">暂无器物卡片</td></tr>';
    } else {
      state.rows.forEach(function (v, i) {
        html += '<tr data-card-row="' + esc(v.dbId) + '">';
        html += '<td class="nc-bone-idx">' + ((state.pageNum - 1) * state.pageSize + i + 1) + '</td>';
        COLS.forEach(function (c) {
          var key = c[0];
          var val = v[key] === null || v[key] === undefined ? '' : v[key];
          var ed = state.canEdit ? ' data-card-edit="1"' : '';
          html += '<td data-card-col="' + key + '" data-card-val="' + esc(val) + '"' + ed + '>' + esc(val) + '</td>';
        });
        html += '<td class="nc-art-op">' + (state.canEdit
          ? '<button type="button" class="nc-btn nc-btn-default nc-art-del" data-card-del="' + esc(v.dbId) + '">删除</button>' : '') + '</td>';
        html += '</tr>';
      });
    }
    tbody.innerHTML = html;
    var info = q('[data-card-pageinfo]');
    if (info) info.textContent = '共 ' + state.total + ' 张 / 第 ' + state.pageNum + ' 页 / 共 ' + state.pages + ' 页';
    var prev = q('[data-card-prev]');
    var next = q('[data-card-next]');
    if (prev) prev.disabled = state.pageNum <= 1;
    if (next) next.disabled = state.pageNum >= state.pages;
    setDialogMode(state.total > 0 ? 'data' : 'empty');
  }

  function bindCellEdit() {
    document.addEventListener('click', function (e) {
      var td = e.target && e.target.closest ? e.target.closest('td[data-card-edit]') : null;
      if (!td || td.querySelector('input')) return;
      var val = td.getAttribute('data-card-val') || '';
      td.innerHTML = '<input type="text" class="nc-art-input" value="' + esc(val) + '">';
      var input = td.querySelector('input'); input.focus(); input.select();
    });
    document.addEventListener('keydown', function (e) {
      if (!e.target || !e.target.classList || !e.target.classList.contains('nc-art-input')) return;
      if (e.key === 'Enter') { e.preventDefault(); commitCell(e.target); }
      else if (e.key === 'Escape') render();
    });
    document.addEventListener('focusout', function (e) {
      if (!e.target || !e.target.classList || !e.target.classList.contains('nc-art-input')) return;
      commitCell(e.target);
    });
    document.addEventListener('click', function (e) {
      var btn = e.target && e.target.closest ? e.target.closest('[data-card-del]') : null;
      if (!btn) return;
      e.preventDefault(); e.stopPropagation();
      var dbId = btn.getAttribute('data-card-del');
      // 用 layer.confirm（异步、不阻塞主线程），避免原生 confirm 在弹层中表现为「页面卡死」
      if (!global.layer || !global.layer.confirm) {
        if (!global.confirm || !global.confirm('确定删除这张器物卡片？')) return;
        doDeleteCard(dbId);
        return;
      }
      global.layer.confirm('确定删除这张器物卡片？', { title: '删除器物卡片', btn: ['确定删除', '取消'] }, function (idx) {
        // layui confirm 回调 idx 是弹层索引（>=1），非按钮索引；点确定即执行删除
        if (global.layer) global.layer.close(idx);
        doDeleteCard(dbId);
      });
    });
  }

  /** 执行删除器物卡片（供 layer.confirm 回调调用） */
  function doDeleteCard(dbId) {
    fetch(api('deleteCard') + '?dbId=' + encodeURIComponent(dbId), { method: 'POST', credentials: 'include' })
      .then(function (r) { return r.text(); })
      .then(function () { msg('已删除', 1); loadPage(); })
      .catch(function (err) { msg('删除失败：' + err.message, 5); });
  }

  /** 找到缓存行对象 */
  function findRow(dbId) {
    for (var i = 0; i < state.rows.length; i++) if (state.rows[i].dbId === dbId) return state.rows[i];
    return null;
  }
  function commitCell(input) {
    var td = input.parentNode;
    var tr = td.closest('tr');
    if (!tr || !td.getAttribute('data-card-col')) { render(); return; }
    var col = td.getAttribute('data-card-col');
    var newVal = input.value;
    var oldVal = td.getAttribute('data-card-val') || '';
    if (newVal === oldVal) { render(); return; }
    var dbId = tr.getAttribute('data-card-row');
    var row = findRow(dbId);
    if (!row) { render(); return; }
    row[col] = newVal;
    row.relicCode = state.relicCode;
    fetch(api('addCard'), {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json;charset=UTF-8' },
      body: JSON.stringify(row)
    })
      .then(function (r) { return r.text(); })
      .then(function () { msg('已保存', 1); loadPage(); })
      .catch(function (e) { msg('保存失败：' + e.message, 5); render(); });
  }

  /** 用户选完文件后：有旧数据时提示覆盖，确认后以 replace 模式导入；取消则中止本次导入 */
  function prepareImportMode() {
    // ★ 导入即覆盖：每次导入都先删除旧数据，只保留最终那一份，不再弹确认框
    //   （原先用原生 window.confirm 同步阻塞主线程，在弹层上下文中会表现为「页面卡死」）
    state.importMode = 'replace';
    return true;
  }

  function importDocxFile() {
    if (!state.canEdit) { msg('只读模式：不可导入', 0); return; }
    var input = document.createElement('input');
    input.type = 'file'; input.accept = '.docx,.doc';
    input.onchange = function () {
      var file = input.files && input.files[0];
      if (!file) return;
      if (!prepareImportMode()) return;
      clearError(); setDialogMode('preview');
      showError('正在解析文件…');
      var fd = new FormData();
      fd.append('relicCode', state.relicCode); fd.append('file', file);
      fetch(api('importCardDocx'), { method: 'POST', credentials: 'include', body: fd })
        .then(function (r) { return r.json(); })
        .then(function (res) {
          if (res && res.code && res.code !== '00000') { showError(res.message || '导入失败'); return; }
          var d = res && res.data ? res.data : res;
          state.parsed = d; renderPreview(); clearError();
        })
        .catch(function (e) { showError('导入失败：' + e.message); });
    };
    input.click();
  }

  function renderPreview() {
    var box = q('[data-card-preview]'); if (!box) return;
    var items = state.parsed && state.parsed.items ? state.parsed.items : [];
    var html = '<div class="nc-art-meta">解析出 ' + items.length + ' 张卡片（发掘年度：'
      + esc(state.parsed.excavYear || '') + '　探方号：' + esc(state.parsed.trenchNo || '') + '）</div>';
    html += '<table class="nc-art-table"><thead><tr><th>登记号</th><th>器名</th><th>器物号</th><th>记录者</th><th>出土单位</th><th>时代</th><th>器物描述</th></tr></thead><tbody>';
    items.slice(0, 50).forEach(function (v) {
      html += '<tr><td>' + esc(v.regNo) + '</td><td>' + esc(v.itemName) + '</td><td>' + esc(v.itemCode)
        + '</td><td>' + esc(v.recorder) + '</td><td>' + esc(v.unitName) + '</td><td>' + esc(v.eraName)
        + '</td><td>' + esc(v.description) + '</td></tr>';
    });
    html += '</tbody></table>';
    if (items.length > 50) html += '<div class="nc-art-meta">（仅预览前 50 张，共 ' + items.length + ' 张）</div>';
    box.innerHTML = html;
  }

  function closeImport() {
    state.parsed = null; clearError();
    setDialogMode(state.total > 0 ? 'data' : 'empty');
  }

  /** 确认导入：勾选「先清空」=replace，否则=append（不再单独提供追加导入按钮） */
  function submitImport() {
    if (!state.parsed || !state.parsed.items || !state.parsed.items.length) { msg('没有可导入的数据', 0); return; }
    var mode = state.importMode || 'append';
    fetch(api('addCardBatch') + '?relicCode=' + encodeURIComponent(state.relicCode)
      + '&mode=' + encodeURIComponent(mode), {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json;charset=UTF-8' },
      body: JSON.stringify(state.parsed.items)
    })
      .then(function (r) { return r.json(); })
      .then(function (res) {
        // 响应统一包装为 Result，必须按业务码判断，不能直接把 JSON 文本提示给用户
        if (res && res.code && res.code !== '00000') {
          throw new Error(res.message || '导入失败');
        }
        msg('导入成功', 1); closeImport(); state.pageNum = 1; loadPage();
        // ★ 原件已覆盖存档，刷新遗迹详情以更新附件卡片（只保留最终那一份）
        if (global.fetchRelicDetail) global.fetchRelicDetail();
      })
      .catch(function (e) { showError('导入失败：' + e.message); });
  }

  function downloadByIframe(url) {
    var iframe = document.createElement('iframe');
    iframe.style.display = 'none'; iframe.src = url;
    document.body.appendChild(iframe);
    setTimeout(function () { if (iframe.parentNode) iframe.parentNode.removeChild(iframe); }, 3000);
  }
  function downloadStat() {
    downloadByIframe(api('downloadCardStat') + '?relicCode=' + encodeURIComponent(state.relicCode));
  }

  function openDialog() {
    var tpl = $('card-dialog-tpl');
    if (!tpl) { msg('器物卡片对话框模板缺失', 5); return; }
    var clone = tpl.content.cloneNode(true);
    var wrap = document.createElement('div'); wrap.appendChild(clone);
    var modal = wrap.firstElementChild;
    modal.id = 'card-dialog-active'; modal.style.display = 'flex';
    document.body.appendChild(modal);
    state.dialogRoot = modal;

    modal.querySelector('[data-card-import]').onclick = importDocxFile;
    modal.querySelector('[data-card-dl-stat]').onclick = downloadStat;
    modal.querySelector('[data-card-prev]').onclick = function () { if (state.pageNum > 1) { state.pageNum--; loadPage(); } };
    modal.querySelector('[data-card-next]').onclick = function () { if (state.pageNum < state.pages) { state.pageNum++; loadPage(); } };
    modal.querySelector('[data-card-submit]').onclick = submitImport;
    modal.querySelector('[data-card-close]').onclick = closeDialog;
    modal.querySelector('[data-card-relic]').textContent = state.relicCode;

    state.pageNum = 1; loadPage();
  }
  function closeDialog() {
    if (state.dialogRoot && state.dialogRoot.parentNode) state.dialogRoot.parentNode.removeChild(state.dialogRoot);
    state.dialogRoot = null;
  }
  function setEditable(editable) { state.canEdit = !!editable; }
  function refresh(opts) {
    opts = opts || {};
    if (opts.relicCode !== undefined) state.relicCode = opts.relicCode || '';
    if (opts.canEdit !== undefined) state.canEdit = !!opts.canEdit;
  }
  var bound = false;
  function init() { if (bound) return; bound = true; bindCellEdit(); }

  global.RelicCard = {
    init: init, refresh: refresh, setEditable: setEditable,
    openDialog: openDialog, closeDialog: closeDialog,
    importDocxFile: importDocxFile, closeImport: closeImport, submitImport: submitImport,
    downloadWordStat: downloadStat
  };
})(typeof window !== 'undefined' ? window : this);
