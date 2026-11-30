package com.arch.nancheng.service;

import com.arch.nancheng.domain.report.TrenchBasicReportVO;

import javax.servlet.http.HttpSession;
import java.util.List;

/**
 * 数据报表服务接口。
 */
public interface ReportService {

    /**
     * 获取「探方基本数据」报表数据。
     *
     * @param session 当前会话
     * @return 探方基本数据报表行集合
     */
    List<TrenchBasicReportVO> getTrenchBasicReport(HttpSession session);

    /**
     * 导出「探方基本数据」报表为 Excel（SpreadsheetML）字符串。
     *
     * @param session 当前会话
     * @return 报表 Excel XML 字符串
     */
    String exportReportExcel(HttpSession session);
}
