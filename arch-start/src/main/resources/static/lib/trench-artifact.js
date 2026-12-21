/**
 * 出土器物登记表 —— 遗迹编辑页前端模块
 *
 * 职责：
 *   ① 分页表格（每页默认20条）渲染行式器物清单
 *   ② 行内编辑：点击单元格编辑，失焦/回车即存；支持新增行、删除行
 *   ③ Word(.doc/.docx) 导入：上传 → 后端解析 → 预览 → 批量替换/追加
 *   ④ 下载 Word 模板 / 数据文档（按附件版式分页）
 *
 * 依赖：layerui 的 layer（可选）；全局代理函数由 relic-edit.html 提供。
 */
(function (global) {
  'use strict';

  var PAGE_SIZE = 20;
  var COLS = ['itemNo', 'category', 'itemName', 'quantity', 'condition', 'layerName', 'era', 'inspector', 'remark'];
  var COL_LABELS = ['编号', '类别', '器物名称', '数量', '现状', '层次', '时代', '验收人', '备注'];

  var state = {
    trenchCode: '',
    canEdit: false,
    pageNum: 1,
    pageSize: PAGE_SIZE,
    total: 0,
    pages: 0,
    rows: [],
    parsed: null,          // 导入预览数据
    importMode: 'append',  // 文件导入模式：append（无数据）/replace（确认覆盖旧数据）
    meta: { location: '', excavator: '', excavDate: '' },
    dialogRoot: null
  };

  function $(id) { return document.getElementById(id); }
  function esc(s) {
    return String(s === null || s === undefined ? '' : s).replace(/[&<>"']/g, function (c) {
      return ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c];
    });
  }
  function api(path) { return '/ncyz/trench/' + path; }
  function msg(text, icon) {
    if (global.layer && global.layer.msg) global.layer.msg(text, { icon: icon === undefined ? 0 : icon });
    else console.log(text);
  }
  function q(sel) { return state.dialogRoot ? state.dialogRoot.querySelector(sel) : null; }

  /* ---------- 弹窗三态（与陶片重量统计表一致）----------
     data：分页清单 / empty：无数据空态 / preview：导入解析预览 */
  function setDialogMode(mode) {
    var empty = q('[data-art-empty]');
    var data = q('[data-art-data]');
    var preview = q('[data-art-preview-wrap]');
    var submit = q('[data-art-submit]');
    var importBtn = q('[data-art-import]');
    var addBtn = q('[data-art-add]');
    var tip = q('[data-art-tip]');

    if (empty) empty.style.display = mode === 'empty' ? 'block' : 'none';
    if (data) data.style.display = mode === 'data' ? 'flex' : 'none';
    if (preview) preview.style.display = mode === 'preview' ? 'block' : 'none';
    if (submit) submit.style.display = mode === 'preview' ? 'inline-flex' : 'none';
    if (addBtn) addBtn.style.display = mode === 'preview' ? 'none' : 'inline-flex';

    if (tip) {
      if (mode === 'empty') tip.textContent = '尚未录入数据';
      else if (mode === 'data') tip.textContent = '共 ' + state.total + ' 条记录，可直接编辑单元格';
      else tip.textContent = '解析结果预览，确认后写入';
    }
    updateDownloadButtons(mode === 'preview');
  }
  function updateDownloadButtons(preview) {
    var importBtn = q('[data-art-import]');
    var statBtn = q('[data-art-dl-stat]');
    var hasData = state.total > 0;
    if (importBtn) importBtn.style.display = preview ? 'none' : 'inline-flex';
    if (statBtn) statBtn.style.display = (preview || !hasData) ? 'none' : 'inline-flex';
  }
  function showImportError(messages) {
    var box = q('[data-art-errors]');
    if (!box) return;
    box.innerHTML = '<div style="background:#fff9ec;border:1px solid #e8d5a8;color:#8a6d1f;padding:9px 12px;'
      + 'border-radius:8px;font-size:13px;">' + (messages || ['导入失败']).map(function (m) {
        return '<div>' + esc(m) + '</div>';
      }).join('') + '</div>';
  }
  function resetImportView() {
    state.parsed = null;
    var box = q('[data-art-errors]');
    if (box) box.innerHTML = '';
    // ★ 复位「确认导入」按钮，避免上一次导入成功后残留「导入中…」+disabled
    var submit = q('[data-art-submit]');
    if (submit) { submit.disabled = false; submit.textContent = '确认导入'; }
    setDialogMode(state.total ? 'data' : 'empty');
  }

  /* ---------- 数据加载 ---------- */
  function loadPage(cb) {
    var url = api('listArtifactPage') + '?trenchCode=' + encodeURIComponent(state.trenchCode)
      + '&pageNum=' + state.pageNum + '&pageSize=' + state.pageSize;
    fetch(url, { credentials: 'include' })
      .then(function (r) { return r.json(); })
      .then(function (res) {
        var d = res && res.data ? res.data : res;
        state.rows = d.list || [];
        state.total = d.total || 0;
        state.pages = d.pages || 0;
        if (cb) cb();
        render();
        setDialogMode(state.total ? 'data' : 'empty');
      })
      .catch(function (e) { msg('加载器物数据失败：' + e.message, 5); });
  }

  /* ---------- 渲染分页表格 ---------- */
  function render() {
    var root = state.dialogRoot;
    if (!root) return;
    var tbody = root.querySelector('[data-art-tbody]');
    if (!tbody) return;
    var html = '';
    if (!state.rows.length) {
      html = '<tr><td colspan="' + (COLS.length + 2) + '" class="nc-art-empty">暂无器物记录，可点击「导入文件」或「新增一行」开始录入</td></tr>';
    } else {
      state.rows.forEach(function (v, i) {
        html += '<tr data-art-row="' + esc(v.dbId) + '">';
        html += '<td class="nc-art-idx">' + ((state.pageNum - 1) * state.pageSize + i + 1) + '</td>';
        COLS.forEach(function (k) {
          var val = v[k] === null || v[k] === undefined ? '' : v[k];
          var editable = state.canEdit ? ' data-art-edit="1"' : '';
          html += '<td data-art-col="' + k + '" data-art-val="' + esc(val) + '"' + editable + '>' + esc(val) + '</td>';
        });
        html += '<td class="nc-art-op">' + (state.canEdit
          ? '<button type="button" class="nc-btn nc-btn-default nc-art-del" data-art-del="' + esc(v.dbId) + '">删除</button>' : '') + '</td>';
        html += '</tr>';
      });
    }
    tbody.innerHTML = html;

    // 分页信息
    var info = root.querySelector('[data-art-pageinfo]');
    if (info) info.textContent = '共 ' + state.total + ' 条 / 第 ' + state.pageNum + ' 页 / 共 ' + state.pages + ' 页';
    var prev = root.querySelector('[data-art-prev]');
    var next = root.querySelector('[data-art-next]');
    if (prev) prev.disabled = state.pageNum <= 1;
    if (next) next.disabled = state.pageNum >= state.pages;
  }

  /* ---------- 单元格编辑（事件委托，document 级，弹层是模板副本） ---------- */
  function bindCellEdit() {
    document.addEventListener('click', function (e) {
      var td = e.target && e.target.closest ? e.target.closest('td[data-art-edit]') : null;
      if (!td || td.querySelector('input')) return;
      var val = td.getAttribute('data-art-val') || '';
      td.innerHTML = '<input type="text" class="nc-art-input" value="' + esc(val) + '">';
      var input = td.querySelector('input');
      input.focus(); input.select();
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
    // 删除行
    document.addEventListener('click', function (e) {
      var btn = e.target && e.target.closest ? e.target.closest('[data-art-del]') : null;
      if (!btn) return;
      e.preventDefault(); e.stopPropagation();
      var dbId = btn.getAttribute('data-art-del');
      // 用 layer.confirm（异步、不阻塞主线程），避免原生 confirm 在弹层中表现为「页面卡死」
      if (!global.layer || !global.layer.confirm) {
        if (!global.confirm || !global.confirm('确定删除这条器物记录？')) return;
        doDeleteArtifact(dbId);
        return;
      }
      global.layer.confirm('确定删除这条器物记录？', { title: '删除器物记录', btn: ['确定删除', '取消'] }, function (idx) {
        // layui confirm 回调 idx 是弹层索引（>=1），非按钮索引；点确定即执行删除
        if (global.layer) global.layer.close(idx);
        doDeleteArtifact(dbId);
      });
    });
  }

  /** 执行删除器物记录（供 layer.confirm 回调调用） */
  function doDeleteArtifact(dbId) {
    fetch(api('deleteArtifact') + '?dbId=' + encodeURIComponent(dbId), { method: 'POST', credentials: 'include' })
      .then(function (r) { return r.text(); })
      .then(function () { msg('已删除', 1); loadPage(); })
      .catch(function (err) { msg('删除失败：' + err.message, 5); });
  }

  function commitCell(input) {
    // 回车提交与紧随其后的 focusout 只放行一次，避免重复请求
    if (input.dataset && input.dataset.artCommitted) return;
    if (input.dataset) input.dataset.artCommitted = '1';

    var td = input.parentNode;
    var tr = td && td.closest ? td.closest('tr') : null;
    if (!tr || !td.getAttribute('data-art-col')) { render(); return; }
    var col = td.getAttribute('data-art-col');
    var newVal = input.value;
    var oldVal = td.getAttribute('data-art-val') || '';
    if (newVal === oldVal) { render(); return; }
    var dbId = tr.getAttribute('data-art-row');

    // 后端 addArtifact 对已有 dbId 执行整行 UPDATE，必须携带完整行数据，
    // 否则未提交的字段会被置为 null（ITEM_NO 非空约束会直接报错）。
    var payload = { dbId: dbId, trenchCode: state.trenchCode };
    var row = null;
    for (var i = 0; i < state.rows.length; i++) {
      if (state.rows[i].dbId === dbId) { row = state.rows[i]; break; }
    }
    COLS.forEach(function (k) { payload[k] = row ? row[k] : null; });
    payload[col] = (col === 'itemNo' || col === 'quantity') ? (parseInt(newVal, 10) || 0) : newVal;

    fetch(api('addArtifact'), {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json;charset=UTF-8' },
      body: JSON.stringify(payload)
    })
      .then(function (r) { return r.json(); })
      .then(function (res) {
        // 业务失败时 HTTP 仍为 200，必须按 code 判断，不能只看网络状态
        if (res && res.code && res.code !== '00000') {
          throw new Error(res.message || '保存失败');
        }
        msg('已保存', 1);
        loadPage();
      })
      .catch(function (e) { msg('保存失败：' + e.message, 5); render(); });
  }

  /* ---------- 新增行 ---------- */
  function addRow() {
    if (!state.canEdit) { msg('只读模式：不可新增', 0); return; }
    var maxNo = 0;
    state.rows.forEach(function (v) { if ((v.itemNo || 0) > maxNo) maxNo = v.itemNo; });
    var payload = {
      trenchCode: state.trenchCode,
      itemNo: maxNo + 1,
      category: '', itemName: '', quantity: 1,
      condition: '', layerName: '', era: '', inspector: '', remark: '',
      sortNo: state.total
    };
    fetch(api('addArtifact'), {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json;charset=UTF-8' },
      body: JSON.stringify(payload)
    })
      .then(function (r) { return r.text(); })
      .then(function () { msg('已新增一行', 1); state.pageNum = state.pages + 1; loadPage(); })
      .catch(function (e) { msg('新增失败：' + e.message, 5); });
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
    if (!state.trenchCode) { msg('请先加载探方详情后再导入', 0); return; }
    var input = document.createElement('input');
    input.type = 'file';
    input.accept = '.doc,.docx';
    input.style.display = 'none';
    document.body.appendChild(input);
    input.onchange = function () {
      var file = input.files && input.files[0];
      if (input.parentNode) input.parentNode.removeChild(input);
      if (!file) return;
      if (!prepareImportMode()) return;
      var fd = new FormData();
      fd.append('trenchCode', state.trenchCode);
      fd.append('file', file);
      showImportError(['正在解析文档中的表格，请稍候…']);
      fetch(api('importArtifactDoc'), { method: 'POST', credentials: 'include', body: fd })
        .then(function (r) { return r.json(); })
        .then(function (res) {
          if (res && res.code && res.code !== '00000') { showImportError([res.message || '导入失败']); return; }
          var d = res && res.data ? res.data : res;
          state.parsed = d;
          state.meta.location = d.location || '';
          state.meta.excavator = d.excavator || '';
          state.meta.excavDate = d.excavDate || '';
          renderPreview();
        })
        .catch(function (e) { showImportError(['导入失败：' + e.message]); });
    };
    input.click();
  }

  function renderPreview() {
    var box = q('[data-art-preview]');
    if (!box) return;
    var items = state.parsed && state.parsed.items ? state.parsed.items : [];
    var html = '<div class="nc-art-meta">发掘地点：' + esc(state.meta.location)
      + '　发掘者：' + esc(state.meta.excavator) + '　发掘日期：' + esc(state.meta.excavDate)
      + '　共 ' + items.length + ' 条</div>';
    html += '<table class="nc-art-table"><thead><tr><th>编号</th><th>类别</th><th>器物名称</th><th>数量</th><th>现状</th><th>层次</th><th>时代</th><th>验收人</th><th>备注</th></tr></thead><tbody>';
    items.slice(0, 50).forEach(function (v) {
      html += '<tr><td>' + esc(v.itemNo) + '</td><td>' + esc(v.category) + '</td><td>' + esc(v.itemName)
        + '</td><td>' + esc(v.quantity) + '</td><td>' + esc(v.condition) + '</td><td>' + esc(v.layerName)
        + '</td><td>' + esc(v.era) + '</td><td>' + esc(v.inspector) + '</td><td>' + esc(v.remark) + '</td></tr>';
    });
    html += '</tbody></table>';
    if (items.length > 50) html += '<div class="nc-art-meta">（仅预览前 50 条，共 ' + items.length + ' 条）</div>';
    box.innerHTML = html;
    var errBox = q('[data-art-errors]');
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
    var btn = q('[data-art-submit]');
    if (btn) { btn.disabled = true; btn.textContent = '导入中…'; }
    fetch(api('addArtifactBatch') + '?trenchCode=' + encodeURIComponent(state.trenchCode)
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
        if (global.fetchTrenchDetail) global.fetchTrenchDetail();
      })
      .catch(function (e) {
        if (btn) { btn.disabled = false; btn.textContent = '确认导入'; }
        msg('导入失败：' + e.message, 5);
      });
  }

  /* ---------- 下载 ---------- */
  function downloadByIframe(url) {
    var iframe = document.createElement('iframe');
    iframe.style.display = 'none';
    iframe.src = url;
    document.body.appendChild(iframe);
    setTimeout(function () { if (iframe.parentNode) iframe.parentNode.removeChild(iframe); }, 3000);
  }
  function downloadStat() {
    downloadByIframe(api('downloadArtifactStat')
      + '?trenchCode=' + encodeURIComponent(state.trenchCode)
      + '&location=' + encodeURIComponent(state.meta.location)
      + '&excavator=' + encodeURIComponent(state.meta.excavator)
      + '&excavDate=' + encodeURIComponent(state.meta.excavDate));
  }

  /* ---------- 对话框 ---------- */
  function openDialog() {
    var tpl = $('art-dialog-tpl');
    if (!tpl) { msg('出土器物登记表对话框模板缺失', 5); return; }
    var clone = tpl.content.cloneNode(true);
    var wrap = document.createElement('div');
    wrap.appendChild(clone);
    var modal = wrap.firstElementChild;
    modal.id = 'art-dialog-active';
    modal.style.display = 'flex';
    document.body.appendChild(modal);
    state.dialogRoot = modal;

    // 绑定按钮（与陶片重量统计表一致：导入文件 / 下载统计表 / 右上角关闭 / 确认导入）
    modal.querySelector('[data-art-add]').onclick = addRow;
    modal.querySelector('[data-art-import]').onclick = importDocxFile;
    modal.querySelector('[data-art-dl-stat]').onclick = downloadStat;
    modal.querySelector('[data-art-prev]').onclick = function () { if (state.pageNum > 1) { state.pageNum--; loadPage(); } };
    modal.querySelector('[data-art-next]').onclick = function () { if (state.pageNum < state.pages) { state.pageNum++; loadPage(); } };
    modal.querySelector('[data-art-submit]').onclick = submitImport;
    modal.querySelector('[data-art-close]').onclick = closeDialog;
    modal.querySelector('[data-art-relic]').textContent = state.trenchCode;

    state.pageNum = 1;
    resetImportView();
    loadPage();
  }
  function closeDialog() {
    if (state.dialogRoot && state.dialogRoot.parentNode) state.dialogRoot.parentNode.removeChild(state.dialogRoot);
    state.dialogRoot = null;
  }

  function setEditable(editable) { state.canEdit = !!editable; }

  function refresh(opts) {
    opts = opts || {};
    if (opts.trenchCode !== undefined) state.trenchCode = opts.trenchCode || '';
    if (opts.canEdit !== undefined) state.canEdit = !!opts.canEdit;
  }

  var bound = false;
  function init() {
    if (bound) return;
    bound = true;
    bindCellEdit();
  }

  global.TrenchArtifact = {
    init: init,
    refresh: refresh,
    setEditable: setEditable,
    openDialog: openDialog,
    closeDialog: closeDialog,
    importDocxFile: importDocxFile,
    closeImport: closeImport,
    submitImport: submitImport,
    downloadWordStat: downloadStat
  };
})(typeof window !== 'undefined' ? window : this);
