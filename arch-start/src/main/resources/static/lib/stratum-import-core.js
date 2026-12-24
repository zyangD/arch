/* ==================== 小件登记 · 批量导入 ====================
   方案：本地化 SheetJS(lib/xlsx.full.min.js) 在浏览器解析 .xlsx/.xls/.csv，预览确认后
   串行调用现有 /ncyz/trench/addSmallFindRegister 逐条落库。零后端改动、无需重启；
   序号以文件「序号」列为准（无该列时按导入行序从 1 开始），提交时随 body.seqNo 传入，后端优先采用。 */
(function(global){
'use strict';
function norm(v){
  if(v==null) return '';
  return String(v).replace(/[\u00a0\u3000]/g,' ').replace(/\s+/g,' ').trim();
}
function halfWidth(s){
  return String(s)
    .replace(/[\uFF10-\uFF19]/g,function(c){return String.fromCharCode(c.charCodeAt(0)-0xFEE0);})
    .replace(/\uFF0E/g,'.').replace(/\uFF0C/g,',').replace(/\uFF0D/g,'-');
}
/* 数值清洗：兼容 "0,9"（逗号小数）、"4.32（东）"（括号备注）、全角数字 */
function toNum(v){
  var s=halfWidth(norm(v));
  if(!s) return null;
  s=s.replace(/[（(][^）)]*[）)]/g,'').replace(/[,，]/g,'.');
  var m=s.match(/-?\d+(?:\.\d+)?/);
  return m?Number(m[0]):null;
}
/* 日期清洗：2026.9.12 / 2026/10/8 / 2026年9月12日 / Date 对象 -> yyyy-MM-dd */
function toDate(v){
  if(v==null||v==='') return null;
  var p=function(n){return (n<10?'0':'')+n;};
  if(v instanceof Date){
    if(isNaN(v.getTime())) return null;
    return v.getFullYear()+'-'+p(v.getMonth()+1)+'-'+p(v.getDate());
  }
  var s=halfWidth(norm(v)).replace(/[年月.\/\-]/g,'-').replace(/日/g,'').replace(/-+/g,'-').replace(/^-|-$/g,'');
  var m=/^(\d{4})-(\d{1,2})-(\d{1,2})/.exec(s);
  if(!m) return null;
  var y=Number(m[1]),mo=Number(m[2]),d=Number(m[3]);
  if(mo<1||mo>12||d<1||d>31) return null;
  return y+'-'+p(mo)+'-'+p(d);
}
/* 质地：中文/数字 -> 0石 1骨 2陶 3铜 4铁 5砖 6瓦 7蚌 8角 9牙；未识别返回原文，由调用方写入备注保留信息。
   刻意不做包含匹配，避免「绿松石」被误判成「石」。 */
var TEXTURE={'石':0,'骨':1,'陶':2,'铜':3,'铁':4,'砖':5,'瓦':6,'蚌':7,'角':8,'牙':9};
function toTexture(v){
  var s=norm(v);
  if(!s) return {code:null,raw:''};
  if(/^[0-9]$/.test(s)) return {code:Number(s),raw:''};
  if(TEXTURE[s]!=null) return {code:TEXTURE[s],raw:''};
  return {code:null,raw:s};
}
function toQty(v){
  var s=norm(v);
  if(!s) return 1;
  if(/^\d+$/.test(s)) return Number(s);
  var n=toNum(v);
  return (n!=null&&n>=0)?Math.round(n):1;
}
/* 与 fieldMaxLen 一致：超长判为错误行，不静默截断，避免写入数据库时被拒绝 */
var MAX={findCode:20,artifactName:100,rtkCode:20,remark:30,coordWest:10,coordSouth:10,coordDepth:10};
/* 表头定位 + 列名构造：兼容两行表头（「坐标（米）」合并 + 西/南/深）、单表头 CSV、系统导出的 SpreadsheetML .xls */
function resolveColumns(aoa){
  var hIdx=-1;
  for(var i=0;i<Math.min(aoa.length,8);i++){
    var line=(aoa[i]||[]).map(function(x){return norm(x).replace(/\s/g,'');}).join('|');
    if(line.indexOf('出土编号')>=0){ hIdx=i; break; }
  }
  if(hIdx<0) return {ok:false,message:'未在表格前 8 行找到「出土编号」表头，请使用标准模板或检查文件。'};
  var head=(aoa[hIdx]||[]).map(function(x){return norm(x).replace(/[\s\u00a0]/g,'');});
  var sub=(aoa[hIdx+1]||[]).map(function(x){return norm(x).replace(/[\s\u00a0]/g,'');});
  var names=head.map(function(h,i){
    var s=sub[i]||'';
    if(/^(西|南|深)$/.test(s)) return '坐标'+s;
    return h||s;
  });
  function idx(keys){
    for(var k=0;k<keys.length;k++){
      for(var j=0;j<names.length;j++){
        if(names[j] && names[j].indexOf(keys[k])>=0) return j;
      }
    }
    return -1;
  }
  var cols={
    seq:idx(['序号']), findCode:idx(['出土编号','编号']), artifactName:idx(['器物名称','名称']),
    texture:idx(['质地']), quantity:idx(['数量']), rtkCode:idx(['RTK','rtk']),
    w:idx(['坐标西']), s:idx(['坐标南']), d:idx(['坐标深']),
    date:idx(['日期','时间']), remark:idx(['备注'])
  };
  if(cols.w<0) cols.w=idx(['西']);
  if(cols.s<0) cols.s=idx(['南']);
  if(cols.d<0) cols.d=idx(['深']);
  if(cols.findCode<0) return {ok:false,message:'未找到「出土编号」列，请检查表头。'};
  return {ok:true,headerRow:hIdx,names:names,cols:cols};
}
function cell(aoa,r,c){ return c<0?'':(aoa[r]||[])[c]; }
/* existingCodes：当前探方已存在的出土编号集合，用于重复提示 */
function parse(aoa,existingCodes){
  var rc=resolveColumns(aoa);
  if(!rc.ok) return {ok:false,message:rc.message,rows:[]};
  var cols=rc.cols, exist=existingCodes||{}, rows=[], skipped=0;
  for(var r=rc.headerRow+1;r<aoa.length;r++){
    var line=aoa[r]||[];
    if(!line.some(function(x){return norm(x)!=='';})) continue;
    var rawFind=norm(cell(aoa,r,cols.findCode));
    if(!rawFind){ skipped++; continue; }
    var warnings=[],errors=[];
    var tex=toTexture(cell(aoa,r,cols.texture));
    var remark=norm(cell(aoa,r,cols.remark));
    if(tex.raw){
      warnings.push('质地「'+tex.raw+'」不在系统枚举内，已保留到备注');
      var keep='质地：'+tex.raw;
      remark=remark?(remark+'；'+keep):keep;
    }
    if(remark.length>MAX.remark){
      remark=remark.slice(0,MAX.remark);
      warnings.push('备注超过 '+MAX.remark+' 字，已截断');
    }
    var body={
      findCode:rawFind,
      artifactName:norm(cell(aoa,r,cols.artifactName)),
      texture:tex.code,
      quantity:toQty(cell(aoa,r,cols.quantity)),
      rtkCode:norm(cell(aoa,r,cols.rtkCode)),
      coordWest:(norm(cell(aoa,r,cols.w))===''?null:String(cell(aoa,r,cols.w))),
      coordSouth:(norm(cell(aoa,r,cols.s))===''?null:String(cell(aoa,r,cols.s))),
      coordDepth:(norm(cell(aoa,r,cols.d))===''?null:String(cell(aoa,r,cols.d))),
      recordDate:toDate(cell(aoa,r,cols.date)),
      remark:remark||null
    };
    if(body.findCode.length>MAX.findCode) errors.push('出土编号超过 '+MAX.findCode+' 字');
    if(body.artifactName.length>MAX.artifactName) errors.push('器物名称超过 '+MAX.artifactName+' 字');
    if(body.rtkCode.length>MAX.rtkCode) errors.push('RTK 超过 '+MAX.rtkCode+' 字');
    var dRaw=norm(cell(aoa,r,cols.date));
    if(dRaw && !body.recordDate) errors.push('日期「'+dRaw+'」无法识别');
    rows.push({
      excelRow:r+1, body:body, warnings:warnings, errors:errors,
      duplicate:!!(exist && exist[body.findCode]),
      seq:cols.seq>=0?norm(cell(aoa,r,cols.seq)):''
    });
  }
  return {ok:true,columns:rc.names,cols:cols,headerRow:rc.headerRow,rows:rows,skipped:skipped};
}
global.SmallFindImport={norm:norm,toNum:toNum,toDate:toDate,toTexture:toTexture,toQty:toQty,parse:parse,TEXTURE:TEXTURE,MAX:MAX};
})(typeof window!=='undefined'?window:globalThis);

/* ==================== 陶片/石块登记 · 批量导入解析核心 ====================
   与小件登记共用同一套弹窗 / 提交流程，但字段与端点不同：
   - 走 reg 类端点 /ncyz/trench/addRegister，必带 regType（陶片=1 / 石块=2）
   - 「名称」列是类别选择器，驱动 regType 并写入 sampleName
   - 「日期」列可能是区间（2026.9.8-9.9），拆成 startDate / endDate
   - 编号为空的行单独标记，由弹窗「允许导入编号为空的行」决定是否导入 */
(function(global){
'use strict';
function norm(v){
  if(v==null) return '';
  return String(v).replace(/[\u00a0\u3000]/g,' ').replace(/\s+/g,' ').trim();
}
function halfWidth(s){
  return String(s)
    .replace(/[\uFF10-\uFF19]/g,function(c){return String.fromCharCode(c.charCodeAt(0)-0xFEE0);})
    .replace(/\uFF0E/g,'.').replace(/\uFF0C/g,',').replace(/\uFF0D/g,'-');
}
function toNum(v){
  var s=halfWidth(norm(v));
  if(!s) return null;
  s=s.replace(/[（(][^）)]*[）)]/g,'').replace(/[,，]/g,'.');
  var m=s.match(/-?\d+(?:\.\d+)?/);
  return m?Number(m[0]):null;
}
function toQty(v){
  var s=norm(v);
  if(!s) return 1;
  if(/^\d+$/.test(s)) return Number(s);
  var n=toNum(v);
  return (n!=null&&n>=0)?Math.round(n):1;
}
function ymd(y,m,d){
  y=Number(y); m=Number(m); d=Number(d);
  if(!(y>=1900&&y<=2200&&m>=1&&m<=12&&d>=1&&d<=31)) return null;
  var p=function(n){return (n<10?'0':'')+n;};
  return y+'-'+p(m)+'-'+p(d);
}
/* 日期片段：'2026.9.8' / '9.8'（省略年，用起始年补全） / Date 对象 */
function datePart(p,defaultYear){
  if(p==null||p==='') return null;
  var pp=function(n){return (n<10?'0':'')+n;};
  if(p instanceof Date){
    if(isNaN(p.getTime())) return null;
    return p.getFullYear()+'-'+pp(p.getMonth()+1)+'-'+pp(p.getDate());
  }
  var s=halfWidth(norm(p)).replace(/[年月]/g,'.').replace(/日/g,'').replace(/\//g,'.').replace(/\s+/g,'');
  var m=/^(\d{4})\.(\d{1,2})\.(\d{1,2})$/.exec(s);
  if(m) return ymd(m[1],m[2],m[3]);
  var m2=/^(\d{1,2})\.(\d{1,2})$/.exec(s);
  if(m2&&defaultYear) return ymd(defaultYear,m2[1],m2[2]);
  return null;
}
/* 日期 / 日期区间：单日期 -> start、end=null；区间 2026.9.8-9.9 -> 2026-09-08 ~ 2026-09-09，可跨月 */
function toDateRange(v){
  if(v==null||v==='') return {start:null,end:null,raw:''};
  var raw=norm(String(v));
  var s=halfWidth(raw).replace(/[年月]/g,'.').replace(/日/g,'').replace(/\//g,'.').replace(/\s+/g,'');
  var parts=s.split(/[~～—至,，;；]/);
  if(parts.length===1){
    var m=/^(\d{4}\.\d{1,2}\.\d{1,2})\s*-\s*(\d{1,2}\.\d{1,2})$/.exec(s);
    if(m) parts=[m[1],m[2]];
    else{
      var m2=/^(\d{4}\.\d{1,2}\.\d{1,2})\s*-\s*(\d{4}\.\d{1,2}\.\d{1,2})$/.exec(s);
      if(m2) parts=[m2[1],m2[2]];
    }
  }
  var start=datePart(parts[0],null);
  var end=null;
  if(parts.length>1){ end=datePart(parts[1],start?start.slice(0,4):null); }
  return {start:start,end:end,raw:raw};
}
/* 「名称」是类别选择器：陶片=1 / 石块=2 / 砖瓦=8；未知类别判错误，避免落到其它 regType 后在本模块不显示 */
var CATEGORY={'陶片':1,'石块':2,'砖瓦':8};
function toCategory(v){
  var s=norm(v);
  if(!s) return {regType:1,sampleName:'',warn:'名称为空，按「陶片」处理',err:''};
  if(CATEGORY[s]!=null) return {regType:CATEGORY[s],sampleName:s,warn:'',err:''};
  return {regType:null,sampleName:s,warn:'',err:'名称「'+s+'」不是本模块类别（仅陶片 / 石块 / 砖瓦）'};
}
var MAX={regCode:20,sampleUnit:50,sampleName:20,collector:20,remark:30};
function resolveColumns(aoa){
  var hIdx=-1;
  for(var i=0;i<Math.min(aoa.length,8);i++){
    var line=(aoa[i]||[]).map(function(x){return norm(x).replace(/[\s\u00a0]/g,'');});
    if(line.some(function(c){return c==='编号'||c.indexOf('登记编号')>=0;})){ hIdx=i; break; }
    if(line.indexOf('名称')>=0&&line.indexOf('采集者')>=0){ hIdx=i; break; }
  }
  if(hIdx<0) return {ok:false,message:'未在表格前 8 行找到表头（需含「编号」或「名称 + 采集者」列），请使用标准模板。'};
  var names=(aoa[hIdx]||[]).map(function(x){return norm(x).replace(/[\s\u00a0]/g,'');});
  function idx(keys){
    for(var k=0;k<keys.length;k++){
      for(var j=0;j<names.length;j++){
        if(names[j]&&names[j].indexOf(keys[k])>=0) return j;
      }
    }
    return -1;
  }
  var cols={
    seq:idx(['序号']), regCode:idx(['登记编号','编号']),
    sampleUnit:idx(['出土单位','取样单位','位置']), sampleName:idx(['名称','类别']),
    quantity:idx(['数量']), collector:idx(['采集者','采集人']),
    date:idx(['日期','起始时间','时间']), remark:idx(['备注'])
  };
  if(cols.regCode<0) return {ok:false,message:'未找到「编号」列，请检查表头。'};
  return {ok:true,headerRow:hIdx,names:names,cols:cols};
}
function cell(aoa,r,c){ return c<0?'':(aoa[r]||[])[c]; }
function parse(aoa,existingCodes){
  var rc=resolveColumns(aoa);
  if(!rc.ok) return {ok:false,message:rc.message,rows:[]};
  var cols=rc.cols, exist=existingCodes||{}, rows=[], skipped=0;
  for(var r=rc.headerRow+1;r<aoa.length;r++){
    var line=aoa[r]||[];
    if(!line.some(function(x){return norm(x)!=='';})){ skipped++; continue; }
    var regCode=norm(cell(aoa,r,cols.regCode));
    var cat=toCategory(cell(aoa,r,cols.sampleName));
    var dr=toDateRange(cell(aoa,r,cols.date));
    var body={
      regType:cat.regType, regCode:regCode||null,
      sampleUnit:norm(cell(aoa,r,cols.sampleUnit))||null, sampleName:cat.sampleName||null,
      quantity:toQty(cell(aoa,r,cols.quantity)), collector:norm(cell(aoa,r,cols.collector))||null,
      startDate:dr.start, endDate:dr.end, remark:norm(cell(aoa,r,cols.remark))||null
    };
    var warnings=[],errors=[];
    if(cat.warn) warnings.push(cat.warn);
    if(cat.err) errors.push(cat.err);
    if(dr.raw&&!dr.start) errors.push('日期「'+dr.raw+'」无法识别');
    if(dr.start&&dr.end&&dr.end<dr.start) warnings.push('结束时间早于起始时间，请核对');
    if(regCode.length>MAX.regCode) errors.push('编号超过 '+MAX.regCode+' 字');
    if(body.sampleUnit&&body.sampleUnit.length>MAX.sampleUnit) errors.push('出土单位超过 '+MAX.sampleUnit+' 字');
    if(body.sampleName&&body.sampleName.length>MAX.sampleName) errors.push('名称超过 '+MAX.sampleName+' 字');
    if(body.collector&&body.collector.length>MAX.collector) errors.push('采集者超过 '+MAX.collector+' 字');
    if(body.remark&&body.remark.length>MAX.remark) errors.push('备注超过 '+MAX.remark+' 字');
    rows.push({
      excelRow:r+1, body:body, warnings:warnings, errors:errors,
      emptyKey:!regCode, duplicate:regCode?!!exist[regCode]:false,
      seq:cols.seq>=0?norm(cell(aoa,r,cols.seq)):'', dateRaw:dr.raw
    });
  }
  return {ok:true,columns:rc.names,cols:cols,headerRow:rc.headerRow,rows:rows,skipped:skipped};
}
global.PotteryImport={
  norm:norm,toNum:toNum,toQty:toQty,toDateRange:toDateRange,toCategory:toCategory,
  parse:parse,CATEGORY:CATEGORY,MAX:MAX
};
})(typeof window!=='undefined'?window:globalThis);

/* ---------- 登记项批量导入：配置驱动（小件登记 / 陶片/石块登记 共用一套弹窗） ----------
   每个模块声明：端点、模块下标、说明文案、预览表头、解析器、去重集合、预览取值、模板。
   新增登记项只需在 IMPORT_CONFIGS 增加一项，并在 renderModules 的按钮条件里放行。 */
/* 登记项批量导入 · 通用解析核心（浏览器 / Node 通用）
   由 SEVEN_IMPORT_CONFIGS 的每模块配置驱动：列定位 → 逐行取值 → transform → 统一校验/去重。 */
(function(global){
'use strict';
/* 鸭子类型判断 Date：避免跨 realm（如 jsdom / iframe）时 instanceof 失效 */
function isDateVal(v){
  return !!(v && typeof v==='object' && typeof v.getTime==='function' && !isNaN(v.getTime()));
}
function norm(v){
  if(v==null) return '';
  if(isDateVal(v)){
    if(isNaN(v.getTime())) return '';
    var p=function(n){return (n<10?'0':'')+n;};
    // Excel「时间」型单元格没有日期部分（基准 1899-12-30），如比例 01:20:00 -> "1:20"
    if(v.getFullYear()<1900) return v.getHours()+':'+p(v.getMinutes());
    return v.getFullYear()+'-'+p(v.getMonth()+1)+'-'+p(v.getDate());
  }
  return String(v).replace(/[\u00a0\u3000]/g,' ').replace(/\s+/g,' ').trim();
}
function halfWidth(s){
  return String(s)
    .replace(/[\uFF10-\uFF19]/g,function(c){return String.fromCharCode(c.charCodeAt(0)-0xFEE0);})
    .replace(/\uFF0E/g,'.').replace(/\uFF0C/g,',').replace(/\uFF0D/g,'-');
}
function toNum(v){
  var s=halfWidth(norm(v));
  if(!s) return null;
  s=s.replace(/[（(][^）)]*[）)]/g,'').replace(/[,，]/g,'.');
  var m=s.match(/-?\d+(?:\.\d+)?/);
  return m?Number(m[0]):null;
}
function toQty(v){
  var s=norm(v);
  if(!s) return 1;
  if(/^\d+$/.test(s)) return Number(s);
  var n=toNum(v);
  return (n!=null&&n>=0)?Math.round(n):1;
}
function ymd(y,m,d){
  y=Number(y); m=Number(m); d=Number(d);
  if(!(y>=1900&&y<=2200&&m>=1&&m<=12&&d>=1&&d<=31)) return null;
  var p=function(n){return (n<10?'0':'')+n;};
  return y+'-'+p(m)+'-'+p(d);
}
function datePart(p,defaultYear){
  if(p==null||p==='') return null;
  var pp=function(n){return (n<10?'0':'')+n;};
  if(isDateVal(p)){
    return p.getFullYear()+'-'+pp(p.getMonth()+1)+'-'+pp(p.getDate());
  }
  var s=halfWidth(norm(p)).replace(/[年月]/g,'.').replace(/日/g,'').replace(/\//g,'.').replace(/-/g,'.').replace(/\s+/g,'');
  var m=/^(\d{4})\.(\d{1,2})\.(\d{1,2})$/.exec(s);
  if(m) return ymd(m[1],m[2],m[3]);
  var m2=/^(\d{1,2})\.(\d{1,2})$/.exec(s);
  if(m2&&defaultYear) return ymd(defaultYear,m2[1],m2[2]);
  return null;
}
/* 日期 / 日期区间；兼容逗号小数误写（2026.9.8-9,9 -> 2026.9.8-9.9）、全角、年月日、区间分隔符。
   无法识别（如 2026.9.）返回 start=null，由调用方标「留意」并留空，不阻断导入。 */
function toDateRange(v){
  if(v==null||v==='') return {start:null,end:null,raw:''};
  var raw=norm(v);
  var s=halfWidth(raw).replace(/[年月]/g,'.').replace(/日/g,'').replace(/\//g,'.').replace(/\s+/g,'');
  s=s.replace(/(\d),(\d)/g,'$1.$2');            // 数字间逗号当小数点（兽骨附件 9,9）
  var parts=s.split(/[~～—至,，;；]/);
  if(parts.length===1){
    var m=/^(\d{4}\.\d{1,2}\.\d{1,2})\s*-\s*(\d{1,2}\.\d{1,2})$/.exec(s);
    if(m) parts=[m[1],m[2]];
    else{
      var m2=/^(\d{4}\.\d{1,2}\.\d{1,2})\s*-\s*(\d{4}\.\d{1,2}\.\d{1,2})$/.exec(s);
      if(m2) parts=[m2[1],m2[2]];
    }
  }
  var start=datePart(parts[0],null), end=null;
  if(parts.length>1) end=datePart(parts[1],start?start.slice(0,4):null);
  return {start:start,end:end,raw:raw};
}
/* 与 square-edit.html fieldMaxLen 一致：[最大长度, 中文名] */
var LENS={
  regCode:[20,'编号'],sampleUnit:[50,'取样/出土单位'],sampleName:[20,'名称'],collector:[20,'采集者'],
  drawingCode:[20,'绘图号'],drawingType:[10,'类型'],drawingName:[100,'图名'],scale:[10,'比例'],
  drawingMethod:[10,'绘图方式'],draftsman:[10,'绘图人'],
  photoContent:[100,'拍摄内容'],cameraType:[50,'相机类型'],photoCode:[20,'摄影号'],
  photoDir:[10,'拍摄方向'],weather:[10,'天气'],photographer:[20,'拍摄者'],
  relatedCode:[20,'遗迹号/小件号'],openLayer:[10,'开口层位'],coord:[50,'坐标'],pointName:[20,'点位名称'],
  remark:[30,'备注']
};
function findHeader(aoa,columns,keyLabel){
  var flat=[];
  columns.forEach(function(keys){ keys.forEach(function(k){ if(k) flat.push(k); }); });
  for(var i=0;i<Math.min(aoa.length,8);i++){
    var line=(aoa[i]||[]).map(function(x){return norm(x).replace(/[\s\u00a0]/g,'');});
    var joined=line.join('|'), hits=0;
    for(var k=0;k<flat.length;k++){ if(joined.indexOf(flat[k])>=0) hits++; }
    if(hits>=2) return i;
    if(keyLabel&&joined.indexOf(keyLabel)>=0) return i;
  }
  return -1;                       // -1 = 无表头，按 fields 顺序固定列
}
function idxOf(names,keys){
  for(var k=0;k<keys.length;k++){
    for(var j=0;j<names.length;j++){
      if(names[j]&&names[j].indexOf(keys[k])>=0) return j;
    }
  }
  return -1;
}
function cell(aoa,r,c){ return c<0?'':(aoa[r]||[])[c]; }

/* cfg：{keyName, keyLabel, columns:[[关键词...]], fields:[...], transform(v,opts)} */
function parse(aoa,cfg,exist,opts){
  opts=opts||{}; exist=exist||{};
  var hr=findHeader(aoa,cfg.columns,cfg.keyLabel), cols;
  if(hr>=0){
    var names=(aoa[hr]||[]).map(function(x){return norm(x).replace(/[\s\u00a0]/g,'');});
    cols=cfg.columns.map(function(keys){ return idxOf(names,keys); });
  }else{
    cols=cfg.fields.map(function(f,i){ return i; });   // 无表头：第 i 列 -> fields[i]
  }
  var start=hr>=0?hr+1:0, rows=[], skipped=0;
  for(var r=start;r<aoa.length;r++){
    var line=aoa[r]||[];
    if(!line.some(function(x){return norm(x)!=='';})){ skipped++; continue; }
    var v={};
    cfg.fields.forEach(function(f,i){ v[f]=norm(cell(aoa,r,cols[i])); });
    var t=cfg.transform(v,opts)||{};
    var body=t.body||{}, warnings=t.warnings||[], errors=t.errors||[];
    Object.keys(body).forEach(function(k){
      var lim=LENS[k];
      if(lim && body[k]!=null && String(body[k]).length>lim[0]) errors.push(lim[1]+' 超过 '+lim[0]+' 字');
    });
    var key=body[cfg.keyName];
    var emptyKey=(key==null||String(key).trim()==='');
    rows.push({
      excelRow:r+1, body:body, warnings:warnings, errors:errors,
      emptyKey:emptyKey, duplicate:(!emptyKey&&!!exist[String(key)]),
      seq:v._seq||'', display:t.display||[], guessType:t.guessType||null,
      typeFromAttachment:!!t.typeFromAttachment   // 类型取自附件列（供预览统计与提交时避免被下拉覆盖）
    });
  }
  return {ok:true,rows:rows,skipped:skipped,headerRow:hr};
}
global.GenericImport={
  norm:norm,halfWidth:halfWidth,toNum:toNum,toQty:toQty,ymd:ymd,toDateRange:toDateRange,
  findHeader:findHeader,idxOf:idxOf,parse:parse,LENS:LENS
};
})(typeof window!=='undefined'?window:globalThis);

/* 7 个登记项的批量导入配置（自包含，浏览器 / Node 两用）
   每项：端点、模块下标、列关键词、字段名、预览表头、模板、transform。
   transform(v,opts) -> {body, warnings, errors, display, guessType} */
(function(global){
'use strict';
var G=global.GenericImport;
var DRAWING_TYPES=['总平面图','四壁图','层下平面图','遗迹平剖面图'];
function typeVal(opts,guess,options){
  var mode=(opts&&opts.typeMode)||'__auto__';
  return mode==='__auto__'?(guess||options[0]):mode;
}
function guessDrawingType(name){
  var n=String(name||'');
  if(n.indexOf('层下平面图')>=0) return '层下平面图';
  if(n.indexOf('总平面图')>=0) return '总平面图';
  if(n.indexOf('四壁图')>=0) return '四壁图';
  if(n.indexOf('平剖面图')>=0) return '遗迹平剖面图';
  return null;
}
function dateWarning(raw,dr,w){
  if(raw&&!dr.start) w.push('日期「'+raw+'」无法识别，已留空');
}
function tpl(head,row){ return [head,row]; }

var CONFIGS={
  /* ---------------- reg 类：人骨 / 兽骨 / 土样植硅石 / 炭样 ---------------- */
  '人骨登记':{
    mi:3, endpoint:'/ncyz/trench/addRegister', keyName:'regCode', keyLabel:'编号',
    // ★ Word 导入源：《人骨登记表》(.doc)
    source:'word', docTemplate:'bone', wordEndpoint:'/ncyz/trench/importRegisterDoc',
    columns:[['序号'],['登记编号','编号'],['取样单位','出土单位','位置'],['数量'],['采集者','采集人'],['日期','时间'],['备注']],
    fields:['_seq','regCode','sampleUnit','quantity','collector','_date','remark'],
    heads:['序号','编号','取样单位','数量','采集者','日期','备注','状态'],
    allowEmptyOption:true,
    transform:function(v){
      var dr=G.toDateRange(v._date), w=[]; dateWarning(v._date,dr,w);
      var body={regType:3,regCode:v.regCode||null,sampleUnit:v.sampleUnit||null,
        quantity:G.toQty(v.quantity),collector:v.collector||null,
        startDate:dr.start,endDate:null,remark:v.remark||null};
      return {body:body,warnings:w,errors:[],
        display:[v.regCode,v.sampleUnit,body.quantity,v.collector,dr.start||'',v.remark]};
    },
    template:function(){return tpl(
      ['序号','编号','取样单位（位置）','数量','采集者','日期','备注'],
      ['1','T0102-1①：1','2026XGNT0102-1①','1','李四','2026.9.10','示例行，导入前请删除']);},
    templateFile:'人骨登记导入模板.xlsx'
  },
  '兽骨登记':{
    mi:4, endpoint:'/ncyz/trench/addRegister', keyName:'regCode', keyLabel:'编号',
    // ★ Word 导入源：《兽骨登记表》(.doc)
    source:'word', docTemplate:'bone', wordEndpoint:'/ncyz/trench/importRegisterDoc',
    columns:[['序号'],['登记编号','编号'],['取样单位','出土单位','位置'],['数量'],['采集者','采集人'],['日期','起始时间','时间'],['备注']],
    fields:['_seq','regCode','sampleUnit','quantity','collector','_date','remark'],
    heads:['序号','编号','取样单位','数量','采集者','起始时间','结束时间','备注','状态'],
    allowEmptyOption:true,
    transform:function(v){
      var dr=G.toDateRange(v._date), w=[]; dateWarning(v._date,dr,w);
      var body={regType:4,regCode:v.regCode||null,sampleUnit:v.sampleUnit||null,
        quantity:G.toQty(v.quantity),collector:v.collector||null,
        startDate:dr.start,endDate:dr.end,remark:v.remark||null};
      return {body:body,warnings:w,errors:[],
        display:[v.regCode,v.sampleUnit,body.quantity,v.collector,dr.start||'',dr.end||'',v.remark]};
    },
    template:function(){return tpl(
      ['序号','编号','取样单位（位置）','数量','采集者','日期','备注'],
      ['1','T6653-3①：1','2026XGNT6653-3①','1','张三','2026.9.8-9.9','示例行，导入前请删除']);},
    templateFile:'兽骨登记导入模板.xlsx'
  },
  '土样登记':{
    mi:5, endpoint:'/ncyz/trench/addRegister', keyName:'regCode', keyLabel:'编号',
    // ★ Word 导入源：《采集土样、植硅石登记表》(.doc) —— 与植硅石登记同一份文档，
    //   按「样本名称」列分流：土样模块取名称含「土样」的行（浮选土样/红烧土样等），
    //   植硅石模块取名称含「植硅石」的行
    source:'word', docTemplate:'sample', wordEndpoint:'/ncyz/trench/importRegisterDoc',
    categoryFilter:{field:'sampleName', includes:['土样'], excludes:['植硅石']},
    columns:[['序号'],['登记编号','编号'],['取样单位','出土单位','位置'],['名称','样本名称'],['数量'],['采集者','采集人'],['日期','时间'],['备注']],
    fields:['_seq','regCode','sampleUnit','sampleName','quantity','collector','_date','remark'],
    heads:['序号','编号','取样单位','名称','类别','数量','采集者','日期','备注','状态'],
    allowEmptyOption:true,
    transform:function(v){
      var dr=G.toDateRange(v._date), w=[], cat=v.sampleName||'';
      dateWarning(v._date,dr,w);
      var regType=5;
      var body={regType:regType,regCode:v.regCode||null,sampleUnit:v.sampleUnit||null,
        sampleName:cat||null,quantity:G.toQty(v.quantity),collector:v.collector||null,
        startDate:dr.start,endDate:null,remark:v.remark||null};
      return {body:body,warnings:w,errors:[],
        display:[v.regCode,v.sampleUnit,cat,'土样',body.quantity,v.collector,dr.start||'',v.remark]};
    },
    template:function(){return tpl(
      ['序号','编号','取样单位（位置）','样本名称','数量','采集者','日期','备注'],
      ['1','H2：1','2026XGNT6653-3H2①','植硅石','1','张三','2026.9.22','示例行，导入前请删除']);},
    templateFile:'土样登记导入模板.xlsx'
  },
  '植硅石登记':{
    mi:6, endpoint:'/ncyz/trench/addRegister', keyName:'regCode', keyLabel:'编号',
    // ★ 与土样登记同一份《采集土样、植硅石登记表》，按「样本名称」列只取植硅石行
    source:'word', docTemplate:'sample', wordEndpoint:'/ncyz/trench/importRegisterDoc',
    categoryFilter:{field:'sampleName', includes:['植硅石'], excludes:['土样']},
    columns:[['序号'],['登记编号','编号'],['取样单位','出土单位','位置'],['名称','样本名称'],['数量'],['采集者','采集人'],['日期','时间'],['备注']],
    fields:['_seq','regCode','sampleUnit','sampleName','quantity','collector','_date','remark'],
    heads:['序号','编号','取样单位','名称','类别','数量','采集者','日期','备注','状态'],
    allowEmptyOption:true,
    transform:function(v){
      var dr=G.toDateRange(v._date), w=[], cat=v.sampleName||'';
      dateWarning(v._date,dr,w);
      var regType=7;
      var body={regType:regType,regCode:v.regCode||null,sampleUnit:v.sampleUnit||null,
        sampleName:cat||null,quantity:G.toQty(v.quantity),collector:v.collector||null,
        startDate:dr.start,endDate:null,remark:v.remark||null};
      return {body:body,warnings:w,errors:[],
        display:[v.regCode,v.sampleUnit,cat,'植硅石',body.quantity,v.collector,dr.start||'',v.remark]};
    },
    template:function(){return tpl(
      ['序号','编号','取样单位（位置）','样本名称','数量','采集者','日期','备注'],
      ['1','H2：1','2026XGNT6653-3H2①','植硅石','1','张三','2026.9.22','示例行，导入前请删除']);},
    templateFile:'植硅石登记导入模板.xlsx'
  },
  '炭样登记':{
    mi:7, endpoint:'/ncyz/trench/addRegister', keyName:'regCode', keyLabel:'编号',
    // ★ Word 导入源：《采集炭样登记表》(.doc)
    source:'word', docTemplate:'sample', wordEndpoint:'/ncyz/trench/importRegisterDoc',
    categoryFilter:{field:'sampleName', includes:['炭样']},
    columns:[['序号'],['登记编号','编号'],['取样单位','出土单位','位置'],['名称','样本名称'],['数量'],['采集者','采集人'],['日期','时间'],['备注']],
    fields:['_seq','regCode','sampleUnit','sampleName','quantity','collector','_date','remark'],
    heads:['序号','编号','取样单位','样本名称','数量','采集者','日期','备注','状态'],
    allowEmptyOption:true,
    transform:function(v){
      var dr=G.toDateRange(v._date), w=[]; dateWarning(v._date,dr,w);
      var body={regType:6,regCode:v.regCode||null,sampleUnit:v.sampleUnit||null,
        sampleName:v.sampleName||null,quantity:G.toQty(v.quantity),collector:v.collector||null,
        startDate:dr.start,endDate:null,remark:v.remark||null};
      return {body:body,warnings:w,errors:[],
        display:[v.regCode,v.sampleUnit,v.sampleName,body.quantity,v.collector,dr.start||'',v.remark]};
    },
    template:function(){return tpl(
      ['序号','编号','取样单位（位置）','样本名称','数量','采集者','日期','备注'],
      ['1','H189②：1','2026XGNT6653-3H189','炭样','1','张三','2026.10.22','示例行，导入前请删除']);},
    templateFile:'炭样登记导入模板.xlsx'
  },
  /* ---------------- drawing / photo / rtk ---------------- */
  '绘图登记':{
    mi:8, endpoint:'/ncyz/trench/addDrawingRegister', keyName:'drawingCode', keyLabel:'绘图号',
    // ★ Word 导入源：《绘图登记表》(.docx) —— 该表无「类型」列，按图名自动识别类型
    source:'word', docTemplate:'drawing', wordEndpoint:'/ncyz/trench/importRegisterDoc',
    /* 以真实附件《绘图.xlsx》为准：表头 序号/类型/绘图号/图 名/比例/绘图时间/绘图方式/绘图人/备注，
       其中「类型」列每行都有明确值，导入时优先级最高，不再按图名猜测。 */
    columns:[['序号'],['类型'],['绘图号'],['图名','图'],['比例'],['绘图时间','时间'],['绘图方式','方式'],['绘图人','绘图者'],['备注']],
    fields:['_seq','drawingTypeRaw','drawingCode','drawingName','scale','_time','drawingMethod','draftsman','remark'],
    heads:['序号','类型','绘图号','图名','比例','绘图时间','绘图方式','绘图人','备注','状态'],
    allowEmptyOption:true, typeOptions:DRAWING_TYPES, typeField:'drawingType',
    typeAutoLabel:'按图名自动识别（仅附件无「类型」列时生效）',
    transform:function(v,opts){
      var dr=G.toDateRange(v._time), w=[], guess=guessDrawingType(v.drawingName);
      dateWarning(v._time,dr,w);
      var raw=(v.drawingTypeRaw==null?'':String(v.drawingTypeRaw).trim());
      var fromAtt=!!raw;                 // 附件「类型」列优先
      var tv=fromAtt?raw:typeVal(opts,guess,DRAWING_TYPES);
      if(fromAtt && DRAWING_TYPES.indexOf(raw)<0) w.push('类型「'+raw+'」不在下拉选项内，将按附件原值提交');
      var body={drawingCode:v.drawingCode||null,drawingType:tv,drawingName:v.drawingName||null,
        scale:v.scale||null,drawingTime:dr.start,drawingMethod:v.drawingMethod||null,
        draftsman:v.draftsman||null,remark:v.remark||null};
      return {body:body,warnings:w,errors:[],guessType:guess,typeFromAttachment:fromAtt,
        display:[tv,v.drawingCode,v.drawingName,v.scale,dr.start||'',v.drawingMethod,v.draftsman,v.remark]};
    },
    template:function(){return tpl(
      ['序号','类型','绘图号','图名','比例','绘图时间','绘图方式','绘图人','备注'],
      ['1','总平面图','2026XGNT6653-3H4-1','2026XGNT6653-3H4平剖面图','1:20','2026.9.19','手绘','张三','示例行，导入前请删除']);},
    templateFile:'绘图登记导入模板.xlsx'
  },
  '摄影登记':{
    mi:9, endpoint:'/ncyz/trench/addPhotographRegister', keyName:'photoCode', keyLabel:'摄影号',
    // ★ Word 导入源：《摄影登记表》(.doc)
    source:'word', docTemplate:'photo', wordEndpoint:'/ncyz/trench/importRegisterDoc',
    /* 以真实附件《摄影.xlsx》为准：表头 序号/拍摄内容/相机类型/摄影号/拍摄方向/天气/时间/拍摄者/备注，
       「类型」字段已取消，不再采集。 */
    columns:[['序号'],['拍摄内容','内容'],['相机类型','相机'],['摄影号','照片号'],['拍摄方向','方向'],['天气'],['时间','拍摄时间'],['拍摄者','摄影者'],['备注']],
    fields:['_seq','photoContent','cameraType','photoCode','photoDir','weather','_time','photographer','remark'],
    heads:['序号','拍摄内容','相机类型','摄影号','拍摄方向','天气','时间','摄影者','备注','状态'],
    allowEmptyOption:true,
    transform:function(v,opts){
      var dr=G.toDateRange(v._time), w=[]; dateWarning(v._time,dr,w);
      var body={photoContent:v.photoContent||null,cameraType:v.cameraType||null,
        photoCode:v.photoCode||null,photoDir:v.photoDir||null,weather:v.weather||null,
        shootTime:dr.start,photographer:v.photographer||null,remark:v.remark||null};
      return {body:body,warnings:w,errors:[],
        display:[v.photoContent,v.cameraType,v.photoCode,v.photoDir,v.weather,dr.start||'',v.photographer,v.remark]};
    },
    template:function(){return tpl(
      ['序号','拍摄内容','相机类型','摄影号','拍摄方向','天气','时间','拍摄者','备注'],
      ['1','2026XGNT6653-3②层下平面照','DJIAIR2S','DJI_0829','自上而下','晴','2026.9.12','张三','示例行，导入前请删除']);},
    templateFile:'摄影登记导入模板.xlsx'
  },
  '器物标本':{
    mi:11, endpoint:'/ncyz/trench/addArtifact', keyName:'itemNo', keyLabel:'编号',
    // ★ 导入源为 Word 登记表（.doc/.docx）：走后端 POI 解析接口，原件自动存档 ft=2；
    //   解析结果转成与 Excel 通道一致的 rows 结构，故预览/去重/提交逻辑完全复用。
    source:'word',
    wordEndpoint:'/ncyz/trench/importArtifactDoc',
    batchEndpoint:'/ncyz/trench/addArtifactBatch',
    columns:[['序号'],['编号','标本号'],['类别','质地'],['器物名称','器物','名称'],['数量'],['现状','状况'],
             ['层次','层位'],['时代'],['验收人','验收'],['备注']],
    fields:['_seq','itemNo','category','itemName','quantity','condition','layerName','era','inspector','remark'],
    heads:['序号','编号','类别','器物名称','数量','现状','层次','时代','验收人','备注','状态'],
    allowEmptyOption:true,
    transform:function(v){
      var w=[], body={};
      // 编号（ITEM_NO）为整型列：兼容「F4：1」等「前缀+数字」写法，取末尾数字
      var no=String(v.itemNo==null?'':v.itemNo).trim();
      var m=no.match(/(\d+)\s*$/);
      body.itemNo=(m?Number(m[1]):(no!==''&&/^\d+$/.test(no)?Number(no):null));
      if(no!==''&&body.itemNo==null) w.push('编号「'+no+'」无法识别为数字，将留空');
      body.category=v.category||null;
      body.itemName=v.itemName||null;
      var q=String(v.quantity==null?'':v.quantity).trim();
      body.quantity=(q!==''&&/^\d+$/.test(q))?Number(q):null;
      if(q!==''&&body.quantity==null) w.push('数量「'+q+'」非整数，将留空');
      body.condition=v.condition||null;
      body.layerName=v.layerName||null;
      body.era=v.era||null;
      body.inspector=v.inspector||null;
      body.remark=v.remark||null;
      return {body:body,warnings:w,errors:[],
        display:[body.itemNo==null?'':body.itemNo,body.category||'',body.itemName||'',
          body.quantity==null?'':body.quantity,body.condition||'',body.layerName||'',
          body.era||'',body.inspector||'',body.remark||'']};
    },
    template:function(){return tpl(
      ['编号','类别','器物名称','数量','现状','层次','时代','验收人','备注'],
      ['1','陶','陶罐','3','整','②','战国','张三','示例行，导入前请删除']);},
    templateFile:'出土器物登记表导入模板.xlsx'
  },
  'RTK数据':{
    mi:10, endpoint:'/ncyz/trench/addRtkRegister', keyName:'relatedCode', keyLabel:'遗迹号',
    // ★ Word 导入源：《RTK记录表》(.doc)
    source:'word', docTemplate:'rtk', wordEndpoint:'/ncyz/trench/importRegisterDoc',
    columns:[['遗迹号','小件号'],['开口层位','层位'],['坐标'],['名称','点位','修改点位'],['时间','记录时间']],
    fields:['relatedCode','openLayer','coord','pointName','_time'],
    heads:['序号','遗迹号/小件号','开口层位','坐标','点位名称','时间','备注','状态'],
    allowEmptyOption:true,
    transform:function(v){
      var dr=G.toDateRange(v._time), w=[]; dateWarning(v._time,dr,w);
      var body={relatedCode:v.relatedCode||null,openLayer:v.openLayer||null,
        coord:v.coord||null,pointName:v.pointName||null,recordTime:dr.start,remark:null};
      return {body:body,warnings:w,errors:[],
        display:[v.relatedCode,v.openLayer,v.coord,v.pointName,dr.start||'','']};
    },
    template:function(){return tpl(
      ['遗迹号/小件号','开口层位','坐标','名称/修改点位信息','时间'],
      ['T6653-3②:1','②','3860880.034,449743.371,91.947','RTK2-0026','2026.9.12']);},
    templateFile:'RTK数据导入模板.xlsx'
  }
};
global.SEVEN_IMPORT_CONFIGS=CONFIGS;
// 暴露绘图类型识别函数与类型枚举到全局：
// ★ wordRowsToRows（主作用域）在 Word 导入绘图时按图名自动识别「类型」，
//   但本 IIFE 内的函数在外部不可见，直接调用会抛 ReferenceError。
global.guessDrawingType=guessDrawingType;
global.DRAWING_TYPES=DRAWING_TYPES;
})(typeof window!=='undefined'?window:globalThis);
