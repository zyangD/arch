/**
 * 器型统计表 —— 遗迹编辑页前端模块
 *
 * 职责：
 *   ① 渲染交叉统计矩阵（行=器形，列=陶质×陶色），小计/合计/百分比实时计算
 *   ② 单元格直接编辑，失焦即存
 *   ③ Word 文档导入：上传 .docx → 后端解析表格 → 预览差异 → 批量提交
 *   ④ 下载 Word 模板 / 统计表、上传原件存档
 *
 * 单位：件。层位取遗迹 OPEN_LAYER。
 * 依赖：lib/relic-pottery-type-import.js（粘贴解析器）
 */
(function (global) {
  'use strict';

  /* ---------------- 矩阵维度定义（与源表一致） ---------------- */

  // 陶质分组：夹砂 / 泥质
  var TEXTURE_GROUPS = [
    { code: 1, name: '夹砂' },
    { code: 2, name: '泥质' }
  ];

  // 陶色：1=红 2=灰 3=褐 4=黑 5=黑皮 6=白 7=灰皮
  // ★ 黑皮不再细分胎色（去掉「红褐胎」）；历史数据中黑皮的 bodyColor='红褐胎' 由 normalizeBody 兼容
  var COLOR_ITEMS = [
    { code: 1, name: '红' },
    { code: 2, name: '灰' },
    { code: 3, name: '褐' },
    { code: 4, name: '黑' },
    { code: 5, name: '黑皮' },
    { code: 6, name: '白' },
    { code: 7, name: '灰皮' }
  ];

  /* ---------------- 状态 ---------------- */

  var state = {
    relicCode: '',      // 当前遗迹编号
    layerName: '',      // 当前生效层位（用户在弹窗顶部层位框输入/选择，切换后按层位加载数据）
    layers: [],         // 该遗迹本表已录入的层位列表（供层位框下拉）
    skipCompare: false, // 本次导入目标为新层位时跳过差异比对（新表无需比对相同）
    rows: [],           // 长表记录：{dbId, textureType, colorType, bodyColor, patternName, pieceCount}
    patterns: [],       // 器形字典（有序，仅作命名登记簿，不决定行集合与行序）
    patternRows: [],    // 器形行清单（有序）：矩阵行的集合与顺序的唯一真相
    canEdit: false,
    parsed: null,       // 最近一次粘贴解析结果
    importMode: 'cover',// 文件导入模式：cover（无数据）/replace（确认覆盖旧数据）
    submitting: false,
    cellBound: false,   // 单元格失焦事件是否已绑定（document 级委托，只需绑一次）
    dialogRoot: null,   // 当前弹层内的根元素（.nc-modal），用于限定弹窗内元素查询范围
    resizeBound: false  // 窗口 resize 监听是否已绑定（只需绑一次）
  };

  /* ---------------- 工具 ---------------- */

  function esc(s) {
    return String(s === null || s === undefined ? '' : s)
      .replace(/[&<>"']/g, function (c) {
        return ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c];
      });
  }

  function $(id) { return document.getElementById(id); }

  /**
   * 弹层内的元素查询
   * <p>★ 弹窗内容是 layui 注入的「模板副本」，页面里同时存在隐藏模板与弹层副本，
   *   二者 id 相同。用 document.getElementById 只会拿到隐藏模板里的那一份（页面底部那个），
   *   导致对弹层的操作完全不生效。故所有弹窗内元素必须限定在 state.dialogRoot 内查询。</p>
   */
  function q(id) {
    if (state.dialogRoot) {
      var el = state.dialogRoot.querySelector('#' + id);
      if (el) return el;
    }
    return document.getElementById(id);
  }

  /**
   * 数值格式化：整数不带小数，小数保留至多 3 位（去掉尾随 0）
   */
  function fmtNum(n) {
    if (n === null || n === undefined || n === '') return '';
    var v = Number(n);
    if (!isFinite(v)) return '';
    if (Math.abs(v - Math.round(v)) < 1e-9) return String(Math.round(v));
    return String(Math.round(v * 1000) / 1000);
  }

  /**
   * 百分比格式化：源表口径为「占总计的比例」，显示为百分数
   */
  function fmtPct(v) {
    if (v === null || v === undefined || !isFinite(v)) return '';
    // 与 Word 模板一致：百分比固定两位小数（4.30% 而非 4.3%）
    return (Math.round(v * 10000) / 100).toFixed(2) + '%';
  }

  /* 汇总行专用：Word 模板中「0」显示为空，而不是 0 / 0.00%，
     只有真正有数值的格子才落字，保证网页表格与导入文档逐格一致。 */
  function fmtSum(n) {
    var s = fmtNum(n);
    return s === '0' ? '' : s;
  }
  function fmtSumPct(v) {
    var s = fmtPct(v);
    return (s === '0%' || s === '0.00%') ? '' : s;
  }

  /**
   * 键：唯一标识一个交叉单元
   */
  function normalizeBody(colorType, bodyColor) {
    return Number(colorType) === 5 ? '' : (bodyColor || '');
  }

  function cellKey(textureType, colorType, bodyColor, patternName) {
    return textureType + '|' + colorType + '|' + normalizeBody(colorType, bodyColor) + '|' + patternName;
  }

  /**
   * 建立「key → 记录」索引
   */
  function buildIndex(list) {
    var map = {};
    (list || []).forEach(function (r) {
      map[cellKey(r.textureType, r.colorType, r.bodyColor, r.patternName)] = r;
    });
    return map;
  }

  /**
   * 列汇总键：仅含 陶质+陶色+胎色，不含器形维度
   * <p>与 cellKey（单格键，含器形）分开，避免两个命名空间互相干扰。</p>
   */
  function colKey(textureType, colorType, bodyColor) {
    return textureType + '|' + colorType + '|' + normalizeBody(colorType, bodyColor);
  }

  /**
   * 取某格的数量
   */
  function getPieceCount(index, textureType, colorType, bodyColor, patternName) {
    var r = index[cellKey(textureType, colorType, bodyColor, patternName)];
    return r && r.pieceCount !== null && r.pieceCount !== undefined ? Number(r.pieceCount) : null;
  }

  /* ---------------- 数据加载 ---------------- */

  /**
   * 加载器形字典（受控字典，按排序号升序）
   * <p>★ 字典已降级为「器形名登记簿」（跨遗迹统一命名），
   *   <b>不再决定矩阵的行集合与行序</b>，行的唯一真相是器形行清单。</p>
   */
  function loadPatterns(cb) {
    fetch('/ncyz/relic/listPotteryPatterns', { credentials: 'include' })
      .then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); })
      .then(function (res) {
        var data = (res && res.data) || [];
        state.patterns = data.map(function (p) { return p.patternName; });
        if (cb) cb();
      })
      .catch(function () {
        state.patterns = [];
        if (cb) cb();
      });
  }

  /**
   * 加载器形行清单（矩阵行的集合与顺序的唯一真相）
   * <p>★ 行清单由文档导入时按文档中器形的出现顺序自动写入，
   *   因此矩阵的行会随用户导入的文档内容自动变化，不受固定字典控制。</p>
   * <p>行清单表未建时接口返回空数组 → 降级为「按数据中出现顺序」渲染。</p>
   */
  function loadPatternRows(cb) {
    if (!state.relicCode) {
      state.patternRows = [];
      if (cb) cb();
      return;
    }
    fetch('/ncyz/relic/listPotteryTypePatternRows?relicCode=' + encodeURIComponent(state.relicCode)
      + '&layerName=' + encodeURIComponent(state.layerName || ''),
      { credentials: 'include' })
      .then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); })
      .then(function (res) {
        var data = (res && res.data) || [];
        state.patternRows = data.filter(function (p) { return !!p; });
        if (cb) cb();
      })
      .catch(function () {
        state.patternRows = [];
        if (cb) cb();
      });
  }

  /**
   * 加载当前遗迹的器型统计数据
   */
  function loadData(cb) {
    if (!state.relicCode) {
      state.rows = [];
      if (cb) cb();
      return;
    }
    fetch('/ncyz/relic/listPotteryTypeByLayer?relicCode=' + encodeURIComponent(state.relicCode)
      + '&layerName=' + encodeURIComponent(state.layerName || ''), { credentials: 'include' })
      .then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); })
      .then(function (res) {
        state.rows = (res && res.data) || [];
        if (cb) cb();
      })
      .catch(function (e) {
        state.rows = [];
        if (global.layer) global.layer.msg('加载器型统计数据失败：' + e.message, { icon: 2 });
        if (cb) cb();
      });
  }

  /* ---------------- 矩阵渲染 ---------------- */

  /**
   * 弹窗三态切换
   * @param {String} mode 'data'（有数据）/ 'empty'（无数据）/ 'preview'（解析预览）
   */
  function setDialogMode(mode) {
    var emptyBox = q('pt-empty');
    var content = q('pt-content');
    var foot = q('pt-foot');
    var preview = q('pt-preview-wrap');
    var submitBtn = q('pt-submit-btn');
    var tip = q('pt-dialog-tip');
    var pasteBtn = q('pt-btn-paste');
    var head = q('pt-dialog-head');

    // 空态：工具条按钮强制单行居中（隐藏与空态卡片重复的提示），其余态恢复正常布局
    if (head) head.classList.toggle('nc-pt-head--empty', mode === 'empty');

    if (emptyBox) emptyBox.style.display = mode === 'empty' ? 'block' : 'none';
    if (content) content.style.display = mode === 'data' ? 'block' : 'none';
    if (foot) foot.style.display = mode === 'data' ? 'flex' : 'none';
    if (preview) preview.style.display = mode === 'preview' ? 'block' : 'none';
    if (submitBtn) submitBtn.style.display = mode === 'preview' ? 'inline-flex' : 'none';

    // 「导入文件」始终可用（预览态除外）；有数据时同时显示「下载统计表」
    updateWordDownloadButtons(mode === 'preview');

    if (tip) {
      if (mode === 'empty') tip.textContent = '尚未录入数据';
      else if (mode === 'data') tip.textContent = '共 ' + state.rows.length + ' 个数据格，可直接编辑单元格';
      else tip.textContent = '解析结果预览，确认后写入';
    }
  }

  /**
   * 操作按钮显隐：
   * 「导入文件」在数据态/空态均显示（预览态隐藏）；「下载统计表」仅在有数据时显示。
   */
  function updateWordDownloadButtons(preview) {
    var pasteBtn = q('pt-btn-paste');
    var statBtn = q('pt-btn-dl-word-stat');
    var hasData = state.rows.length > 0;
    if (pasteBtn) pasteBtn.style.display = preview ? 'none' : 'inline-flex';
    if (statBtn) statBtn.style.display = (preview || !hasData) ? 'none' : 'inline-flex';
  }

  /**
   * 渲染交叉统计矩阵
   * <p>小计/合计/百分比行由前端实时计算，不入库。</p>
   */
  function render() {
    var host = q('pt-content');
    if (!host) return;

    var meta = q('pt-dialog-meta');
    if (meta) {
      var relicEl = q('pt-dialog-relic');
      var layerSelect = q('pt-layer-select');
      if (relicEl) relicEl.textContent = state.relicCode || '';
      if (layerSelect) layerSelect.value = state.layerName || '';
    }

    if (!state.rows.length) {
      host.innerHTML = '';
      setDialogMode('empty');
      fitDialogSize();
      return;
    }

    var index = buildIndex(state.rows);

    /* 器形列表（行的集合与顺序）：
       ★ 唯一真相 = 器形行清单 state.patternRows（由文档导入时按文档中器形顺序自动写入）
         · 行清单中的器形：即使该行暂无数据也显示（可手工填值），顺序即行清单顺序
         · 数据中出现但行清单中没有的器形：追加在后面（历史数据兼容）
       ★ 不再把「器形字典」当行集合 —— 固定字典会让文档里没有的器形也凭空多出空行，
         这正是要消除的「固定控制」。 */
    var patterns = [];
    state.patternRows.forEach(function (p) {
      if (p && patterns.indexOf(p) < 0) patterns.push(p);
    });
    var extra = [];
    state.rows.forEach(function (r) {
      if (r.patternName && patterns.indexOf(r.patternName) < 0 && extra.indexOf(r.patternName) < 0) {
        extra.push(r.patternName);
      }
    });
    patterns = patterns.concat(extra);

    if (!patterns.length) {
      host.innerHTML = '';
      setDialogMode('empty');
      fitDialogSize();
      return;
    }

    // 计算小计与合计
    var colSum = {};     // 列小计（按 陶质+陶色+胎色 归集，不含器形维度）
    var rowSum = {};     // 行小计（按器形归集）
    var texSum = {};     // 陶质分组小计
    var grand = 0;

    TEXTURE_GROUPS.forEach(function (tg) {
      COLOR_ITEMS.forEach(function (ci) {
        colSum[colKey(tg.code, ci.code, ci.bodyColor || '')] = 0;
      });
      texSum[tg.code] = 0;
    });

    patterns.forEach(function (p) {
      rowSum[p] = 0;
      TEXTURE_GROUPS.forEach(function (tg) {
        COLOR_ITEMS.forEach(function (ci) {
          var v = getPieceCount(index, tg.code, ci.code, ci.bodyColor || '', p);
          if (v !== null) {
            rowSum[p] += v;
            colSum[colKey(tg.code, ci.code, ci.bodyColor || '')] += v;
            texSum[tg.code] += v;
            grand += v;
          }
        });
      });
    });

    // 表头
    /* ---------- 表头（与 Word 模板严格一致）----------
       Word 模板表格拓扑（pottery-type-template.docx）：
         第1行：陶  质(跨2列) | 夹    砂(跨6列) | 泥    质(跨6列) | 合  计 | 百分比（%）
         第2行：角标格「陶色\器形」(跨2列，tl2br 斜线) | 红 灰 褐 黑 黑皮 白 ×2
         数据行：器形(竖排窄列，rowspan 跨全部器形行) | 罐/盆… | 12 数据格 | 合计 | 百分比
       网页按同一拓扑还原：
         · 「陶质」独占表头第1行，与「夹砂」「泥质」同一行平齐
         · 斜线角标格移到表头第2行，跨「窄列 + 器形名列」两列
         · 数据行首列为竖排「器形」窄列，rowspan 覆盖所有器形行
       列位分配（共 16 列）：
         pos1    = 竖排器形窄列（表体）
         pos2    = 器形名（素面/中绳纹…）
         pos3-14 = 12 个陶色数据列（夹砂 6 + 泥质 6）
         pos15   = 合计    pos16 = 百分比
       表头第1行的「陶质」跨 pos1+pos2 两列，与 Word 模板的 gridSpan=2 对应。 */
    var html = '<div class="nc-pt-wrap"><table class="nc-pt-table"><thead>';
    html += '<tr>';
    // 陶质：跨「窄列 + 器形名列」两列，与夹砂/泥质同一行平齐
    html += '<th class="pt-tex" colspan="2">陶  质</th>';
    TEXTURE_GROUPS.forEach(function (tg) {
      html += '<th class="pt-grp-' + tg.code + '" colspan="' + COLOR_ITEMS.length + '">' + esc(tg.name) + '</th>';
    });
    html += '<th rowspan="2" class="pt-col-total">合  计</th>';
    html += '<th rowspan="2" class="pt-col-pct">百分比<br>（%）</th>';
    html += '</tr><tr>';
    // 斜线角标格：跨「窄列 + 器形名列」两列，斜线左上→右下，「陶色」居右上、「器形」居左下
    html += '<th class="pt-corner" colspan="2">'
      + '<span class="pt-c-color">陶色</span>'
      + '<span class="pt-c-pat">器形</span></th>';
    TEXTURE_GROUPS.forEach(function (tg) {
      COLOR_ITEMS.forEach(function (ci) {
        html += '<th class="pt-col-' + tg.code + '">' + esc(ci.name)
          + (ci.bodyColor ? '<br><span class="pt-sub">' + esc(ci.bodyColor) + '</span>' : '') + '</th>';
      });
    });
    html += '</tr></thead><tbody>';

    // 数据行
    patterns.forEach(function (p, pi) {
      html += '<tr>';
      // 首行插入竖排「器形」窄列，rowspan 覆盖全部器形行
      if (pi === 0) {
        html += '<td class="pt-vlabel" rowspan="' + patterns.length + '">器<br>形</td>';
      }
      // 器形名单元格内嵌删除按钮（不新增列，保持与 Word 模板严格同构的 16 列）
      html += '<td class="pt-pattern">' + esc(p)
        + (state.canEdit
          ? '<button type="button" class="pt-row-del" title="删除该器形行" data-pt-del-pattern="' + esc(p) + '">'
            + '<iconify-icon icon="lucide:x"></iconify-icon></button>'
          : '')
        + '</td>';
      TEXTURE_GROUPS.forEach(function (tg) {
        COLOR_ITEMS.forEach(function (ci) {
          var rec = index[cellKey(tg.code, ci.code, ci.bodyColor || '', p)];
          var v = rec ? rec.pieceCount : '';
          html += '<td class="pt-cell"><input type="text" inputmode="decimal" data-tex="' + tg.code + '"'
            + ' data-col="' + ci.code + '" data-body="' + esc(ci.bodyColor || '') + '"'
            + ' data-pattern="' + esc(p) + '" data-dbid="' + esc(rec ? rec.dbId || '' : '') + '"'
            + ' value="' + esc(v === null || v === undefined ? '' : fmtNum(v)) + '"'
            + (state.canEdit ? '' : ' readonly') + '></td>';
        });
      });
      html += '<td class="pt-total">' + esc(fmtSum(rowSum[p])) + '</td>';
      html += '<td class="pt-pct">' + (grand ? fmtSumPct(rowSum[p] / grand) : '') + '</td></tr>';
    });

    // 小计行：各陶色列小计 + 合计列总计（0 显示为空，与 Word 模板一致）
    html += '<tr class="pt-sum"><td class="pt-sum-label" colspan="2">小　计</td>';
    TEXTURE_GROUPS.forEach(function (tg) {
      COLOR_ITEMS.forEach(function (ci) {
        html += '<td>' + esc(fmtSum(colSum[colKey(tg.code, ci.code, ci.bodyColor || '')])) + '</td>';
      });
    });
    html += '<td class="pt-total">' + esc(fmtSum(grand)) + '</td><td class="pt-pct"></td></tr>';

    // 百分比行（口径：占总计的比例，与源表一致；合计列留空，与导出文档一致）
    html += '<tr class="pt-sum"><td class="pt-sum-label" colspan="2">百分比（%）</td>';
    TEXTURE_GROUPS.forEach(function (tg) {
      COLOR_ITEMS.forEach(function (ci) {
        var c = colSum[colKey(tg.code, ci.code, ci.bodyColor || '')];
        html += '<td>' + esc(grand ? fmtSumPct(c / grand) : '') + '</td>';
      });
    });
    html += '<td class="pt-total"></td><td class="pt-pct"></td></tr>';

    // 合计行：按陶质分组跨列合并，合计列留空（与导出文档一致）
    html += '<tr class="pt-sum pt-sum-grand"><td class="pt-sum-label" colspan="2">合　计</td>';
    TEXTURE_GROUPS.forEach(function (tg) {
      html += '<td colspan="' + COLOR_ITEMS.length + '" class="pt-grand-' + tg.code + '">'
        + esc(fmtSum(texSum[tg.code])) + '</td>';
    });
    html += '<td class="pt-total"></td><td class="pt-pct"></td></tr>';

    // 陶质分组百分比行：按陶质分组跨列合并，100 写最右百分比列（与导出文档一致）
    html += '<tr class="pt-sum pt-sum-grand"><td class="pt-sum-label" colspan="2">百分比（%）</td>';
    TEXTURE_GROUPS.forEach(function (tg) {
      html += '<td colspan="' + COLOR_ITEMS.length + '" class="pt-grand-' + tg.code + '">'
        + esc(grand ? fmtSumPct(texSum[tg.code] / grand) : '') + '</td>';
    });
    html += '<td class="pt-total"></td><td class="pt-pct">' + (grand ? '100' : '') + '</td></tr>';

    html += '</tbody></table></div>';
    host.innerHTML = html;

    // 底部合计说明
    var foot = q('pt-foot');
    if (foot) {
      foot.style.display = 'flex';
      var texParts = TEXTURE_GROUPS.map(function (tg) {
        return esc(tg.name) + ' <b>' + esc(fmtSum(texSum[tg.code])) + '</b> 件'
          + (grand ? (fmtSumPct(texSum[tg.code] / grand) ? '（' + fmtSumPct(texSum[tg.code] / grand) + '）' : '') : '');
      });
      foot.innerHTML = '<span>合计 <b>' + esc(fmtSum(grand)) + '</b> 件</span>'
        + '<span>' + texParts.join('</span><span>　') + '</span>'
        + '<span style="color:var(--c-muted);font-size:12px;">百分比口径：占总计的比例</span>';
    }

    // 切换到「有数据」态：显示矩阵、隐藏空态与预览
    setDialogMode('data');
    // 录入态同步（只读时单元格不可编辑）
    setEditable(state.canEdit);
    // 内容渲染完成后按自然高度重算弹层尺寸（器形数量变化会改变内容高度）
    fitDialogSize();
  }

  /* ---------------- 单元格编辑 ---------------- */

  /**
   * 单元格失焦保存
   */
  function onCellBlur(input) {
    if (!state.canEdit) return;
    var raw = String(input.value || '').trim();
    if (raw === '') {
      // 清空 = 删除该格记录
      var dbId = input.getAttribute('data-dbid');
      if (dbId) {
        deletePieceCount(dbId);
      }
      return;
    }
    var num = Number(raw);
    if (!isFinite(num) || num < 0) {
      if (global.layer) global.layer.msg('数量必须是不小于 0 的数字', { icon: 0 });
      input.value = '';
      render();
      return;
    }
    var body = {
      dbId: input.getAttribute('data-dbid') || null,
      relicCode: state.relicCode,
      layerName: state.layerName,
      textureType: Number(input.getAttribute('data-tex')),
      colorType: Number(input.getAttribute('data-col')),
      bodyColor: input.getAttribute('data-body') || '',
      patternName: input.getAttribute('data-pattern'),
      pieceCount: num,
      remark: null
    };
    saveCell(body, input);
  }

  /**
   * 保存单格
   */
  function saveCell(body, input) {
    fetch('/ncyz/relic/addPotteryType', {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json;charset=UTF-8' },
      body: JSON.stringify(body)
    })
      .then(function (r) { return r.text(); })
      .then(function (txt) {
        var code = null, msg = '';
        if (txt && txt.trim().charAt(0) === '{') {
          try { var j = JSON.parse(txt); code = j.code; msg = j.message; } catch (e) { }
        }
        if (code && code !== '00000' && code !== 'OK') {
          throw new Error(msg || '保存失败');
        }
        if (global.layer) global.layer.msg('已保存', { icon: 1, time: 800 });
        loadData(render);
      })
      .catch(function (e) {
        if (global.layer) global.layer.msg('保存失败：' + e.message, { icon: 2 });
        loadData(render);
      });
  }

  /**
   * 删除单格
   */
  function deletePieceCount(dbId) {
    fetch('/ncyz/relic/deletePotteryType?dbId=' + encodeURIComponent(dbId), {
      method: 'POST', credentials: 'include'
    })
      .then(function (r) { return r.text(); })
      .then(function () {
        if (global.layer) global.layer.msg('已清空该格', { icon: 1, time: 800 });
        loadData(render);
      })
      .catch(function (e) {
        if (global.layer) global.layer.msg('清空失败：' + e.message, { icon: 2 });
      });
  }

  /* ---------------- 器形行管理（删除行） ---------------- */

  /**
   * 删除一个器形行（连带清除该器形的数量数据）
   * <p>★ 行集合由导入的 Word 文档决定：新增行已下线，矩阵内只保留删除入口。</p>
   */
  function deletePatternRow(patternName) {
    if (!state.canEdit) {
      if (global.layer) global.layer.msg('只读模式：不可删除器形行', { icon: 0 });
      return;
    }
    if (!patternName) return;
    global.layer.confirm('确定删除器形行「' + esc(patternName) + '」？<br>该器形在本遗迹下的数量数据将一并清除。', {
      title: '删除器形行', btn: ['确定删除', '取消']
    }, function (idx) {
      var url = '/ncyz/relic/deletePotteryTypePatternRow?relicCode=' + encodeURIComponent(state.relicCode)
        + '&layerName=' + encodeURIComponent(state.layerName || '')
        + '&patternName=' + encodeURIComponent(patternName);
      fetch(url, { method: 'POST', credentials: 'include' })
        .then(function (r) { return r.text(); })
        .then(function (txt) {
          var code = null, msg = '';
          if (txt && txt.trim().charAt(0) === '{') {
            try { var j = JSON.parse(txt); code = j.code; msg = j.message; } catch (e) { }
          }
          if (code && code !== '00000' && code !== 'OK') {
            throw new Error(msg || '删除失败');
          }
          global.layer.close(idx);
          if (global.layer) global.layer.msg('已删除器形行「' + patternName + '」', { icon: 1 });
          reloadMatrix();
        })
        .catch(function (e) {
          global.layer.close(idx);
          if (global.layer) global.layer.msg('删除失败：' + e.message, { icon: 2 });
        });
    });
  }

  /**
   * 重新加载行清单与数据并重绘矩阵
   */
  function reloadMatrix() {
    loadPatternRows(function () {
      loadData(function () {
        if (global.__ptLayerIndex !== undefined) render();
      });
    });
  }

  /* ---------------- Excel 粘贴录入 ---------------- */

  /**
   * 弹层尺寸自适应
   * <p>★ layui 的 layer.open({area:[w,'auto']}) 在内容渲染后不会重新计算高度，
   *   而 layer.style(idx,{area:[...]}) 里的 area 不是 CSS 属性，layui 的 style() 只认
   *   width/height/top/left —— 传 area 完全无效。因此这里改为手工控制：</p>
   *   <ol>
   *     <li>先按内容自然高度设置弹层高度（表头 + 表格 + 底部汇总），让全部内容一次显示；</li>
   *     <li>若自然高度超出视口，则压到视口可用高度，并让内容区自身滚动（不再出现双层滚动条）。</li>
   *     <li>★ 必须自己重算 top：layui 的 offset:"auto" 在 open 时按当时的旧高度算好了居中位置，
   *         我们事后改了高度却没改 top，弹窗底部会溢出视口（实测溢出 258px）。</li>
   *   </ol>
   *   宽度同样按状态区分：有数据用矩阵自然宽度，无数据用窄宽度（避免大片空白）。
   *
   * @param {Number} [widthPx] 指定宽度（px）；不传则按当前是否有数据自动决定
   */
  function fitDialogSize(widthPx) {
    if (!global.layer || global.__ptLayerIndex === undefined) return;
    var idx = global.__ptLayerIndex;
    var layero = document.getElementById('layui-layer' + idx);
    if (!layero) return;
    var content = layero.querySelector('.layui-layer-content');
    var title = layero.querySelector('.layui-layer-title');
    if (!content) return;

    var vw = global.innerWidth || document.documentElement.clientWidth || 1024;
    var vh = global.innerHeight || document.documentElement.clientHeight || 768;
    var hasData = state.rows.length > 0;

    // ---- 1. 宽度 ----
    // 有数据：矩阵自然宽约 920px + 弹窗内边距 48px ≈ 970px → 上限 1020（不产生横向滚动）
    // 无数据：窄宽度即可，避免大片空白
    var w = widthPx;
    if (w === undefined || w === null) {
      w = hasData ? Math.min(1020, vw - 40) : Math.min(560, vw - 40);
    }
    w = Math.max(320, Math.min(w, vw - 24));
    layero.style.width = w + 'px';

    // ---- 2. 高度：先让内容按自然高度展开，量出真实高度 ----
    // layui 的 .layui-layer-content 默认带显式 height 且 overflow:auto，
    // 会先按 area 高度裁切，故这里临时解除高度限制再测量 scrollHeight。
    content.style.height = 'auto';
    content.style.overflow = 'hidden';
    var natural = content.scrollHeight;

    var titleH = title ? title.offsetHeight : 50;
    // 视口可用高度：扣除标题栏 + 上下各 12px 安全边距
    var avail = Math.max(200, vh - titleH - 24);
    // ★ 策略：优先「完整显示全部内容」。
    //   内容自然高度 <= 可用高度 → 按自然高度铺开，不出现任何滚动条；
    //   确实装不下（矮屏）→ 弹窗压到视口内，内容区自身滚动（这是物理上无法避免的）。
    var fits = natural <= avail;
    var height = fits ? natural : avail;

    // ---- 3. 写回高度 ----
    content.style.height = height + 'px';
    // 装得下就完整显示（不出现滚动条）；装不下让内容区滚动
    content.style.overflow = fits ? 'hidden' : 'auto';

    // ---- 4. 弹层总高与定位 ----
    var layerH = height + titleH;
    layero.style.height = layerH + 'px';
    // ★ 重算垂直居中：layui 在 open 时按旧高度算的 top 不再适用。
    //   高度超出视口时贴顶（top=12），保证标题栏始终可见、内容从顶部开始可读。
    layero.style.top = (layerH + 24 <= vh)
      ? Math.max(12, Math.round((vh - layerH) / 2)) + 'px'
      : '12px';
    // 水平居中同理（宽度可能被我们改过）
    layero.style.left = Math.max(0, Math.round((vw - w) / 2)) + 'px';
  }

  /**
   * 打开「器型统计表」对话框
   * <p>由采集资料网格中的「器型统计表」格子点击触发。
   * 有数据显示矩阵，无数据显示空态 + 读取剪贴板导入按钮。</p>
   */
  function openDialog() {
    if (!state.relicCode) {
      if (global.layer) global.layer.msg('请先加载遗迹详情后再录入', { icon: 0 });
      return;
    }
    state.parsed = null;
    // 模板始终取页面里那个隐藏的 #pt-dialog（layui 注入的是它的副本）
    var tpl = document.getElementById('pt-dialog');
    if (!tpl) return;
    var html = tpl.outerHTML.replace(/\sid="pt-dialog"/, '');
    html = html.replace('class="nc-modal"', 'class="nc-modal" style="display:block"');
    var vw = global.innerWidth || document.documentElement.clientWidth || 1024;
    var idx = global.layer.open({
      type: 1, title: '器型统计表', skin: 'nc-skin',
      area: [Math.max(320, Math.min(1020, vw - 40)) + 'px', 'auto'],
      shade: 0.5, content: html
    });
    global.__ptLayerIndex = idx;
    // ★ 记录弹层内的根元素：页面里同时存在隐藏模板与弹层副本（id 相同），
    //   后续所有弹窗内元素查询都必须限定在这个根内，否则会操作到隐藏模板上（页面底部那个）。
    var layero = document.getElementById('layui-layer' + idx);
    state.dialogRoot = layero ? layero.querySelector('.nc-modal') : null;
    // 初始按内容自然高度铺开（此时还是空态，后续 render 后会再调一次）
    fitDialogSize();
    resetImportView();
    // ★ 先加载已录入层位，默认选中一个（或保留上次选择），再按层位加载数据
    loadLayers(function () {
      var layerSelect = q('pt-layer-select');
      var current = state.layerName || '';
      if (state.layers.indexOf(current) < 0) {
        current = state.layers.length ? state.layers[0] : '';
      }
      state.layerName = current;
      if (layerSelect) layerSelect.value = current;
      loadPatternRows(function () {
        loadData(function () {
          if (global.__ptLayerIndex === undefined) return;
          render();
          // 宽度按是否有数据自动决定（有数据用矩阵自然宽，无数据用窄宽），并按内容重算高度
          fitDialogSize();
        });
      });
    });

    // 窗口尺寸变化时重新适配（只绑一次）
    if (!state.resizeBound) {
      state.resizeBound = true;
      var timer = null;
      global.addEventListener('resize', function () {
        if (timer) clearTimeout(timer);
        timer = setTimeout(function () {
          if (global.__ptLayerIndex !== undefined) fitDialogSize();
        }, 150);
      });
    }
  }

  /**
   * 关闭对话框
   */
  function closeImport() {
    if (global.layer && global.__ptLayerIndex !== undefined) {
      global.layer.close(global.__ptLayerIndex);
      global.__ptLayerIndex = undefined;
      state.dialogRoot = null;
    }
  }

  /**
   * 加载该遗迹本表已录入的层位列表，填充顶部层位框的 datalist。
   */
  function loadLayers(cb) {
    if (!state.relicCode) { state.layers = []; fillLayerOptions(); if (cb) cb(); return; }
    fetch('/ncyz/relic/listPotteryTypeLayers?relicCode=' + encodeURIComponent(state.relicCode), { credentials: 'include' })
      .then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); })
      .then(function (res) {
        var data = (res && res.data) || [];
        // 只保留纯数字层位（历史非数字/空层位不在下拉框展示）
        state.layers = data.filter(function (l) { return /^\d+$/.test(String(l)); });
        fillLayerOptions();
        if (cb) cb();
      })
      .catch(function () { state.layers = []; fillLayerOptions(); if (cb) cb(); });
  }

  /** 把已录入的纯数字层位写入顶部下拉框供切换 */
  function fillLayerOptions() {
    var sel = q('pt-layer-select');
    if (!sel) return;
    var cur = state.layerName || '';
    sel.innerHTML = '';
    // 只显示纯数字层位
    state.layers.forEach(function (l) {
      if (!/^\d+$/.test(String(l))) return;
      var o = document.createElement('option');
      o.value = l; o.textContent = l; sel.appendChild(o);
    });
    // 当前层位是纯数字但不在列表（如刚输入的新层位）则补一项，保证可见可选
    // ★ 仅在确有已录入层位时才补，避免无数据时把遗迹开口层位 cur 补成空下拉框的一项
    if (state.layers.length > 0 && cur && /^\d+$/.test(cur) && state.layers.indexOf(cur) < 0) {
      var extra = document.createElement('option');
      extra.value = cur; extra.textContent = cur; sel.appendChild(extra);
    }
    sel.value = cur;
    // ★ 是否显示层位选择只取决于后端已录入层位列表，绝不受遗迹开口层位 cur 影响
    var hasStat = state.layers.length > 0;
    sel.style.display = hasStat ? '' : 'none';
    var layerLbl = sel.parentNode ? sel.parentNode.querySelector('label.nc-layer-label') : null;
    if (layerLbl) layerLbl.style.display = hasStat ? '' : 'none';
  }

  /**
   * 切换层位：按顶部下拉框选中的已录入层位，重新加载该层位的数据与行清单。
   * 新层位请在「导入文件」时输入，导入成功后会自动出现在下拉框。
   */
  function applyLayer() {
    if (!state.relicCode) {
      if (global.layer) global.layer.msg('请先加载遗迹详情后再切换分层', { icon: 0 });
      return;
    }
    var sel = q('pt-layer-select');
    var layer = sel ? String(sel.value || '') : '';
    state.layerName = layer;
    state.parsed = null;
    var errBox = q('pt-import-errors'); if (errBox) errBox.innerHTML = '';
    loadPatternRows(function () {
      loadData(function () {
        if (global.__ptLayerIndex !== undefined) render();
      });
    });
  }

  /**
   * 重置弹窗视图（回到「有数据 / 无数据」态，清掉上一次的解析预览）
   */
  function resetImportView() {
    var errBox = q('pt-import-errors');
    if (errBox) errBox.innerHTML = '';
    setDialogMode(state.rows.length ? 'data' : 'empty');
  }

  /**
   * 解析表格文本并进入预览态
   * <p>文本来源统一走这里：Word 文档中的表格由后端解析后回传（TSV）。</p>
   */
  function handleParsedText(text) {
    if (!text || !text.trim()) {
      showImportError(['未能从文档中读取到表格内容']);
      return;
    }
    var res = global.RelicPotteryTypeImport
      ? global.RelicPotteryTypeImport.parseClipboardText(text)
      : { ok: false, errors: ['表格解析器未加载'], items: [], warnings: [] };
    if (!res.ok) {
      showImportError(res.errors || ['解析失败']);
      return;
    }
    state.parsed = res;
    renderPreview(res);
  }

  /**
   * 导入「器型统计表」Word 文档中的表格
   * <p>
   * ★ 输入是<b>附件文件</b>（.docx）而不是剪贴板文本：
   *   后端把文档里的表格按「Excel 复制到剪贴板」的语义展开合并单元格后转成 TSV，
   *   前端再用同一套固定列模型解析 ——
   *   <b>器形行由文档决定，列固定不变</b>。
   * </p>
   * <p>导入的同时，原件会存档为该遗迹的「器型统计表」附件。</p>
   */
  /** 用户选完文件后：有旧数据时提示覆盖，确认后以 replace 模式导入；取消则中止本次导入 */
  function prepareImportMode() {
    // ★ 导入即覆盖：每次导入都先删除旧数据，只保留最终那一份，不再弹确认框
    //   （原先用原生 window.confirm 同步阻塞主线程，在弹层上下文中会表现为「页面卡死」）
    state.importMode = 'replace';
    return true;
  }

  function importDocxFile() {
    if (!state.canEdit) {
      if (global.layer) global.layer.msg('只读模式：不可导入数据', { icon: 0 });
      return;
    }
    if (!state.relicCode) {
      if (global.layer) global.layer.msg('请先加载遗迹详情后再导入', { icon: 0 });
      return;
    }
    // ★ 先弹框输入层位数字（layui 异步 prompt，原生 prompt 会卡死弹层），确认后再选文件
    if (!global.layer || !global.layer.prompt) {
      if (global.layer) global.layer.msg('当前环境不支持分层输入', { icon: 0 });
      return;
    }
    global.layer.prompt({
      title: '请输入分层数字（若无分层，输入1）',
      formType: 0, value: state.layerName || '', maxlength: 64,
      btn: ['确定', '取消'], area: ['360px', 'auto']
    }, function (layerVal, promptIdx) {
      if (promptIdx !== undefined) global.layer.close(promptIdx);
      layerVal = String(layerVal == null ? '' : layerVal).trim();
      if (!/^\d+$/.test(layerVal)) {
        if (global.layer) global.layer.msg('分层只能输入数字（如 1、2、5），已取消导入', { icon: 0 });
        return;
      }
      // ★ 新增层位（此前未录入过）无历史数据，预览时跳过「相同/变更」比对
      state.skipCompare = state.layers.indexOf(layerVal) < 0;
      state.layerName = layerVal;
      // 新输入的层位补进下拉列表，使导入后顶部可见可选
      if (state.layers.indexOf(layerVal) < 0) state.layers.push(layerVal);
      fillLayerOptions();
      var sel = q('pt-layer-select'); if (sel) sel.value = layerVal;
      pickDocxFile();
    });
    return;
  }

  /** 选择统计表文档并解析（层位已在 layer.prompt 中确定） */
  function pickDocxFile() {
    var input = document.createElement('input');
    input.type = 'file';
    input.accept = '.docx';
    input.style.display = 'none';
    document.body.appendChild(input);
    input.onchange = function () {
      var file = input.files && input.files[0];
      document.body.removeChild(input);
      if (!file) return;
      if (!prepareImportMode()) return;
      var fd = new FormData();
      fd.append('relicCode', state.relicCode);
      fd.append('layerName', state.layerName || '');
      fd.append('file', file);
      var errBox = q('pt-import-errors');
      if (errBox) {
        errBox.innerHTML = '<div style="background:#fff9ec;border:1px solid #e8d5a8;color:#8a6d1f;padding:9px 12px;'
          + 'border-radius:8px;font-size:13px;">正在解析文档中的表格，请稍候…</div>';
      }
      fetch('/ncyz/relic/importPotteryTypeDocx', {
        method: 'POST', credentials: 'include', body: fd
      })
        .then(function (r) { return r.text(); })
        .then(function (txt) {
          // 后端统一包装为 {code,message,data}：data 即解析出的表格文本（TSV）
          var payload = null;
          try { payload = JSON.parse(txt); } catch (e) { payload = null; }
          if (!payload) {
            showImportError(['服务器返回异常，请重试']);
            return;
          }
          if (payload.code && payload.code !== '00000' && payload.code !== 'OK') {
            showImportError([payload.message || '解析失败']);
            return;
          }
          handleParsedText(payload.data || '');
        })
        .catch(function (e) {
          showImportError(['导入失败：' + e.message]);
        });
    };
    input.click();
  }

  /**
   * 显示解析错误
   */
  function showImportError(errors) {
    var box = q('pt-import-errors');
    var btn = q('pt-submit-btn');
    if (btn) btn.disabled = true;
    // 回到「有数据/无数据」态，隐藏上一次的预览
    setDialogMode(state.rows.length ? 'data' : 'empty');
    if (!box) return;
    var html = '<div style="background:#fff4ee;border:1px solid #f0c9a8;color:#a85b35;padding:9px 12px;'
      + 'border-radius:8px;font-size:13px;">';
    html += '<b>无法解析粘贴内容：</b><ul style="margin:6px 0 0;padding-left:18px;">';
    (errors || []).forEach(function (e) { html += '<li>' + esc(e) + '</li>'; });
    html += '</ul></div>';
    box.innerHTML = html;
  }

  /**
   * 渲染预览（矩阵形态 + 差异标记）
   */
  function renderPreview(res) {
    var head = q('pt-preview-head');
    var body = q('pt-preview-body');
    var btn = q('pt-submit-btn');
    var errBox = q('pt-import-errors');
    if (!head || !body) return;

    if (errBox) errBox.innerHTML = '';

    // 现有数据索引（用于差异标记）；新增层位无历史数据，跳过比对
    var exist = state.skipCompare ? {} : buildIndex(state.rows);

    // 解析出的器形顺序
    var patterns = res.patternNames.slice();
    // ★ 列是固定的：预览表头一律用解析器给出的固定 10 列
    //   （夹砂红/灰/褐/黑/黑皮 + 泥质红/灰/褐/黑/黑皮），
    //   与网页矩阵、Word 模板同构，不随剪贴板内容变化。
    //   剪贴板里没有对应列的固定列仍会显示，只是全为「—」。
    var dataCols = [];
    if (res.columns) {
      res.columns.forEach(function (c) {
        if (c.isTotal || !c.texture || !c.color) return;
        dataCols.push({
          textureType: c.texture.code,
          colorType: c.color.code,
          bodyColor: c.bodyColor || '',
          label: c.texture.name + '/' + c.color.name
        });
      });
    }
    // 兜底：解析器未给出列信息时，从解析出的数据项反推
    if (!dataCols.length) {
      var colSeen = {};
      res.items.forEach(function (it) {
        var k = it.textureType + '|' + it.colorType + '|' + (it.bodyColor || '');
        if (colSeen[k]) return;
        colSeen[k] = true;
        dataCols.push({
          textureType: it.textureType, colorType: it.colorType,
          bodyColor: it.bodyColor || '', label: it.textureName + '/' + it.colorName
        });
      });
    }

    // 表头
    var headHtml = '<th style="text-align:left;">器形</th>';
    dataCols.forEach(function (c) { headHtml += '<th>' + esc(c.label) + '</th>'; });
    headHtml += '<th>合计</th>';
    head.innerHTML = headHtml;

    // 表体
    var bodyHtml = '';
    var addCount = 0, chgCount = 0, sameCount = 0;
    var byPattern = {};
    res.items.forEach(function (it) {
      var k = it.textureType + '|' + it.colorType + '|' + (it.bodyColor || '') + '|' + it.patternName;
      byPattern[k] = it;
    });

    patterns.forEach(function (p) {
      bodyHtml += '<tr><td class="pt-rowhead">' + esc(p) + '</td>';
      var rowTotal = 0;
      dataCols.forEach(function (c) {
        var k = c.textureType + '|' + c.colorType + '|' + c.bodyColor + '|' + p;
        var it = byPattern[k];
        var old = exist[k];
        if (!it) {
          bodyHtml += '<td class="pt-none">—</td>';
          return;
        }
        rowTotal += it.pieceCount;
        var cls = 'pt-new', mark = '';
        if (old && !state.skipCompare) {
          var oldW = Number(old.pieceCount);
          if (Math.abs(oldW - it.pieceCount) < 1e-9) { cls = 'pt-same'; mark = '（相同）'; sameCount++; }
          else { cls = 'pt-chg'; mark = '（原 ' + fmtNum(oldW) + '）'; chgCount++; }
        } else {
          addCount++;
        }
        bodyHtml += '<td class="' + cls + '">' + esc(fmtNum(it.pieceCount)) + mark + '</td>';
      });
      bodyHtml += '<td class="pt-total">' + esc(fmtNum(rowTotal)) + '</td></tr>';
    });
    body.innerHTML = bodyHtml;

    // 汇总
    var total = 0;
    res.items.forEach(function (it) { total += it.pieceCount; });
    var sumEl = q('pt-preview-sum');
    if (sumEl) {
      sumEl.innerHTML = '<span>共识别 <b>' + res.patternCount + '</b> 种器形、<b>' + res.items.length + '</b> 个数据格</span>'
        + '<span>新增 <b>' + addCount + '</b> 格</span>'
        + (state.skipCompare ? '' : '<span>变更 <b>' + chgCount + '</b> 格</span>'
          + '<span>相同 <b>' + sameCount + '</b> 格</span>')
        + '<span>合计 <b>' + esc(fmtNum(total)) + '</b> 件</span>';
    }
    if (res.warnings && res.warnings.length) {
      var wBox = q('pt-import-errors');
      if (wBox) {
        wBox.innerHTML = '<div style="background:#fff9ec;border:1px solid #e8d5a8;color:#8a6d1f;padding:9px 12px;'
          + 'border-radius:8px;font-size:13px;"><b>提示：</b><ul style="margin:6px 0 0;padding-left:18px;">'
          + res.warnings.map(function (w) { return '<li>' + esc(w) + '</li>'; }).join('')
          + '</ul></div>';
      }
    }
    // 切换到预览态
    setDialogMode('preview');
    // ★ 每次进入预览态都把「确认导入」按钮复位为可用态，避免上一次导入成功后
    //   残留的「导入中…」文案 + disabled 让本次无法确认导入
    if (btn) { btn.disabled = false; btn.innerHTML = '<iconify-icon icon="lucide:check"></iconify-icon>确认导入'; }
    // 预览矩阵高度与数据态不同，需按新内容重算弹层尺寸
    fitDialogSize();
  }

  /**
   * 提交批量导入
   * <p>
   * ★ 允许「有器形行但无数值」的情况提交：此时 items 为空，提交目的只是
   *   让后端按剪贴板顺序重建行清单（用户在 Excel 里预留的空白器形行照样成为矩阵行，
   *   随后可手工填值）。
   * </p>
   */
  function submitImport() {
    if (!state.parsed) return;
    if (!state.parsed.items.length && !state.parsed.patternNames.length) return;
    if (state.submitting) return;
    state.submitting = true;
    var btn = q('pt-submit-btn');
    if (btn) { btn.disabled = true; btn.textContent = '导入中…'; }

    var body = {
      relicCode: state.relicCode,
      layerName: state.layerName,
      mode: state.importMode || 'cover',
      // ★ 剪贴板中的器形顺序（已去重、保持出现顺序）：
      //   后端据此重建该遗迹的器形行清单 → 矩阵的行随剪贴板内容自动变化，
      //   不再由固定字典决定行的集合与顺序
      patternRows: state.parsed.patternNames.slice(),
      items: state.parsed.items.map(function (it) {
        return {
          textureType: it.textureType,
          colorType: it.colorType,
          bodyColor: it.bodyColor || '',
          patternName: it.patternName,
          pieceCount: it.pieceCount,
          remark: null
        };
      })
    };

    fetch('/ncyz/relic/addPotteryTypeBatch', {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json;charset=UTF-8' },
      body: JSON.stringify(body)
    })
      .then(function (r) { return r.text(); })
      .then(function (txt) {
        var code = null, msg = '';
        if (txt && txt.trim().charAt(0) === '{') {
          try { var j = JSON.parse(txt); code = j.code; msg = j.message; } catch (e) { }
        }
        if (code && code !== '00000' && code !== 'OK') {
          throw new Error(msg || '导入失败');
        }
        if (global.layer) global.layer.msg('导入成功', { icon: 1 });
        // ★ 复位提交态：否则下次点击「确认导入」会被 if (state.submitting) 拦截而不执行，
        //   且按钮会一直停留在「导入中…」
        state.submitting = false;
        if (btn) { btn.disabled = false; btn.innerHTML = '<iconify-icon icon="lucide:check"></iconify-icon>确认导入'; }
        // 导入后回到矩阵视图（不关闭弹窗），用户可立即查看/继续编辑
        state.parsed = null;
        var errBox2 = q('pt-import-errors');
        if (errBox2) errBox2.innerHTML = '';
        // ★ 导入后须重新加载器形行清单（后端已按剪贴板顺序重建），
        //   否则矩阵仍显示导入前的行集合
        loadLayers(function () {
          loadPatternRows(function () {
            loadData(function () {
              if (global.__ptLayerIndex !== undefined) render();
            });
          });
        });
        // ★ 原件已覆盖存档，刷新遗迹详情以更新附件卡片（只保留最终那一份）
        if (global.fetchRelicDetail) global.fetchRelicDetail();
      })
      .catch(function (e) {
        if (global.layer) global.layer.msg('导入失败：' + e.message, { icon: 2 });
        state.submitting = false;
        if (btn) { btn.disabled = false; btn.innerHTML = '<iconify-icon icon="lucide:check"></iconify-icon>确认导入'; }
      });
  }

  /* ---------------- Word 模板 / 统计表下载 ---------------- */

  /**
   * 通过隐藏 iframe 触发文件下载
   * <p>★ 项目铁律：下载端点一律 ResponseEntity<byte[]>，前端用隐藏 iframe 同步下载，
   *   禁 fetch → blob（大文件会因 Blob URL 回收时机不稳而中断）。</p>
   * <p>服务端出错时返回的是 JSON（而非文件流），iframe 载入后读到的正文以「{」开头，
   *   据此提示错误信息；正常下载时 iframe 正文为空，视为成功。</p>
   *
   * @param {String} url 下载接口地址（已含查询串）
   * @param {String} okMsg 成功提示文案
   */
  function downloadByIframe(url, okMsg) {
    var frame = document.createElement('iframe');
    frame.style.display = 'none';
    frame.name = 'pt_docx_frame_' + (+new Date());
    var handled = false;
    function finishWithError(msg) {
      if (handled) { return; }
      handled = true;
      if (global.layer) global.layer.msg(msg || '下载失败', { icon: 2 });
      setTimeout(function () { try { document.body.removeChild(frame); } catch (e) { } }, 3000);
    }
    frame.onload = function () {
      try {
        var doc = frame.contentDocument || (frame.contentWindow && frame.contentWindow.document);
        var txt = doc && doc.body ? (doc.body.innerText || '') : '';
        if (txt && txt.trim().charAt(0) === '{') {
          var msg = '';
          try {
            var j = JSON.parse(txt);
            msg = j && j.message ? j.message : '';
          } catch (e) { }
          finishWithError(msg);
        }
      } catch (e) { /* 跨域/无权限读取时忽略，按成功（已触发下载）处理 */ }
    };
    frame.onerror = function () {
      finishWithError('下载失败：下载被浏览器拦截，请允许本站点下载或重试');
    };
    document.body.appendChild(frame);
    // 关键：在用户手势内同步发起原生下载
    frame.src = url;
    setTimeout(function () {
      if (handled) { return; }
      handled = true;
      if (global.layer) global.layer.msg(okMsg, { icon: 1, time: 3000 });
      setTimeout(function () { try { document.body.removeChild(frame); } catch (e) { } }, 6000);
    }, 1500);
  }

  /**
   * 下载 Word 统计表（样式与模板一致，表格内含实际数据）
   */
  function downloadWordStat() {
    if (!state.relicCode) {
      if (global.layer) global.layer.msg('请先加载遗迹详情后再下载', { icon: 0 });
      return;
    }
    if (!state.rows.length) {
      if (global.layer) global.layer.msg('当前遗迹暂无统计数据，请先录入数据', { icon: 0 });
      return;
    }
    var url = '/ncyz/relic/downloadPotteryTypeStat?relicCode=' + encodeURIComponent(state.relicCode)
      + '&layerName=' + encodeURIComponent(state.layerName || '');
    downloadByIframe(url, '统计表已开始下载（' + state.relicCode + '器型统计表.docx）');
  }

  /* ---------------- 对外接口 ---------------- */

  /**
   * 设置可编辑态
   * <p>只读时：矩阵单元格置 readonly，弹窗内「导入文件」按钮隐藏；
   * Word 下载按钮不受影响（下载是只读操作，只读角色也应可导出）。</p>
   */
  function setEditable(editable) {
    state.canEdit = !!editable;
    // 已渲染的矩阵单元格同步置只读
    var cells = document.querySelectorAll('.nc-pt-table td.pt-cell input');
    for (var i = 0; i < cells.length; i++) {
      cells[i].readOnly = !state.canEdit;
    }
    // 弹窗内的录入类按钮
    var pasteBtn = q('pt-btn-paste');
    // 按钮显隐按「数据有无」互斥切换；只读时导入按钮额外隐藏
    updateWordDownloadButtons();
    if (pasteBtn && !state.canEdit) pasteBtn.style.display = 'none';
    var tip = q('pt-dialog-tip');
    if (tip && !state.canEdit) tip.textContent = '只读模式：可查看数据，不可录入';
  }

  global.RelicPotteryType = {
    /**
     * 初始化：绑定事件、加载数据
     * @param {Object} opts {relicCode, layerName, canEdit}
     */
    init: function (opts) {
      opts = opts || {};
      state.relicCode = opts.relicCode || '';
      state.layerName = '';
      state.canEdit = !!opts.canEdit;

      // 单元格失焦保存：★ 必须用 document 级事件委托。
      //   layui layer.open 注入的是模板 DOM 的副本，事件绑在模板节点上不会作用于弹层中的副本。
      if (!state.cellBound) {
        state.cellBound = true;
        document.addEventListener('focusout', function (e) {
          var t = e.target;
          if (t && t.tagName === 'INPUT' && t.closest && t.closest('td.pt-cell')
            && t.closest('.nc-pt-table')) {
            onCellBlur(t);
          }
        });
        // 删除器形行按钮：同样是 document 级委托（弹层是模板副本）
        document.addEventListener('click', function (e) {
          var btn = e.target && e.target.closest ? e.target.closest('[data-pt-del-pattern]') : null;
          if (!btn) return;
          e.preventDefault();
          e.stopPropagation();
          deletePatternRow(btn.getAttribute('data-pt-del-pattern'));
        });
      }

      // 只加载字典与行清单，不渲染（数据在弹窗打开时按需加载）
      loadPatterns(function () { });
      loadPatternRows(function () { });
    },

    /**
     * 详情加载完成后刷新（遗迹编号/层位/可编辑态可能已变）
     */
    refresh: function (opts) {
      opts = opts || {};
      if (opts.relicCode !== undefined) state.relicCode = opts.relicCode || '';
      /* 层位不再取遗迹开口层位：由用户在弹窗顶部层位框输入/切换 */
      if (opts.canEdit !== undefined) state.canEdit = !!opts.canEdit;
      loadPatterns(function () { });
      loadPatternRows(function () { });
    },

    render: render,
    renderPreview: renderPreview,
    setEditable: setEditable,
    openDialog: openDialog,
    closeImport: closeImport,
    importDocxFile: importDocxFile,
    submitImport: submitImport,
    deletePatternRow: deletePatternRow,
    downloadWordStat: downloadWordStat,
    applyLayer: applyLayer,
    loadLayers: loadLayers
  };

})(typeof window !== 'undefined' ? window : this);
