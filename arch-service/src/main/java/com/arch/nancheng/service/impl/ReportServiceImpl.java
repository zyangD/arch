package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.report.TrenchBasicReportVO;
import com.arch.nancheng.manager.ReportManager;
import com.arch.nancheng.service.ReportService;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpSession;
import java.util.List;

@Service
public class ReportServiceImpl implements ReportService {

    private final ReportManager reportManager;

    public ReportServiceImpl(ReportManager reportManager) {
        this.reportManager = reportManager;
    }

    @Override
    public List<TrenchBasicReportVO> getTrenchBasicReport(HttpSession session) {
        return reportManager.buildTrenchBasicReport(session);
    }

    @Override
    public String exportReportExcel(HttpSession session) {
        return reportManager.buildReportExcelXml(reportManager.buildTrenchBasicReport(session));
    }
}
