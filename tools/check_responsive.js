/**
 * 页面响应式（屏幕自适应）自检脚本
 *
 * 用途：新增/修改页面后跑一遍，快速发现遗漏的响应式处理。
 * 用法：node .compile-tmp/check_responsive.js <html文件路径> [更多路径...]
 *
 * 检查项：
 *   1. viewport meta（移动端必需）
 *   2. @media 断点数量与断点值
 *   3. 固定像素宽度（可能是硬伤：超过 480px 且不在任何 @media 内）
 *   4. table 元素是否有可滚动容器包裹（否则窄屏必然撑破布局）
 *   5. flex/grid 布局是否缺 minmax/auto-fill（等分列在窄屏会挤爆）
 *   6. position:fixed 元素（移动端易错位）
 */

const fs = require('fs');

function check(file) {
  const html = fs.readFileSync(file, 'utf8');
  const name = file.split(/[\\/]/).pop();
  const issues = [];
  const warns = [];
  const info = [];

  /* 1. viewport */
  if (!/<meta\s+name=["']viewport["']/i.test(html)) {
    issues.push('缺少 <meta name="viewport"> —— 移动端会按 980px 虚拟宽度渲染');
  }

  /* 2. @media 断点 */
  const medias = html.match(/@media[^{]*\{/g) || [];
  const bpSet = new Set();
  medias.forEach(m => {
    const m2 = m.match(/(\d+)px/);
    if (m2) bpSet.add(m2[1] + 'px');
  });
  const bpList = Array.from(bpSet).sort((a, b) => parseInt(a) - parseInt(b));
  if (!medias.length) {
    issues.push('没有任何 @media 断点 —— 页面未做屏幕自适应');
  } else {
    info.push('@media 断点 ' + medias.length + ' 处：' + (bpList.join(' / ') || '未含 px 断点'));
    if (!bpList.some(b => parseInt(b) <= 900)) {
      warns.push('没有 ≤900px 的断点（项目主断点为 max-width:900px）');
    }
  }

  /* 3. 固定像素宽度 */
  // 取出所有 @media 块内容，块内的固定宽度不算问题
  let inMedia = '';
  let depth = 0, inBlock = false;
  const mediaRanges = [];
  const re = /@media[^{]*\{/g;
  let mm;
  while ((mm = re.exec(html)) !== null) {
    let d = 1, i = re.lastIndex;
    while (i < html.length && d > 0) {
      if (html[i] === '{') d++;
      else if (html[i] === '}') d--;
      i++;
    }
    mediaRanges.push([mm.index, i]);
  }
  const inMediaAt = pos => mediaRanges.some(r => pos >= r[0] && pos <= r[1]);

  const widthRe = /(?:^|[;{\s])(width|min-width)\s*:\s*(\d{3,})px/g;
  let wm;
  const seen = new Set();
  while ((wm = widthRe.exec(html)) !== null) {
    const w = parseInt(wm[2]);
    if (w < 480) continue;                       // 小于 480px 一般可接受
    if (inMediaAt(wm.index)) continue;            // 断点内已做适配
    const line = html.slice(0, wm.index).split('\n').length;
    const key = wm[1] + w + '@' + line;
    if (seen.has(key)) continue;
    seen.add(key);
    // min-width 用在可滚动容器里是合理的；width 固定则更可能是硬伤
    if (wm[1] === 'min-width') {
      warns.push('L' + line + ': min-width:' + w + 'px —— 若外层无 overflow-x:auto，窄屏会撑破布局');
    } else {
      issues.push('L' + line + ': width:' + w + 'px 固定宽度且未做断点适配');
    }
  }

  /* 4. table 是否在可滚动容器内 */
  const tables = html.match(/<table[^>]*>/gi) || [];
  if (tables.length) {
    // overflow:auto 同时支持横向与纵向滚动，比仅 overflow-x:auto 更通用，两者都算通过
    const hasScrollWrap = /overflow-x\s*:\s*auto/i.test(html)
      || /(^|[;{\s])overflow\s*:\s*auto/i.test(html);
    if (!hasScrollWrap) {
      issues.push('页面有 <table> 但没有 overflow:auto / overflow-x:auto 的滚动容器 —— 窄屏表格会撑破页面');
    } else {
      info.push('表格 ' + tables.length + ' 个，已存在滚动容器');
    }
  }

  /* 5. flex/grid 等分列 */
  const gridRe = /grid-template-columns\s*:\s*repeat\((\d+)\s*,\s*1fr\)/g;
  let gm;
  while ((gm = gridRe.exec(html)) !== null) {
    if (inMediaAt(gm.index)) continue;
    const line = html.slice(0, gm.index).split('\n').length;
    warns.push('L' + line + ': grid-template-columns:repeat(' + gm[1] + ',1fr) 等分列，建议用 minmax() 或在断点内降列');
  }
  // flex 子项固定宽度
  const flexRe = /\.([a-z0-9-]+)\{[^}]*flex\s*:\s*0\s+0\s+(\d{3,})px/gi;
  let fm;
  while ((fm = flexRe.exec(html)) !== null) {
    if (inMediaAt(fm.index)) continue;
    const line = html.slice(0, fm.index).split('\n').length;
    warns.push('L' + line + ': .' + fm[1] + ' 固定 flex-basis ' + fm[2] + 'px');
  }

  /* 6. position:fixed */
  const fixedRe = /position\s*:\s*fixed/g;
  let fx;
  while ((fx = fixedRe.exec(html)) !== null) {
    const line = html.slice(0, fx.index).split('\n').length;
    warns.push('L' + line + ': position:fixed —— 移动端易错位，确认是否需要');
  }

  return { name, issues, warns, info };
}

const files = process.argv.slice(2);
if (!files.length) {
  console.error('用法: node check_responsive.js <html文件> [更多文件...]');
  process.exit(2);
}

let fail = 0;
files.forEach(f => {
  const r = check(f);
  console.log('\n===== ' + r.name + ' =====');
  r.info.forEach(i => console.log('  ℹ ' + i));
  if (!r.issues.length && !r.warns.length) {
    console.log('  ✓ 响应式检查通过');
    return;
  }
  r.issues.forEach(i => console.log('  ✗ [必须修] ' + i));
  r.warns.forEach(w => console.log('  ⚠ [建议确认] ' + w));
  if (r.issues.length) fail++;
});

console.log('\n' + (fail ? '✗ ' + fail + ' 个文件存在必须修的问题' : '✓ 全部通过'));
process.exit(fail ? 1 : 0);
