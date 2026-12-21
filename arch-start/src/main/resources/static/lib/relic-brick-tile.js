/**
 * 瓦片/砖块统计表 —— 遗迹编辑页前端模块（配置驱动，一套代码服务两张表）
 *
 * statType=1 瓦片：列=类型分组 | 纹饰(行) | 泥质红陶 | 泥质灰陶 | 合计 | 百分比
 * statType=2 砖块：列=类型(行) | 残块数量 | 百分比
 *
 * 功能：① 文档导入解析（行/纹饰按文档实际内容生成）② 行清单驱动渲染 ③ 单元格直接编辑
 *       ④ 行增删 ⑤ 层位切换 ⑥ 下载统计表 Word
 */
(function (global) {
  'use strict';

  // 列定义
  var CONFIG = {
    1: {
      title: '瓦片统计表', unit: '个',
      types: [{ code: 1, name: '泥质红陶' }, { code: 2, name: '泥质灰陶' }],
      hasGroup: true,
      prefix: 'bt1',
      dialogId: 'bt1-dialog'
    },
    2: {
      title: '砖块统计表', unit: '个',
      types: [{ code: 1, name: '残块数量' }],
      hasGroup: false,
      prefix: 'bt2',
      dialogId: 'bt2-dialog'
    }
  };

  // 每个 statType 独立状态
  var states = {
    1: newState(),
    2: newState()
  };
  function newState() {
    return {
      relicCode: '', layerName: '', layers: [], canEdit: false,
      rows: [],        // 数据格 [{dbId,groupName,rowName,clayType,pieceCount}]
      rowRows: [],     // 行清单 [{groupName,rowName,sortNo}]
      parsed: null, dialogRoot: null, importMode: 'replace', submitting: false
    };
  }

  function esc(s) {
    return String(s === null || s === undefined ? '' : s)
      .replace(/[&<>"']/g, function (c) {
        return ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c];
      });
  }
  function $(id) { return document.getElementById(id); }
  function q(st, id) {
    var root = st.dialogRoot;
    if (root) { var el = root.querySelector('#' + id); if (el) return el; }
    return document.getElementById(id);
  }
  function fmtNum(n) {
    if (n === null || n === undefined || n === '') return '';
    var v = Number(n);
    if (!isFinite(v)) return '';
    if (Math.abs(v - Math.round(v)) < 1e-9) return String(Math.round(v));
    return String(Math.round(v * 1000) / 1000);
  }
  function fmtSum(n) { var s = fmtNum(n); return s === '0' ? '' : s; }
  function fmtPct(v) {
    if (v === null || v === undefined || !isFinite(v)) return '';
    var s = (Math.round(v * 10000) / 100);
    if (s === 0) return '';
    return s + '%';
  }
  function norm(s) { return s === null || s === undefined ? '' : String(s).trim(); }
  function cellKey(g, r, c) { return norm(g) + '|' + norm(r) + '|' + c; }

  /* ---------------- 数据加载 ---------------- */
  function loadLayers(st, statType, cb) {
    if (!st.relicCode) { st.layers = []; if (cb) cb(); return; }
    fetch('/ncyz/relic/listBrickTileLayers?relicCode=' + encodeURIComponent(st.relicCode)
      + '&statType=' + statType, { credentials: 'include' })
      .then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); })
      .then(function (res) {
        var data = (res && res.data) || [];
        st.layers = data.filter(function (l) { return /^\d+$/.test(String(l)); });
        if (cb) cb();
      }).catch(function () { st.layers = []; if (cb) cb(); });
  }

  function loadRowsData(st, statType, cb) {
    if (!st.relicCode) { st.rowRows = []; st.rows = []; if (cb) cb(); return; }
    var base = '/ncyz/relic/listBrickTile?relicCode=' + encodeURIComponent(st.relicCode)
      + '&layerName=' + encodeURIComponent(st.layerName || '') + '&statType=' + statType;
    Promise.all([
      fetch(base, { credentials: 'include' }).then(function (r) { return r.json(); }),
      fetch(base.replace('/listBrickTile?', '/listBrickTileRows?'), { credentials: 'include' }).then(function (r) { return r.json(); })
    ]).then(function (arr) {
      st.rows = (arr[0] && arr[0].data) || [];
      st.rowRows = (arr[1] && arr[1].data) || [];
      if (cb) cb();
    }).catch(function (e) {
      st.rows = []; st.rowRows = [];
      if (global.layer) global.layer.msg('加载统计数据失败：' + e.message, { icon: 2 });
      if (cb) cb();
    });
  }

  function fillLayerOptions(st, cfg) {
    var sel = q(st, cfg.prefix + '-layer-select');
    if (!sel) return;
    var cur = st.layerName || '';
    sel.innerHTML = '';
    st.layers.forEach(function (l) {
      var o = document.createElement('option');
      o.value = l; o.textContent = l; sel.appendChild(o);
    });
    // ★ 仅在确有已录入层位时才补当前层位，避免无数据时把开口层位 cur 补成空下拉框的一项
    if (st.layers.length > 0 && cur && st.layers.indexOf(cur) < 0) {
      var extra = document.createElement('option');
      extra.value = cur; extra.textContent = cur; sel.appendChild(extra);
    }
    sel.value = cur;
    // ★ 是否显示层位选择只取决于后端已录入层位列表，绝不受遗迹开口层位 cur 影响
    var hasStat = st.layers.length > 0;
    sel.style.display = hasStat ? '' : 'none';
    var layerLbl = sel.parentNode ? sel.parentNode.querySelector('label.nc-layer-label') : null;
    if (layerLbl) layerLbl.style.display = hasStat ? '' : 'none';
  }

  /* ---------------- 渲染 ---------------- */
  function render(st, statType) {
    var cfg = CONFIG[statType];
    var host = q(st, cfg.prefix + '-content');
    if (!host) return;
    var relicEl = q(st, cfg.prefix + '-dialog-relic');
    if (relicEl) relicEl.textContent = st.relicCode || '';
    var sel = q(st, cfg.prefix + '-layer-select');
    if (sel) sel.value = st.layerName || '';

    // 建立 行键 -> 显示行 列表（行清单优先，数据中出现但清单没有的追加）
    var displayRows = [];
    var seen = {};
    st.rowRows.forEach(function (r) {
      var g = norm(r.groupName), n = norm(r.rowName);
      if (!n) return;
      var k = g + '|' + n;
      if (!seen[k]) { seen[k] = 1; displayRows.push({ groupName: g, rowName: n }); }
    });
    st.rows.forEach(function (r) {
      var g = norm(r.groupName), n = norm(r.rowName);
      if (!n) return;
      var k = g + '|' + n;
      if (!seen[k]) { seen[k] = 1; displayRows.push({ groupName: g, rowName: n }); }
    });

    var index = {};
    st.rows.forEach(function (r) { index[cellKey(r.groupName, r.rowName, r.clayType)] = r; });

    var grand = 0, colSum = {};
    cfg.types.forEach(function (t) { colSum[t.code] = 0; });
    displayRows.forEach(function (dr) {
      cfg.types.forEach(function (t) {
        var rec = index[cellKey(dr.groupName, dr.rowName, t.code)];
        if (rec && rec.pieceCount !== null && rec.pieceCount !== undefined) {
          var v = Number(rec.pieceCount);
          if (isFinite(v)) { colSum[t.code] += v; grand += v; }
        }
      });
    });

    if (!displayRows.length) {
      host.innerHTML = '';
      setDialogMode(st, cfg, 'empty');
      fitDialogSize(st, cfg);
      return;
    }

    var html = '<div class="nc-pc-wrap"><table class="nc-pc-table bt-table" data-stat-type="' + statType + '"><thead><tr>';
    if (cfg.hasGroup) html += '<th>类型</th>';
    html += '<th>' + (statType === 1 ? '纹饰' : '类型') + '</th>';
    cfg.types.forEach(function (t) { html += '<th>' + esc(t.name) + '</th>'; });
    html += '<th>合计（' + cfg.unit + '）</th><th>百分比（%）</th>';
    if (st.canEdit) html += '<th>操作</th>';
    html += '</tr></thead><tbody>';

    displayRows.forEach(function (dr) {
      html += '<tr>';
      if (cfg.hasGroup) html += '<td class="bt-group">' + esc(dr.groupName) + '</td>';
      html += '<td class="bt-rowname">' + esc(dr.rowName) + '</td>';
      var rowTotal = 0;
      cfg.types.forEach(function (t) {
        var rec = index[cellKey(dr.groupName, dr.rowName, t.code)];
        var v = rec ? rec.pieceCount : '';
        var vn = (v === '' || v === null || v === undefined) ? 0 : Number(v);
        if (isFinite(vn)) rowTotal += vn;
        html += '<td class="pc-cell"><input type="text" inputmode="decimal" data-group="' + esc(dr.groupName)
          + '" data-row="' + esc(dr.rowName) + '" data-clay="' + t.code
          + '" data-dbid="' + esc(rec ? rec.dbId || '' : '') + '" value="' + esc(fmtNum(v))
          + '"' + (st.canEdit ? '' : ' readonly') + '></td>';
      });
      html += '<td class="bt-total">' + esc(fmtSum(rowTotal)) + '</td>';
      html += '<td class="bt-pct">' + esc(grand ? fmtPct(rowTotal / grand) : '') + '</td>';
      if (st.canEdit) {
        html += '<td><button type="button" class="pc-row-del" title="删除该行" data-bt-del="1"'
          + ' data-group="' + esc(dr.groupName) + '" data-row="' + esc(dr.rowName) + '">'
          + '<iconify-icon icon="lucide:x"></iconify-icon></button></td>';
      }
      html += '</tr>';
    });

    // 合计行
    html += '<tr class="pc-sum"><td class="bt-sum-label" colspan="' + (cfg.hasGroup ? 2 : 1) + '">合计</td>';
    cfg.types.forEach(function (t) { html += '<td>' + esc(fmtSum(colSum[t.code])) + '</td>'; });
    html += '<td class="bt-total">' + esc(fmtSum(grand)) + '</td><td class="bt-pct"></td>';
    if (st.canEdit) html += '<td></td>';
    html += '</tr>';
    // 百分比行
    html += '<tr class="pc-sum"><td class="bt-sum-label" colspan="' + (cfg.hasGroup ? 2 : 1) + '">百分比（%）</td>';
    cfg.types.forEach(function (t) { html += '<td>' + esc(grand ? fmtPct(colSum[t.code] / grand) : '') + '</td>'; });
    html += '<td class="bt-total"></td><td class="bt-pct">' + (grand ? '100%' : '') + '</td>';
    if (st.canEdit) html += '<td></td>';
    html += '</tr>';
    html += '</tbody></table></div>';
    host.innerHTML = html;

    var foot = q(st, cfg.prefix + '-foot');
    if (foot) { foot.style.display = 'none'; }

    setDialogMode(st, cfg, 'data');
    fitDialogSize(st, cfg);
  }

  function setDialogMode(st, cfg, mode) {
    var emptyBox = q(st, cfg.prefix + '-empty');
    var content = q(st, cfg.prefix + '-content');
    var preview = q(st, cfg.prefix + '-preview-wrap');
    var submitBtn = q(st, cfg.prefix + '-submit-btn');
    var tip = q(st, cfg.prefix + '-dialog-tip');
    var pasteBtn = q(st, cfg.prefix + '-btn-paste');
    var statBtn = q(st, cfg.prefix + '-btn-dl-word-stat');
    if (emptyBox) emptyBox.style.display = mode === 'empty' ? 'block' : 'none';
    if (content) content.style.display = mode === 'data' ? 'block' : 'none';
    if (preview) preview.style.display = mode === 'preview' ? 'block' : 'none';
    if (submitBtn) submitBtn.style.display = mode === 'preview' ? 'inline-flex' : 'none';
    var hasData = st.rows.length > 0 || st.rowRows.length > 0;
    if (pasteBtn) pasteBtn.style.display = (mode === 'preview' || !st.canEdit) ? 'none' : 'inline-flex';
    if (statBtn) statBtn.style.display = (mode === 'preview' || !hasData) ? 'none' : 'inline-flex';
    if (tip) {
      if (mode === 'empty') tip.textContent = '尚未录入数据';
      else if (mode === 'data') tip.textContent = '共 ' + st.rowRows.length + ' 行，可直接编辑单元格';
      else tip.textContent = '解析结果预览，确认后写入';
    }
  }

  /**
   * 弹层尺寸自适应（与其他登记表 relic-pottery-*.js 完全一致）
   * <p>★ layui 的 layer.open({area:[w,'auto']}) 在内容渲染后不会重新计算高度，
   *   而 layer.style(idx,{area:[...]}) 里的 area 不是 CSS 属性、完全无效。
   *   因此手工控制：先解除 content 高度限制量出自然高度，装得下就完整铺开，
   *   装不下压到视口内让内容区自身滚动；同时重算 top/left 保持居中、避免溢出视口。</p>
   */
  function fitDialogSize(st, cfg) {
    var idx = st._layerIndex;
    if (idx === undefined || idx === null) return;
    var layero = document.getElementById('layui-layer' + idx);
    if (!layero) return;
    var content = layero.querySelector('.layui-layer-content');
    var title = layero.querySelector('.layui-layer-title');
    if (!content) return;

    var vw = global.innerWidth || document.documentElement.clientWidth || 1024;
    var vh = global.innerHeight || document.documentElement.clientHeight || 768;
    var hasData = st.rows.length > 0 || st.rowRows.length > 0 || !!st.parsed;

    // ---- 宽度：有数据用矩阵自然宽（表格 min-width 920），无数据用窄宽避免大片空白 ----
    var w = hasData ? Math.min(1020, vw - 40) : Math.min(560, vw - 40);
    w = Math.max(320, Math.min(w, vw - 24));
    layero.style.width = w + 'px';

    // ---- 高度：先解除限制，量出内容自然高度 ----
    content.style.height = 'auto';
    content.style.overflow = 'hidden';
    var natural = content.scrollHeight;
    var titleH = title ? title.offsetHeight : 50;
    var avail = Math.max(200, vh - titleH - 24);
    var fits = natural <= avail;
    var height = fits ? natural : avail;
    content.style.height = height + 'px';
    content.style.overflow = fits ? 'hidden' : 'auto';

    // ---- 弹层总高与居中 ----
    var layerH = height + titleH;
    layero.style.height = layerH + 'px';
    layero.style.top = (layerH + 24 <= vh)
      ? Math.max(12, Math.round((vh - layerH) / 2)) + 'px'
      : '12px';
    layero.style.left = Math.max(0, Math.round((vw - w) / 2)) + 'px';
  }

  /* ---------------- 单元格编辑 ---------------- */
  function onCellBlur(st, statType, input) {
    if (!st.canEdit || st.submitting) return;
    var raw = String(input.value || '').trim();
    var group = input.getAttribute('data-group');
    var row = input.getAttribute('data-row');
    var clay = Number(input.getAttribute('data-clay'));
    var dbId = input.getAttribute('data-dbid');
    if (raw !== '' && !/^-?\d+(\.\d+)?$/.test(raw)) {
      if (global.layer) global.layer.msg('数量必须是数字', { icon: 0 });
      render(st, statType);
      return;
    }
    // 空且无原记录：无需操作
    if (raw === '' && !dbId) return;
    var body = {
      relicCode: st.relicCode, layerName: st.layerName, statType: statType,
      groupName: group, rowName: row, clayType: clay,
      pieceCount: raw === '' ? 0 : Number(raw)
    };
    if (dbId) body.dbId = dbId;
    fetch('/ncyz/relic/addBrickTile', {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json;charset=UTF-8' },
      body: JSON.stringify(body)
    }).then(function (r) { return r.json(); }).then(function (res) {
      if (!res || res.code !== '00000') throw new Error((res && res.message) || '保存失败');
      loadRowsData(st, statType, function () { render(st, statType); });
    }).catch(function (e) {
      if (global.layer) global.layer.msg('保存失败：' + e.message, { icon: 2 });
      render(st, statType);
    });
  }

  function deleteRow(st, statType, group, row) {
    if (!st.canEdit) return;
    if (global.layer) global.layer.confirm('确定删除「' + row + '」这一行吗？', { title: '删除确认', btn: ['删除', '取消'] }, function (idx) {
      global.layer.close(idx);
      var p = 'relicCode=' + encodeURIComponent(st.relicCode)
        + '&layerName=' + encodeURIComponent(st.layerName || '')
        + '&statType=' + statType
        + '&groupName=' + encodeURIComponent(group || '')
        + '&rowName=' + encodeURIComponent(row);
      fetch('/ncyz/relic/deleteBrickTileRow?' + p, { method: 'POST', credentials: 'include' })
        .then(function (r) { return r.json(); }).then(function (res) {
          if (!res || res.code !== '00000') throw new Error((res && res.message) || '删除失败');
          loadRowsData(st, statType, function () { render(st, statType); });
        }).catch(function (e) { if (global.layer) global.layer.msg('删除失败：' + e.message, { icon: 2 }); });
    });
  }

  /* ---------------- 文档导入 ---------------- */
  function importDocx(st, statType) {
    if (!st.canEdit) { if (global.layer) global.layer.msg('只读模式：不可导入', { icon: 0 }); return; }
    if (!st.relicCode) { if (global.layer) global.layer.msg('请先加载遗迹详情', { icon: 0 }); return; }
    var cfg = CONFIG[statType];
    if (!global.layer || !global.layer.prompt) return;
    global.layer.prompt({
      title: '请输入层位数字（只能输入数字，如：2、5）',
      formType: 0, value: st.layerName || '', maxlength: 64, btn: ['确定', '取消'], area: ['360px', 'auto']
    }, function (val, idx) {
      if (idx !== undefined) global.layer.close(idx);
      val = String(val == null ? '' : val).trim();
      if (!/^\d+$/.test(val)) { if (global.layer) global.layer.msg('层位只能输入数字，已取消导入', { icon: 0 }); return; }
      st.layerName = val;
      fillLayerOptions(st, cfg);
      var sel = q(st, cfg.prefix + '-layer-select'); if (sel) sel.value = val;
      pickFile(st, statType);
    });
  }

  function pickFile(st, statType) {
    var cfg = CONFIG[statType];
    var input = document.createElement('input');
    input.type = 'file'; input.accept = '.docx'; input.style.display = 'none';
    document.body.appendChild(input);
    input.onchange = function () {
      var file = input.files && input.files[0];
      try { document.body.removeChild(input); } catch (e) {}
      if (!file) return;
      var errBox = q(st, cfg.prefix + '-import-errors');
      if (errBox) errBox.innerHTML = '<div style="padding:9px 12px;color:#8a6d1f;background:#fff9ec;border:1px solid #e8d5a8;border-radius:8px;">正在解析文档中的表格，请稍候…</div>';
      var fd = new FormData();
      fd.append('relicCode', st.relicCode);
      fd.append('statType', String(statType));
      fd.append('file', file);
      fetch('/ncyz/relic/importBrickTileDocx', { method: 'POST', credentials: 'include', body: fd })
        .then(function (r) { return r.text(); })
        .then(function (txt) {
          var payload = null; try { payload = JSON.parse(txt); } catch (e) {}
          if (!payload) { showErr(st, cfg, ['服务器返回异常，请重试']); return; }
          if (payload.code && payload.code !== '00000' && payload.code !== 'OK') { showErr(st, cfg, [payload.message || '解析失败']); return; }
          handleParsed(st, statType, payload.data || '');
        })
        .catch(function (e) { showErr(st, cfg, ['导入失败：' + e.message]); });
    };
    input.click();
  }

  function showErr(st, cfg, errors) {
    var box = q(st, cfg.prefix + '-import-errors');
    if (box) box.innerHTML = '<div style="padding:9px 12px;color:#a33;background:#fff0ee;border:1px solid #e8b5ac;border-radius:8px;">'
      + esc(errors.join('；')) + '</div>';
    setDialogMode(st, cfg, st.rows.length || st.rowRows.length ? 'data' : 'empty');
    fitDialogSize(st, cfg);
  }

  /** 解析 TSV：瓦片 类型|纹饰|泥红|泥灰|...；砖块 类型|数量|... */
  function handleParsed(st, statType, text) {
    var cfg = CONFIG[statType];
    if (!text || !text.trim()) { showErr(st, cfg, ['未能从文档中读取到表格内容']); return; }
    var lines = text.split(/\r?\n/);
    var rowRows = [];   // {groupName,rowName,sortNo}
    var items = [];     // {groupName,rowName,clayType,pieceCount}
    var seen = {};
    var firstData = true;
    lines.forEach(function (line) {
      var cols = line.split('\t');
      for (var i = 0; i < cols.length; i++) cols[i] = String(cols[i]).replace(/\u000B/g, '').trim();
      var c0 = cols[0] || '', c1 = cols[1] || '';
      // 跳过表头与汇总行
      if (!c0 && !c1) return;
      if (/^(类型|合计|百分比|小计|陶质|纹饰)/.test(c0.replace(/\s/g, ''))) return;
      if (/^(类型|合计|百分比|小计)/.test(c1.replace(/\s/g, ''))) return;
      var group, rowName, valueCols;
      if (statType === 1) {
        group = c0; rowName = c1; valueCols = [cols[2], cols[3]];
      } else {
        group = ''; rowName = c0; valueCols = [cols[1]];
      }
      if (!rowName) return;
      // 表头第二行泥质红陶/泥质灰陶
      if (/^泥质/.test(rowName)) return;
      var key = group + '|' + rowName;
      if (!seen[key]) { seen[key] = 1; rowRows.push({ groupName: group, rowName: rowName, sortNo: rowRows.length + 1 }); }
      cfg.types.forEach(function (t, ti) {
        var raw = norm(valueCols[ti]);
        if (raw === '') return;
        if (!/^-?\d+(\.\d+)?$/.test(raw)) return;
        items.push({ groupName: group, rowName: rowName, clayType: t.code, pieceCount: Number(raw) });
      });
      firstData = false;
    });
    if (!rowRows.length) { showErr(st, cfg, ['文档中未识别到有效的数据行']); return; }
    st.parsed = { rowRows: rowRows, items: items };
    renderPreview(st, statType);
  }

  function renderPreview(st, statType) {
    var cfg = CONFIG[statType];
    var head = q(st, cfg.prefix + '-preview-head');
    var body = q(st, cfg.prefix + '-preview-body');
    if (!head || !body) return;
    var p = st.parsed;
    var h = '<th>' + (cfg.hasGroup ? '类型' : '') + '</th><th>' + (statType === 1 ? '纹饰' : '类型') + '</th>';
    cfg.types.forEach(function (t) { h += '<th>' + esc(t.name) + '</th>'; });
    head.innerHTML = h;
    var idx = {};
    p.items.forEach(function (it) { idx[cellKey(it.groupName, it.rowName, it.clayType)] = it.pieceCount; });
    var b = '';
    p.rowRows.forEach(function (r) {
      b += '<tr>';
      if (cfg.hasGroup) b += '<td>' + esc(r.groupName) + '</td>';
      b += '<td>' + esc(r.rowName) + '</td>';
      cfg.types.forEach(function (t) {
        var v = idx[cellKey(r.groupName, r.rowName, t.code)];
        b += '<td>' + esc(v === undefined ? '' : fmtNum(v)) + '</td>';
      });
      b += '</tr>';
    });
    body.innerHTML = b;
    var sum = q(st, cfg.prefix + '-preview-sum');
    if (sum) sum.textContent = '共识别 ' + p.rowRows.length + ' 行、' + p.items.length + ' 个数据格（导入将覆盖当前层位）';
    setDialogMode(st, cfg, 'preview');
    fitDialogSize(st, cfg);
  }

  function submitImport(st, statType) {
    if (!st.parsed || st.submitting) return;
    st.submitting = true;
    var body = {
      relicCode: st.relicCode, layerName: st.layerName, statType: statType,
      mode: 'replace', rowRows: st.parsed.rowRows, items: st.parsed.items
    };
    fetch('/ncyz/relic/addBrickTileBatch', {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json;charset=UTF-8' },
      body: JSON.stringify(body)
    }).then(function (r) { return r.json(); }).then(function (res) {
      st.submitting = false;
      if (!res || res.code !== '00000') throw new Error((res && res.message) || '导入失败');
      if (global.layer) global.layer.msg((res && res.message) || '导入成功', { icon: 1 });
      st.parsed = null;
      if (!st.layers.some(function (l) { return String(l) === String(st.layerName); })) st.layers.push(st.layerName);
      loadRowsData(st, statType, function () {
        var sel = q(st, CONFIG[statType].prefix + '-layer-select');
        if (sel) sel.value = st.layerName;
        render(st, statType);
      });
    }).catch(function (e) {
      st.submitting = false;
      if (global.layer) global.layer.msg('导入失败：' + e.message, { icon: 2 });
    });
  }

  function downloadWord(st, statType) {
    if (!st.relicCode) return;
    var url = '/ncyz/relic/downloadBrickTileStat?relicCode=' + encodeURIComponent(st.relicCode)
      + '&layerName=' + encodeURIComponent(st.layerName || '') + '&statType=' + statType;
    var frame = document.createElement('iframe');
    frame.style.display = 'none'; frame.src = url;
    document.body.appendChild(frame);
    setTimeout(function () { try { document.body.removeChild(frame); } catch (e) {} }, 8000);
  }

  /* ---------------- 弹窗 ---------------- */
  function openDialog(statType) {
    var st = states[statType], cfg = CONFIG[statType];
    if (!st.relicCode) { if (global.layer) global.layer.msg('请先加载遗迹详情', { icon: 0 }); return; }
    st.parsed = null;
    var tpl = document.getElementById(cfg.dialogId);
    if (!tpl) { if (global.layer) global.layer.msg('对话框模板缺失：' + cfg.dialogId, { icon: 2 }); return; }
    var html = tpl.outerHTML.replace(new RegExp('\\sid="' + cfg.dialogId + '"'), '');
    html = html.replace('class="nc-modal"', 'class="nc-modal" style="display:block"');
    var vw = global.innerWidth || document.documentElement.clientWidth || 1024;
    var idx = global.layer.open({
      type: 1, title: cfg.title, skin: 'nc-skin',
      area: [Math.max(320, Math.min(900, vw - 40)) + 'px', 'auto'], shade: 0.5, content: html
    });
    st['_layerIndex'] = idx;
    var layero = document.getElementById('layui-layer' + idx);
    st.dialogRoot = layero ? layero.querySelector('.nc-modal') : null;
    setDialogMode(st, cfg, 'empty');
    fitDialogSize(st, cfg);
    loadLayers(st, statType, function () {
      var current = st.layerName || '';
      if (st.layers.indexOf(current) < 0) current = st.layers.length ? st.layers[0] : '';
      st.layerName = current;
      fillLayerOptions(st, cfg);
      loadRowsData(st, statType, function () { render(st, statType); });
    });
  }

  function applyLayer(st, statType) {
    var cfg = CONFIG[statType];
    var sel = q(st, cfg.prefix + '-layer-select');
    st.layerName = sel ? String(sel.value || '') : '';
    st.parsed = null;
    loadRowsData(st, statType, function () { render(st, statType); });
  }

  function bindEvents() {
    if (global.__btBound) return;
    global.__btBound = true;
    // 窗口尺寸变化时，对当前打开的砖瓦弹层重新适配尺寸（节流，只绑一次）
    var resizeTimer = null;
    global.addEventListener('resize', function () {
      if (resizeTimer) clearTimeout(resizeTimer);
      resizeTimer = setTimeout(function () {
        [1, 2].forEach(function (n) {
          var s = states[n];
          if (s._layerIndex !== undefined && s._layerIndex !== null) fitDialogSize(s, CONFIG[n]);
        });
      }, 150);
    });
    document.addEventListener('focusout', function (e) {
      var t = e.target;
      if (t && t.tagName === 'INPUT' && t.closest && t.closest('td.pc-cell') && t.closest('.bt-table')) {
        var table = t.closest('.bt-table');
        var statType = table.getAttribute('data-stat-type');
        onCellBlur(states[statType], Number(statType), t);
      }
    });
    document.addEventListener('click', function (e) {
      var btn = e.target && e.target.closest ? e.target.closest('[data-bt-del]') : null;
      if (!btn) return;
      e.preventDefault(); e.stopPropagation();
      var table = btn.closest('.bt-table');
      var statType = Number(table.getAttribute('data-stat-type'));
      deleteRow(states[statType], statType, btn.getAttribute('data-group'), btn.getAttribute('data-row'));
    });
  }

  global.RelicBrickTile = {
    init: function (opts) { bindEvents(); },
    refresh: function (opts) {
      opts = opts || {};
      [1, 2].forEach(function (st) {
        var s = states[st];
        if (opts.relicCode !== undefined) s.relicCode = opts.relicCode || '';
        if (opts.canEdit !== undefined) s.canEdit = !!opts.canEdit;
      });
    },
    openDialog: openDialog,
    applyLayer: function (statType) { applyLayer(states[statType], statType); },
    importDocx: function (statType) { importDocx(states[statType], statType); },
    submitImport: function (statType) { submitImport(states[statType], statType); },
    downloadWord: function (statType) { downloadWord(states[statType], statType); }
  };

})(typeof window !== 'undefined' ? window : this);
