package com.arch.nancheng.web;

import com.arch.nancheng.common.enums.RoleEnum;
import com.arch.nancheng.common.response.Result;
import com.arch.nancheng.domain.report.TrenchBasicReportVO;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.service.ReportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * 数据报表接口。
 * <p>「数据报表」菜单与「人员管理」同级，仅对领队（role=1）开放。</p>
 */
@RestController
@RequestMapping("/report")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /**
     * 探方基本数据报表。
     */
    @GetMapping("/trenchBasic")
    public Result<List<TrenchBasicReportVO>> trenchBasic(HttpSession session) {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        if (user == null || user.getRole() == null
                || RoleEnum.TEAM_LEADER.getCode() != user.getRole().intValue()) {
            return Result.failed("AUTH", "数据报表仅对领队开放");
        }
        List<TrenchBasicReportVO> list = reportService.getTrenchBasicReport(session);
        return Result.success(list);
    }

    /**
     * 探方基本数据报表导出（Excel / SpreadsheetML）。
     * <p>返回 {@link ResponseEntity}{@code <byte[]>}：若无探方数据，返回 JSON 提示而非空文件；
     * 采用 ResponseEntity 而非直接写响应，以避免 {@code @RestController} 下全局响应切面把 {@code void} 返回
     * 二次包装成 {@code Result} 时与 {@code application/vnd.ms-excel} 冲突。前端用隐藏 iframe 触发原生下载。</p>
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(HttpSession session) {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        if (user == null || user.getRole() == null
                || RoleEnum.TEAM_LEADER.getCode() != user.getRole().intValue()) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String msg = "{\"success\":false,\"message\":\"导出失败：数据报表仅对领队开放\"}";
            return new ResponseEntity<>(msg.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        }
        List<TrenchBasicReportVO> list = reportService.getTrenchBasicReport(session);
        if (list == null || list.isEmpty()) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String msg = "{\"success\":false,\"message\":\"暂无可导出的探方基本数据\"}";
            return new ResponseEntity<>(msg.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        }
        String xml = reportService.exportReportExcel(session);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf("application/vnd.ms-excel"));
        String dateStr = new SimpleDateFormat("yyyyMMdd").format(new Date());
        headers.setContentDispositionFormData("attachment", encodeFileName("探方基本数据_" + dateStr + ".xls"));
        return new ResponseEntity<>(xml.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
    }

    private String encodeFileName(String fileName) {
        if (fileName == null) {
            return "attachment";
        }
        try {
            return URLEncoder.encode(fileName, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return fileName;
        }
    }
}
