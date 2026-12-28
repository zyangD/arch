package com.arch.nancheng.service.impl;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.common.enums.ApprovalBizTypeEnum;
import com.arch.nancheng.domain.diary.DiaryInfoDO;
import com.arch.nancheng.domain.diary.DiaryInfoRequestVO;
import com.arch.nancheng.domain.diary.DiaryInfoVO;
import com.arch.nancheng.domain.diary.DiaryZipItem;
import com.arch.nancheng.domain.diary.UserDiarySummaryVO;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.manager.ApprovalManager;
import com.arch.nancheng.manager.DiaryInfoManager;
import com.arch.nancheng.service.DataPermissionService;
import com.arch.nancheng.service.DiaryInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 发掘日记 Service 实现类
 * <p>通过注入 manager 层的 {@link DiaryInfoManager} 完成日记数据保存与查询。</p>
 */
@Service
public class DiaryInfoServiceImpl implements DiaryInfoService {

    /**
     * 日记导出固定首行：发掘地点（只出现在整篇文档的第一行，不随每条日记重复）。
     */
    private static final String DIARY_LOCATION_LINE = "地点：荥阳南城遗址";

    /**
     * 日记导出 OOXML（真实 .docx）固定部件 XML，与样例 10.24.docx 风格一致：
     * 五号宋体（10.5pt）、首行缩进 2 字符、约 1.5 倍行距、A4 页边距（上下 2.54cm / 左右 3.17cm）。
     */
    private static final String DOCX_CONTENT_TYPES =
            "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\r\n"
            + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
            + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
            + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
            + "<Default Extension=\"png\" ContentType=\"image/png\"/>"
            + "<Default Extension=\"jpeg\" ContentType=\"image/jpeg\"/>"
            + "<Default Extension=\"jpg\" ContentType=\"image/jpeg\"/>"
            + "<Default Extension=\"gif\" ContentType=\"image/gif\"/>"
            + "<Default Extension=\"bmp\" ContentType=\"image/bmp\"/>"
            + "<Default Extension=\"webp\" ContentType=\"image/webp\"/>"
            + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
            + "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>"
            + "<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>"
            + "<Override PartName=\"/docProps/app.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.extended-properties+xml\"/>"
            + "</Types>";

    private static final String DOCX_ROOT_RELS =
            "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\r\n"
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>"
            + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>"
            + "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties\" Target=\"docProps/app.xml\"/>"
            + "</Relationships>";

    private static final String DOCX_DOCUMENT_RELS =
            "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\r\n"
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
            + "</Relationships>";

    private static final String DOCX_STYLES =
            "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\r\n"
            + "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
            + "<w:docDefaults><w:rPrDefault><w:rPr>"
            + "<w:rFonts w:ascii=\"SimSun\" w:eastAsia=\"SimSun\" w:hAnsi=\"SimSun\"/>"
            + "<w:sz w:val=\"21\"/><w:szCs w:val=\"21\"/>"
            + "</w:rPr></w:rPrDefault>"
            + "<w:pPrDefault><w:pPr><w:spacing w:after=\"0\" w:line=\"360\" w:lineRule=\"auto\"/>"
            + "<w:ind w:firstLineChars=\"200\"/></w:pPr></w:pPrDefault></w:docDefaults>"
            + "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/><w:qFormat/></w:style>"
            + "</w:styles>";

    private static final String DOCX_APP =
            "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\r\n"
            + "<Properties xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/extended-properties\">"
            + "<Application>arch-center</Application></Properties>";

    /**
     * 发掘日记 Manager，由 manager 层提供
     */
    @Autowired
    private DiaryInfoManager diaryInfoManager;

    /**
     * 轻量级数据权限框架，负责计算可见用户编码集合（本人 + 全部下级）
     */
    @Autowired
    private DataPermissionService dataPermissionService;

    /**
     * 审批引擎 Manager，用于日记「提交并审核」时发起审批（组长→指导老师→领队 多级链路）
     */
    @Autowired
    private ApprovalManager approvalManager;

    /** 日记图片附件落盘目录 */
    @Value("${diary.image.upload-path:${user.home}/arch-center/uploads/diary-image}")
    private String diaryImageUploadPath;

    /**
     * 新增发掘日记
     * <p>校验必填字段（用户编码、日记日期、日记内容）与内容长度后，交由 manager 层保存。</p>
     *
     * @param requestVO 日记新增请求对象（userCode 由登录会话填充）
     */
    @Override
    public void addDiary(DiaryInfoRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("日记数据不能为空");
        }
        if (requestVO.getUserCode() == null || requestVO.getUserCode().trim().isEmpty()) {
            throw new IllegalArgumentException("未获取到登录用户信息，请先登录后再提交日记");
        }
        if (requestVO.getDiaryDate() == null || requestVO.getDiaryDate().trim().isEmpty()) {
            throw new IllegalArgumentException("日记日期不能为空");
        }
        if (requestVO.getContent() == null || requestVO.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("日记内容不能为空");
        }
        if (requestVO.getContent().length() > 1000) {
            throw new IllegalArgumentException("日记内容不能超过 1000 字");
        }
        diaryInfoManager.saveDiaryInfo(requestVO);
    }

    /**
     * 提交日记并启动审批（“提交并审核”按钮）
     * <p>先落库为「保存」状态并拿到日记主键，再交由审批引擎发起审批：
     * 审批链按申请人角色构建为 组长→指导老师→领队（自动跳过申请人自身角色），串行流转；
     * 若申请人为领队且组织链上无上级审批人，则审批引擎自动置为已通过。</p>
     *
     * @param requestVO  日记新增请求（diaryDate、content 必填，userCode 由会话填充）
     * @param currentUser 当前登录用户（申请人）
     * @return 新写入的日记主键（DB_ID）
     */
    @Override
    public String submitDiaryForApproval(DiaryInfoRequestVO requestVO, UserInfoDO currentUser) {
        if (requestVO == null) {
            throw new IllegalArgumentException("日记数据不能为空");
        }
        if (currentUser == null || currentUser.getUserCode() == null || currentUser.getUserCode().trim().isEmpty()) {
            throw new IllegalArgumentException("未获取到登录用户信息，请先登录后再提交日记");
        }
        requestVO.setUserCode(currentUser.getUserCode());
        if (requestVO.getDiaryDate() == null || requestVO.getDiaryDate().trim().isEmpty()) {
            throw new IllegalArgumentException("日记日期不能为空");
        }
        if (requestVO.getContent() == null || requestVO.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("日记内容不能为空");
        }
        if (requestVO.getContent().length() > 1000) {
            throw new IllegalArgumentException("日记内容不能超过 1000 字");
        }
        // 1. 先落库为「保存」状态，拿到日记主键
        String dbId = diaryInfoManager.saveDiaryInfo(requestVO);
        // 2. 发起审批：审批引擎按申请人角色构建多级链路（含申请人自身角色跳过）
        approvalManager.submitInitial(ApprovalBizTypeEnum.DIARY.getCode(), dbId, currentUser.getUserCode());
        return dbId;
    }

    /**
     * 新增页（跳转页）保存日记：8 个模块文本 + 最多 3 张图片附件。
     * <p>模块完整内容写入各自列；DIARY_CONTENT 写入拼接摘要（最长 1000 字），保证旧版列表/导出兼容。
     * 图片落盘到 diary.image.upload-path，文件名写入 IMAGE_1~3；submit=true 时随后发起审批流。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String saveDiaryDetailed(DiaryInfoRequestVO requestVO, List<MultipartFile> images,
                                    UserInfoDO currentUser, boolean submit) {
        if (requestVO == null) {
            throw new IllegalArgumentException("日记数据不能为空");
        }
        if (currentUser == null || currentUser.getUserCode() == null || currentUser.getUserCode().trim().isEmpty()) {
            throw new IllegalArgumentException("未获取到登录用户信息，请先登录后再提交日记");
        }
        requestVO.setUserCode(currentUser.getUserCode());
        if (requestVO.getDiaryDate() == null || requestVO.getDiaryDate().trim().isEmpty()) {
            throw new IllegalArgumentException("日记日期不能为空");
        }

        requestVO.setContent(buildDiaryModuleDigest(requestVO));

        // 本次已成功落盘的图片文件名；任一环节失败时补偿删除，避免留下孤儿文件
        List<String> storedNames = new ArrayList<>();
        try {
            // 1. 落库（含 8 个模块列与兼容摘要）
            String dbId = diaryInfoManager.saveDiaryInfo(requestVO);

            // 2. 图片附件：按传入顺序最多取 3 张，落盘后回写文件名
            if (images != null) {
                for (MultipartFile file : images) {
                    if (storedNames.size() >= 3) {
                        break;
                    }
                    if (file == null || file.isEmpty()) {
                        continue;
                    }
                    storedNames.add(storeDiaryImage(file));
                }
                if (!storedNames.isEmpty()) {
                    DiaryInfoDO update = new DiaryInfoDO();
                    update.setDbId(dbId);
                    if (storedNames.size() > 0) update.setImage1(storedNames.get(0));
                    if (storedNames.size() > 1) update.setImage2(storedNames.get(1));
                    if (storedNames.size() > 2) update.setImage3(storedNames.get(2));
                    diaryInfoManager.updateDiaryInfo(update);
                }
            }

            // 3. 需要提交时发起审批流
            if (submit) {
                approvalManager.submitInitial(ApprovalBizTypeEnum.DIARY.getCode(), dbId, currentUser.getUserCode());
            }
            return dbId;
        } catch (Exception e) {
            // 数据库变更交给 @Transactional 回滚；磁盘文件不受事务管理，需手动补偿删除。
            // 注意：必须继续抛出异常，事务才会真正回滚。
            cleanupStoredImages(storedNames);
            throw e;
        }
    }

    /** 补偿删除本次已落盘的图片文件；删除失败仅记录日志，不影响原始异常向上抛出 */
    private void cleanupStoredImages(List<String> storedNames) {
        if (storedNames == null) {
            return;
        }
        for (String name : storedNames) {
            try {
                Files.deleteIfExists(Paths.get(diaryImageUploadPath).resolve(name));
            } catch (IOException ignore) {
                // 补偿删除失败不覆盖原始业务异常
            }
        }
    }

    /** 单张日记图片落盘，返回存储文件名（校验格式与 20MB 上限） */
    private String storeDiaryImage(MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.')).toLowerCase(Locale.ROOT) : ".jpg";
        if (!Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp").contains(ext)) {
            throw new IllegalArgumentException("图片格式不支持：" + ext);
        }
        if (file.getSize() > 20L * 1024 * 1024) {
            throw new IllegalArgumentException("单张图片不能超过 20MB");
        }
        String storedName = "diary_" + System.currentTimeMillis() + "_"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8) + ext;
        try {
            Path dir = Paths.get(diaryImageUploadPath);
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            // 拷贝中途失败可能已生成部分文件，立即清理，避免孤儿文件
            try {
                Files.deleteIfExists(Paths.get(diaryImageUploadPath).resolve(storedName));
            } catch (IOException ignore) {
            }
            throw new RuntimeException("保存日记图片失败：" + storedName, e);
        }
        return storedName;
    }

    /** 读取日记图片字节；仅允许 diary_ 开头的简单文件名，拒绝路径穿越 */
    @Override
    public byte[] loadDiaryImage(String fileName) {
        if (fileName == null || !fileName.matches("diary_[0-9A-Za-z_.-]+")) {
            throw new IllegalArgumentException("非法的图片文件名");
        }
        try {
            return Files.readAllBytes(Paths.get(diaryImageUploadPath).resolve(fileName));
        } catch (IOException e) {
            throw new RuntimeException("读取日记图片失败", e);
        }
    }

    /**
     * 查询单篇日记详情（LEFT JOIN user_info 取姓名），供日记审核详情页展示。
     *
     * @param dbId 日记主键
     * @return 日记详情 VO（含 userName）；不存在返回 null
     */
    @Override
    public DiaryInfoVO selectDiaryDetailById(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("日记主键不能为空");
        }
        return diaryInfoManager.selectDiaryDetailById(dbId.trim());
    }

    /**
     * 编辑（更新）发掘日记
     * <p>校验主键后查询已有日记以保留归属与创建时间，按权限仅允许编辑「本人 + 全部下级」的日记。
     * 新版编辑弹窗按 8 个模块提交（与查看日记详情一致）：同步更新 8 个模块列，并重建 DIARY_CONTENT
     * 兼容摘要；旧版只传 content 的请求仍走原有兼容逻辑。</p>
     *
     * @param requestVO  日记更新请求（dbId 必填，8 个模块字段或 content 二选一）
     * @param currentUser 当前登录用户（用于数据隔离权限校验）
     */
    @Override
    public void updateDiary(DiaryInfoRequestVO requestVO, UserInfoDO currentUser) {
        if (requestVO == null) {
            throw new IllegalArgumentException("日记数据不能为空");
        }
        if (requestVO.getDbId() == null || requestVO.getDbId().trim().isEmpty()) {
            throw new IllegalArgumentException("日记主键不能为空");
        }
        // 1. 查询已有日记，保留归属与创建时间
        DiaryInfoDO existing = diaryInfoManager.selectDiaryById(requestVO.getDbId().trim());
        if (existing == null || Boolean.TRUE.equals(existing.getDeleteFlag())) {
            throw new IllegalArgumentException("日记不存在或已删除");
        }
        // 2. 数据隔离：仅允许编辑「本人可见集合（本人 + 全部下级）」内的日记
        List<String> visibleCodes = dataPermissionService.getVisibleUserCodes(currentUser);
        if (!visibleCodes.contains(existing.getUserCode())) {
            throw new IllegalArgumentException("无权编辑他人日记");
        }
        // 3. 模块编辑模式：回填未提交的模块为库中原值，重建摘要并同步 8 个模块列
        boolean moduleMode = hasDiaryModuleFields(requestVO);
        String content;
        if (moduleMode) {
            fillMissingModulesFrom(requestVO, existing);
            content = buildDiaryModuleDigest(requestVO);
            existing.setExcavationProgress(requestVO.getExcavationProgress());
            existing.setStratigraphyAnalysis(requestVO.getStratigraphyAnalysis());
            existing.setRelicClearance(requestVO.getRelicClearance());
            existing.setSampleCollection(requestVO.getSampleCollection());
            existing.setRecordCompletion(requestVO.getRecordCompletion());
            existing.setLaborStatus(requestVO.getLaborStatus());
            existing.setIndoorSorting(requestVO.getIndoorSorting());
            existing.setOtherRemarks(requestVO.getOtherRemarks());
        } else {
            // 兼容旧版：仅更新整段正文
            content = requestVO.getContent();
            if (content == null || content.trim().isEmpty()) {
                throw new IllegalArgumentException("日记内容不能为空");
            }
            if (content.length() > 1000) {
                throw new IllegalArgumentException("日记内容不能超过 1000 字");
            }
        }
        // 4. 更新日期、天气、内容与更新时间，保留归属与创建时间
        if (requestVO.getDiaryDate() != null && !requestVO.getDiaryDate().trim().isEmpty()) {
            existing.setDiaryDate(java.sql.Date.valueOf(requestVO.getDiaryDate().trim()));
        }
        existing.setContent(content);
        existing.setWeather(requestVO.getWeather());
        existing.setUpdateTime(new java.util.Date());
        diaryInfoManager.updateDiaryInfo(existing);
    }

    /**
     * 拼接 8 个模块为 DIARY_CONTENT 兼容摘要（最长 1000 字），供新增页与编辑弹窗共用。
     * <p>顺序与名称须与查看/编辑弹窗的模块定义保持一致。</p>
     */
    private String buildDiaryModuleDigest(DiaryInfoRequestVO requestVO) {
        String[][] modules = {
                {"探方发掘进度", requestVO.getExcavationProgress()},
                {"层位关系及现象分析", requestVO.getStratigraphyAnalysis()},
                {"遗迹清理情况", requestVO.getRelicClearance()},
                {"样品采集情况", requestVO.getSampleCollection()},
                {"记录完成情况", requestVO.getRecordCompletion()},
                {"用工状况", requestVO.getLaborStatus()},
                {"室内整理", requestVO.getIndoorSorting()},
                {"其他说明", requestVO.getOtherRemarks()}
        };
        StringBuilder digest = new StringBuilder();
        for (String[] module : modules) {
            if (module[1] != null && !module[1].trim().isEmpty()) {
                if (digest.length() > 0) {
                    digest.append('\n');
                }
                digest.append(module[0]).append("：").append(module[1].trim());
            }
        }
        if (digest.length() == 0) {
            throw new IllegalArgumentException("请至少填写一个模块内容");
        }
        String content = digest.toString();
        return content.length() > 1000 ? content.substring(0, 1000) : content;
    }

    /** 请求中是否带有 8 个模块字段（任一非 null 即为模块化编辑，空串表示清空该模块） */
    private boolean hasDiaryModuleFields(DiaryInfoRequestVO requestVO) {
        return requestVO.getExcavationProgress() != null
                || requestVO.getStratigraphyAnalysis() != null
                || requestVO.getRelicClearance() != null
                || requestVO.getSampleCollection() != null
                || requestVO.getRecordCompletion() != null
                || requestVO.getLaborStatus() != null
                || requestVO.getIndoorSorting() != null
                || requestVO.getOtherRemarks() != null;
    }

    /** 部分提交的模块字段回填为库中原值，保证摘要与各模块列一致；空串仍表示清空 */
    private void fillMissingModulesFrom(DiaryInfoRequestVO requestVO, DiaryInfoDO existing) {
        if (requestVO.getExcavationProgress() == null) requestVO.setExcavationProgress(existing.getExcavationProgress() == null ? "" : existing.getExcavationProgress());
        if (requestVO.getStratigraphyAnalysis() == null) requestVO.setStratigraphyAnalysis(existing.getStratigraphyAnalysis() == null ? "" : existing.getStratigraphyAnalysis());
        if (requestVO.getRelicClearance() == null) requestVO.setRelicClearance(existing.getRelicClearance() == null ? "" : existing.getRelicClearance());
        if (requestVO.getSampleCollection() == null) requestVO.setSampleCollection(existing.getSampleCollection() == null ? "" : existing.getSampleCollection());
        if (requestVO.getRecordCompletion() == null) requestVO.setRecordCompletion(existing.getRecordCompletion() == null ? "" : existing.getRecordCompletion());
        if (requestVO.getLaborStatus() == null) requestVO.setLaborStatus(existing.getLaborStatus() == null ? "" : existing.getLaborStatus());
        if (requestVO.getIndoorSorting() == null) requestVO.setIndoorSorting(existing.getIndoorSorting() == null ? "" : existing.getIndoorSorting());
        if (requestVO.getOtherRemarks() == null) requestVO.setOtherRemarks(existing.getOtherRemarks() == null ? "" : existing.getOtherRemarks());
    }

    /**
     * 分页查询所有用户及其日记总量
     * <p>分页逻辑与遗迹列表一致：校验并修正分页参数，计算偏移量，
     * 分别获取当前页数据与用户总数，最后组装为 {@link PageResult}。</p>
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页数量
     * @return 分页结果
     */
    @Override
    public PageResult<UserDiarySummaryVO> selectUserDiarySummaryPaged(long pageNum, long pageSize, List<String> visibleCodes) {
        // 1. 分页参数校验与修正：页码最小为 1，每页数量最小为 10
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }
        // 2. 计算偏移量
        long offset = (pageNum - 1) * pageSize;
        // 3. 查询当前页数据与用户总数（visibleCodes 非空时仅统计集合内用户，实现数据隔离）
        List<UserDiarySummaryVO> list = diaryInfoManager.selectUserDiarySummaryPaged(offset, pageSize, visibleCodes);
        long total = diaryInfoManager.countUsers(visibleCodes);
        // 4. 组装分页结果
        return PageResult.build(pageNum, pageSize, total, list);
    }

    /**
     * 查询指定用户的全部日记（排除已删除，按日期倒序），供 Word 导出
     * <p>校验用户编码后，委托 manager 查询该用户全部日记。</p>
     *
     * @param userCode 用户编码，必填
     * @return 日记列表
     */
    @Override
    public List<DiaryInfoVO> selectDiaryByUser(String userCode) {
        if (userCode == null || userCode.trim().isEmpty()) {
            throw new IllegalArgumentException("用户编码不能为空");
        }
        return diaryInfoManager.selectDiaryByUser(userCode.trim());
    }

    /**
     * 分页查询指定用户的日记列表
     * <p>校验用户编码后按日记日期倒序分页返回。</p>
     *
     * @param userCode 用户编码，必填
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页数量
     * @return 分页结果
     */
    @Override
    public PageResult<DiaryInfoVO> selectDiaryPageByUser(String userCode, long pageNum, long pageSize) {
        if (userCode == null || userCode.trim().isEmpty()) {
            throw new IllegalArgumentException("用户编码不能为空");
        }
        String code = userCode.trim();
        // 1. 分页参数校验与修正
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }
        // 2. 计算偏移量
        long offset = (pageNum - 1) * pageSize;
        // 3. 查询当前页数据与该用户日记总数
        List<DiaryInfoVO> list = diaryInfoManager.selectDiaryPageByUser(code, offset, pageSize);
        long total = diaryInfoManager.countDiaryByUser(code);
        // 4. 组装分页结果
        return PageResult.build(pageNum, pageSize, total, list);
    }

    /**
     * 查询全部用户及其日记总量（不含分页），供导出前判断是否为空。
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅统计集合内用户，实现数据隔离）
     * @return 用户日记总量汇总列表
     */
    @Override
    public List<UserDiarySummaryVO> selectAllUserDiarySummary(List<String> visibleCodes) {
        return diaryInfoManager.selectAllUserDiarySummary(visibleCodes);
    }

    /**
     * 批量导出"探方日记列表"为 ZIP 压缩包。
     * <p>逐个用户查询其全部日记，渲染为真实 OOXML 的 .docx 文档（可被 Word 直接打开），
     * 再以"用户名+的发掘日记.docx"为条目名打包为 ZIP 写入输出流。</p>
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅导出集合内用户的日记，实现数据隔离）
     * @param out          目标输出流
     */
    @Override
    public void exportSquareDiaryZip(List<String> visibleCodes, OutputStream out) {
        // 1. 获取可见集合内（或当前用户）有日记的用户汇总
        List<UserDiarySummaryVO> users = diaryInfoManager.selectAllUserDiarySummary(visibleCodes);
        if (users == null || users.isEmpty()) {
            return;
        }
        // 2. 逐用户生成 Word 文档并收集为 ZIP 条目
        List<DiaryZipItem> items = new ArrayList<>();
        for (UserDiarySummaryVO u : users) {
            if (u == null || u.getUserCode() == null || u.getUserCode().trim().isEmpty()) {
                continue;
            }
            List<DiaryInfoVO> entries = diaryInfoManager.selectDiaryByUser(u.getUserCode().trim());
            if (entries == null || entries.isEmpty()) {
                continue;
            }
            String displayName = (u.getUserName() != null && !u.getUserName().trim().isEmpty())
                    ? u.getUserName().trim() : u.getUserCode().trim();
            String title = displayName + "的发掘日记";
            byte[] docBytes = buildDiaryDocx(title, entries);
            DiaryZipItem item = new DiaryZipItem();
            item.setEntryName(sanitizeDiaryEntryName(displayName) + "的发掘日记.docx");
            item.setContent(docBytes);
            items.add(item);
        }
        // 3. 写入 ZIP（无条目则产出空包，由调用方判断）
        diaryInfoManager.writeDiaryZip(items, out);
    }

    /**
     * 生成单个用户的真实 .docx 文档字节（OOXML 格式，可被 Word 直接打开）。
     * <p>整篇文档第一行固定为发掘地点「地点：荥阳南城遗址」（只出现一次，不随每条日记重复）；
     * 其后按日记日期倒序，每篇日记依次为「日期行（年月日 星期 天气X）→ 正文段落（首行缩进 2 字符）」，
     * 篇与篇之间空一行分隔。页面为 A4、上下 2.54cm / 左右 3.17cm 页边距，五号宋体、约 1.5 倍行距。
     * 与前端 diary-management.html 的 buildDiaryDocx 实现保持一致。</p>
     */
    private byte[] buildDiaryDocx(String title, List<DiaryInfoVO> entries) {
        // 收集本次文档需要嵌入的图片（含缩放后的显示尺寸与关系 Id）
        List<DiaryImageRef> imageRefs = new ArrayList<>();
        String bodyXml = buildDiaryDocxBody(entries, imageRefs);
        String documentXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\r\n"
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" "
                + "xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\" "
                + "xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" "
                + "xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">"
                + "<w:body>" + bodyXml
                + "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>"
                + "<w:pgMar w:top=\"1440\" w:right=\"1800\" w:bottom=\"1440\" w:left=\"1800\" "
                + "w:header=\"720\" w:footer=\"720\" w:gutter=\"0\"/></w:sectPr>"
                + "</w:body></w:document>";

        // 文档关系：styles + 各图片
        StringBuilder rels = new StringBuilder(DOCX_DOCUMENT_RELS.substring(0,
                DOCX_DOCUMENT_RELS.lastIndexOf("</Relationships>")));
        for (DiaryImageRef ref : imageRefs) {
            rels.append("<Relationship Id=\"").append(ref.rId)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"media/")
                    .append(ref.partName).append("\"/>");
        }
        rels.append("</Relationships>");

        Map<String, byte[]> parts = new LinkedHashMap<>();
        parts.put("[Content_Types].xml", DOCX_CONTENT_TYPES.getBytes(StandardCharsets.UTF_8));
        parts.put("_rels/.rels", DOCX_ROOT_RELS.getBytes(StandardCharsets.UTF_8));
        parts.put("word/document.xml", documentXml.getBytes(StandardCharsets.UTF_8));
        parts.put("word/_rels/document.xml.rels", rels.toString().getBytes(StandardCharsets.UTF_8));
        parts.put("word/styles.xml", DOCX_STYLES.getBytes(StandardCharsets.UTF_8));
        parts.put("docProps/core.xml", buildDiaryCoreXml(title).getBytes(StandardCharsets.UTF_8));
        parts.put("docProps/app.xml", DOCX_APP.getBytes(StandardCharsets.UTF_8));
        for (DiaryImageRef ref : imageRefs) {
            parts.put("word/media/" + ref.partName, ref.bytes);
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, byte[]> part : parts.entrySet()) {
                zos.putNextEntry(new ZipEntry(part.getKey()));
                zos.write(part.getValue());
                zos.closeEntry();
            }
        } catch (IOException e) {
            throw new RuntimeException("生成日记 docx 失败", e);
        }
        return baos.toByteArray();
    }

    /** 日记导出中一张待嵌入图片的引用信息（关系 Id、包内部件名、字节、缩放后的 EMU 尺寸） */
    private static class DiaryImageRef {
        String rId;
        String partName;
        byte[] bytes;
        long cx;
        long cy;
    }

    /**
     * 组装 .docx 的正文 XML：整篇首行为固定地点行，其后逐篇日记输出日期行与正文段落。
     * 正文按 \r\n / \r / \n 拆行，每个非空行渲染为一个独立段落（首行缩进 2 字符），
     * 即日记中的回车在文档中体现为"另起一行、新段落显示"；连续空行跳过；篇与篇之间空一行。
     */
    private String buildDiaryDocxBody(List<DiaryInfoVO> entries, List<DiaryImageRef> imageRefs) {
        StringBuilder sb = new StringBuilder();
        // 整篇文档第一行：固定地点行（仅此一次）
        sb.append(paragraphXml(DIARY_LOCATION_LINE));
        if (entries == null || entries.isEmpty()) {
            return sb.toString();
        }
        boolean first = true;
        for (DiaryInfoVO e : entries) {
            if (!first) {
                sb.append("<w:p/>"); // 篇与篇之间空一行
            }
            first = false;
            String date = (e.getDiaryDate() != null && !e.getDiaryDate().isEmpty()) ? e.getDiaryDate() : "未填写日期";
            String content = (e.getContent() != null) ? e.getContent() : "";
            String weather = (e.getWeather() != null && !e.getWeather().trim().isEmpty()) ? e.getWeather().trim() : "";
            // 日期行：年月日 + 星期 + 天气（天气写作"天气X"；无天气则仅"年月日 星期"）
            sb.append(paragraphXml(formatDiaryHeader(date, weather)));
            // 正文：保留原始换行，每个非空行一个独立段落；"模块名："部分加粗
            String[] lines = content.split("\\r\\n|\\r|\\n", -1);
            boolean anyLine = false;
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                sb.append(contentParagraphXml(trimmed));
                anyLine = true;
            }
            if (!anyLine) {
                sb.append("<w:p/>"); // 无正文时保留一个空段落
            }
            // 图片附件：显示在该篇日记正文下方，按最大宽度等比缩放
            appendDiaryImages(sb, e, imageRefs);
        }
        return sb.toString();
    }

    /** 日记正文行：识别「模块名：」前缀并将模块名加粗，其余内容普通显示 */
    private String contentParagraphXml(String text) {
        int colon = text.indexOf('：');
        if (colon > 0 && colon < text.length() - 1) {
            String label = text.substring(0, colon + 1);
            String rest = text.substring(colon + 1);
            return "<w:p><w:pPr><w:ind w:firstLineChars=\"200\"/></w:pPr>"
                    + "<w:r><w:rPr><w:b/><w:bCs/></w:rPr><w:t xml:space=\"preserve\">" + escapeHtml(label) + "</w:t></w:r>"
                    + "<w:r><w:t xml:space=\"preserve\">" + escapeHtml(rest) + "</w:t></w:r></w:p>";
        }
        return paragraphXml(text);
    }

    /** 将一篇日记的 1~3 张图片以 inline drawing 追加到正文下方，读取磁盘文件并按最大宽度等比缩放 */
    private void appendDiaryImages(StringBuilder sb, DiaryInfoVO e, List<DiaryImageRef> refs) {
        if (e == null || refs == null) {
            return;
        }
        String[] names = {e.getImage1(), e.getImage2(), e.getImage3()};
        final int docPrIdBase = 1000 + refs.size() * 10;
        final long MAX_W = 4_800_000L;   // 约 13.3cm，A4 正文宽度内
        final long MAX_H = 3_200_000L;   // 约 8.9cm
        for (String name : names) {
            if (name == null || name.trim().isEmpty()) {
                continue;
            }
            byte[] bytes = readDiaryImageBytes(name.trim());
            if (bytes == null || bytes.length == 0) {
                continue;
            }
            int[] dim = imagePixelSize(bytes);
            long cx = MAX_W, cy = MAX_H;
            if (dim != null && dim[0] > 0 && dim[1] > 0) {
                // 先统一换算为 EMU（96dpi: 1px = 9525 EMU），再按比例缩放到上限内，只缩小不放大
                double rawW = dim[0] * 9525.0, rawH = dim[1] * 9525.0;
                double ratio = Math.min(MAX_W / rawW, MAX_H / rawH);
                ratio = Math.min(ratio, 1.0);
                cx = Math.max(1, Math.round(rawW * ratio));
                cy = Math.max(1, Math.round(rawH * ratio));
            }
            DiaryImageRef ref = new DiaryImageRef();
            ref.rId = "rIdImg" + docPrIdBase + refs.size();
            ref.partName = "diary_img_" + refs.size() + "." + imageExt(name);
            ref.bytes = bytes;
            ref.cx = cx;
            ref.cy = cy;
            refs.add(ref);

            int docPrId = docPrIdBase + refs.size();
            sb.append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr><w:r><w:drawing>"
                    + "<wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\">"
                    + "<wp:extent cx=\"").append(cx).append("\" cy=\"").append(cy).append("\"/>"
                    + "<wp:effectExtent l=\"0\" t=\"0\" r=\"0\" b=\"0\"/>"
                    + "<wp:docPr id=\"").append(docPrId).append("\" name=\"日记图片").append(docPrId).append("\"/>"
                    + "<wp:cNvGraphicFramePr><a:graphicFrameLocks xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" noChangeAspect=\"1\"/></wp:cNvGraphicFramePr>"
                    + "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">"
                    + "<pic:pic>"
                    + "<pic:nvPicPr><pic:cNvPr id=\"").append(docPrId).append("\" name=\"图片").append(docPrId)
                    .append("\"/><pic:cNvPicPr/></pic:nvPicPr>"
                    + "<pic:blipFill><a:blip r:embed=\"").append(ref.rId).append("\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>"
                    + "<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"").append(cx).append("\" cy=\"").append(cy)
                    .append("\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr>"
                    + "</pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>");
        }
    }

    /** 读取日记图片字节（仅允许 diary_ 开头的简单文件名，防止路径穿越）；不存在返回 null */
    private byte[] readDiaryImageBytes(String name) {
        if (!name.matches("diary_[0-9A-Za-z_.-]+")) {
            return null;
        }
        try {
            Path p = Paths.get(diaryImageUploadPath).resolve(name);
            return Files.isRegularFile(p) ? Files.readAllBytes(p) : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** 读取图片像素宽高（支持 png/jpeg/gif/bmp），失败返回 null */
    private int[] imagePixelSize(byte[] bytes) {
        try {
            java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            return img != null ? new int[]{img.getWidth(), img.getHeight()} : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** 取图片扩展名（小写，含点），用于 docx 内部部件名 */
    private String imageExt(String name) {
        int dot = name.lastIndexOf('.');
        if (dot > 0 && dot < name.length() - 1) {
            String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (ext.equals("jpeg")) return "jpeg";
            if (ext.equals("jpg") || ext.equals("png") || ext.equals("gif") || ext.equals("bmp")) return ext;
        }
        return "png";
    }

    /**
     * 渲染单个 OOXML 段落：首行缩进 2 字符，继承 Normal 样式的五号宋体、约 1.5 倍行距。
     */
    private String paragraphXml(String text) {
        return "<w:p><w:pPr><w:ind w:firstLineChars=\"200\"/></w:pPr>"
                + "<w:r><w:t xml:space=\"preserve\">" + escapeHtml(text) + "</w:t></w:r></w:p>";
    }

    /**
     * 生成 docProps/core.xml（文档核心属性），title 取自"姓名 的发掘日记"。
     */
    private String buildDiaryCoreXml(String title) {
        String t = (title != null && !title.trim().isEmpty()) ? title.trim() : "发掘日记";
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\r\n"
                + "<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" "
                + "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\" "
                + "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">"
                + "<dc:title>" + escapeHtml(t) + "</dc:title>"
                + "<dc:creator>arch-center</dc:creator>"
                + "<cp:lastModifiedBy>arch-center</cp:lastModifiedBy>"
                + "</cp:coreProperties>";
    }

    /**
     * 清理条目名中的非法字符（路径分隔符、Windows 保留字符等），并避免以 "." 开头。
     */
    private String sanitizeDiaryEntryName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "用户";
        }
        String cleaned = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        while (cleaned.startsWith(".")) {
            cleaned = cleaned.substring(1);
        }
        return cleaned.isEmpty() ? "用户" : cleaned;
    }

    /**
     * 转义 HTML/XML 特殊字符，避免日记内容破坏文档结构。
     */
    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    /**
     * 组装每日日记日期行：年月日 + 空格 + 星期 + 天气（天气写法与样例一致，如"天气阴"）。
     * <p>日期字符串形如 {@code 2026-10-24}，解析为"2026年10月24日 星期六"，再拼接天气；
     * 天气为空时仅保留"年月日 星期"。解析失败则回退为原始日期字符串。</p>
     */
    private String formatDiaryHeader(String dateStr, String weather) {
        StringBuilder sb = new StringBuilder(formatCnDate(dateStr));
        if (weather != null && !weather.isEmpty()) {
            // 天气统一写作"天气X"（如 天气阴 / 天气晴）；已带"天气"前缀时不再重复
            sb.append(" ").append(weather.startsWith("天气") ? weather : ("天气" + weather));
        }
        return sb.toString();
    }

    /**
     * 将 {@code yyyy-MM-dd} 格式的日期字符串转换为"年月日 星期"形式（如"2026年9月3日 星期四"）。
     */
    private String formatCnDate(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return "未填写日期";
        }
        try {
            java.time.LocalDate ld = java.time.LocalDate.parse(dateStr.trim());
            java.time.DayOfWeek dow = ld.getDayOfWeek();
            String[] weekNames = {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};
            int idx = dow.getValue() % 7; // MONDAY=1..SUNDAY=7 → SUNDAY%7=0
            return ld.getYear() + "年" + ld.getMonthValue() + "月" + ld.getDayOfMonth() + "日 " + weekNames[idx];
        } catch (Exception ex) {
            return dateStr;
        }
    }
}
