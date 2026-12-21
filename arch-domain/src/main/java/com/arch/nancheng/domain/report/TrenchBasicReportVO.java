package com.arch.nancheng.domain.report;

import lombok.Data;

import java.io.Serializable;

/**
 * 探方基本数据报表 行视图对象
 * <p>列定义与附件《报表.xlsx》保持一致：</p>
 * <ul>
 *   <li>基础：探方编号 / 发掘区间 / 负责人</li>
 *   <li>遗迹类型（9 类）：灰坑 / 墓葬 / 房址 / 窑址 / 井 / 路面 / 灶 / 柱洞 / 灰沟</li>
 *   <li>遗迹年代（5 档）：秦汉 / 东周 / 商 / 二里头 / 龙山</li>
 *   <li>小件（件，11 列含汇总）：石质 / 陶质 / 骨质 / 铜质 / 铁质 / 砖质 / 瓦质 / 蚌质 / 角质 / 牙质 / 汇总</li>
 *   <li>记录资料（袋，7 列）：陶片 / 石块 / 人骨 / 兽骨 / 土样 / 植硅石 / 碳粒</li>
 *   <li>绘图（5 列含汇总）：总平面图 / 四壁图 / 层下平面图 / 遗迹平剖面图 / 汇总</li>
 *   <li>摄影（3 列含汇总）：四壁照 / 层下照 / 汇总</li>
 * </ul>
 * 数据由后端从 trench_info / relic_info / 各登记子表实时聚合得到。
 */
@Data
public class TrenchBasicReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 探方编号 */
    private String trenchCode;
    /** 发掘区间（由 AREA_CODE 数字映射为「N号发掘区」） */
    private String areaName;
    /** 负责人 */
    private String leaderName;

    // ===== 遗迹类型（9 类） =====
    private Integer huiKeng = 0;   // 灰坑
    private Integer muZang = 0;    // 墓葬
    private Integer fangZhi = 0;   // 房址
    private Integer yaoZhi = 0;    // 窑址
    private Integer jing = 0;      // 井
    private Integer luMian = 0;    // 路面
    private Integer zao = 0;       // 灶
    private Integer zhuDong = 0;   // 柱洞
    private Integer huiGou = 0;    // 灰沟

    // ===== 遗迹年代（5 档） =====
    private Integer qinHan = 0;    // 秦汉
    private Integer dongZhou = 0;  // 东周
    private Integer shang = 0;     // 商
    private Integer erLitou = 0;   // 二里头
    private Integer longShan = 0;  // 龙山

    // ===== 小件（件，含汇总） =====
    private Integer stone = 0;     // 石质
    private Integer pottery = 0;   // 陶质
    private Integer bone = 0;      // 骨质
    private Integer bronze = 0;    // 铜质
    private Integer iron = 0;      // 铁质
    private Integer brick = 0;     // 砖质
    private Integer tile = 0;      // 瓦质
    private Integer shell = 0;     // 蚌质
    private Integer horn = 0;      // 角质
    private Integer tooth = 0;     // 牙质
    private Integer smallTotal = 0;// 汇总

    // ===== 记录资料（袋） =====
    private Integer potteryBag = 0;    // 陶片（袋，登记项 regType=1）
    private Integer stoneBag = 0;      // 石块（袋，登记项 regType=2）
    private Integer humanBone = 0;     // 人骨
    private Integer animalBone = 0;    // 兽骨（袋）
    private Integer soilBag = 0;       // 土样（袋，登记项 regType=5）
    private Integer phytolithBag = 0;  // 植硅石（袋，登记项 regType=7）
    private Integer charcoal = 0;      // 碳粒(袋)

    // ===== 绘图（含汇总） =====
    private Integer planTotal = 0;   // 总平面图
    private Integer wall = 0;        // 四壁图
    private Integer underLayer = 0;  // 层下平面图
    private Integer sectionPlan = 0; // 遗迹平剖面图
    private Integer drawingTotal = 0;// 汇总

    // ===== 摄影（含汇总） =====
    private Integer wallPhoto = 0;   // 四壁照
    private Integer underPhoto = 0;  // 层下照
    private Integer photoTotal = 0;  // 汇总
}
