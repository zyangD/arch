package com.arch.nancheng.web;

import com.arch.nancheng.common.enums.RoleEnum;
import com.arch.nancheng.common.response.Result;
import com.arch.nancheng.domain.ai.AiExportReq;
import com.arch.nancheng.domain.ai.AiQueryReq;
import com.arch.nancheng.domain.ai.AiQueryResult;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.manager.ai.AiSchemaManager;
import com.arch.nancheng.service.AiQueryService;
import com.arch.nancheng.service.ai.AiExcelBuilder;
import com.arch.nancheng.service.ai.AiLlmClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 自然语言查库接口（AI 工作台 - 查库 Tab）。
 * <p>用户用自然语言提问，系统经 LLM 生成 SQL、安全校验、数据权限过滤后，
 * 返回数据库真实查询结果。所有接口均要求登录态。</p>
 */
@RestController
@RequestMapping("/ai-query")
public class AiQueryController {

    @Autowired
    private AiQueryService aiQueryService;

    @Autowired
    private AiSchemaManager aiSchemaManager;

    @Autowired
    private AiLlmClient aiLlmClient;

    /** 自然语言查库 */
    @PostMapping("/ask")
    public Result<AiQueryResult> ask(@RequestBody AiQueryReq req, HttpSession session) {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        if (!isLeader(user)) {
            return Result.failed("AUTH", leaderOnlyMsg(user));
        }
        String question = req == null ? null : req.getQuestion();
        return Result.success(aiQueryService.query(question, user));
    }

    /** 当前使用的模型与可查表数量（供前端展示） */
    @GetMapping("/status")
    public Result<Map<String, Object>> status(HttpSession session) {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        if (!isLeader(user)) {
            return Result.failed("AUTH", leaderOnlyMsg(user));
        }
        Map<String, Object> info = new HashMap<String, Object>();
        info.put("provider", aiLlmClient.providerName());
        info.put("allowedTables", aiSchemaManager.getAllowedTables().size());
        return Result.success(info);
    }

    /** 把当前查询结果导出为 xlsx */
    @PostMapping("/exportExcel")
    public ResponseEntity<byte[]> exportExcel(@RequestBody AiExportReq req, HttpSession session) {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        if (!isLeader(user)) {
            return jsonError(leaderOnlyMsg(user));
        }
        if (req == null || req.getColumns() == null || req.getColumns().isEmpty()) {
            return jsonError("没有可导出的结果");
        }
        try {
            byte[] bytes = AiExcelBuilder.build(req);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.valueOf(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            String date = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
            String name = "查询结果_" + date + ".xlsx";
            headers.set("Content-Disposition", "attachment; filename*=UTF-8''" + encodeFileName(name));
            return new ResponseEntity<byte[]>(bytes, headers, org.springframework.http.HttpStatus.OK);
        } catch (Exception e) {
            return jsonError("导出失败：" + e.getMessage());
        }
    }

    private ResponseEntity<byte[]> jsonError(String msg) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType(MediaType.APPLICATION_JSON, java.nio.charset.StandardCharsets.UTF_8));
        String safe = msg.replace("\\", "\\\\").replace("\"", "\\\"");
        return new ResponseEntity<byte[]>(
                ("{\"code\":\"A0001\",\"message\":\"" + safe + "\"}").getBytes(java.nio.charset.StandardCharsets.UTF_8),
                headers, org.springframework.http.HttpStatus.OK);
    }

    private String encodeFileName(String fileName) {
        try {
            return URLEncoder.encode(fileName, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return fileName;
        }
    }

    /** 手动刷新表结构字典（表结构变更后调用） */
    @PostMapping("/refreshSchema")
    public Result<Map<String, Object>> refreshSchema(HttpSession session) {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        if (!isLeader(user)) {
            return Result.failed("AUTH", leaderOnlyMsg(user));
        }
        aiSchemaManager.refresh();
        Map<String, Object> info = new HashMap<String, Object>();
        info.put("allowedTables", aiSchemaManager.getAllowedTables().size());
        return Result.success(info);
    }

    /** AI 工作台仅对领队开放：未登录或角色非领队一律拒绝 */
    private boolean isLeader(UserInfoDO user) {
        return user != null && user.getRole() != null
                && RoleEnum.TEAM_LEADER.getCode() == user.getRole().intValue();
    }

    /** 权限不足提示文案：未登录与角色不符区分开 */
    private String leaderOnlyMsg(UserInfoDO user) {
        return user == null ? "未登录或会话已失效" : "AI工作台仅对领队开放";
    }
}
