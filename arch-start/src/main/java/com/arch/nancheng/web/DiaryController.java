package com.arch.nancheng.web;

import com.arch.nancheng.common.exception.ClientException;
import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.common.response.Result;
import com.arch.nancheng.domain.diary.DiaryInfoRequestVO;
import com.arch.nancheng.domain.diary.DiaryInfoVO;
import com.arch.nancheng.domain.diary.UserDiarySummaryVO;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.service.DiaryInfoService;
import com.arch.nancheng.service.UserInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 发掘日记控制器
 * <p>对外提供日记新增、用户日记总量分页查询与指定用户日记列表分页查询接口；
 * 新增时从登录会话中读取当前用户，自动填充日记的用户编码。</p>
 */
@RestController
@RequestMapping("/diary")
public class DiaryController {

    /**
     * 发掘日记服务，负责日记数据的业务处理
     */
    @Autowired
    private DiaryInfoService diaryInfoService;

    /**
     * 用户服务，负责计算当前登录用户的可见用户编码集合（本人 + 全部下级），用于数据隔离
     */
    @Autowired
    private UserInfoService userInfoService;

    /**
     * 新增发掘日记
     * <p>从登录会话（{@code session}）中获取当前登录用户，以其用户编码填充日记记录；
     * 若会话中无登录用户，则提示先登录。日记日期与内容由请求体提供。</p>
     *
     * @param requestVO 日记新增请求对象（diaryDate、content 必填，userCode 由会话填充）
     * @param session   HTTP 会话，用于获取登录用户
     * @return 操作结果
     */
    @PostMapping("/addDiary")
    public Result<Void> addDiary(@RequestBody DiaryInfoRequestVO requestVO, HttpSession session) {
        // 从登录会话中获取当前用户，填充日记的用户编码
        UserInfoDO currentUser = (UserInfoDO) session.getAttribute("user");
        if (currentUser == null) {
            return Result.failed("请先登录后再提交日记");
        }
        requestVO.setUserCode(currentUser.getUserCode());
        diaryInfoService.addDiary(requestVO);
        return Result.success(null);
    }

    /**
     * 编辑（更新）发掘日记
     * <p>任何角色仅可编辑「本人可见集合（本人 + 全部下级）」内的日记，由 {@code DataPermissionService}
     * 统一校验：可见集合外的日记直接拒绝，避免越权。仅更新日记日期与内容，
     * 保留归属（userCode）与创建时间，不改动日记归属。</p>
     *
     * @param requestVO 日记更新请求（dbId 必填，diaryDate/content 为待更新字段）
     * @param session   HTTP 会话，用于获取登录用户与权限校验
     * @return 操作结果
     */
    @PostMapping("/updateDiary")
    public Result<Void> updateDiary(@RequestBody DiaryInfoRequestVO requestVO, HttpSession session) {
        // 从登录会话中获取当前用户，用于权限校验
        UserInfoDO currentUser = (UserInfoDO) session.getAttribute("user");
        if (currentUser == null) {
            return Result.failed("请先登录后再编辑日记");
        }
        diaryInfoService.updateDiary(requestVO, currentUser);
        return Result.success(null);
    }

    /**
     * 提交日记并启动审批（“提交并审核”按钮）
     * <p>从登录会话获取当前用户作为申请人，先以「保存」状态落库再发起 组长→指导老师→领队 多级审批；
     * 返回新建日记的主键。</p>
     *
     * @param requestVO 日记请求对象（diaryDate、content 必填，userCode 由会话填充）
     * @param session   HTTP 会话，用于获取登录用户
     * @return 操作结果，data 为新建日记主键
     */
    @PostMapping("/submitForApproval")
    public Result<String> submitForApproval(@RequestBody DiaryInfoRequestVO requestVO, HttpSession session) {
        UserInfoDO currentUser = (UserInfoDO) session.getAttribute("user");
        if (currentUser == null) {
            return Result.failed("请先登录后再提交日记");
        }
        requestVO.setUserCode(currentUser.getUserCode());
        String dbId = diaryInfoService.submitDiaryForApproval(requestVO, currentUser);
        return Result.success(dbId);
    }

    /**
     * 新增页（跳转页）保存日记：8 个模块文本域 + 最多 3 张图片附件。
     * <p>submit=false 仅保存（状态 0），submit=true 保存后发起审批流；归还新建日记主键。</p>
     */
    @PostMapping("/addDiaryDetailed")
    public Result<String> addDiaryDetailed(
            @RequestParam(value = "diaryDate", required = false) String diaryDate,
            @RequestParam(value = "weather", required = false) String weather,
            @RequestParam(value = "excavationProgress", required = false) String excavationProgress,
            @RequestParam(value = "stratigraphyAnalysis", required = false) String stratigraphyAnalysis,
            @RequestParam(value = "relicClearance", required = false) String relicClearance,
            @RequestParam(value = "sampleCollection", required = false) String sampleCollection,
            @RequestParam(value = "recordCompletion", required = false) String recordCompletion,
            @RequestParam(value = "laborStatus", required = false) String laborStatus,
            @RequestParam(value = "otherRemarks", required = false) String otherRemarks,
            @RequestParam(value = "indoorSorting", required = false) String indoorSorting,
            @RequestParam(value = "submit", defaultValue = "false") boolean submit,
            @RequestParam(value = "image1", required = false) MultipartFile image1,
            @RequestParam(value = "image2", required = false) MultipartFile image2,
            @RequestParam(value = "image3", required = false) MultipartFile image3,
            HttpSession session) {
        UserInfoDO currentUser = (UserInfoDO) session.getAttribute("user");
        if (currentUser == null) {
            return Result.failed("请先登录后再提交日记");
        }
        DiaryInfoRequestVO requestVO = new DiaryInfoRequestVO();
        requestVO.setDiaryDate(diaryDate);
        requestVO.setWeather(weather);
        requestVO.setExcavationProgress(excavationProgress);
        requestVO.setStratigraphyAnalysis(stratigraphyAnalysis);
        requestVO.setRelicClearance(relicClearance);
        requestVO.setSampleCollection(sampleCollection);
        requestVO.setRecordCompletion(recordCompletion);
        requestVO.setLaborStatus(laborStatus);
        requestVO.setOtherRemarks(otherRemarks);
        requestVO.setIndoorSorting(indoorSorting);
        List<MultipartFile> images = java.util.Arrays.asList(image1, image2, image3);
        String dbId = diaryInfoService.saveDiaryDetailed(requestVO, images, currentUser, submit);
        return Result.success(dbId);
    }

    /** 在线预览日记图片附件（按存储文件名读取，拒绝路径穿越） */
    @GetMapping("/image")
    public ResponseEntity<byte[]> diaryImage(@RequestParam("name") String name) {
        byte[] bytes;
        try {
            bytes = diaryInfoService.loadDiaryImage(name);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
        }
        HttpHeaders headers = new HttpHeaders();
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) {
            headers.setContentType(MediaType.IMAGE_PNG);
        } else if (lower.endsWith(".gif")) {
            headers.setContentType(MediaType.IMAGE_GIF);
        } else if (lower.endsWith(".webp")) {
            headers.setContentType(MediaType.parseMediaType("image/webp"));
        } else {
            headers.setContentType(MediaType.IMAGE_JPEG);
        }
        headers.setCacheControl("no-cache");
        return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
    }

    /**
     * 查询单篇日记详情（含姓名），供日记审核详情页展示只读内容。
     *
     * @param dbId 日记主键
     * @return 日记详情 VO
     */
    @GetMapping("/detail")
    public Result<DiaryInfoVO> detail(@RequestParam(value = "dbId", required = false) String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return Result.failed("日记主键不能为空");
        }
        DiaryInfoVO vo = diaryInfoService.selectDiaryDetailById(dbId.trim());
        return Result.success(vo);
    }

    /**
     * 分页查询所有用户及其日记总量
     * <p>供日记管理页"探方日记列表"使用：以用户为维度汇总日记数量与最近日记日期，
     * 前端点击"查看"后携带 userCode 调用 {@link #listPageByUser} 进入该用户的日记页面。</p>
     *
     * @param pageNum  页码，从 1 开始，默认 1
     * @param pageSize 每页数量，默认 10
     * @return 分页结果，list 元素含 userCode/userName/role/diaryCount/latestDiaryDate
     */
    @GetMapping("/listUserDiaryPage")
    public PageResult<UserDiarySummaryVO> listUserDiaryPage(@RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                                            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                                                            HttpSession session) {
        // 数据隔离：按当前登录用户的可见集合（本人 + 全部下级）过滤用户，避免越权
        List<String> visibleCodes = userInfoService.getVisibleUserCodes(session);
        return diaryInfoService.selectUserDiarySummaryPaged(pageNum, pageSize, visibleCodes);
    }

    /**
     * 分页查询指定用户的日记列表
     * <p>供"用户的日记页面"使用：按日记日期倒序返回该用户的日记记录。</p>
     *
     * @param userCode 用户编码（必填，对应 user_info.USER_CODE）
     * @param pageNum  页码，从 1 开始，默认 1
     * @param pageSize 每页数量，默认 10
     * @return 分页结果，list 元素含 dbId/userCode/userName/diaryDate/content
     */
    @GetMapping("/listPageByUser")
    public PageResult<DiaryInfoVO> listPageByUser(@RequestParam(value = "userCode", required = false) String userCode,
                                                  @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                                  @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                                                  HttpSession session) {
        // 数据隔离：未指定 userCode 时默认看本人；指定时校验其是否在可见集合（本人 + 全部下级）内，避免越权
        List<String> visibleCodes = userInfoService.getVisibleUserCodes(session);
        if (userCode == null || userCode.trim().isEmpty()) {
            UserInfoDO currentUser = (UserInfoDO) session.getAttribute("user");
            userCode = currentUser != null ? currentUser.getUserCode() : null;
        }
        if (userCode == null || userCode.trim().isEmpty()) {
            throw new IllegalArgumentException("用户编码不能为空");
        }
        if (!visibleCodes.contains(userCode.trim())) {
            throw new IllegalArgumentException("无权查看该用户的日记");
        }
        return diaryInfoService.selectDiaryPageByUser(userCode.trim(), pageNum, pageSize);
    }

    /**
     * 导出指定用户的全部日记（供前端拼装 Word 文档）
     * <p>未指定 userCode 时默认看本人；指定时校验其是否在可见集合（本人 + 全部下级）内，避免越权导出他人日记。</p>
     *
     * @param userCode 用户编码（领队传目标用户编码；学生可省略，自动取本人）
     * @param session  HTTP 会话，用于获取登录用户
     * @return 该用户全部日记列表（按日期倒序）
     */
    @GetMapping("/listAllByUser")
    public List<DiaryInfoVO> listAllByUser(@RequestParam(value = "userCode", required = false) String userCode,
                                                   HttpSession session) {
        // 数据隔离：未指定 userCode 时默认看本人；指定时校验其是否在可见集合（本人 + 全部下级）内，避免越权
        List<String> visibleCodes = userInfoService.getVisibleUserCodes(session);
        if (userCode == null || userCode.trim().isEmpty()) {
            UserInfoDO currentUser = (UserInfoDO) session.getAttribute("user");
            userCode = currentUser != null ? currentUser.getUserCode() : null;
        }
        if (userCode == null || userCode.trim().isEmpty()) {
            throw new ClientException("用户编码不能为空");
        }
        if (!visibleCodes.contains(userCode.trim())) {
            throw new ClientException("无权查看该用户的日记");
        }
        return diaryInfoService.selectDiaryByUser(userCode.trim());
    }

    /**
     * 批量导出"探方日记列表"为 ZIP 压缩包。
     * <p>压缩包内每位用户一个 Word 文档（按日期归档日记）；文件名形如 {@code 探方日记_YYYYMMDD.zip}。
     * 按当前登录用户的可见集合（本人 + 全部下级）过滤导出范围，避免越权。</p>
     * <p>返回 {@link ResponseEntity}{@code <byte[]>}：无数据时返回 JSON 提示而非空包。采用 ResponseEntity
     * 而非直接写响应流，以避免 {@code @RestController} 下全局响应切面把 {@code void} 返回二次包装成
     * {@code Result} 时与 {@code application/zip} 冲突（同遗迹/探方导出端点的既有坑，见 GlobalResponseBodyAdvice）。</p>
     *
     * @param session HTTP 会话，用于数据隔离
     * @return 压缩包字节流（或无数据时的 JSON 提示）
     * @throws IOException 打包失败时抛出
     */
    @GetMapping("/exportSquare")
    public ResponseEntity<byte[]> exportSquare(HttpSession session) throws IOException {
        // 数据隔离：按当前登录用户的可见集合（本人 + 全部下级）过滤导出范围，避免越权
        List<String> visibleCodes = userInfoService.getVisibleUserCodes(session);
        List<UserDiarySummaryVO> users = diaryInfoService.selectAllUserDiarySummary(visibleCodes);
        HttpHeaders headers = new HttpHeaders();
        // 无数据时返回 JSON 提示（前端 diary-management.html 据此弹窗，而非下载空包）
        if (users == null || users.isEmpty()) {
            headers.setContentType(MediaType.APPLICATION_JSON);
            String msg = "{\"success\":false,\"message\":\"当前没有可导出的探方日记\"}";
            return new ResponseEntity<>(msg.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        }
        // 先在内存缓冲中打包为 ZIP，再作为字节流返回（ResponseEntity 不会被全局响应切面包装）
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        diaryInfoService.exportSquareDiaryZip(visibleCodes, baos);
        String dateStr = new SimpleDateFormat("yyyyMMdd").format(new Date());
        headers.setContentType(MediaType.valueOf("application/zip"));
        headers.setContentDispositionFormData("attachment", encodeDiaryFileName("探方日记_" + dateStr + ".zip"));
        return new ResponseEntity<>(baos.toByteArray(), headers, HttpStatus.OK);
    }

    /**
     * 将中文文件名按 UTF-8 编码后用于 Content-Disposition，兼容各浏览器下载时的中文显示。
     */
    private String encodeDiaryFileName(String fileName) {
        if (fileName == null) {
            return "attachment";
        }
        try {
            return URLEncoder.encode(fileName, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (Exception e) {
            return fileName;
        }
    }
}
