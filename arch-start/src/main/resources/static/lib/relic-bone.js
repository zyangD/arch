/**
 * 兽骨鉴定表 —— 遗迹编辑页前端模块
 *
 * ① 122 列宽表（列定义由后端 /listBoneHeaders 下发），横向滚动，每页 20 条
 * ② 行内编辑：点击单元格编辑，失焦/回车存到 dataJson 对应列（/updateBoneCell）
 * ③ xlsx 导入：上传 → 后端解析 → 预览 → 批量替换/追加
 * ④ 下载 xlsx 模板 / 数据文档（按附件 122 列表头）
 */
(function (global) {
  'use strict';

  var PAGE_SIZE = 20;
  var state = {
    relicCode: '',
    canEdit: false,
    pageNum: 1, pageSize: PAGE_SIZE, total: 0, pages: 0,
    rows: [], headers: [],
    parsed: null, dialogRoot: null,
    importMode: 'append'
  };

  function $(id) { return document.getElementById(id); }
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
  function q(sel) { return state.dialogRoot ? state.dialogRoot.querySelector(sel) : null; }

  /* ---------- 弹窗三态（与陶片重量统计表一致）----------
     data：分页清单 / empty：无数据空态 / preview：导入解析预览 */
  function setDialogMode(mode) {
    var empty = q('[data-bone-empty]');
    var data = q('[data-bone-data]');
    var preview = q('[data-bone-preview-wrap]');
    var submit = q('[data-bone-submit]');
    var importBtn = q('[data-bone-import]');
    var tip = q('[data-bone-tip]');

    if (empty) empty.style.display = mode === 'empty' ? 'block' : 'none';
    if (data) data.style.display = mode === 'data' ? 'flex' : 'none';
    if (preview) preview.style.display = mode === 'preview' ? 'block' : 'none';
    if (submit) submit.style.display = mode === 'preview' ? 'inline-flex' : 'none';

    if (tip) {
      if (mode === 'empty') tip.textContent = '尚未录入数据';
      else if (mode === 'data') tip.textContent = '共 ' + state.total + ' 条记录，可直接编辑单元格';
      else tip.textContent = '解析结果预览，确认后写入';
    }
    updateDownloadButtons(mode === 'preview');
  }
  function updateDownloadButtons(preview) {
    var importBtn = q('[data-bone-import]');
    var statBtn = q('[data-bone-dl-stat]');
    var hasData = state.total > 0;
    if (importBtn) importBtn.style.display = preview ? 'none' : 'inline-flex';
    if (statBtn) statBtn.style.display = (preview || !hasData) ? 'none' : 'inline-flex';
  }
  function showImportError(messages) {
    var box = q('[data-bone-errors]');
    if (!box) return;
    box.innerHTML = '<div style="background:#fff9ec;border:1px solid #e8d5a8;color:#8a6d1f;padding:9px 12px;'
      + 'border-radius:8px;font-size:13px;">' + (messages || ['导入失败']).map(function (m) {
        return '<div>' + esc(m) + '</div>';
      }).join('') + '</div>';
  }
  function resetImportView() {
    state.parsed = null;
    var box = q('[data-bone-errors]');
    if (box) box.innerHTML = '';
    // ★ 复位「确认导入」按钮，避免上一次导入成功后残留「导入中…」+disabled
    var submit = q('[data-bone-submit]');
    if (submit) { submit.disabled = false; submit.textContent = '确认导入'; }
    setDialogMode(state.total ? 'data' : 'empty');
  }
  function dataMap(v) {
    try { return JSON.parse(v.dataJson || '{}'); } catch (e) { return {}; }
  }

  function ensureHeaders(cb) {
    if (state.headers.length) { cb(); return; }
    fetch(api('listBoneHeaders'), { credentials: 'include' })
      .then(function (r) { return r.json(); })
      .then(function (res) {
        var d = res && res.data ? res.data : res;
        state.headers = d.headers || [];
        cb();
      })
      .catch(function (e) { msg('加载表头失败：' + e.message, 5); cb(); });
  }

  function loadPage(cb) {
    var url = api('listBonePage') + '?relicCode=' + encodeURIComponent(state.relicCode)
      + '&pageNum=' + state.pageNum + '&pageSize=' + state.pageSize;
    fetch(url, { credentials: 'include' })
      .then(function (r) { return r.json(); })
      .then(function (res) {
        var d = res && res.data ? res.data : res;
        state.rows = d.list || []; state.total = d.total || 0; state.pages = d.pages || 0;
        if (cb) cb();
        render();
        setDialogMode(state.total ? 'data' : 'empty');
      })
      .catch(function (e) { msg('加载兽骨数据失败：' + e.message, 5); });
  }

  function render() {
    var root = state.dialogRoot;
    if (!root) return;
    var wrap = root.querySelector('[data-bone-grid]');
    if (!wrap) return;
    var hs = state.headers;
    var html = '<table class="nc-bone-table"><thead><tr><th class="nc-bone-idx">#</th>';
    hs.forEach(function (h) { html += '<th title="' + esc(h.label) + '">' + esc(h.label) + '</th>'; });
    html += '<th>操作</th></tr></thead><tbody>';
    if (!state.rows.length) {
      html += '<tr><td colspan="' + (hs.length + 2) + '" class="nc-art-empty">暂无兽骨记录，可点击「导入文件」开始录入</td></tr>';
    } else {
      state.rows.forEach(function (v, i) {
        var m = dataMap(v);
        html += '<tr data-bone-row="' + esc(v.dbId) + '">';
        html += '<td class="nc-bone-idx">' + ((state.pageNum - 1) * state.pageSize + i + 1) + '</td>';
        hs.forEach(function (h) {
          var val = m[h.key] || '';
          var ed = state.canEdit ? ' data-bone-edit="1"' : '';
          html += '<td data-bone-col="' + esc(h.key) + '" data-bone-val="' + esc(val) + '"' + ed + '>' + esc(val) + '</td>';
        });
        html += '<td class="nc-art-op">' + (state.canEdit
          ? '<button type="button" class="nc-btn nc-btn-default nc-art-del" data-bone-del="' + esc(v.dbId) + '">删除</button>' : '') + '</td>';
        html += '</tr>';
      });
    }
    html += '</tbody></table>';
    wrap.innerHTML = html;
    var info = root.querySelector('[data-bone-pageinfo]');
    if (info) info.textContent = '共 ' + state.total + ' 条 / 第 ' + state.pageNum + ' 页 / 共 ' + state.pages + ' 页';
    var prev = root.querySelector('[data-bone-prev]');
    var next = root.querySelector('[data-bone-next]');
    if (prev) prev.disabled = state.pageNum <= 1;
    if (next) next.disabled = state.pageNum >= state.pages;
  }

  function bindCellEdit() {
    document.addEventListener('click', function (e) {
      var td = e.target && e.target.closest ? e.target.closest('td[data-bone-edit]') : null;
      if (!td || td.querySelector('input')) return;
      var val = td.getAttribute('data-bone-val') || '';
      td.innerHTML = '<input type="text" class="nc-art-input" value="' + esc(val) + '">';
      var input = td.querySelector('input'); input.focus(); input.select();
    });
    document.addEventListener('keydown', function (e) {
      if (!e.target || !e.target.classList || !e.target.classList.contains('nc-art-input')) return;
      if (e.key === 'Enter') { e.preventDefault(); commitCell(e.target); }
      else if (e.key === 'Escape') { render(); }
    });
    document.addEventListener('focusout', function (e) {
      if (!e.target || !e.target.classList || !e.target.classList.contains('nc-art-input')) return;
      commitCell(e.target);
    });
    document.addEventListener('click', function (e) {
      var btn = e.target && e.target.closest ? e.target.closest('[data-bone-del]') : null;
      if (!btn) return;
      e.preventDefault(); e.stopPropagation();
      var dbId = btn.getAttribute('data-bone-del');
      // 用 layer.confirm（异步、不阻塞主线程），避免原生 confirm 在弹层中表现为「页面卡死」
      if (!global.layer || !global.layer.confirm) {
        if (!global.confirm || !global.confirm('确定删除这条兽骨记录？')) return;
        doDeleteBone(dbId);
        return;
      }
      global.layer.confirm('确定删除这条兽骨记录？', { title: '删除兽骨记录', btn: ['确定删除', '取消'] }, function (idx) {
        // layui confirm 回调 idx 是弹层索引（>=1），非按钮索引；点确定即执行删除
        if (global.layer) global.layer.close(idx);
        doDeleteBone(dbId);
      });
    });
  }

  /** 执行删除兽骨记录（供 layer.confirm 回调调用） */
  function doDeleteBone(dbId) {
    fetch(api('deleteBone') + '?dbId=' + encodeURIComponent(dbId), { method: 'POST', credentials: 'include' })
      .then(function (r) { return r.text(); })
      .then(function () { msg('已删除', 1); loadPage(); })
      .catch(function (err) { msg('删除失败：' + err.message, 5); });
  }

  function commitCell(input) {
    var td = input.parentNode;
    var tr = td.closest('tr');
    if (!tr || !td.getAttribute('data-bone-col')) { render(); return; }
    var col = td.getAttribute('data-bone-col');
    var newVal = input.value;
    var oldVal = td.getAttribute('data-bone-val') || '';
    if (newVal === oldVal) { render(); return; }
    var dbId = tr.getAttribute('data-bone-row');
    var url = api('updateBoneCell') + '?dbId=' + encodeURIComponent(dbId)
      + '&colKey=' + encodeURIComponent(col) + '&colValue=' + encodeURIComponent(newVal);
    fetch(url, { method: 'POST', credentials: 'include' })
      .then(function (r) { return r.text(); })
      .then(function () { msg('已保存', 1); loadPage(); })
      .catch(function (e) { msg('保存失败：' + e.message, 5); render(); });
  }

  /* ---------- 导入（三态：数据 / 空态 / 解析预览） ---------- */
  /** 用户选完文件后：有旧数据时提示覆盖，确认后以 replace 模式导入；取消则中止本次导入 */
  function prepareImportMode() {
    // ★ 导入即覆盖：每次导入都先删除旧数据，只保留最终那一份，不再弹确认框
    //   （原先用原生 window.confirm 同步阻塞主线程，在弹层上下文中会表现为「页面卡死」）
    state.importMode = 'replace';
    return true;
  }

  function importDocxFile() {
    if (!state.canEdit) { msg('只读模式：不可导入', 0); return; }
    if (!state.relicCode) { msg('请先加载遗迹详情后再导入', 0); return; }
    var input = document.createElement('input');
    input.type = 'file'; input.accept = '.xlsx,.xls';
    input.style.display = 'none';
    document.body.appendChild(input);
    input.onchange = function () {
      var file = input.files && input.files[0];
      if (input.parentNode) input.parentNode.removeChild(input);
      if (!file) return;
      if (!prepareImportMode()) return;
      var fd = new FormData();
      fd.append('relicCode', state.relicCode); fd.append('file', file);
      showImportError(['正在解析 Excel 表格，请稍候…']);
      fetch(api('importBoneExcel'), { method: 'POST', credentials: 'include', body: fd })
        .then(function (r) { return r.json(); })
        .then(function (res) {
          if (res && res.code && res.code !== '00000') { showImportError([res.message || '导入失败']); return; }
          var d = res && res.data ? res.data : res;
          state.parsed = d;
          renderPreview();
        })
        .catch(function (e) { showImportError(['导入失败：' + e.message]); });
    };
    input.click();
  }

  function renderPreview() {
    var box = q('[data-bone-preview]');
    if (!box) return;
    var items = state.parsed && state.parsed.items ? state.parsed.items : [];
    var m0 = items.length ? dataMap(items[0]) : {};
    var html = '<div class="nc-art-meta">解析出 ' + items.length + ' 条兽骨记录（遗址：' + esc(m0.A || '') + '　探方：' + esc(m0.B || '') + '　单位：' + esc(m0.C || '') + '）</div>';
    html += '<table class="nc-art-table"><thead><tr><th>行号</th><th>遗址</th><th>探方</th><th>单位</th><th>年代</th><th>种属</th><th>骨骼名称</th><th>数量</th><th>重量(g)</th></tr></thead><tbody>';
    items.slice(0, 50).forEach(function (v) {
      var m = dataMap(v);
      html += '<tr><td>' + esc(v.rowNo) + '</td><td>' + esc(m.A || '') + '</td><td>' + esc(m.B || '')
        + '</td><td>' + esc(m.C || '') + '</td><td>' + esc(m.D || '') + '</td><td>' + esc(m.E || '')
        + '</td><td>' + esc(m.F || '') + '</td><td>' + esc(m.I || '') + '</td><td>' + esc(m.S || '') + '</td></tr>';
    });
    html += '</tbody></table>';
    if (items.length > 50) html += '<div class="nc-art-meta">（仅预览前 50 条，共 ' + items.length + ' 条）</div>';
    box.innerHTML = html;
    var errBox = q('[data-bone-errors]');
    if (errBox) errBox.innerHTML = '';
    setDialogMode('preview');
  }

  function closeImport() {
    state.parsed = null;
    resetImportView();
  }
  function submitImport() {
    if (!state.parsed || !state.parsed.items || !state.parsed.items.length) { msg('没有可导入的数据', 0); return; }
    var mode = state.importMode || 'append';
    var btn = q('[data-bone-submit]');
    if (btn) { btn.disabled = true; btn.textContent = '导入中…'; }
    fetch(api('addBoneBatch') + '?relicCode=' + encodeURIComponent(state.relicCode)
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
      .catch(function (e) {
        if (btn) { btn.disabled = false; btn.textContent = '确认导入'; }
        msg('导入失败：' + e.message, 5);
      });
  }

  function downloadByIframe(url) {
    var iframe = document.createElement('iframe');
    iframe.style.display = 'none'; iframe.src = url;
    document.body.appendChild(iframe);
    setTimeout(function () { if (iframe.parentNode) iframe.parentNode.removeChild(iframe); }, 3000);
  }
  function downloadStat() {
    downloadByIframe(api('downloadBoneStat') + '?relicCode=' + encodeURIComponent(state.relicCode));
  }

  function openDialog() {
    var tpl = $('bone-dialog-tpl');
    if (!tpl) { msg('兽骨鉴定表对话框模板缺失', 5); return; }
    var clone = tpl.content.cloneNode(true);
    var wrap = document.createElement('div'); wrap.appendChild(clone);
    var modal = wrap.firstElementChild;
    modal.id = 'bone-dialog-active'; modal.style.display = 'flex';
    document.body.appendChild(modal);
    state.dialogRoot = modal;

    // 绑定按钮（与陶片重量统计表一致：导入文件 / 下载统计表 / 右上角关闭 / 确认导入）
    modal.querySelector('[data-bone-import]').onclick = importDocxFile;
    modal.querySelector('[data-bone-dl-stat]').onclick = downloadStat;
    modal.querySelector('[data-bone-prev]').onclick = function () { if (state.pageNum > 1) { state.pageNum--; loadPage(); } };
    modal.querySelector('[data-bone-next]').onclick = function () { if (state.pageNum < state.pages) { state.pageNum++; loadPage(); } };
    modal.querySelector('[data-bone-submit]').onclick = submitImport;
    modal.querySelector('[data-bone-close]').onclick = closeDialog;
    modal.querySelector('[data-bone-relic]').textContent = state.relicCode;

    state.pageNum = 1;
    resetImportView();
    ensureHeaders(function () { loadPage(); });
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

  global.RelicBone = {
    init: init, refresh: refresh, setEditable: setEditable,
    openDialog: openDialog, closeDialog: closeDialog,
    importDocxFile: importDocxFile, closeImport: closeImport, submitImport: submitImport,
downloadWordStat: downloadStat
  };
})(typeof window !== 'undefined' ? window : this);
