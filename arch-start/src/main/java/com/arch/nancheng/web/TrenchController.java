package com.arch.nancheng.web;

import com.arch.nancheng.common.enums.AttachmentTypeEnum;
import com.arch.nancheng.common.enums.ResultCodeEnum;
import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.trench.TrenchAttachmentDO;
import com.arch.nancheng.domain.trench.TrenchDrawingRegisterRequestVO;
import com.arch.nancheng.domain.trench.TrenchInfoDetailVO;
import com.arch.nancheng.domain.trench.TrenchInfoUpdateRequestVO;
import com.arch.nancheng.domain.trench.TrenchInfoVO;
import com.arch.nancheng.domain.trench.TrenchPhotographRegisterRequestVO;
import com.arch.nancheng.domain.trench.TrenchRegisterRequestVO;
import com.arch.nancheng.domain.trench.TrenchRegisterVO;
import com.arch.nancheng.domain.trench.TrenchRtkRegisterRequestVO;
import com.arch.nancheng.domain.trench.TrenchSmallFindRegisterRequestVO;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.service.TrenchInfoService;
import com.arch.nancheng.service.UserInfoService;
import com.arch.nancheng.service.DataPermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.arch.nancheng.domain.relic.PotteryPatternVO;
import com.arch.nancheng.domain.trench.TrenchPotteryWeightVO;
import com.arch.nancheng.domain.trench.TrenchPotteryWeightRequestVO;
import com.arch.nancheng.domain.trench.TrenchPotteryCountVO;
import com.arch.nancheng.domain.trench.TrenchPotteryCountRequestVO;
import com.arch.nancheng.domain.trench.TrenchPotteryTypeVO;
import com.arch.nancheng.domain.trench.TrenchPotteryTypeRequestVO;
import com.arch.nancheng.domain.trench.TrenchArtifactVO;
import com.arch.nancheng.service.TrenchPotteryWeightService;
import com.arch.nancheng.service.TrenchPotteryCountService;
import com.arch.nancheng.service.TrenchPotteryTypeService;
import com.arch.nancheng.service.TrenchArtifactService;
import com.arch.nancheng.service.impl.TrenchRegisterDocReader;
import javax.servlet.http.HttpSession;

import java.io.ByteArrayOutputStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 探方控制器类
 * <p>
 * 对外提供探方相关的查询接口，所有请求统一由 {@link TrenchInfoService} 完成业务处理。
 * </p>
 */
@RestController
@RequestMapping("/trench")
public class TrenchController {

    /**
     * 探方信息服务，负责探方数据的业务处理
     */
    @Autowired
    private TrenchInfoService trenchInfoService;

    @Autowired
    private TrenchPotteryWeightService trenchPotteryWeightService;

    @Autowired
    private TrenchPotteryCountService trenchPotteryCountService;

    @Autowired
    private TrenchPotteryTypeService trenchPotteryTypeService;

    @Autowired
    private TrenchArtifactService trenchArtifactService;

    @Autowired
    private UserInfoService userService;

    @Autowired
    private DataPermissionService dataPermissionService;

    /**
     * 请求级会话（Spring 注入请求作用域代理，按当前请求解析），供编辑权限守卫读取当前登录用户。
     */
    @Autowired
    private HttpSession session;

    /**
     * 查询探方数据（用于新增遗迹等下拉框填充）
     * <p>按当前登录角色做数据隔离：领队（role=1）返回全部探方，学生（role=2）仅返回本人名下探方。</p>
     *
     * @param session 会话（用于角色数据隔离）
     * @return 探方信息列表
     */
    @GetMapping("/list")
    public List<TrenchInfoVO> selectAll(HttpSession session) {
        return trenchInfoService.selectAll(session);
    }

    /**
     * 分页查询所有探方数据
     * <p>通过页码与每页数量进行分页查询，返回分页结果（含当前页数据与总记录数）。</p>
     *
     * @param pageNum  页码，默认 1
     * @param pageSize 每页数量，默认 10
     * @return 探方信息分页结果
     */
    @GetMapping("/listPage")
    public PageResult<TrenchInfoVO> selectAllPaged(@RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                                    @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                                                    @RequestParam(value = "trenchCode", required = false) String trenchCode,
                                                    @RequestParam(value = "areaCode", required = false) String areaCode,
                                                    @RequestParam(value = "leaderName", required = false) String leaderName,
                                                    @RequestParam(value = "status", required = false) Integer status,
                                                    HttpSession session) {
        // 数据隔离：学生仅查本人负责的探方；领队查全部；trenchCode/areaCode/leaderName/status 为列表检索条件（领队可见）
        return trenchInfoService.selectAllPaged(pageNum, pageSize, session, trenchCode, areaCode, leaderName, status);
    }

    /**
     * 导出探方数据（领队角色可用）
     * <p>根据筛选条件查询全部探方并聚合完整详情（基本信息 + 各类登记项），
     * 返回详情列表供前端生成多 sheet 的 Excel 文件。学生角色自动隔离为本人名下数据。</p>
     *
     * @param trenchCode 探方编号（筛选条件，可空）
     * @param areaCode   发掘区号（筛选条件，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 探方详情 VO 列表（由全局响应切面包装为 Result.success(data)）
     */
    @GetMapping("/exportData")
    public List<TrenchInfoDetailVO> exportData(@RequestParam(value = "trenchCode", required = false) String trenchCode,
                                              @RequestParam(value = "areaCode", required = false) String areaCode,
                                              @RequestParam(value = "leaderName", required = false) String leaderName,
                                              HttpSession session) {
        return trenchInfoService.exportData(trenchCode, areaCode, leaderName, session);
    }

    /**
     * 组合导出（探方基本信息 + 每探方登记模块/统计表文档 + 附件）
     * <p>压缩包顶层为 Excel 文件「探方数据_YYYYMMDD.xls」（沿用原"导出"按钮的文件名与 Sheet 结构）；
     * 每个探方以探方编号为一级目录，其下：
     * {@code 登记模块/探方编号+登记表名.docx}（各登记项 Word 文档，与登记项「下载Word登记表」一致，含砖瓦登记，仅有数据者）、
     * {@code 统计表/统计表名.docx}（动态生成的统计表 Word 文档，仅有数据者）、
     * 其余附件按 {@code 父文件夹/[子分类]/文件名} 目录（照片、绘图带子分类，视频、三维建模无子分类）。</p>
     * <p>返回 {@link ResponseEntity}{@code <byte[]>}：若探方数据与附件均为空，返回 JSON 提示而非空包；
     * 若部分附件磁盘文件缺失被跳过，附 {@code X-Export-Skipped} 头。采用 ResponseEntity 而非直接写响应，
     * 以避免 {@code @RestController} 下全局响应切面把 {@code void} 返回二次包装成 {@code Result} 时与 {@code application/zip} 冲突。</p>
     *
     * @param trenchCode 探方编号（筛选条件，可空）
     * @param areaCode   发掘区号（筛选条件，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 压缩包字节流（或空数据时的 JSON 提示）
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCombined(@RequestParam(value = "trenchCode", required = false) String trenchCode,
                              @RequestParam(value = "areaCode", required = false) String areaCode,
                              @RequestParam(value = "leaderName", required = false) String leaderName,
                              HttpSession session) {
        // 1. 查询符合条件的探方基本信息与附件（均按会话角色隔离）
        List<TrenchInfoDetailVO> details = trenchInfoService.exportData(trenchCode, areaCode, leaderName, session);
        List<TrenchAttachmentDO> attachments = trenchInfoService.listExportAttachments(trenchCode, areaCode, leaderName, session);
        // 2. 两者皆为空时返回 JSON 提示（前端据此弹窗，而非下载空包）
        if ((details == null || details.isEmpty()) && (attachments == null || attachments.isEmpty())) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String msg = "{\"success\":false,\"message\":\"当前筛选条件下没有可导出的探方数据\"}";
            return new ResponseEntity<>(msg.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        }
        // 3. 先在内存缓冲中打包为 ZIP，再作为字节流返回（返回 ResponseEntity<byte[]> 可避免被全局响应切面把 void 返回二次包装成 Result 而与 application/zip 冲突）
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int written = trenchInfoService.exportCombinedZip(details, attachments, baos);
        // 4. 组装 ZIP 下载响应（文件名含导出日期 YYYYMMDD）
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf("application/zip"));
        String dateStr = new SimpleDateFormat("yyyyMMdd").format(new Date());
        headers.setContentDispositionFormData("attachment", encodeFileName("探方数据导出_" + dateStr + ".zip"));
        // 若部分附件文件缺失被跳过，附带头信息便于前端提示用户
        int totalAtt = (attachments == null ? 0 : attachments.size());
        int skipped = totalAtt - written;
        if (skipped > 0) {
            headers.set("X-Export-Skipped", String.valueOf(skipped));
        }
        return new ResponseEntity<>(baos.toByteArray(), headers, HttpStatus.OK);
    }

    /**
     * 导出探方附件（领队角色可用）
     * <p>根据筛选条件查询全部探方附件，并打包为 ZIP 下载：压缩包内以「探方编号」为一级文件夹，
     * 再以「父文件夹」为二级文件夹（照片、绘图另按子分类建三级文件夹）分类存放原始文件。学生角色仅能导出本人名下探方附件。</p>
     * <p>返回 {@link ResponseEntity}{@code <byte[]>}：无数据 / 全部文件缺失时返回 JSON 提示而非空文件或坏包；
     * 部分文件缺失被跳过则附 {@code X-Export-Skipped} 头。采用 ResponseEntity 而非直接写响应，
     * 以避免 {@code @RestController} 下全局响应切面把 {@code void} 返回二次包装成 {@code Result} 时与 {@code application/zip} 冲突。</p>
     *
     * @param trenchCode 探方编号（筛选条件，可空）
     * @param areaCode   发掘区号（筛选条件，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 压缩包字节流（或空数据时的 JSON 提示）
     */
    @GetMapping("/exportAttachments")
    public ResponseEntity<byte[]> exportAttachments(@RequestParam(value = "trenchCode", required = false) String trenchCode,
                                  @RequestParam(value = "areaCode", required = false) String areaCode,
                                  @RequestParam(value = "leaderName", required = false) String leaderName,
                                  HttpSession session) {
        // 1. 先查询符合条件的附件（兼做数据隔离与空数据判定）
        List<TrenchAttachmentDO> attachments = trenchInfoService.listExportAttachments(trenchCode, areaCode, leaderName, session);
        HttpHeaders headers = new HttpHeaders();
        // 2. 无数据 / 全部文件缺失时返回 JSON 提示（前端据此弹窗，而非下载空文件或坏包）
        if (attachments == null || attachments.isEmpty()) {
            headers.setContentType(MediaType.APPLICATION_JSON);
            String msg = "{\"success\":false,\"message\":\"当前筛选条件下没有可导出的探方附件\"}";
            return new ResponseEntity<>(msg.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        }
        // 3. 先在内存缓冲中打包为 ZIP，确认有实际条目后再作为字节流返回
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int written = trenchInfoService.exportAttachmentsZip(attachments, baos);
        if (written == 0) {
            headers.setContentType(MediaType.APPLICATION_JSON);
            String msg = "{\"success\":false,\"message\":\"当前筛选条件下没有可导出的探方附件文件（相关文件可能已从磁盘移除）\"}";
            return new ResponseEntity<>(msg.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        }
        // 4. 组装 ZIP 下载响应（文件名含导出日期 YYYYMMDD）
        headers.setContentType(MediaType.valueOf("application/zip"));
        String dateStr = new SimpleDateFormat("yyyyMMdd").format(new Date());
        headers.setContentDispositionFormData("attachment", encodeFileName("探方附件_" + dateStr + ".zip"));
        // 若部分附件文件缺失被跳过，附带头信息便于前端提示用户
        int skipped = attachments.size() - written;
        if (skipped > 0) {
            headers.set("X-Export-Skipped", String.valueOf(skipped));
        }
        return new ResponseEntity<>(baos.toByteArray(), headers, HttpStatus.OK);
    }

    /**
     * 根据当前登录用户的可见用户编码集合查询探方数据（本人 + 全部下级）
     *
     * @param session 会话（用于角色数据隔离）
     * @return 探方信息列表
     */
    @GetMapping("/selectByVisibleCodes")
    public List<TrenchInfoVO> selectByVisibleCodes(HttpSession session) {
        return trenchInfoService.selectByVisibleCodes(userService.getVisibleUserCodes(session));
    }

    /**
     * 根据探方编号查询探方完整详情
     * <p>包含探方基本信息、附件、绘图登记、摄影登记、登记模块、RTK 登记、小件登记等信息。</p>
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 探方详情 VO，若探方编号不存在则基本信息为 null
     */
    @GetMapping("/selectDetailByTrenchCode")
    public TrenchInfoDetailVO selectDetailByTrenchCode(@RequestParam("trenchCode") String trenchCode) {
        return trenchInfoService.selectDetailByTrenchCode(trenchCode);
    }

    /**
     * 上传探方附件
     * <p>接收探方编号、文件类型与文件本体，保存文件并记录附件信息。</p>
     *
     * @param trenchCode 探方编号，如 NC_001
     * @param fileType   文件类型：1=发掘记录，2=发掘出土器物(标本)登记表，3=陶片数量统计表，
     *                   4=陶片重量统计表，5=器物统计表，6=图片影像资料，7=绘图影像资料，8=视频影像资料，9=三维建模
     * @param file       上传的文件
     */
    @PostMapping("/uploadAttachment")
    public void uploadAttachment(@RequestParam("trenchCode") String trenchCode,
                                @RequestParam("fileType") Integer fileType,
                                @RequestParam(value = "subType", required = false) Integer subType,
                                @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        trenchInfoService.uploadAttachment(trenchCode, fileType, subType, file);
    }

    /**
     * 删除探方附件
     * <p>根据附件主键，将磁盘文件重命名标记（文件名后缀加"已删除"），并将附件记录逻辑删除（删除标志位置为 1）。</p>
     *
     * @param dbId 附件主键
     */
    @PostMapping("/deleteAttachment")
    public void deleteAttachment(@RequestParam("dbId") String dbId) {
        dataPermissionService.assertCanEditTrenchByChildDbId(session, dbId);
        trenchInfoService.deleteAttachment(dbId);
    }

    /**
     * 根据探方附件主键下载文件
     * <p>根据附件主键查询附件记录并读取磁盘文件内容，以附件形式（Content-Disposition: attachment）
     * 返回文件流；响应文件名优先使用原始文件名（fileName），缺失时回退为存储文件名。</p>
     *
     * @param dbId 附件主键
     * @return 文件下载响应（含文件字节流与下载头）
     */
    @GetMapping("/downloadAttachment")
    public ResponseEntity<byte[]> downloadAttachment(@RequestParam("dbId") String dbId) {
        // 1. 查询附件记录，获取原始文件名（用于下载时展示）
        TrenchAttachmentDO attachment = trenchInfoService.getAttachmentById(dbId);
        String downloadName = attachment != null && attachment.getFileName() != null
                ? attachment.getFileName()
                : dbId;
        // 2. 读取文件字节内容（记录/文件缺失时返回 404，而非抛异常被全局异常切面包装成 JSON，
        //    否则前端用 window.location 跳转后会拿到 JSON 文本而非文件，表现为下载失败）
        byte[] bytes;
        try {
            bytes = trenchInfoService.downloadAttachment(dbId);
        } catch (RuntimeException e) {
            // 记录/文件缺失：返回 404 交由前端提示，而非抛异常被全局异常切面包装成 JSON
            return new ResponseEntity<>(org.springframework.http.HttpStatus.NOT_FOUND);
        }
        // 3. 组装下载响应头（文件名做 URL 编码，兼容中文名）
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(downloadName));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /**
     * 根据探方附件主键在线预览文件
     * <p>与下载不同，本接口以 {@code Content-Disposition: inline} 返回，并按文件扩展名设置正确的
     * MIME 类型（图片 / 视频 / PDF），使浏览器能够直接渲染、无需先下载到本地。视频类文件支持
     * HTTP Range 请求，便于在浏览器中拖动进度条。</p>
     *
     * @param dbId       附件主键
     * @param rangeHeader 浏览器可能携带的 Range 请求头（用于视频分段加载）
     * @return 文件预览响应（内联展示）
     */
    @GetMapping("/previewAttachment")
    public ResponseEntity<byte[]> previewAttachment(@RequestParam("dbId") String dbId,
                                                   @RequestHeader(value = "Range", required = false) String rangeHeader) {
        // 1. 查询附件记录，获取原始文件名（用于推断 MIME 类型与预览标题）
        TrenchAttachmentDO attachment = trenchInfoService.getAttachmentById(dbId);
        if (attachment == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).body(null);
        }
        // 2. 读取文件字节内容（文件缺失时返回 404，避免异常暴露）
        byte[] bytes;
        try {
            bytes = trenchInfoService.downloadAttachment(dbId);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).body(null);
        }
        String name = attachment.getFileName() != null && !attachment.getFileName().trim().isEmpty()
                ? attachment.getFileName()
                : (attachment.getFileUrl() != null ? attachment.getFileUrl() : dbId);
        MediaType mediaType = detectMediaType(name);

        // 3. 组装内联预览响应头（文件名做 URL 编码，兼容中文名）
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentDispositionFormData("inline", encodeFileName(name));
        headers.set("Accept-Ranges", "bytes");
        long total = bytes.length;

        // 4. 处理 Range 请求（视频拖动进度条）：仅返回请求区间，状态码 206
        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            String range = rangeHeader.substring("bytes=".length()).split(",")[0].trim();
            long start = 0;
            long end = total - 1;
            try {
                if (range.contains("-")) {
                    String[] parts = range.split("-");
                    if (!parts[0].isEmpty()) {
                        start = Long.parseLong(parts[0]);
                    }
                    if (parts.length > 1 && !parts[1].isEmpty()) {
                        end = Long.parseLong(parts[1]);
                    }
                }
                if (end >= total) {
                    end = total - 1;
                }
                if (start < 0 || start > end || start >= total) {
                    headers.set("Content-Range", "bytes */" + total);
                    return new ResponseEntity<>(org.springframework.http.HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE);
                }
            } catch (NumberFormatException e) {
                start = 0;
                end = total - 1;
            }
            long len = end - start + 1;
            byte[] slice = Arrays.copyOfRange(bytes, (int) start, (int) end + 1);
            headers.setContentLength(len);
            headers.set("Content-Range", "bytes " + start + "-" + end + "/" + total);
            return new ResponseEntity<>(slice, headers, org.springframework.http.HttpStatus.PARTIAL_CONTENT);
        }

        headers.setContentLength(total);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /**
     * 根据文件名扩展名推断预览所需的 MIME 类型。
     * 仅识别图片、视频、PDF 等浏览器可直接渲染的类型，其余回退为 application/octet-stream。
     *
     * @param fileName 文件名（含扩展名）
     * @return 对应的 MediaType
     */
    private MediaType detectMediaType(String fileName) {
        if (fileName == null) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return MediaType.IMAGE_JPEG;
        }
        if (lower.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (lower.endsWith(".gif")) {
            return MediaType.IMAGE_GIF;
        }
        if (lower.endsWith(".webp")) {
            return MediaType.valueOf("image/webp");
        }
        if (lower.endsWith(".bmp")) {
            return MediaType.valueOf("image/bmp");
        }
        if (lower.endsWith(".mp4")) {
            return MediaType.valueOf("video/mp4");
        }
        if (lower.endsWith(".mov")) {
            return MediaType.valueOf("video/quicktime");
        }
        if (lower.endsWith(".webm")) {
            return MediaType.valueOf("video/webm");
        }
        if (lower.endsWith(".pdf")) {
            return MediaType.APPLICATION_PDF;
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    /**
     * 对下载文件名做 UTF-8 URL 编码，避免中文文件名在响应头中乱码。
     *
     * @param fileName 文件名
     * @return 编码后的文件名
     */
    /** 取当前登录用户姓名（用于文档抬头「统计人」） */
    private String currentUserName() {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        return user == null ? "" : user.getUserName();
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

    /**
     * 新增探方登记项
     * <p>通过请求体接收探方登记项数据，完成数据新增并保存，返回新增后的记录（含生成的主键）。</p>
     *
     * @param registerRequestVO 探方登记项数据对象，必填字段：trenchCode（探方编号）、regType（登记类型）
     * @return 新增后的探方登记项 VO（含生成的主键 dbId）
     */
    @PostMapping("/addRegister")
    public String addTrenchRegister(@RequestBody TrenchRegisterRequestVO registerRequestVO) {
        dataPermissionService.assertCanEditTrench(session, registerRequestVO.getTrenchCode());
        trenchInfoService.addTrenchRegister(registerRequestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 探方登记项 · Word 登记表解析（批量导入用）
     * <p>各登记项的批量导入以参考模版里的 Word 登记表为载体：出土陶瓷片/石块、出土小件、
     * 采集土样/植硅石、采集炭样、兽骨、人骨、绘图、摄影、RTK。
     * 本端点只做「解析」，不落库：返回结构化行，由前端走各登记项既有的新增接口逐条写入。</p>
     *
     * @param trenchCode 探方编号（用于权限校验）
     * @param template   模板类型：pottery|smallfind|sample|bone|drawing|photo|rtk
     * @param file       登记表 Word 文件（.doc/.docx）
     * @return {rows:[{字段名:值}], notes:[提示]}
     */
    @PostMapping("/importRegisterDoc")
    public Map<String, Object> importRegisterDoc(@RequestParam("trenchCode") String trenchCode,
                                                 @RequestParam("template") String template,
                                                 @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw new IllegalArgumentException("读取上传文件失败：" + e.getMessage(), e);
        }
        TrenchRegisterDocReader.ParseResult r =
                TrenchRegisterDocReader.parse(bytes, file.getOriginalFilename(), template);
        Map<String, Object> res = new HashMap<String, Object>();
        res.put("rows", r.rows);
        res.put("notes", r.notes);
        return res;
    }

    /**
     * 删除探方登记项
     * <p>根据登记项主键，将记录逻辑删除（删除标志位置为 1），数据保留便于审计与恢复。</p>
     *
     * @param dbId 探方登记项主键
     * @return 操作成功提示
     */
    @PostMapping("/deleteRegister")
    public String deleteTrenchRegister(@RequestParam("dbId") String dbId) {
        dataPermissionService.assertCanEditTrenchByChildDbId(session, dbId);
        trenchInfoService.deleteTrenchRegister(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 修改探方登记项
     * <p>根据请求体中的主键（dbId）更新对应记录的数据。</p>
     *
     * @param registerRequestVO 探方登记项数据对象，必填：dbId（主键）
     * @return 操作成功提示
     */
    @PostMapping("/updateRegister")
    public String updateTrenchRegister(@RequestBody TrenchRegisterRequestVO registerRequestVO) {
        dataPermissionService.assertCanEditTrench(session, registerRequestVO.getTrenchCode());
        trenchInfoService.updateTrenchRegister(registerRequestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    // ==================== 小件登记 ====================

    /**
     * 新增小件出土登记项
     *
     * @param requestVO 小件登记数据对象，必填：trenchCode（探方编号）
     * @return 操作成功提示
     */
    @PostMapping("/addSmallFindRegister")
    public String addSmallFindRegister(@RequestBody TrenchSmallFindRegisterRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchInfoService.addSmallFindRegister(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 删除小件出土登记项（逻辑删除）
     *
     * @param dbId 登记项主键
     * @return 操作成功提示
     */
    @PostMapping("/deleteSmallFindRegister")
    public String deleteSmallFindRegister(@RequestParam("dbId") String dbId) {
        dataPermissionService.assertCanEditTrenchByChildDbId(session, dbId);
        trenchInfoService.deleteSmallFindRegister(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 修改小件出土登记项
     *
     * @param requestVO 小件登记数据对象，必填：dbId（主键）
     * @return 操作成功提示
     */
    @PostMapping("/updateSmallFindRegister")
    public String updateSmallFindRegister(@RequestBody TrenchSmallFindRegisterRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchInfoService.updateSmallFindRegister(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    // ==================== 绘图登记 ====================

    /**
     * 新增绘图登记项
     *
     * @param requestVO 绘图登记数据对象，必填：trenchCode（探方编号）
     * @return 操作成功提示
     */
    @PostMapping("/addDrawingRegister")
    public String addDrawingRegister(@RequestBody TrenchDrawingRegisterRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchInfoService.addDrawingRegister(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 删除绘图登记项（逻辑删除）
     *
     * @param dbId 登记项主键
     * @return 操作成功提示
     */
    @PostMapping("/deleteDrawingRegister")
    public String deleteDrawingRegister(@RequestParam("dbId") String dbId) {
        dataPermissionService.assertCanEditTrenchByChildDbId(session, dbId);
        trenchInfoService.deleteDrawingRegister(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 修改绘图登记项
     *
     * @param requestVO 绘图登记数据对象，必填：dbId（主键）
     * @return 操作成功提示
     */
    @PostMapping("/updateDrawingRegister")
    public String updateDrawingRegister(@RequestBody TrenchDrawingRegisterRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchInfoService.updateDrawingRegister(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    // ==================== 摄影登记 ====================

    /**
     * 新增摄影登记项
     *
     * @param requestVO 摄影登记数据对象，必填：trenchCode（探方编号）
     * @return 操作成功提示
     */
    @PostMapping("/addPhotographRegister")
    public String addPhotographRegister(@RequestBody TrenchPhotographRegisterRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchInfoService.addPhotographRegister(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 删除摄影登记项（逻辑删除）
     *
     * @param dbId 登记项主键
     * @return 操作成功提示
     */
    @PostMapping("/deletePhotographRegister")
    public String deletePhotographRegister(@RequestParam("dbId") String dbId) {
        dataPermissionService.assertCanEditTrenchByChildDbId(session, dbId);
        trenchInfoService.deletePhotographRegister(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 修改摄影登记项
     *
     * @param requestVO 摄影登记数据对象，必填：dbId（主键）
     * @return 操作成功提示
     */
    @PostMapping("/updatePhotographRegister")
    public String updatePhotographRegister(@RequestBody TrenchPhotographRegisterRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchInfoService.updatePhotographRegister(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    // ==================== RTK 数据 ====================

    /**
     * 新增 RTK 登记项
     *
     * @param requestVO RTK 登记数据对象，必填：trenchCode（探方编号）
     * @return 操作成功提示
     */
    @PostMapping("/addRtkRegister")
    public String addRtkRegister(@RequestBody TrenchRtkRegisterRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchInfoService.addRtkRegister(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 删除 RTK 登记项（逻辑删除）
     *
     * @param dbId 登记项主键
     * @return 操作成功提示
     */
    @PostMapping("/deleteRtkRegister")
    public String deleteRtkRegister(@RequestParam("dbId") String dbId) {
        dataPermissionService.assertCanEditTrenchByChildDbId(session, dbId);
        trenchInfoService.deleteRtkRegister(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 修改 RTK 登记项
     *
     * @param requestVO RTK 登记数据对象，必填：dbId（主键）
     * @return 操作成功提示
     */
    @PostMapping("/updateRtkRegister")
    public String updateRtkRegister(@RequestBody TrenchRtkRegisterRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchInfoService.updateRtkRegister(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 修改探方基本信息
     * <p>根据探方编号更新基本信息，目前仅持久化「发掘经过」字段。其余基本信息
     * （年度 / 发掘区 / 探方编号 / 负责人）为只读展示，不参与更新。</p>
     *
     * @param requestVO 探方基本信息更新对象，必填：trenchCode（探方编号）
     * @return 操作成功提示
     */
    @PostMapping("/updateTrenchInfo")
    public String updateTrenchInfo(@RequestBody TrenchInfoUpdateRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchInfoService.updateTrenchInfo(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /* ==================== 陶片重量统计表（遗迹级交叉统计矩阵，单位：克） ==================== */

    /**
     * 查询某遗迹下的全部陶片重量统计记录
     * <p>返回长表记录（一行 = 一个非空交叉单元），由前端聚合成交叉矩阵展示。</p>
     *
     * @param trenchCode 遗迹编号
     * @return 重量统计记录列表
     */
    @GetMapping("/listPotteryWeight")
    public List<TrenchPotteryWeightVO> listPotteryWeight(@RequestParam("trenchCode") String trenchCode) {
        return trenchPotteryWeightService.listByTrenchCode(trenchCode);
    }

    /**
     * 查询某遗迹某层位下的陶片重量统计记录
     *
     * @param trenchCode 遗迹编号
     * @param layerName 层位，空字符串表示未分层
     * @return 重量统计记录列表
     */
    @GetMapping("/listPotteryWeightByLayer")
    public List<TrenchPotteryWeightVO> listPotteryWeightByLayer(@RequestParam("trenchCode") String trenchCode,
                                                                @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        return trenchPotteryWeightService.listByTrenchCodeAndLayer(trenchCode, layerName);
    }

    /**
     * 查询陶片纹饰字典（全部未删除项，按排序号升序）
     *
     * @return 纹饰字典列表
     */
    @GetMapping("/listPotteryPatterns")
    public List<PotteryPatternVO> listPotteryPatterns() {
        return trenchPotteryWeightService.listPatterns();
    }

    /**
     * 查询某遗迹的纹饰行清单（矩阵的行集合与行序）
     * <p>
     * ★ 行清单是行集合与行序的唯一真相：剪贴板导入时按剪贴板中纹饰的出现顺序自动写入，
     * 不再由固定字典控制。行清单表未建时返回空数组，前端自动退化为按数据出现顺序渲染。
     * </p>
     *
     * @param trenchCode 遗迹编号
     * @return 纹饰名称列表（按行序升序）
     */
    @GetMapping("/listPotteryPatternRows")
    public List<String> listPotteryPatternRows(@RequestParam("trenchCode") String trenchCode) {
        return trenchPotteryWeightService.listPatternRows(trenchCode);
    }

    /**
     * 手工删除一个纹饰行（同时清除该纹饰的重量数据）
     *
     * @param trenchCode   遗迹编号
     * @param patternName 纹饰名称
     * @return 操作成功提示
     */
    @PostMapping("/deletePotteryPatternRow")
    public String deletePotteryPatternRow(@RequestParam("trenchCode") String trenchCode,
                                          @RequestParam("patternName") String patternName) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        trenchPotteryWeightService.deletePatternRow(trenchCode, patternName);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 导入「陶片重量统计表」Word 附件中的表格
     * <p>
     * ★ 输入是<b>附件文件</b>（.docx）而不是剪贴板文本：后端把文档里的表格按
     * 「Excel 复制到剪贴板」的语义展开合并单元格后转成 TSV 返回，
     * 前端再用同一套固定列模型解析 ——
     * <b>纹饰行由文档决定，列固定不变</b>。
     * </p>
     * <p>导入的同时把原件存档为该遗迹的「陶片重量统计表」附件（FILE_TYPE=5）。</p>
     *
     * @param trenchCode 遗迹编号
     * @param file      上传的 Word 文件
     * @return 表格文本（TSV）
     */
    @PostMapping("/importPotteryWeightDocx")
    public String importPotteryWeightDocx(@RequestParam("trenchCode") String trenchCode,
                                           @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        // 先解析：解析失败不产生附件残留
        String tsv = trenchPotteryWeightService.parseDocxTable(file);
        // 原件存档为「陶片重量统计表」附件
        trenchInfoService.uploadAttachment(trenchCode, AttachmentTypeEnum.POTTERY_WEIGHT.getCode(), null, file);
        return tsv;
    }

    /**
     * 保存单格陶片重量数据
     * <p>手工编辑矩阵单元格时调用；dbId 为空走新增，非空走按主键更新。</p>
     *
     * @param requestVO 重量数据请求对象（必填 trenchCode）
     * @return 操作成功提示
     */
    @PostMapping("/addPotteryWeight")
    public String addPotteryWeight(@RequestBody TrenchPotteryWeightRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchPotteryWeightService.savePotteryWeight(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 批量导入陶片重量数据（Excel 粘贴场景）
     * <p>整个批次在同一事务内完成，失败整体回滚。</p>
     *
     * @param requestVO 批量导入请求对象（必填 trenchCode）
     * @return 操作成功提示
     */
    @PostMapping("/addPotteryWeightBatch")
    public String addPotteryWeightBatch(@RequestBody TrenchPotteryWeightRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        int n = trenchPotteryWeightService.importPotteryWeightBatch(requestVO);
        return "成功导入 " + n + " 条数据";
    }

    /**
     * 按主键删除单格陶片重量数据
     * <p>dbId 为陶片重量记录的主键，需先反查其所属遗迹再做权限判定。</p>
     *
     * @param dbId 重量记录主键
     * @return 操作成功提示
     */
    @PostMapping("/deletePotteryWeight")
    public String deletePotteryWeight(@RequestParam("dbId") String dbId) {
        String trenchCode = trenchPotteryWeightService.getTrenchCodeByDbId(dbId);
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        trenchPotteryWeightService.deletePotteryWeight(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 下载「陶片重量统计表」空白 Word 模板
     * <p>模板以工程内置的 pottery-weight-template.docx 为底稿，表格内容为空，
     * 仅自动填入发掘年度、探方号、单位号、统计人与填表时间；
     * 文件名中的遗迹编号取当前遗迹编号。</p>
     *
     * @param trenchCode 遗迹编号
     * @return 文件下载响应（含 .docx 字节流与下载头）
     */
    @GetMapping("/downloadPotteryWeightTemplate")
    public ResponseEntity<byte[]> downloadPotteryWeightTemplate(@RequestParam("trenchCode") String trenchCode) {
        // 下载为只读操作，按可见范围校验（只读角色亦可导出其可见范围内的数据）
        dataPermissionService.assertCanViewTrench(session, trenchCode);
        byte[] bytes = trenchPotteryWeightService.exportTemplateDocx(trenchCode, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(trenchCode + "陶片重量统计表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /**
     * 下载「陶片重量统计表」数据 Word 文档
     * <p>与空白模板同一底稿，样式完全一致，表格内填入该遗迹的重量统计矩阵与各汇总项。</p>
     *
     * @param trenchCode 遗迹编号
     * @return 文件下载响应（含 .docx 字节流与下载头）
     */
    @GetMapping("/downloadPotteryWeightStat")
    public ResponseEntity<byte[]> downloadPotteryWeightStat(@RequestParam("trenchCode") String trenchCode) {
        // 下载为只读操作，按可见范围校验（只读角色亦可导出其可见范围内的数据）
        dataPermissionService.assertCanViewTrench(session, trenchCode);
        byte[] bytes = trenchPotteryWeightService.exportStatDocx(trenchCode, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(trenchCode + "陶片重量统计表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /* ==================== 陶片数量统计表（遗迹级交叉统计矩阵，单位：件） ==================== */

    /** 查询某遗迹下的全部陶片数量统计记录 */
    @GetMapping("/listPotteryCount")
    public List<TrenchPotteryCountVO> listPotteryCount(@RequestParam("trenchCode") String trenchCode) {
        return trenchPotteryCountService.listByTrenchCode(trenchCode);
    }

    /** 查询某遗迹某层位下的陶片数量统计记录 */
    @GetMapping("/listPotteryCountByLayer")
    public List<TrenchPotteryCountVO> listPotteryCountByLayer(@RequestParam("trenchCode") String trenchCode,
                                                              @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        return trenchPotteryCountService.listByTrenchCodeAndLayer(trenchCode, layerName);
    }

    /**
     * 查询某遗迹的纹饰行清单（数量统计表的行集合与行序）
     * <p>行清单由文档导入时按文档中纹饰出现顺序写入；行清单表未建时返回空数组，
     * 前端退化为按数据出现顺序渲染。</p>
     */
    @GetMapping("/listPotteryCountPatternRows")
    public List<String> listPotteryCountPatternRows(@RequestParam("trenchCode") String trenchCode) {
        return trenchPotteryCountService.listPatternRows(trenchCode);
    }

    /** 手工删除一个纹饰行（同时清除该纹饰的数量数据） */
    @PostMapping("/deletePotteryCountPatternRow")
    public String deletePotteryCountPatternRow(@RequestParam("trenchCode") String trenchCode,
                                               @RequestParam("patternName") String patternName) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        trenchPotteryCountService.deletePatternRow(trenchCode, patternName);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 导入「陶片数量统计表」Word 附件中的表格
     * <p>后端把文档表格按「Excel 复制到剪贴板」语义展开合并单元格后转成 TSV 返回，
     * 前端按固定列模型解析（纹饰行由文档决定，列固定）；同时把原件存档为
     * 「陶片数量统计」附件（FILE_TYPE=4）。</p>
     */
    @PostMapping("/importPotteryCountDocx")
    public String importPotteryCountDocx(@RequestParam("trenchCode") String trenchCode,
                                          @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        String tsv = trenchPotteryCountService.parseDocxTable(file);
        trenchInfoService.uploadAttachment(trenchCode, AttachmentTypeEnum.POTTERY_COUNT.getCode(), null, file);
        return tsv;
    }

    /** 保存单格陶片数量数据（dbId 为空走新增，非空走更新） */
    @PostMapping("/addPotteryCount")
    public String addPotteryCount(@RequestBody TrenchPotteryCountRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchPotteryCountService.savePotteryCount(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 批量导入陶片数量数据（Word 导入场景，整批同事务） */
    @PostMapping("/addPotteryCountBatch")
    public String addPotteryCountBatch(@RequestBody TrenchPotteryCountRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        int n = trenchPotteryCountService.importPotteryCountBatch(requestVO);
        return "成功导入 " + n + " 条数据";
    }

    /** 按主键删除单格陶片数量数据 */
    @PostMapping("/deletePotteryCount")
    public String deletePotteryCount(@RequestParam("dbId") String dbId) {
        String trenchCode = trenchPotteryCountService.getTrenchCodeByDbId(dbId);
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        trenchPotteryCountService.deletePotteryCount(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 下载「陶片数量统计表」空白 Word 模板 */
    @GetMapping("/downloadPotteryCountTemplate")
    public ResponseEntity<byte[]> downloadPotteryCountTemplate(@RequestParam("trenchCode") String trenchCode) {
        dataPermissionService.assertCanViewTrench(session, trenchCode);
        byte[] bytes = trenchPotteryCountService.exportTemplateDocx(trenchCode, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(trenchCode + "陶片数量统计表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 下载「陶片数量统计表」数据 Word 文档 */
    @GetMapping("/downloadPotteryCountStat")
    public ResponseEntity<byte[]> downloadPotteryCountStat(@RequestParam("trenchCode") String trenchCode) {
        dataPermissionService.assertCanViewTrench(session, trenchCode);
        byte[] bytes = trenchPotteryCountService.exportStatDocx(trenchCode, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(trenchCode + "陶片数量统计表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /* ==================== 器型统计表（遗迹级交叉统计矩阵，行=器形动态，列=陶质×陶色） ==================== */

    /** 查询某遗迹下的全部器型统计记录 */
    @GetMapping("/listPotteryType")
    public List<TrenchPotteryTypeVO> listPotteryType(@RequestParam("trenchCode") String trenchCode) {
        return trenchPotteryTypeService.listByTrenchCode(trenchCode);
    }

    /** 查询某遗迹某层位下的器型统计记录 */
    @GetMapping("/listPotteryTypeByLayer")
    public List<TrenchPotteryTypeVO> listPotteryTypeByLayer(@RequestParam("trenchCode") String trenchCode,
                                                            @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        return trenchPotteryTypeService.listByTrenchCodeAndLayer(trenchCode, layerName);
    }

    /** 查询某遗迹的器形行清单（器型统计表的行集合与行序） */
    @GetMapping("/listPotteryTypePatternRows")
    public List<String> listPotteryTypePatternRows(@RequestParam("trenchCode") String trenchCode) {
        return trenchPotteryTypeService.listPatternRows(trenchCode);
    }

    /** 手工删除一个器形行（同时清除该器形的统计数） */
    @PostMapping("/deletePotteryTypePatternRow")
    public String deletePotteryTypePatternRow(@RequestParam("trenchCode") String trenchCode,
                                               @RequestParam("patternName") String patternName) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        trenchPotteryTypeService.deletePatternRow(trenchCode, patternName);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 导入「器型统计表」Word 附件中的表格（合并单元格按 Excel 语义展开为 TSV），原件存档为 FILE_TYPE=6 */
    @PostMapping("/importPotteryTypeDocx")
    public String importPotteryTypeDocx(@RequestParam("trenchCode") String trenchCode,
                                         @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        String tsv = trenchPotteryTypeService.parseDocxTable(file);
        trenchInfoService.uploadAttachment(trenchCode, AttachmentTypeEnum.ARTIFACT_STATISTICS.getCode(), null, file);
        return tsv;
    }

    /** 保存单格器型统计数据（dbId 为空走新增，非空走更新） */
    @PostMapping("/addPotteryType")
    public String addPotteryType(@RequestBody TrenchPotteryTypeRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        trenchPotteryTypeService.savePotteryType(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 批量导入器型统计数据（Word 导入场景，整批同事务） */
    @PostMapping("/addPotteryTypeBatch")
    public String addPotteryTypeBatch(@RequestBody TrenchPotteryTypeRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO.getTrenchCode());
        int n = trenchPotteryTypeService.importPotteryTypeBatch(requestVO);
        return "成功导入 " + n + " 条数据";
    }

    /** 按主键删除单格器型统计数据 */
    @PostMapping("/deletePotteryType")
    public String deletePotteryType(@RequestParam("dbId") String dbId) {
        String trenchCode = trenchPotteryTypeService.getTrenchCodeByDbId(dbId);
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        trenchPotteryTypeService.deletePotteryType(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 下载「器型统计表」空白 Word 模板 */
    @GetMapping("/downloadPotteryTypeTemplate")
    public ResponseEntity<byte[]> downloadPotteryTypeTemplate(@RequestParam("trenchCode") String trenchCode) {
        dataPermissionService.assertCanViewTrench(session, trenchCode);
        byte[] bytes = trenchPotteryTypeService.exportTemplateDocx(trenchCode, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(trenchCode + "陶片器形统计表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 下载「器型统计表」数据 Word 文档（表格下方含统计人/填表时间/审核者） */
    @GetMapping("/downloadPotteryTypeStat")
    public ResponseEntity<byte[]> downloadPotteryTypeStat(@RequestParam("trenchCode") String trenchCode) {
        dataPermissionService.assertCanViewTrench(session, trenchCode);
        byte[] bytes = trenchPotteryTypeService.exportStatDocx(trenchCode, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(trenchCode + "陶片器形统计表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /* ==================== 出土器物登记表（遗迹级行式清单，网页分页20条/页） ==================== */

    /** 分页查询某遗迹的出土器物记录 */
    @GetMapping("/listArtifactPage")
    public Map<String, Object> listArtifactPage(@RequestParam("trenchCode") String trenchCode,
                                                 @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                                                 @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return trenchArtifactService.listPage(trenchCode, pageNum, pageSize);
    }

    /** 保存/更新一条出土器物记录 */
    @PostMapping("/addArtifact")
    public String addArtifact(@RequestBody TrenchArtifactVO vo) {
        dataPermissionService.assertCanEditTrench(session, vo.getTrenchCode());
        trenchArtifactService.save(vo);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 批量导入出土器物记录 */
    @PostMapping("/addArtifactBatch")
    public String addArtifactBatch(@RequestParam("trenchCode") String trenchCode,
                                    @RequestParam(value = "mode", defaultValue = "replace") String mode,
                                    @RequestBody List<TrenchArtifactVO> items) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        int n = trenchArtifactService.importBatch(trenchCode, items, mode);
        return "成功导入 " + n + " 条数据";
    }

    /** 删除一条出土器物记录 */
    @PostMapping("/deleteArtifact")
    public String deleteArtifact(@RequestParam("dbId") String dbId) {
        String trenchCode = trenchArtifactService.getTrenchCodeByDbId(dbId);
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        trenchArtifactService.delete(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 导入「出土器物登记表」Word/doc 附件，解析为结构化记录，原件存档 FILE_TYPE=3 */
    @PostMapping("/importArtifactDoc")
    public Map<String, Object> importArtifactDoc(@RequestParam("trenchCode") String trenchCode,
                                                  @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditTrench(session, trenchCode);
        Map<String, Object> result = trenchArtifactService.parseDocx(file);
        trenchInfoService.uploadAttachment(trenchCode, AttachmentTypeEnum.ARTIFACT_REGISTER.getCode(), null, file);
        return result;
    }

    /** 下载「出土器物登记表」空白模板 */
    @GetMapping("/downloadArtifactTemplate")
    public ResponseEntity<byte[]> downloadArtifactTemplate(@RequestParam("trenchCode") String trenchCode) {
        dataPermissionService.assertCanViewTrench(session, trenchCode);
        byte[] bytes = trenchArtifactService.exportTemplateDocx(trenchCode);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(trenchCode + "出土器物登记表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 下载「出土器物登记表」数据文档（按附件版式分页） */
    @GetMapping("/downloadArtifactStat")
    public ResponseEntity<byte[]> downloadArtifactStat(@RequestParam("trenchCode") String trenchCode,
                                                        @RequestParam(value = "location", required = false, defaultValue = "") String location,
                                                        @RequestParam(value = "excavator", required = false, defaultValue = "") String excavator,
                                                        @RequestParam(value = "excavDate", required = false, defaultValue = "") String excavDate) {
        dataPermissionService.assertCanViewTrench(session, trenchCode);
        byte[] bytes = trenchArtifactService.exportStatDocx(trenchCode, location, excavator, excavDate);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(trenchCode + "出土器物登记表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /**
     * 下载探方登记项 Word 登记表
     * <p>导出的表头/列结构与批量导入模板一致，可直接再次导入；数据取自探方最新登记数据（与页面表格一致）。</p>
     *
     * @param trenchCode 探方编号
     * @param template   模板类型：pottery|smallfind|sample|bone|drawing|photo|rtk
     * @param regType    登记类别（可空，reg 类模块用于过滤）
     * @param title      表格标题（可空，默认按模板类型命名）
     */
    @GetMapping("/downloadRegisterDoc")
    public ResponseEntity<byte[]> downloadRegisterDoc(@RequestParam("trenchCode") String trenchCode,
                                                       @RequestParam("template") String template,
                                                       @RequestParam(value = "regType", required = false) Integer regType,
                                                       @RequestParam(value = "title", required = false) String title) {
        dataPermissionService.assertCanViewTrench(session, trenchCode);
        String safeTitle = (title == null || title.trim().isEmpty()) ? defaultRegisterTitle(template) : title.trim();
        byte[] bytes = trenchInfoService.exportRegisterDocx(trenchCode, template, regType, safeTitle);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(trenchCode + safeTitle + ".docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 模板类型 -> 默认登记表标题 */
    private String defaultRegisterTitle(String template) {
        if (template == null) return "登记表";
        if ("pottery".equals(template)) return "登记表";
        if ("smallfind".equals(template)) return "出土小件登记表";
        if ("sample".equals(template)) return "采集样品登记表";
        if ("bone".equals(template)) return "骨骼登记表";
        if ("drawing".equals(template)) return "绘图登记表";
        if ("photo".equals(template)) return "摄影登记表";
        if ("rtk".equals(template)) return "RTK记录表";
        return "登记表";
    }

}
