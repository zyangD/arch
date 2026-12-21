/**
 * 陶片数量统计表 —— Excel 粘贴解析器
 *
 * 用途：把用户从 Excel 复制的「陶片数量统计表」区域，解析成可直接入库的长表项数组。
 *
 * 源表结构（三层表头交叉统计矩阵）：
 *   列方向：陶质(夹砂/泥质) → 陶色(红/灰/褐/黑/黑皮/白/灰皮) → 数值
 *            「黑皮」不再细分胎色；历史数据中的"红褐胎"由归一化兼容
 *   行方向：纹饰（素面/中绳纹/弦纹/…）
 *   尾部：小计 / 百分比 / 合计 / 百分比 四行汇总（不入库，需跳过）
 *
 * 解析三步：
 *   ① 定位表头区：找到含「陶质/陶色」的行，并确定数据区起始行
 *   ② 逐列解析复合语义（陶质 / 陶色 / 胎色）
 *   ③ 逐行取纹饰名作为行标签，跳过汇总行
 *
 * 合并单元格兼容性：
 *   Excel 复制到剪贴板时，纵向/横向合并的单元格值会被展开到每个格子；
 *   而用 openpyxl 之类工具读到的原始文件里，合并区只有左上角有值。
 *   本解析器两种都能处理：某列若自带陶质词则用自身的，
 *   否则向前继承最近的、含陶质词的列（合并区在横向上的传播）。
 *
 * 输出：{ ok, items, columns, rows, errors, warnings, headerRow }
 *
 * 依赖：无（纯文本解析），挂载为 global.RelicPotteryCountImport
 */
(function (global) {
  'use strict';

  /* ---------------- 字典 ---------------- */

  // 陶质：1=夹砂，2=泥质
  var TEXTURES = [
    { code: 1, name: '夹砂', keys: ['夹砂'] },
    { code: 2, name: '泥质', keys: ['泥质'] }
  ];

  // 陶色：1=红，2=灰,3=褐,4=黑,5=黑皮,6=白,7=灰皮
  // ★ 匹配顺序：「黑皮」必须先于「黑」、「灰皮」必须先于「灰」，否则会被误判
  var COLORS = [
    { code: 5, name: '黑皮', keys: ['黑皮'] },
    { code: 1, name: '红', keys: ['红'] },
    { code: 7, name: '灰皮', keys: ['灰皮'] },
    { code: 2, name: '灰', keys: ['灰'] },
    { code: 3, name: '褐', keys: ['褐'] },
    { code: 4, name: '黑', keys: ['黑'] },
    { code: 6, name: '白', keys: ['白'] }
  ];

  // ★★ 固定数据列（14 列）：矩阵的数据列集合与顺序永远固定，不随剪贴板表头变化
  //   顺序与网页矩阵 / Word 模板严格一致：
  //   夹砂（红 灰 褐 黑 黑皮 白 灰皮） + 泥质（红 灰 褐 黑 黑皮 白 灰皮）
  //   剪贴板的数据列按「位置」对上（纹饰名列的下一列起连续 14 列），
  //   因此源 Excel（17 列）、Word 统计表（18 列）、网页矩阵（18 列）三种来源都能对齐。
  var FIXED_DATA_COLUMNS = [
    { textureCode: 1, textureName: '夹砂', colorCode: 1, colorName: '红', bodyColor: '' },
    { textureCode: 1, textureName: '夹砂', colorCode: 2, colorName: '灰', bodyColor: '' },
    { textureCode: 1, textureName: '夹砂', colorCode: 3, colorName: '褐', bodyColor: '' },
    { textureCode: 1, textureName: '夹砂', colorCode: 4, colorName: '黑', bodyColor: '' },
    { textureCode: 1, textureName: '夹砂', colorCode: 5, colorName: '黑皮', bodyColor: '' },
    { textureCode: 1, textureName: '夹砂', colorCode: 6, colorName: '白', bodyColor: '' },
    { textureCode: 1, textureName: '夹砂', colorCode: 7, colorName: '灰皮', bodyColor: '' },
    { textureCode: 2, textureName: '泥质', colorCode: 1, colorName: '红', bodyColor: '' },
    { textureCode: 2, textureName: '泥质', colorCode: 2, colorName: '灰', bodyColor: '' },
    { textureCode: 2, textureName: '泥质', colorCode: 3, colorName: '褐', bodyColor: '' },
    { textureCode: 2, textureName: '泥质', colorCode: 4, colorName: '黑', bodyColor: '' },
    { textureCode: 2, textureName: '泥质', colorCode: 5, colorName: '黑皮', bodyColor: '' },
    { textureCode: 2, textureName: '泥质', colorCode: 6, colorName: '白', bodyColor: '' },
    { textureCode: 2, textureName: '泥质', colorCode: 7, colorName: '灰皮', bodyColor: '' }
  ];

  // ★ 表头特征词：用于判定「这一行还在表头区」
  //   源表表头有 2~5 行（陶质行 / 陶色行 / 胎色行），Word 与网页矩阵是 2 行。
  var HEADER_FEATURE_WORDS = ['陶质', '陶色', '夹砂', '泥质', '黑皮', '灰皮', '白', '红褐胎',
    '百分比', '合计', '红', '灰', '褐', '黑'];

  // 汇总行行标签关键词：命中即跳过该行（汇总值由系统实时计算，不入库）
  var SUMMARY_KEYS = ['小计', '合计', '百分比'];

  // 表头定位关键词
  var HEADER_KEYS = ['陶质', '陶色'];

  // 层级标签词：出现在行标签列中，不是真正的纹饰名
  var HIERARCHY_LABELS = ['陶质', '陶色', '纹饰', '纹', '饰'];

  /* ---------------- 工具 ---------------- */

  /**
   * 文本归一化：去首尾空白、去所有空白字符（含全角空格）
   * 源表存在「夹    砂」「陶  质」这类用空格分隔的写法，必须先归一才能匹配
   */
  function norm(v) {
    if (v === null || v === undefined) return '';
    return String(v)
      .replace(/[\u00a0\u3000]/g, '')
      .replace(/[\s]+/g, '')
      .replace(/[‍﻿]/g, '')
      .trim();
  }

  /**
   * 判断单元格是否为空
   */
  function isBlank(v) {
    if (v === null || v === undefined) return true;
    if (typeof v === 'string') return norm(v) === '';
    return false;
  }

  /**
   * 判断是否为数值（支持 "1,480" 这类带千分位的写法）
   * @returns {number|null} 合法返回数字，否则返回 null
   */
  function toNumber(v) {
    if (v === null || v === undefined || v === '') return null;
    if (typeof v === 'number') return isFinite(v) ? v : null;
    var s = String(v).replace(/[\s,，]/g, '');
    if (s === '') return null;
    if (!/^-?\d+(\.\d+)?$/.test(s)) return null;
    var n = parseFloat(s);
    return isFinite(n) ? n : null;
  }

  /**
   * 在一段文本中匹配字典项
   * @param {string} text 已归一化的文本
   * @param {Array} dict 字典数组
   * @returns {Object|null}
   */
  function matchDict(text, dict) {
    if (!text) return null;
    for (var i = 0; i < dict.length; i++) {
      for (var k = 0; k < dict[i].keys.length; k++) {
        if (text.indexOf(dict[i].keys[k]) >= 0) {
          return dict[i];
        }
      }
    }
    return null;
  }

  /**
   * 判断行标签是否为汇总行（小计/合计/百分比）
   */
  function isSummaryRow(text) {
    if (!text) return false;
    for (var i = 0; i < SUMMARY_KEYS.length; i++) {
      if (text.indexOf(SUMMARY_KEYS[i]) >= 0) return true;
    }
    return false;
  }

  /**
   * 判断文本是否只是层级标签词（陶质/陶色/纹饰/纹/饰），不是真正的纹饰名
   */
  function isHierarchyLabel(text) {
    if (!text) return true;
    for (var i = 0; i < HIERARCHY_LABELS.length; i++) {
      if (text === HIERARCHY_LABELS[i]) return true;
    }
    return false;
  }

  /* ---------------- 步骤① 定位表头区与数据区 ---------------- */

  /**
   * 定位表头区起始行
   * 源表第 1 行是「陶  质 | 夹  砂 | 泥  质 | 合」，
   * 命中关键词数不足 2，故不能用探方页 findHeader 的「命中≥2」策略。
   * @returns {number} 表头起始行下标，未找到返回 -1
   */
  function findHeaderRow(aoa) {
    var limit = Math.min(aoa.length, 10);
    for (var i = 0; i < limit; i++) {
      var line = aoa[i] || [];
      for (var j = 0; j < line.length; j++) {
        var t = norm(line[j]);
        if (!t) continue;
        for (var k = 0; k < HEADER_KEYS.length; k++) {
          if (t.indexOf(HEADER_KEYS[k]) >= 0) {
            return i;
          }
        }
      }
    }
    return -1;
  }

  /**
   * 判断某一行是否仍属于表头区
   * <p>判据 = 「含表头特征词」且「整行不含任何数值」。</p>
   * <p>★ 为什么不用「含数字」判数据区：用户在 Excel 里预留的空白纹饰行
   *   （先占位、稍后手工填值）不含数字，按「含数字」判定会被误当表头丢掉，
   *   该纹饰就不会成为矩阵中的一行 —— 与「行集合完全由剪贴板决定」相悖。</p>
   * <p>★ 为什么不用「出现像纹饰名的文本」判数据区：Word 统计表 / 网页矩阵的
   *   斜线角标格是「陶色\纹饰」，复制后归一化成「陶色纹饰」，会被误当成纹饰名，
   *   于是表头的陶色行被当成第一条纹饰行 → 陶色列全部丢失。</p>
   */
  function isHeaderLikeRow(line) {
    var hasFeature = false;
    for (var j = 0; j < line.length; j++) {
      var raw = line[j];
      if (isBlank(raw)) continue;
      // 含数字 → 一定是数据行
      if (toNumber(raw) !== null) return false;
      var t = norm(raw);
      for (var k = 0; k < HEADER_FEATURE_WORDS.length; k++) {
        if (t.indexOf(HEADER_FEATURE_WORDS[k]) >= 0) { hasFeature = true; break; }
      }
    }
    return hasFeature;
  }

  /**
   * 定位数据区起始行
   * <p>表头区可能有多行（陶质行 / 陶色行 / 胎色行），其下才是数据行。
   *   从表头起始行往下逐行跳过「仍属表头区」的行，第一个非表头行即数据区起点。</p>
   * @returns {number} 数据区起始行下标，未找到返回 -1
   */
  function findDataStart(aoa, headerRow) {
    for (var r = headerRow + 1; r < aoa.length; r++) {
      if (!isHeaderLikeRow(aoa[r] || [])) return r;
    }
    // 兜底：整块都被判成表头行 → 退回「第一个含数字的行」
    for (var r2 = headerRow + 1; r2 < aoa.length; r2++) {
      var line = aoa[r2] || [];
      for (var j = 0; j < line.length; j++) {
        if (toNumber(line[j]) !== null) {
          return r2;
        }
      }
    }
    return -1;
  }

  /* ---------------- 步骤② 逐列解析复合语义 ---------------- */

  /**
   * 解析单列的语义（陶质 / 陶色 / 胎色）
   * <p>合并单元格兼容：若某列自身文本里没有陶质词（如合并区只在最左列有值），
   *   则向前继承最近的、含陶质词的列的陶质，并用 own 标记区分「自带」与「继承」。</p>
   * @returns {Object} {texture, color, bodyColor, own}
   */
  function parseColumnSemantics(texts, prevTexture) {
    var joined = texts.join('');
    var ownTex = matchDict(joined, TEXTURES);
    var tex = ownTex || prevTexture || null;
    var rest = joined;
    if (ownTex) rest = joined.split(ownTex.name).join('');
    var colr = matchDict(rest, COLORS);
    var bodyRest = rest;
    if (colr) bodyRest = bodyRest.split(colr.name).join('');
    bodyRest = bodyRest.replace(/[\d.]/g, '');
    var body = '';
    if (bodyRest && bodyRest.length <= 10 && !isHierarchyLabel(bodyRest)) body = bodyRest;
    return { texture: tex, color: colr, bodyColor: body, own: !!ownTex };
  }

  /**
   * 找「陶质 + 陶色」对应的固定列下标
   * @returns {number} 固定列下标，未命中返回 -1
   */
  function fixedColumnIndex(textureCode, colorCode) {
    for (var i = 0; i < FIXED_DATA_COLUMNS.length; i++) {
      var fx = FIXED_DATA_COLUMNS[i];
      if (fx.textureCode === textureCode && fx.colorCode === colorCode) return i;
    }
    return -1;
  }

  /**
   * 建立「固定列 ← 剪贴板列」的映射
   * <p>
   * ★★ 本表的数据列是<b>固定的 14 列</b>（夹砂红/灰/褐/黑/黑皮/白/灰皮 + 泥质红/灰/褐/黑/黑皮/白/灰皮），
   *   顺序与网页矩阵、Word 模板严格一致，<b>不随剪贴板表头变化</b>。
   * </p>
   * <p>
   * 对应规则（按位置）：从纹饰名列的下一列开始，连续 14 列依次对应固定列。
   *   源 Excel 是「层级标签 | 纹饰名 | 14 数据列 | 合计」，
   *   Word 统计表与网页矩阵是「竖排纹饰窄列 | 纹饰名 | 14 数据列 | 合计 | 百分比」，
   *   三者的纹饰名都在第 2 位、数据列都从第 3 位起，故位置对齐对三种来源都成立。
   * </p>
   * <p>
   * 语义纠正：若表头区能解析出某列的陶质/陶色（该列自带陶质词才可信），
   *   且与按位置对应的固定列不一致（例如用户只复制了泥质组那几列，位置会整体前移），
   *   则改用语义对应的固定列；反之若位置列明确属于别的固定列，该固定列视为无来源。
   * </p>
   *
   * @param {Number} labelCol 纹饰名列下标
   * @returns {Array} columns，固定 14 项，每项 {index, texture, color, bodyColor, isTotal, label}
   *                 index = -1 表示该固定列在剪贴板中没有对应列
   */
  function resolveColumns(aoa, headerRow, dataStart, labelCol) {
    var maxCol = 0;
    for (var i = 0; i < aoa.length; i++) {
      var len = (aoa[i] || []).length;
      if (len > maxCol) maxCol = len;
    }

    // ---- 1) 收集表头区各列文本（纵向合并：值只在左上角，故需收集整段）----
    var texts = [];
    for (var c = 0; c < maxCol; c++) {
      var list = [];
      for (var r = headerRow; r < dataStart; r++) {
        var cell = (aoa[r] || [])[c];
        if (!isBlank(cell)) {
          var t = norm(cell);
          if (list.indexOf(t) < 0) list.push(t);
        }
      }
      texts.push(list);
    }

    // ---- 2) 逐列解析语义（合并区向前继承陶质）----
    var sem = [];
    var lastTexture = null;
    for (var c2 = 0; c2 < maxCol; c2++) {
      var s = parseColumnSemantics(texts[c2], lastTexture);
      if (s.texture) lastTexture = s.texture;
      sem.push(s);
    }

    // ---- 3) 语义 → 固定列 的候选（同一固定列取第一个命中的列）----
    //   ★ 陶质允许「向前继承」（合并单元格未展开时，只有合并区最左列有「夹砂/泥质」），
    //     继承是源表两种形态的通用规则，不能因「非自带」就丢弃语义。
    var semPick = {};
    for (var c3 = 0; c3 < maxCol; c3++) {
      var sc = sem[c3];
      if (!sc || !sc.texture || !sc.color) continue;
      var hit = fixedColumnIndex(sc.texture.code, sc.color.code);
      if (hit >= 0 && semPick[hit] === undefined) semPick[hit] = c3;
    }

    // ---- 4) 位置对应：纹饰名列的下一列起连续 14 列 ----
    var posStart = (labelCol < 0 ? 1 : labelCol) + 1;
    var used = {};
    var assign = [];
    // 4a) 语义明确的列优先
    for (var g = 0; g < FIXED_DATA_COLUMNS.length; g++) {
      if (semPick[g] !== undefined) {
        assign[g] = semPick[g];
        used[semPick[g]] = true;
      }
    }
    // 4b) 其余固定列按位置补齐（跳过已被占用的列，避免同一列被两个固定列抢）
    for (var g2 = 0; g2 < FIXED_DATA_COLUMNS.length; g2++) {
      if (assign[g2] !== undefined) continue;
      var pos = posStart + g2;
      if (pos < 0 || pos >= maxCol) continue;
      if (used[pos]) continue;
      // 位置列若明确属于别的固定列 → 本固定列在剪贴板中没有来源，不用位置
      var ps = sem[pos];
      if (ps && ps.own && ps.texture && ps.color) {
        var other = fixedColumnIndex(ps.texture.code, ps.color.code);
        if (other >= 0 && other !== g2) continue;
      }
      assign[g2] = pos;
      used[pos] = true;
    }

    // ---- 5) 输出固定的 14 列 ----
    var columns = [];
    for (var g3 = 0; g3 < FIXED_DATA_COLUMNS.length; g3++) {
      var fx2 = FIXED_DATA_COLUMNS[g3];
      var idx = assign[g3] === undefined ? -1 : assign[g3];
      columns.push({
        index: idx,
        texture: { code: fx2.textureCode, name: fx2.textureName },
        color: { code: fx2.colorCode, name: fx2.colorName },
        bodyColor: fx2.bodyColor,
        isTotal: false,
        label: fx2.textureName + '/' + fx2.colorName + (fx2.bodyColor ? '/' + fx2.bodyColor : '')
      });
    }
    return columns;
  }

  /* ---------------- 步骤③ 解析行标签与数据区 ---------------- */

  /**
   * 判断某列右侧是否存在数值列
   * <p>数据列一定在纹饰名列右边，用它来区分「纹饰名列」与「层级标签列/空列」。</p>
   */
  function hasNumericOnRight(aoa, dataStart, col) {
    for (var c = col + 1; c < maxColOf(aoa); c++) {
      for (var r = dataStart; r < aoa.length; r++) {
        var v = (aoa[r] || [])[c];
        if (!isBlank(v) && toNumber(v) !== null) return true;
      }
    }
    return false;
  }

  /**
   * 取整块数据的最大列数
   */
  function maxColOf(aoa) {
    var max = 0;
    for (var i = 0; i < aoa.length; i++) {
      var len = (aoa[i] || []).length;
      if (len > max) max = len;
    }
    return max;
  }

  /**
   * 找纹饰名所在的列
   * <p>源表纹饰名在 B 列（第 2 列）；A 列是「陶质/陶色/纹饰/纹/饰」这类层级标签。</p>
   * <p>★ 判据：数据区里能取到真正的纹饰名（排除层级标签词与汇总词），
   *   且<b>该列右侧存在数值列</b> —— 数据列一定在纹饰名列右边，
   *   这样前面几列是层级标签或空列时也能稳定定位。</p>
   */
  function resolveLabelColumn(aoa, headerRow, dataStart) {
    var maxCol = maxColOf(aoa);
    var fallback = -1;
    for (var c = 0; c < maxCol; c++) {
      var hit = false;
      for (var r = dataStart; r < Math.min(aoa.length, dataStart + 40); r++) {
        var cell = (aoa[r] || [])[c];
        if (isBlank(cell)) continue;
        var t = norm(cell);
        if (isSummaryRow(t)) continue;
        if (isHierarchyLabel(t)) continue;
        if (t.length > 20) continue;
        hit = true;
        break;
      }
      if (!hit) continue;
      if (fallback < 0) fallback = c;
      if (hasNumericOnRight(aoa, dataStart, c)) return c;
    }
    return fallback >= 0 ? fallback : 1;
  }

  /**
   * 取一行的"行标签候选"文本（用于识别汇总行）
   * <p>源表汇总行的小计/合计文字写在 A 列，而纹饰名在 B 列且为空，
   * 故判断汇总行时必须同时看标签列的前几列。</p>
   */
  function rowSummaryText(line, labelCol) {
    for (var c = 0; c < labelCol + 1 && c < line.length; c++) {
      if (isBlank(line[c])) continue;
      var t = norm(line[c]);
      if (isSummaryRow(t)) return t;
    }
    return '';
  }

  /* ---------------- 主解析入口 ---------------- */

  /**
   * 解析 AOA（二维数组）为长表项
   *
   * @param {Array} aoa 二维数组（第一行为表头）
   * @returns {Object} { ok, items, columns, rows, errors, warnings, headerRow }
   */
  function parse(aoa) {
    var result = {
      ok: false,
      items: [],
      columns: [],
      patternNames: [],
      patternCount: 0,
      errors: [],
      warnings: [],
      headerRow: -1
    };

    if (!aoa || !aoa.length) {
      result.errors.push('粘贴内容为空');
      return result;
    }

    // ① 定位表头区与数据区
    var headerRow = findHeaderRow(aoa);
    if (headerRow < 0) {
      result.errors.push('未找到表头：请确认复制区域包含「陶质 / 陶色」表头行');
      return result;
    }
    result.headerRow = headerRow;

    var dataStart = findDataStart(aoa, headerRow);
    if (dataStart < 0) {
      result.errors.push('未找到纹饰行：请确认复制区域包含「纹饰」名称列');
      return result;
    }

    // ② 定位纹饰名列 → ③ 建立「固定列 ← 剪贴板列」映射
    var labelCol = resolveLabelColumn(aoa, headerRow, dataStart);
    result.labelCol = labelCol;
    var columns = resolveColumns(aoa, headerRow, dataStart, labelCol);
    result.columns = columns;

    // 有效数据列：固定 14 列中在剪贴板里能找到对应列的那些（index >= 0）
    var dataCols = columns.filter(function (c) {
      return !c.isTotal && c.texture && c.color && c.index >= 0;
    });
    if (!dataCols.length) {
      result.errors.push('未识别到数据列：请确认复制区域包含「纹饰名」列及其右侧的数量数据列（最多 14 列：夹砂红/灰/褐/黑/黑皮/白/灰皮 + 泥质红/灰/褐/黑/黑皮/白/灰皮）');
      return result;
    }
    var seen = {};   // 同批次内去重：同格只保留最后一次
    var rowCount = 0;

    for (var r = dataStart; r < aoa.length; r++) {
      var line = aoa[r] || [];

      // 汇总行（小计/合计/百分比）：跳过，不入库
      if (rowSummaryText(line, labelCol)) continue;

      var label = norm(line[labelCol]);

      // 纹饰名为空但该行有数值 → 警告（可能是漏填纹饰名），跳过该行不入库
      if (!label) {
        var hasValue = false;
        for (var d = 0; d < dataCols.length; d++) {
          if (toNumber(line[dataCols[d].index]) !== null) { hasValue = true; break; }
        }
        if (hasValue) {
          result.warnings.push('Excel 第 ' + (r + 1) + ' 行有数值但纹饰名称为空，已跳过');
        }
        continue;
      }

      // 该行是否有有效数值，没有则整行跳过（避免把空行变成一条 0 记录）
      var rowHasNumber = false;
      for (var e = 0; e < dataCols.length; e++) {
        if (toNumber(line[dataCols[e].index]) !== null) { rowHasNumber = true; break; }
      }

      // ★ 纹饰行集合完全由剪贴板内容决定：
      //   只要剪贴板里出现了该纹饰名，就登记为一个行（行序 = 出现顺序），
      //   即使该行所有格都为空（用户随后可手工填值）。
      //   这样矩阵的行不再由固定字典控制，而是随剪贴板自动变化。
      if (result.patternNames.indexOf(label) < 0) result.patternNames.push(label);

      if (!rowHasNumber) continue;

      rowCount++;

      // 逐列取值
      for (var f = 0; f < dataCols.length; f++) {
        var dc = dataCols[f];
        var raw = line[dc.index];
        if (isBlank(raw)) continue;

        var num = toNumber(raw);
        if (num === null) {
          result.errors.push('Excel 第 ' + (r + 1) + ' 行「' + label + '」的 ' + dc.label + ' 列值「'
            + String(raw).trim() + '」不是有效数字');
          continue;
        }
        if (num < 0) {
          result.errors.push('Excel 第 ' + (r + 1) + ' 行「' + label + '」的 ' + dc.label + ' 列存在负值');
          continue;
        }

        var key = dc.texture.code + '|' + dc.color.code + '|' + dc.bodyColor + '|' + label;
        var item = {
          textureType: dc.texture.code,
          colorType: dc.color.code,
          bodyColor: dc.bodyColor || '',
          patternName: label,
          pieceCount: num,
          remark: null,
          excelRow: r + 1,
          textureName: dc.texture.name,
          colorName: dc.color.name
        };
        // 同批次内同格重复 → 后者覆盖前者
        if (seen[key] !== undefined) {
          result.items[seen[key]] = item;
        } else {
          seen[key] = result.items.length;
          result.items.push(item);
        }
      }
    }

    if (!result.patternNames.length) {
      result.errors.push('未识别到任何纹饰行：请确认复制区域包含「纹饰」名称列');
      return result;
    }
    // ★ 允许「有纹饰行但无数值」：用户在 Excel 里预留空白纹饰行（先占位、稍后手工填值），
    //   这时行清单要照常建立（行集合完全由剪贴板决定），只是本次没有可入库的数值。
    //   注意：这种情况下 items 为空，前端导入需允许空 items 提交（只重建行清单）。
    if (!result.items.length) {
      result.warnings.push('剪贴板中的纹饰行均无数值，将只建立行（不写入数量），请在表格中手工填值');
    }

    result.ok = true;
    result.rows = rowCount;
    // 去重后的纹饰数：Excel 复制时纵向合并的纹饰名会铺到多行（如"素面"占 3 行），
    // 故对外展示的纹饰种类数以 patternNames 为准
    result.patternCount = result.patternNames.length;
    return result;
  }

  /**
   * 从剪贴板文本解析
   * @param {string} text 剪贴板纯文本（Excel 复制出来为 TSV）
   * @returns {Object} 同 parse()
   */
  function parseClipboardText(text) {
    if (!text) {
      return { ok: false, items: [], columns: [], rows: 0, errors: ['剪贴板内容为空'], warnings: [] };
    }
    // Excel 复制为 TSV：制表符分列、换行分行
    var lines = String(text).replace(/\r\n/g, '\n').replace(/\r/g, '\n').split('\n');
    var aoa = lines.map(function (l) {
      return l.split('\t');
    });
    // 去掉尾部完全空行
    while (aoa.length && aoa[aoa.length - 1].every(function (c) { return isBlank(c); })) {
      aoa.pop();
    }
    return parse(aoa);
  }

  global.RelicPotteryCountImport = {
    TEXTURES: TEXTURES,
    COLORS: COLORS,
    parse: parse,
    parseClipboardText: parseClipboardText,
    norm: norm,
    toNumber: toNumber
  };

})(typeof window !== 'undefined' ? window : this);
