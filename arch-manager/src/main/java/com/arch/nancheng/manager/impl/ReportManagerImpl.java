package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.report.ReportMapper;
import com.arch.nancheng.domain.report.TrenchBasicReportVO;
import com.arch.nancheng.manager.ReportManager;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 探方基本数据报表聚合实现。
 * <p>从各业务表取出未删除记录，在内存中按探方编号（TRENCH_CODE）聚合，
 * 并依据既定规则映射：</p>
 * <ul>
 *   <li>遗迹类型：RELIC_NAME 关键字 → 9 类（灰坑/墓葬/房址/窑址/井/路面/灶/柱洞/灰沟）</li>
 *   <li>遗迹年代：ERA 关键字 → 秦汉 / 东周 / 商 / 二里头 / 龙山</li>
 *   <li>小件质地：TEXTURE(0石/1骨/2陶/3铜/4铁/5砖/6瓦/7蚌/8角/9牙) → 石质/陶质/骨质/铜质/铁质/砖质/瓦质/蚌质/角质/牙质</li>
 *   <li>记录资料：REG_TYPE(1陶片/2石块/3人骨/4兽骨/5土样/6炭粒/7植硅石) → 对应列（陶片、石块、土样、植硅石分别独立统计）</li>
 *   <li>绘图/摄影：DRAWING_TYPE / PHOTO_TYPE 分别计数，并给出汇总</li>
 * </ul>
 * 映射规则按用户确认口径执行，不依赖库内历史数据的真实性。
 */
@Service
public class ReportManagerImpl implements ReportManager {

    private final ReportMapper reportMapper;

    public ReportManagerImpl(ReportMapper reportMapper) {
        this.reportMapper = reportMapper;
    }

    @Override
    public List<TrenchBasicReportVO> buildTrenchBasicReport(HttpSession session) {
        List<Map<String, Object>> trenches = reportMapper.selectAllTrenches();
        List<Map<String, Object>> relics = reportMapper.selectAllRelics();
        List<Map<String, Object>> smalls = reportMapper.selectAllSmallFinds();
        List<Map<String, Object>> regs = reportMapper.selectAllRegisters();
        List<Map<String, Object>> drawings = reportMapper.selectAllDrawings();
        List<Map<String, Object>> photos = reportMapper.selectAllPhotos();

        // 探方编号 -> 各维度计数数组
        Map<String, int[]> relType = new HashMap<>();   // 9 类遗迹
        Map<String, int[]> relEra = new HashMap<>();    // 5 档年代
        Map<String, int[]> smallMat = new HashMap<>();  // 10 类质地
        Map<String, int[]> regSum = new HashMap<>();    // 7 类记录资料：陶片/石块/人骨/兽骨/土样/植硅石/碳粒
        Map<String, int[]> draw = new HashMap<>();      // 3 类绘图 + 汇总
        Map<String, int[]> photo = new HashMap<>();     // 2 类摄影 + 汇总

        for (Map<String, Object> r : relics) {
            String tc = str(r.get("trenchCode"));
            int tb = classifyRelicType(str(r.get("relicName")));
            if (tb >= 0) {
                relType.computeIfAbsent(tc, k -> new int[9])[tb]++;
            }
            int eb = classifyEra(str(r.get("era")));
            if (eb >= 0) {
                relEra.computeIfAbsent(tc, k -> new int[5])[eb]++;
            }
        }

        for (Map<String, Object> s : smalls) {
            String tc = str(s.get("trenchCode"));
            int mat = textureToMaterial(intVal(s.get("texture")));
            if (mat >= 0) {
                smallMat.computeIfAbsent(tc, k -> new int[10])[mat]++;
            }
        }

        for (Map<String, Object> g : regs) {
            String tc = str(g.get("trenchCode"));
            Integer rt = intVal(g.get("regType"));
            Integer q = intVal(g.get("quantity"));
            int qty = (q == null) ? 1 : q;
            if (rt == null) {
                continue;
            }
            int[] arr = regSum.computeIfAbsent(tc, k -> new int[7]);
            if (rt == 1) {
                arr[0] += qty;        // 陶片(袋)
            } else if (rt == 2) {
                arr[1] += qty;        // 石块(袋)
            } else if (rt == 3) {
                arr[2] += qty;        // 人骨
            } else if (rt == 4) {
                arr[3] += qty;        // 兽骨（袋）
            } else if (rt == 5) {
                arr[4] += qty;        // 土样(袋)
            } else if (rt == 7) {
                arr[5] += qty;        // 植硅石(袋)
            } else if (rt == 6) {
                arr[6] += qty;        // 碳粒(袋)
            }
        }

        for (Map<String, Object> d : drawings) {
            String tc = str(d.get("trenchCode"));
            String type = str(d.get("drawingType"));
            int[] arr = draw.computeIfAbsent(tc, k -> new int[5]); // [总平面图, 四壁图, 层下平面图, 遗迹平剖面图, 汇总]
            if ("总平面图".equals(type)) {
                arr[0]++;
            } else if ("四壁图".equals(type)) {
                arr[1]++;
            } else if ("层下平面图".equals(type)) {
                arr[2]++;
            } else if ("遗迹平剖面图".equals(type)) {
                arr[3]++;
            }
            arr[4]++; // 汇总
        }

        for (Map<String, Object> p : photos) {
            String tc = str(p.get("trenchCode"));
            String type = str(p.get("photoType"));
            int[] arr = photo.computeIfAbsent(tc, k -> new int[3]); // [四壁照, 层下照, 汇总]
            if ("四壁照".equals(type)) {
                arr[0]++;
            } else if ("层下照".equals(type)) {
                arr[1]++;
            }
            arr[2]++; // 汇总
        }

        List<TrenchBasicReportVO> result = new ArrayList<>();
        for (Map<String, Object> tr : trenches) {
            String tc = str(tr.get("trenchCode"));
            TrenchBasicReportVO vo = new TrenchBasicReportVO();
            vo.setTrenchCode(tc);
            vo.setAreaName(tr.get("areaCode") == null ? "" : String.valueOf(tr.get("areaCode")));
            vo.setLeaderName(str(tr.get("leaderName")));

            int[] rt = relType.getOrDefault(tc, new int[9]);
            vo.setHuiKeng(rt[0]);
            vo.setMuZang(rt[1]);
            vo.setFangZhi(rt[2]);
            vo.setYaoZhi(rt[3]);
            vo.setJing(rt[4]);
            vo.setLuMian(rt[5]);
            vo.setZao(rt[6]);
            vo.setZhuDong(rt[7]);
            vo.setHuiGou(rt[8]);

            int[] re = relEra.getOrDefault(tc, new int[5]);
            vo.setQinHan(re[0]);
            vo.setDongZhou(re[1]);
            vo.setShang(re[2]);
            vo.setErLitou(re[3]);
            vo.setLongShan(re[4]);

            int[] sm = smallMat.getOrDefault(tc, new int[10]);
            vo.setStone(sm[0]);
            vo.setPottery(sm[1]);
            vo.setBone(sm[2]);
            vo.setBronze(sm[3]);
            vo.setIron(sm[4]);
            vo.setBrick(sm[5]);
            vo.setTile(sm[6]);
            vo.setShell(sm[7]);
            vo.setHorn(sm[8]);
            vo.setTooth(sm[9]);
            int smallTotal = 0;
            for (int v : sm) {
                smallTotal += v;
            }
            vo.setSmallTotal(smallTotal);

            int[] rg = regSum.getOrDefault(tc, new int[7]);
            vo.setPotteryBag(rg[0]);
            vo.setStoneBag(rg[1]);
            vo.setHumanBone(rg[2]);
            vo.setAnimalBone(rg[3]);
            vo.setSoilBag(rg[4]);
            vo.setPhytolithBag(rg[5]);
            vo.setCharcoal(rg[6]);

            int[] dr = draw.getOrDefault(tc, new int[5]);
            vo.setPlanTotal(dr[0]);
            vo.setWall(dr[1]);
            vo.setUnderLayer(dr[2]);
            vo.setSectionPlan(dr[3]);
            vo.setDrawingTotal(dr[4]);

            int[] ph = photo.getOrDefault(tc, new int[3]);
            vo.setWallPhoto(ph[0]);
            vo.setUnderPhoto(ph[1]);
            vo.setPhotoTotal(ph[2]);

            result.add(vo);
        }
        return result;
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static Integer intVal(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        try {
            return Integer.valueOf(o.toString().trim());
        } catch (Exception e) {
            return null;
        }
    }

    /** RELIC_NAME 关键字 → 9 类遗迹下标；无法归类返回 -1（不计入任何分桶） */
    private static int classifyRelicType(String name) {
        if (name == null || name.isEmpty()) {
            return -1;
        }
        if (name.contains("墓")) {
            return 1; // 墓葬
        }
        if (name.contains("房址")) {
            return 2; // 房址
        }
        if (name.contains("坑")) {
            return 0; // 灰坑
        }
        if (name.contains("窑")) {
            return 3; // 窑址
        }
        if (name.contains("井")) {
            return 4; // 井
        }
        if (name.contains("路")) {
            return 5; // 路面
        }
        if (name.contains("灶")) {
            return 6; // 灶
        }
        if (name.contains("柱洞")) {
            return 7; // 柱洞
        }
        if (name.contains("沟")) {
            return 8; // 灰沟
        }
        return -1;
    }

    /** ERA 关键字 → 年代档位下标（0=秦汉, 1=东周, 2=商, 3=二里头, 4=龙山）；无法归类返回 -1 */
    private static int classifyEra(String era) {
        if (era == null || era.isEmpty()) {
            return -1;
        }
        if (era.contains("汉")) {
            return 0; // 秦汉
        }
        if (era.contains("东周")) {
            return 1; // 东周
        }
        if (era.contains("商")) {
            return 2; // 商
        }
        if (era.contains("二里头") || era.contains("二里岗")) {
            return 3; // 二里头（兼容历史旧值“二里岗”）
        }
        if (era.contains("龙山")) {
            return 4; // 龙山
        }
        return -1;
    }

    /** TEXTURE(0石/1骨/2陶/3铜/4铁/5砖/6瓦/7蚌/8角/9牙) → 报表质地下标(0石质/1陶质/2骨质/3铜质/4铁质/5砖质/6瓦质/7蚌质/8角质/9牙质)；未知返回 -1 */
    private static int textureToMaterial(Integer tex) {
        if (tex == null) {
            return -1;
        }
        switch (tex) {
            case 0:
                return 0; // 石质
            case 1:
                return 2; // 骨质
            case 2:
                return 1; // 陶质
            case 3:
                return 3; // 铜质
            case 4:
                return 4; // 铁质
            case 5:
                return 5; // 砖质
            case 6:
                return 6; // 瓦质
            case 7:
                return 7; // 蚌质
            case 8:
                return 8; // 角质
            case 9:
                return 9; // 牙质
            default:
                return -1;
        }
    }

    /**
     * 生成「探方基本数据」报表 Excel（SpreadsheetML XML，与前端 trench-report.html 分组表头 41 列一致：
     * 探方编号 / 发掘区间 / 负责人 / 遗迹类型(9) / 遗迹年代(5) / 小件(11：10 类质地+汇总) / 陶片石块 / 人骨 / 兽骨 / 土样植硅石 / 碳粒 / 绘图(5) / 摄影(1)）。
     * 两行表头：第一行分组（跨列/跨行），第二行子表头用 ss:Index 显式定位列号，避开第一行跨行合并的列，
     * 否则 Excel 会把子列误排到被合并列而整行丢弃。
     *
     * @param list 报表行集合（可为空）
     * @return Excel XML 字符串（UTF-8）
     */
    public String buildReportExcelXml(List<TrenchBasicReportVO> list) {
        StringBuilder sb = new StringBuilder();
        // 第一行：分组表头（跨行/跨列合并），列按 1..41 连续排布
        sb.append("<Row>");
        sb.append(xmlCell("探方编号", 1, 0, 1));
        sb.append(xmlCell("发掘区间", 2, 0, 1));
        sb.append(xmlCell("负责人", 3, 0, 1));
        sb.append(xmlCell("遗迹类型", 4, 8, 0));       // 覆盖 4..12
        sb.append(xmlCell("遗迹年代", 13, 4, 0));      // 覆盖 13..17
        sb.append(xmlCell("小件（件）", 18, 10, 0));   // 覆盖 18..28
        sb.append(xmlCell("陶片(袋)", 29, 0, 1));
        sb.append(xmlCell("石块(袋)", 30, 0, 1));
        sb.append(xmlCell("人骨", 31, 0, 1));
        sb.append(xmlCell("兽骨（袋）", 32, 0, 1));
        sb.append(xmlCell("土样(袋)", 33, 0, 1));
        sb.append(xmlCell("植硅石(袋)", 34, 0, 1));
        sb.append(xmlCell("碳粒(袋)", 35, 0, 1));
        sb.append(xmlCell("绘图", 36, 4, 0));         // 覆盖 36..40
        sb.append(xmlCell("摄影", 41, 0, 1));         // 单列
        sb.append("</Row>");

        // 第二行：分组子表头（显式 ss:Index 定位列号，避开第一行跨行合并的 1/2/3 与 29..35/41）
        sb.append("<Row>");
        int[] subIdx = {4,5,6,7,8,9,10,11,12, 13,14,15,16,17, 18,19,20,21,22,23,24,25,26,27,28, 36,37,38,39,40};
        String[] subVals = {
                "灰坑","墓葬","房址","窑址","井","路面","灶","柱洞","灰沟",
                "秦汉","东周","商","二里头","龙山",
                "石质","陶质","骨质","铜质","铁质","砖质","瓦质","蚌质","角质","牙质","汇总",
                "总平面图","四壁图","层下平面图","遗迹平剖面图","汇总"
        };
        for (int i = 0; i < subIdx.length; i++) {
            sb.append(xmlCell(subVals[i], subIdx[i], 0, 0));
        }
        sb.append("</Row>");

        // 数据行（41 列，顺序与前端一致）
        if (list != null) {
            for (TrenchBasicReportVO r : list) {
                sb.append("<Row>");
                sb.append(xmlCell(str(r.getTrenchCode())));
                sb.append(xmlCell(str(r.getAreaName())));
                sb.append(xmlCell(str(r.getLeaderName())));
                sb.append(xmlCell(str(r.getHuiKeng())));
                sb.append(xmlCell(str(r.getMuZang())));
                sb.append(xmlCell(str(r.getFangZhi())));
                sb.append(xmlCell(str(r.getYaoZhi())));
                sb.append(xmlCell(str(r.getJing())));
                sb.append(xmlCell(str(r.getLuMian())));
                sb.append(xmlCell(str(r.getZao())));
                sb.append(xmlCell(str(r.getZhuDong())));
                sb.append(xmlCell(str(r.getHuiGou())));
                sb.append(xmlCell(str(r.getQinHan())));
                sb.append(xmlCell(str(r.getDongZhou())));
                sb.append(xmlCell(str(r.getShang())));
                sb.append(xmlCell(str(r.getErLitou())));
                sb.append(xmlCell(str(r.getLongShan())));
                sb.append(xmlCell(str(r.getStone())));
                sb.append(xmlCell(str(r.getPottery())));
                sb.append(xmlCell(str(r.getBone())));
                sb.append(xmlCell(str(r.getBronze())));
                sb.append(xmlCell(str(r.getIron())));
                sb.append(xmlCell(str(r.getBrick())));
                sb.append(xmlCell(str(r.getTile())));
                sb.append(xmlCell(str(r.getShell())));
                sb.append(xmlCell(str(r.getHorn())));
                sb.append(xmlCell(str(r.getTooth())));
                sb.append(xmlCell(str(r.getSmallTotal())));
                sb.append(xmlCell(str(r.getPotteryBag())));
                sb.append(xmlCell(str(r.getStoneBag())));
                sb.append(xmlCell(str(r.getHumanBone())));
                sb.append(xmlCell(str(r.getAnimalBone())));
                sb.append(xmlCell(str(r.getSoilBag())));
                sb.append(xmlCell(str(r.getPhytolithBag())));
                sb.append(xmlCell(str(r.getCharcoal())));
                sb.append(xmlCell(str(r.getPlanTotal())));
                sb.append(xmlCell(str(r.getWall())));
                sb.append(xmlCell(str(r.getUnderLayer())));
                sb.append(xmlCell(str(r.getSectionPlan())));
                sb.append(xmlCell(str(r.getDrawingTotal())));
                sb.append(xmlCell(str(r.getPhotoTotal())));
                sb.append("</Row>");
            }
        }

        String sheet = "<Worksheet ss:Name=\"探方基本数据\"><Table>" + sb + "</Table></Worksheet>";
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?mso-application progid=\"Excel.Sheet\"?>\n"
                + "<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">"
                + sheet + "</Workbook>";
    }

    /** 单参数单元格（无列定位、无合并），委托到完整签名。 */
    private static String xmlCell(String v) {
        return xmlCell(v, 0, 0, 0);
    }

    /**
     * 生成单个 Excel 单元格 XML（数值自动判定为 Number，其余 String，特殊字符转义），支持列定位(ss:Index)/跨列(ss:MergeAcross)/跨行(ss:MergeDown)。
     */
    private static String xmlCell(String v, int index, int mergeAcross, int mergeDown) {
        String s = (v == null) ? "" : v;
        StringBuilder attrs = new StringBuilder();
        if (index > 0) {
            attrs.append(" ss:Index=\"").append(index).append("\"");
        }
        if (mergeAcross > 0) {
            attrs.append(" ss:MergeAcross=\"").append(mergeAcross).append("\"");
        }
        if (mergeDown > 0) {
            attrs.append(" ss:MergeDown=\"").append(mergeDown).append("\"");
        }
        boolean isNum = !s.isEmpty() && s.matches("-?\\d+(\\.\\d+)?");
        return "<Cell" + attrs + "><Data ss:Type=\"" + (isNum ? "Number" : "String") + "\">" + xmlEscape(s) + "</Data></Cell>";
    }

    /** 对文本做 XML 特殊字符转义，避免生成的 Excel XML 非法。 */
    private static String xmlEscape(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
