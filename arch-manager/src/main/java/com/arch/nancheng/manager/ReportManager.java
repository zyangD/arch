package com.arch.nancheng.manager;

import com.arch.nancheng.domain.report.TrenchBasicReportVO;

import javax.servlet.http.HttpSession;
import java.util.List;

/**
 * 数据报表聚合管理接口。
 */
public interface ReportManager {

    /**
     * 构建「探方基本数据」报表：按探方编号聚合遗迹、小件、各项登记、绘图与摄影数据。
     *
     * @param session 当前会话（预留数据权限扩展）
     * @return 每个探方一行的报表数据
     */
    List<TrenchBasicReportVO> buildTrenchBasicReport(HttpSession session);

    /**
     * 生成「探方基本数据」报表 Excel（SpreadsheetML，与前端 trench-report.html 分组表头 32 列一致）。
     *
     * @param list 报表行集合（可为空）
     * @return Excel XML 字符串（UTF-8）
     */
    String buildReportExcelXml(List<TrenchBasicReportVO> list);
}
