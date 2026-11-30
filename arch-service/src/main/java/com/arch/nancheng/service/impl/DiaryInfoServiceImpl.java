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
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
     * <p>校验主键与内容后，查询已有日记以保留归属与创建时间；按权限仅允许本人或领队编辑，
     * 再更新日记日期与内容并置更新时间，交由 manager 层落库。</p>
     *
     * @param requestVO  日记更新请求（dbId 必填，diaryDate/content 为待更新字段）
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
        if (requestVO.getContent() == null || requestVO.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("日记内容不能为空");
        }
        if (requestVO.getContent().length() > 1000) {
            throw new IllegalArgumentException("日记内容不能超过 1000 字");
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
        // 3. 仅更新日期与内容，保留归属与创建时间
        if (requestVO.getDiaryDate() != null && !requestVO.getDiaryDate().trim().isEmpty()) {
            existing.setDiaryDate(java.sql.Date.valueOf(requestVO.getDiaryDate().trim()));
        }
        existing.setContent(requestVO.getContent());
        existing.setWeather(requestVO.getWeather());
        existing.setUpdateTime(new java.util.Date());
        diaryInfoManager.updateDiaryInfo(existing);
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
        String documentXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\r\n"
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<w:body>" + buildDiaryDocxBody(entries)
                + "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>"
                + "<w:pgMar w:top=\"1440\" w:right=\"1800\" w:bottom=\"1440\" w:left=\"1800\" "
                + "w:header=\"720\" w:footer=\"720\" w:gutter=\"0\"/></w:sectPr>"
                + "</w:body></w:document>";
        Map<String, String> parts = new LinkedHashMap<>();
        parts.put("[Content_Types].xml", DOCX_CONTENT_TYPES);
        parts.put("_rels/.rels", DOCX_ROOT_RELS);
        parts.put("word/document.xml", documentXml);
        parts.put("word/_rels/document.xml.rels", DOCX_DOCUMENT_RELS);
        parts.put("word/styles.xml", DOCX_STYLES);
        parts.put("docProps/core.xml", buildDiaryCoreXml(title));
        parts.put("docProps/app.xml", DOCX_APP);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, String> part : parts.entrySet()) {
                zos.putNextEntry(new ZipEntry(part.getKey()));
                byte[] bytes = part.getValue().getBytes(StandardCharsets.UTF_8);
                zos.write(bytes);
                zos.closeEntry();
            }
        } catch (IOException e) {
            throw new RuntimeException("生成日记 docx 失败", e);
        }
        return baos.toByteArray();
    }

    /**
     * 组装 .docx 的正文 XML：整篇首行为固定地点行，其后逐篇日记输出日期行与正文段落。
     * 正文按 \r\n / \r / \n 拆行，每个非空行渲染为一个独立段落（首行缩进 2 字符），
     * 即日记中的回车在文档中体现为"另起一行、新段落显示"；连续空行跳过；篇与篇之间空一行。
     */
    private String buildDiaryDocxBody(List<DiaryInfoVO> entries) {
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
            // 正文：保留原始换行，每个非空行一个独立段落
            String[] lines = content.split("\\r\\n|\\r|\\n", -1);
            boolean anyLine = false;
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                sb.append(paragraphXml(trimmed));
                anyLine = true;
            }
            if (!anyLine) {
                sb.append("<w:p/>"); // 无正文时保留一个空段落
            }
        }
        return sb.toString();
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
