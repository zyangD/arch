package com.arch.nancheng.service.impl;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.trench.*;
import com.arch.nancheng.common.enums.AttachmentTypeEnum;
import com.arch.nancheng.manager.TrenchInfoManager;
import com.arch.nancheng.service.TrenchInfoService;
import com.arch.nancheng.service.UserInfoService;
import com.arch.nancheng.service.TrenchArtifactService;
import com.arch.nancheng.service.TrenchPotteryCountService;
import com.arch.nancheng.service.TrenchPotteryTypeService;
import com.arch.nancheng.service.TrenchPotteryWeightService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 探方信息 Service 实现类
 * <p>
 * 通过注入 manager 层的 {@link TrenchInfoManager} 完成业务数据获取，
 * 业务逻辑与数据访问解耦。
 * </p>
 */
@Service
public class TrenchInfoServiceImpl implements TrenchInfoService {

    /**
     * 探方附件上传根目录（可通过配置覆盖，默认使用用户目录下的 arch-center/uploads/trench-attachment）
     */
    @Value("${trench.attachment.upload-path:${user.home}/arch-center/uploads/trench-attachment}")
    private String attachmentUploadPath;

    /**
     * 探方信息 Manager，由 manager 层提供
     */
    @Autowired
    private TrenchInfoManager trenchInfoManager;

    @Autowired
    private UserInfoService userService;

    @Autowired
    private TrenchPotteryWeightService trenchPotteryWeightService;
    @Autowired
    private TrenchPotteryCountService trenchPotteryCountService;
    @Autowired
    private TrenchPotteryTypeService trenchPotteryTypeService;
    @Autowired
    private TrenchArtifactService trenchArtifactService;

    /**
     * 查询探方数据（用于新增遗迹等下拉框填充）
     * <p>按当前登录用户的层级可见集合做数据隔离：返回本人及其全部下级名下的探方（LEADER_CODE IN 可见集合）。</p>
     *
     * @param session 会话（用于角色数据隔离）
     * @return 探方信息列表
     */
    @Override
    public List<TrenchInfoVO> selectAll(HttpSession session) {
        // 角色隔离：学生仅查本人负责的探方，领队查全部（leaderCode 为 null 时不过滤）
        List<String> visibleCodes = userService.getVisibleUserCodes(session);
        return trenchInfoManager.selectFiltered(null, null, null, visibleCodes);
    }

    /**
     * 分页查询所有探方数据
     * <p>分页查询逻辑在 service 层实现：校验并修正分页参数，计算偏移量，
     * 分别获取当前页数据与总记录数，最后组装为 {@link PageResult}。</p>
     *
     * @param pageNum    页码（从 1 开始）
     * @param pageSize   每页数量
     * @param leaderName 负责人姓名（学生角色传入本人姓名仅查自己名下探方；领队传 null 查全部）
     * @return 分页结果，包含当前页数据与总记录数
     */
    @Override
    public PageResult<TrenchInfoVO> selectAllPaged(long pageNum, long pageSize, HttpSession session) {
        List<String> visibleCodes = userService.getVisibleUserCodes(session);
        // 1. 分页参数校验与修正：页码最小为 1，每页数量最小为 10
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }
        // 2. 计算偏移量（(pageNum - 1) * pageSize）
        long offset = (pageNum - 1) * pageSize;
        // 3. 查询当前页数据与总记录数
        List<TrenchInfoVO> list = trenchInfoManager.selectAllPaged(offset, pageSize, visibleCodes);
        long total = trenchInfoManager.countAll(visibleCodes);
        // 4. 组装分页结果
        return PageResult.build(pageNum, pageSize, total, list);
    }

    /**
     * 分页查询探方数据（支持按探方编号/发掘区号筛选）
     * <p>在 service 层完成分页逻辑，并将筛选条件透传至 manager 层，同时进行角色数据隔离。</p>
     *
     * @param pageNum    页码（从 1 开始）
     * @param pageSize   每页数量
     * @param session    会话（用于角色数据隔离）
     * @param trenchCode 探方编号（筛选条件，可空）
     * @param areaCode   发掘区号（筛选条件，可空）
     * @return 分页结果，包含当前页数据与总记录数
     */
    @Override
    public PageResult<TrenchInfoVO> selectAllPaged(long pageNum, long pageSize, HttpSession session, String trenchCode, String areaCode, String leaderName, Integer status) {
        List<String> visibleCodes = userService.getVisibleUserCodes(session);
        // 1. 分页参数校验与修正：页码最小为 1，每页数量最小为 10
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }
        // 2. 计算偏移量（(pageNum - 1) * pageSize）
        long offset = (pageNum - 1) * pageSize;
        // 3. 查询当前页数据与总记录数（带筛选条件）
        List<TrenchInfoVO> list = trenchInfoManager.selectAllPaged(offset, pageSize, visibleCodes, trenchCode, areaCode, leaderName, status);
        long total = trenchInfoManager.countAll(visibleCodes, trenchCode, areaCode, leaderName, status);
        // 4. 组装分页结果
        return PageResult.build(pageNum, pageSize, total, list);
    }

    /**
     * 导出探方数据：根据筛选条件查询全部探方并聚合完整详情。
     * <p>仅能导出当前用户可见集合（本人 + 全部下级）名下的探方，避免越权。</p>
     *
     * @param trenchCode 探方编号（筛选条件，可空）
     * @param areaCode   发掘区号（筛选条件，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 探方详情 VO 列表
     */
    @Override
    public List<TrenchInfoDetailVO> exportData(String trenchCode, String areaCode, String leaderName, HttpSession session) {
        List<String> visibleCodes = userService.getVisibleUserCodes(session);
        return trenchInfoManager.exportData(trenchCode, areaCode, leaderName, visibleCodes);
    }

    /**
     * 根据可见用户编码集合查询探方数据（本人 + 全部下级）
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级）
     * @return 探方信息列表
     */
    @Override
    public List<TrenchInfoVO> selectByVisibleCodes(List<String> visibleCodes) {
        return trenchInfoManager.selectByVisibleCodes(visibleCodes);
    }

    /**
     * 根据探方编号查询探方完整详情
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 探方详情 VO，若探方编号不存在则基本信息为 null
     */
    @Override
    public TrenchInfoDetailVO selectDetailByTrenchCode(String trenchCode) {
        return trenchInfoManager.selectDetailByTrenchCode(trenchCode);
    }

    /**
     * 上传探方附件
     * <p>按算法生成唯一文件名后落盘保存，并将附件信息记录到探方附件表。</p>
     *
     * @param trenchCode 探方编号，如 NC_001
     * @param fileType   文件类型
     * @param subType    附件子分类：照片(1四壁照,2探方层下照,3小件照,4建模照,5室内整理照)；绘图(1电子版,2扫描版)；null=未分类
     * @param file       上传的文件
     */
    @Override
    public void uploadAttachment(String trenchCode, Integer fileType, Integer subType, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            throw new IllegalArgumentException("探方编号不能为空");
        }
        if (fileType == null) {
            throw new IllegalArgumentException("文件类型不能为空");
        }

        // 0. 解析附件类型（校验编码合法性，并用于文件名中携带中文类型名）
        AttachmentTypeEnum attachmentType = AttachmentTypeEnum.getByCode(fileType);
        if (attachmentType == null) {
            throw new IllegalArgumentException("不支持的附件类型编码：" + fileType);
        }

        // 1. 按算法生成唯一存储文件名（文件名中带上探方编号、附件类型中文名）
        String originalFilename = file.getOriginalFilename();
        String extension = extractExtension(originalFilename);
        String storedName = generateStoredFileName(trenchCode, attachmentType.getTypeName(), extension);

        // 2. 落盘保存文件
        Path uploadDir = Paths.get(attachmentUploadPath);
        try {
            Files.createDirectories(uploadDir);
            Path targetPath = uploadDir.resolve(storedName);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("保存探方附件文件失败：" + storedName, e);
        }

        trenchInfoManager.saveTrenchAttachment(trenchCode, fileType, subType, originalFilename, storedName);
    }

    /**
     * 删除探方附件
     * <p>根据附件主键：先定位磁盘文件并将其文件名后缀加上"已删除"标记，再将附件记录逻辑删除（删除标志位置为 1）。</p>
     *
     * @param dbId 附件主键
     */
    @Override
    public void deleteAttachment(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("附件主键不能为空");
        }

        // 1. 根据主键查询附件记录（用于定位磁盘文件）
        TrenchAttachmentDO attachmentDO = trenchInfoManager.getAttachmentById(dbId);
        if (attachmentDO == null) {
            throw new IllegalArgumentException("附件记录不存在：" + dbId);
        }

        // 2. 定位磁盘文件并将文件名后缀加上"已删除"标记
        renameDeletedFile(attachmentDO.getFileUrl());

        // 3. 逻辑删除：将附件记录删除标志位置为 1
        trenchInfoManager.deleteTrenchAttachment(dbId);
    }

    /**
     * 根据附件主键查询附件记录
     *
     * @param dbId 附件主键
     * @return 附件记录，若不存在则返回 null
     */
    @Override
    public TrenchAttachmentDO getAttachmentById(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("附件主键不能为空");
        }
        return trenchInfoManager.getAttachmentById(dbId);
    }

    /**
     * 下载探方附件
     * <p>根据附件主键查询附件记录，定位磁盘文件并读取内容返回，供 controller 写出下载响应。</p>
     *
     * @param dbId 附件主键
     * @return 文件字节内容
     */
    @Override
    public byte[] downloadAttachment(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("附件主键不能为空");
        }
        // 1. 根据主键查询附件记录
        TrenchAttachmentDO attachmentDO = trenchInfoManager.getAttachmentById(dbId);
        if (attachmentDO == null) {
            throw new IllegalArgumentException("附件记录不存在：" + dbId);
        }
        // 2. 读取磁盘文件内容并返回
        return trenchInfoManager.readAttachmentBytes(attachmentDO);
    }

    /**
     * 查询可导出的全部探方附件（按当前登录角色隔离，支持筛选）。
     * <p>仅返回当前用户可见集合（本人 + 全部下级）名下探方的附件，避免越权。</p>
     *
     * @param trenchCode 探方编号（筛选条件，可空）
     * @param areaCode   发掘区号（筛选条件，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 探方附件记录列表
     */
    @Override
    public List<TrenchAttachmentDO> listExportAttachments(String trenchCode, String areaCode, String leaderName, HttpSession session) {
        List<String> visibleCodes = userService.getVisibleUserCodes(session);
        return trenchInfoManager.selectAllAttachments(trenchCode, areaCode, leaderName, visibleCodes);
    }

    /**
     * 将探方附件按"探方编号 / 附件类型"两级目录写入 ZIP 输出流。
     *
     * @param attachments 探方附件记录列表
     * @param out         目标输出流（通常为 HttpServletResponse 的输出流）
     */
    @Override
    public int exportAttachmentsZip(List<TrenchAttachmentDO> attachments, OutputStream out) {
        return trenchInfoManager.writeAttachmentsZip(attachments, out);
    }

    /**
     * 组合导出：将探方基本信息 Excel（多 sheet）与各探方附件打包为单个 ZIP。
     *
     * @param details     探方详情 VO 列表
     * @param attachments 探方附件记录列表
     * @param out         目标输出流
     * @return 实际成功写入 ZIP 的附件条目数（Excel 不计入）
     */
    @Override
    public int exportCombinedZip(List<TrenchInfoDetailVO> details, List<TrenchAttachmentDO> attachments, OutputStream out) {
        // 从数据库实时生成每个探方的登记项 Word 文档（与登记项「下载Word登记表」同模板/同内容）与四个统计表文档
        Map<String, byte[]> statDocs = new LinkedHashMap<>();
        if (details != null) {
            for (TrenchInfoDetailVO detail : details) {
                if (detail == null || detail.getTrenchInfo() == null) {
                    continue;
                }
                String rawCode = detail.getTrenchInfo().getTrenchCode();
                if (rawCode == null || rawCode.trim().isEmpty()) {
                    continue;
                }
                final String code = rawCode.trim();
                final TrenchInfoDetailVO finalDetail = detail;
                final Integer year = detail.getTrenchInfo().getYear();
                // 登记模块 Word 文档：12 个登记项（含砖瓦登记）各自生成与页面「下载Word登记表」一致的 docx；
                // 与统计表一致，无数据跳过，不生成空文档
                String regDir = code + "/登记模块/";
                for (final RegDocDef def : REGISTER_DOC_DEFS) {
                    putStatDoc(statDocs, regDir + code + def.title + ".docx",
                            () -> !buildRegisterRows(finalDetail, def.template, def.regType).isEmpty(),
                            () -> TrenchRegisterTemplateFiller.build(
                                    resolveRegisterTplKey(def.template, def.regType), code, year,
                                    buildRegisterRows(finalDetail, def.template, def.regType)));
                }
                String dir = code + "/统计表/";
                // 陶片数量统计表（无数据跳过，不生成空文件）
                putStatDoc(statDocs, dir + code + "陶片数量统计表.docx",
                        () -> notEmpty(trenchPotteryCountService.listByTrenchCode(code)),
                        () -> trenchPotteryCountService.exportStatDocx(code, ""));
                // 陶片重量统计表（无数据跳过，不生成空文件）
                putStatDoc(statDocs, dir + code + "陶片重量统计表.docx",
                        () -> notEmpty(trenchPotteryWeightService.listByTrenchCode(code)),
                        () -> trenchPotteryWeightService.exportStatDocx(code, ""));
                // 器型统计表（无数据跳过，不生成空文件）
                putStatDoc(statDocs, dir + code + "器型统计表.docx",
                        () -> notEmpty(trenchPotteryTypeService.listByTrenchCode(code)),
                        () -> trenchPotteryTypeService.exportStatDocx(code, ""));
                // 发掘出土器物登记表（无数据跳过，不生成空文件）
                putStatDoc(statDocs, dir + code + "出土器物登记表.docx",
                        () -> notEmpty(trenchArtifactService.listAll(code)),
                        () -> trenchArtifactService.exportStatDocx(code, "", "", ""));
            }
        }
        return trenchInfoManager.exportCombinedZip(details, attachments, statDocs, out);
    }

    /**
     * 尝试生成单个统计表文档并放入集合。
     * <p>先通过 {@code hasData} 判断该探方是否存在对应统计数据：无数据则直接跳过，
     * 从根源上避免导出只有表头、没有数据行的空文件；有数据但生成过程抛异常时同样跳过，
     * 不影响整体导出。</p>
     */
    private void putStatDoc(Map<String, byte[]> statDocs, String entryName,
                            java.util.function.BooleanSupplier hasData,
                            java.util.function.Supplier<byte[]> supplier) {
        try {
            if (!hasData.getAsBoolean()) {
                return;
            }
            byte[] bytes = supplier.get();
            if (bytes != null && bytes.length > 0) {
                statDocs.put(entryName, bytes);
            }
        } catch (Exception ignore) {
            // 该探方暂无此类统计数据或生成失败，跳过该文档
        }
    }

    /** 集合非空判断（null 或空均视为无数据）。 */
    private static boolean notEmpty(java.util.Collection<?> c) {
        return c != null && !c.isEmpty();
    }

    /**
     * 新增探方登记项
     * <p>校验必填参数后，交由 manager 层完成数据落库，并返回新增后的记录。</p>
     *
     * @param registerRequestVO 探方登记项数据对象
     */
    @Override
    public void addTrenchRegister(TrenchRegisterRequestVO registerRequestVO) {
        if (registerRequestVO == null) {
            throw new IllegalArgumentException("探方登记项数据不能为空");
        }
        if (registerRequestVO.getTrenchCode() == null || registerRequestVO.getTrenchCode().trim().isEmpty()) {
            throw new IllegalArgumentException("探方编号不能为空");
        }
        if (registerRequestVO.getRegType() == null) {
            throw new IllegalArgumentException("登记类型不能为空");
        }
        trenchInfoManager.saveTrenchRegister(registerRequestVO);
    }

    /**
     * 删除探方登记项
     * <p>校验主键后，交由 manager 层完成逻辑删除。</p>
     *
     * @param dbId 探方登记项主键
     */
    @Override
    public void deleteTrenchRegister(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("探方登记项主键不能为空");
        }
        trenchInfoManager.deleteTrenchRegister(dbId);
    }

    /**
     * 修改探方登记项
     * <p>校验主键后，交由 manager 层根据主键更新数据。</p>
     *
     * @param registerRequestVO 探方登记项数据对象
     */
    @Override
    public void updateTrenchRegister(TrenchRegisterRequestVO registerRequestVO) {
        if (registerRequestVO == null) {
            throw new IllegalArgumentException("探方登记项数据不能为空");
        }
        if (registerRequestVO.getDbId() == null || registerRequestVO.getDbId().trim().isEmpty()) {
            throw new IllegalArgumentException("探方登记项主键不能为空");
        }
        trenchInfoManager.updateTrenchRegister(registerRequestVO);
    }

    // ==================== 小件登记 ====================

    @Override
    public void addSmallFindRegister(TrenchSmallFindRegisterRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("小件登记数据不能为空");
        }
        if (requestVO.getTrenchCode() == null || requestVO.getTrenchCode().trim().isEmpty()) {
            throw new IllegalArgumentException("探方编号不能为空");
        }
        trenchInfoManager.saveSmallFindRegister(requestVO);
    }

    @Override
    public void deleteSmallFindRegister(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("小件登记项主键不能为空");
        }
        trenchInfoManager.deleteSmallFindRegister(dbId);
    }

    @Override
    public void updateSmallFindRegister(TrenchSmallFindRegisterRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("小件登记数据不能为空");
        }
        if (requestVO.getDbId() == null || requestVO.getDbId().trim().isEmpty()) {
            throw new IllegalArgumentException("小件登记项主键不能为空");
        }
        trenchInfoManager.updateSmallFindRegister(requestVO);
    }

    // ==================== 绘图登记 ====================

    @Override
    public void addDrawingRegister(TrenchDrawingRegisterRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("绘图登记数据不能为空");
        }
        if (requestVO.getTrenchCode() == null || requestVO.getTrenchCode().trim().isEmpty()) {
            throw new IllegalArgumentException("探方编号不能为空");
        }
        // 绘图登记"类型"为必填项：必须从总平面图 / 四壁图 / 层下平面图中选定其一
        if (requestVO.getDrawingType() == null || requestVO.getDrawingType().trim().isEmpty()) {
            throw new IllegalArgumentException("绘图类型不能为空，请选择 总平面图 / 四壁图 / 层下平面图 / 遗迹平剖面图");
        }
        trenchInfoManager.saveDrawingRegister(requestVO);
    }

    @Override
    public void deleteDrawingRegister(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("绘图登记项主键不能为空");
        }
        trenchInfoManager.deleteDrawingRegister(dbId);
    }

    @Override
    public void updateDrawingRegister(TrenchDrawingRegisterRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("绘图登记数据不能为空");
        }
        if (requestVO.getDbId() == null || requestVO.getDbId().trim().isEmpty()) {
            throw new IllegalArgumentException("绘图登记项主键不能为空");
        }
        // 绘图登记"类型"为必填项：修改时同样不允许清空
        if (requestVO.getDrawingType() == null || requestVO.getDrawingType().trim().isEmpty()) {
            throw new IllegalArgumentException("绘图类型不能为空，请选择 总平面图 / 四壁图 / 层下平面图 / 遗迹平剖面图");
        }
        trenchInfoManager.updateDrawingRegister(requestVO);
    }

    // ==================== 摄影登记 ====================

    @Override
    public void addPhotographRegister(TrenchPhotographRegisterRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("摄影登记数据不能为空");
        }
        if (requestVO.getTrenchCode() == null || requestVO.getTrenchCode().trim().isEmpty()) {
            throw new IllegalArgumentException("探方编号不能为空");
        }
        // 摄影登记"类型"列已取消采集（四壁照/层下照不再录入），故 PHOTO_TYPE 改为可选，不再强制校验
        trenchInfoManager.savePhotographRegister(requestVO);
    }

    @Override
    public void deletePhotographRegister(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("摄影登记项主键不能为空");
        }
        trenchInfoManager.deletePhotographRegister(dbId);
    }

    @Override
    public void updatePhotographRegister(TrenchPhotographRegisterRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("摄影登记数据不能为空");
        }
        if (requestVO.getDbId() == null || requestVO.getDbId().trim().isEmpty()) {
            throw new IllegalArgumentException("摄影登记项主键不能为空");
        }
        // 摄影登记"类型"列已取消采集，PHOTO_TYPE 改为可选，修改时不再强制校验
        trenchInfoManager.updatePhotographRegister(requestVO);
    }

    // ==================== RTK 数据 ====================

    @Override
    public void addRtkRegister(TrenchRtkRegisterRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("RTK 登记数据不能为空");
        }
        if (requestVO.getTrenchCode() == null || requestVO.getTrenchCode().trim().isEmpty()) {
            throw new IllegalArgumentException("探方编号不能为空");
        }
        trenchInfoManager.saveRtkRegister(requestVO);
    }

    @Override
    public void deleteRtkRegister(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("RTK 登记项主键不能为空");
        }
        trenchInfoManager.deleteRtkRegister(dbId);
    }

    @Override
    public void updateRtkRegister(TrenchRtkRegisterRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("RTK 登记数据不能为空");
        }
        if (requestVO.getDbId() == null || requestVO.getDbId().trim().isEmpty()) {
            throw new IllegalArgumentException("RTK 登记项主键不能为空");
        }
        trenchInfoManager.updateRtkRegister(requestVO);
    }

    /**
     * 修改探方基本信息（仅持久化可编辑的「发掘经过」）
     * <p>校验探方编号后，交由 manager 层按探方编号更新基本信息。</p>
     *
     * @param requestVO 探方基本信息更新对象，必填：trenchCode（探方编号）
     */
    @Override
    public void updateTrenchInfo(TrenchInfoUpdateRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("探方基本信息数据不能为空");
        }
        if (requestVO.getTrenchCode() == null || requestVO.getTrenchCode().trim().isEmpty()) {
            throw new IllegalArgumentException("探方编号不能为空");
        }
        trenchInfoManager.updateTrenchInfo(requestVO);
    }

    /**
     * 将磁盘文件重命名，在文件名扩展名之前插入"已删除"标记。
     * <p>例如 {@code NC_001_图片影像资料_xxxx_1694.jpg} 重命名为 {@code NC_001_图片影像资料_xxxx_1694已删除.jpg}。</p>
     *
     * @param fileUrl 附件记录中保存的相对 URL 路径
     */
    private void renameDeletedFile(String fileUrl) {
        if (fileUrl == null || fileUrl.trim().isEmpty()) {
            return;
        }
        // 从相对 URL 中提取存储文件名（取最后一段路径）
        String storedName = fileUrl;
        int slashIndex = fileUrl.lastIndexOf('/');
        if (slashIndex >= 0) {
            storedName = fileUrl.substring(slashIndex + 1);
        }
        Path sourcePath = Paths.get(attachmentUploadPath).resolve(storedName);
        if (!Files.exists(sourcePath)) {
            // 磁盘文件可能已被清理，跳过重命名，但继续完成记录的逻辑删除
            return;
        }
        String deletedName = appendDeletedMark(storedName);
        Path targetPath = Paths.get(attachmentUploadPath).resolve(deletedName);
        try {
            Files.move(sourcePath, targetPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("重命名探方附件文件失败：" + storedName, e);
        }
    }

    /**
     * 在文件名扩展名之前插入"已删除"标记；无扩展名则直接追加在文件名末尾。
     *
     * @param fileName 原文件名（含扩展名）
     * @return 加标记后的文件名
     */
    private String appendDeletedMark(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex > 0) {
            return fileName.substring(0, dotIndex) + "已删除" + fileName.substring(dotIndex);
        }
        return fileName + "已删除";
    }

    /**
     * 提取文件扩展名（含点，如 .jpg；无扩展名则返回空串）
     */
    private String extractExtension(String filename) {
        if (filename == null) {
            return "";
        }
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex > 0 && dotIndex < filename.length() - 1) {
            return filename.substring(dotIndex);
        }
        return "";
    }

    /**
     * 文件名生成算法：探方编号 + 附件类型中文名 + UUID（去横线） + 毫秒时间戳 + 原始扩展名，
     * 既保证唯一性，又保留可追溯的探方编号前缀、类型中文名与原始格式。
     *
     * @param trenchCode 探方编号，如 NC_001
     * @param typeName   附件类型中文名（来自枚举），如 "图片影像资料"
     * @param extension  原始扩展名（含点），如 .jpg
     * @return 存储文件名
     */
    private String generateStoredFileName(String trenchCode, String typeName, String extension) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        long timestamp = System.currentTimeMillis();
        String safeTrenchCode = trenchCode.replaceAll("[^A-Za-z0-9_-]", "_");
        // 中文类型名做安全处理：仅保留中文、字母、数字、下划线、连字符，其余替换为下划线
        String safeTypeName = typeName.replaceAll("[^一-龥A-Za-z0-9_-]", "_");
        return safeTrenchCode + "_" + safeTypeName + "_" + uuid + "_" + timestamp + extension;
    }

    // ==================== 登记项 Word 导出（与导入模板格式一致） ====================

    @Override
    public byte[] exportRegisterDocx(String trenchCode, String template, Integer regType, String title) {
        TrenchInfoDetailVO detail = trenchInfoManager.selectDetailByTrenchCode(trenchCode);
        String tpl = template == null ? "" : template.trim();
        List<List<String>> rows = buildRegisterRows(detail, tpl, regType);
        String tplKey = resolveRegisterTplKey(tpl, regType);
        Integer year = detail != null && detail.getTrenchInfo() != null ? detail.getTrenchInfo().getYear() : null;
        return TrenchRegisterTemplateFiller.build(tplKey, trenchCode, year, rows);
    }

    /**
     * 登记项导出配置（模块名/文档标题/template/regType），与前端 square-edit.html 的
     * {@code REGISTER_DOC_EXPORT} 一一对应；供压缩包导出生成与「下载Word登记表」一致的 Word 文档。
     */
    private static final class RegDocDef {
        final String title;
        final String template;
        final Integer regType;

        RegDocDef(String title, String template, Integer regType) {
            this.title = title;
            this.template = template;
            this.regType = regType;
        }
    }

    private static final RegDocDef[] REGISTER_DOC_DEFS = {
            new RegDocDef("出土小件登记表", "smallfind", null),
            new RegDocDef("陶片登记表", "pottery", 1),
            new RegDocDef("石块登记表", "pottery", 2),
            new RegDocDef("砖瓦登记表", "pottery", 8),
            new RegDocDef("人骨登记表", "bone", 3),
            new RegDocDef("兽骨登记表", "bone", 4),
            new RegDocDef("土样登记表", "sample", 5),
            new RegDocDef("植硅石登记表", "sample", 7),
            new RegDocDef("炭样登记表", "sample", 6),
            new RegDocDef("绘图登记表", "drawing", null),
            new RegDocDef("摄影登记表", "photo", null),
            new RegDocDef("RTK记录表", "rtk", null)
    };

    /**
     * 按登记项模板组装导出/预览数据行（与页面「下载Word登记表」同源逻辑）。
     */
    private List<List<String>> buildRegisterRows(TrenchInfoDetailVO detail, String template, Integer regType) {
        List<List<String>> rows = new ArrayList<List<String>>();
        String tpl = template == null ? "" : template.trim();
        if ("pottery".equals(tpl)) {
            // 陶片/石块/砖瓦共用模板1，数据列：序号|编号|出土单位|名称|数量|采集者|日期|备注
            for (TrenchRegisterVO r : filterRegister(detail, regType)) {
                rows.add(row(seq(r.getSeqNo()), r.getRegCode(), r.getSampleUnit(), r.getSampleName(),
                        num(r.getQuantity()), r.getCollector(), dateRange(r.getStartDate(), r.getEndDate()), r.getRemark()));
            }
        } else if ("sample".equals(tpl)) {
            // 土样/植硅石→模板3，炭样→模板4；数据列：序号|编号|取样单位|样本名称|数量|采集者|日期|备注
            for (TrenchRegisterVO r : filterRegister(detail, regType)) {
                rows.add(row(seq(r.getSeqNo()), r.getRegCode(), r.getSampleUnit(), r.getSampleName(),
                        num(r.getQuantity()), r.getCollector(), dateRange(r.getStartDate(), r.getEndDate()), r.getRemark()));
            }
        } else if ("bone".equals(tpl)) {
            // 兽骨→模板5，人骨→模板6；数据列：序号|编号|取样单位|数量|采集者|日期|备注
            for (TrenchRegisterVO r : filterRegister(detail, regType)) {
                rows.add(row(seq(r.getSeqNo()), r.getRegCode(), r.getSampleUnit(),
                        num(r.getQuantity()), r.getCollector(), dateRange(r.getStartDate(), r.getEndDate()), r.getRemark()));
            }
        } else if ("smallfind".equals(tpl)) {
            // 小件模板2（两级表头），数据列：序号|出土编号|器物名称|质地|数量|RTK|西|南|深|日期|备注
            List<TrenchSmallFindRegisterVO> list = sortedBySeq(
                    detail == null || detail.getSmallFindRegisters() == null ? null : detail.getSmallFindRegisters(),
                    new java.util.function.Function<TrenchSmallFindRegisterVO, Integer>() {
                        @Override public Integer apply(TrenchSmallFindRegisterVO r) { return r.getSeqNo(); }
                    });
            for (TrenchSmallFindRegisterVO r : list) {
                rows.add(row(seq(r.getSeqNo()), r.getFindCode(), r.getArtifactName(), texture(r.getTexture()),
                        num(r.getQuantity()), r.getRtkCode(), nvl(r.getCoordWest()), nvl(r.getCoordSouth()),
                        nvl(r.getCoordDepth()), date(r.getRecordDate()), r.getRemark()));
            }
        } else if ("drawing".equals(tpl)) {
            // 绘图模板7，数据列：序号|绘图号|图名|比例|绘图时间|绘图方式|绘图人|备注
            List<TrenchDrawingRegisterVO> list = sortedBySeq(
                    detail == null || detail.getDrawingRegisters() == null ? null : detail.getDrawingRegisters(),
                    new java.util.function.Function<TrenchDrawingRegisterVO, Integer>() {
                        @Override public Integer apply(TrenchDrawingRegisterVO r) { return r.getSeqNo(); }
                    });
            for (TrenchDrawingRegisterVO r : list) {
                rows.add(row(seq(r.getSeqNo()), r.getDrawingCode(), r.getDrawingName(), nvl(r.getScale()),
                        dateTime(r.getDrawingTime()), nvl(r.getDrawingMethod()), nvl(r.getDraftsman()), r.getRemark()));
            }
        } else if ("photo".equals(tpl)) {
            // 摄影模板8，数据列：序号|拍摄内容|相机类型|摄影号|拍摄方向|天气|时间|拍摄者|备注
            List<TrenchPhotographRegisterVO> list = sortedBySeq(
                    detail == null || detail.getPhotographRegisters() == null ? null : detail.getPhotographRegisters(),
                    new java.util.function.Function<TrenchPhotographRegisterVO, Integer>() {
                        @Override public Integer apply(TrenchPhotographRegisterVO r) { return r.getSeqNo(); }
                    });
            for (TrenchPhotographRegisterVO r : list) {
                rows.add(row(seq(r.getSeqNo()), nvl(r.getPhotoContent()), nvl(r.getCameraType()), r.getPhotoCode(),
                        nvl(r.getPhotoDir()), nvl(r.getWeather()), dateTime(r.getShootTime()), nvl(r.getPhotographer()), r.getRemark()));
            }
        } else if ("rtk".equals(tpl)) {
            // RTK 模板9，数据列：序号|遗迹号/小件号|开口层位|坐标|名称|时间
            // ★ 与其他登记表一致带「序号」列；导出文档可直接再次导入（导入端按表头自动识别序号列）
            List<TrenchRtkRegisterVO> list = sortedBySeq(
                    detail == null || detail.getRtkRegisters() == null ? null : detail.getRtkRegisters(),
                    new java.util.function.Function<TrenchRtkRegisterVO, Integer>() {
                        @Override public Integer apply(TrenchRtkRegisterVO r) { return r.getSeqNo(); }
                    });
            for (TrenchRtkRegisterVO r : list) {
                rows.add(row(seq(r.getSeqNo()), nvl(r.getRelatedCode()), nvl(r.getOpenLayer()), nvl(r.getCoord()),
                        nvl(r.getPointName()), dateTime(r.getRecordTime())));
            }
        } else {
            throw new IllegalArgumentException("未知的登记表模板类型：" + tpl);
        }
        return rows;
    }

    /** 登记表 template/regType → 模板资源键（与前端导出及 TrenchRegisterTemplateFiller 约定一致） */
    private String resolveRegisterTplKey(String template, Integer regType) {
        String tpl = template == null ? "" : template.trim();
        if ("pottery".equals(tpl)) return "pottery";
        if ("sample".equals(tpl)) return (regType != null && regType.intValue() == 6) ? "carbon" : "sample";
        if ("bone".equals(tpl)) return (regType != null && regType.intValue() == 4) ? "animalbone" : "humanbone";
        if ("smallfind".equals(tpl)) return "smallfind";
        if ("drawing".equals(tpl)) return "drawing";
        if ("photo".equals(tpl)) return "photo";
        if ("rtk".equals(tpl)) return "rtk";
        throw new IllegalArgumentException("未知的登记表模板类型：" + tpl);
    }

    /** 按 regType 过滤登记模块数据，并按序号（SEQ_NO）升序排列（与页面 sortRegBySeqNo 一致） */
    private List<TrenchRegisterVO> filterRegister(TrenchInfoDetailVO detail, Integer regType) {
        List<TrenchRegisterVO> result = new ArrayList<TrenchRegisterVO>();
        if (detail == null || detail.getRegisters() == null) return result;
        for (TrenchRegisterVO r : detail.getRegisters()) {
            if (regType != null && !regType.equals(r.getRegType())) continue;
            result.add(r);
        }
        java.util.Collections.sort(result, new java.util.Comparator<TrenchRegisterVO>() {
            @Override public int compare(TrenchRegisterVO a, TrenchRegisterVO b) {
                return seqVal(a.getSeqNo()).compareTo(seqVal(b.getSeqNo()));
            }
        });
        return result;
    }

    private Integer seqVal(Integer seqNo) {
        return seqNo == null ? Integer.MAX_VALUE : seqNo;
    }

    /** 通用：按序号（SEQ_NO）数值升序排列，null 排末尾（与页面 sortRegBySeqNo 一致） */
    private <T> List<T> sortedBySeq(List<T> src, java.util.function.Function<T, Integer> seqGetter) {
        List<T> result = new ArrayList<T>();
        if (src == null) return result;
        result.addAll(src);
        java.util.Collections.sort(result, new java.util.Comparator<T>() {
            @Override public int compare(T a, T b) {
                return seqVal(seqGetter.apply(a)).compareTo(seqVal(seqGetter.apply(b)));
            }
        });
        return result;
    }

    private String seq(Integer seqNo) { return seqNo == null ? "" : String.valueOf(seqNo); }
    private String num(Integer n) { return n == null ? "" : String.valueOf(n); }
    private String nvl(String s) { return s == null ? "" : s; }

    private String texture(Integer code) {
        if (code == null) return "";
        switch (code) {
            case 0: return "石";
            case 1: return "骨";
            case 2: return "陶";
            case 3: return "铜";
            case 4: return "铁";
            case 5: return "砖";
            case 6: return "瓦";
            case 7: return "蚌";
            case 8: return "角";
            case 9: return "牙";
            default: return "";
        }
    }

    /** 日期：yyyy.M.d */
    private String date(java.time.LocalDate d) {
        if (d == null) return "";
        return d.getYear() + "." + d.getMonthValue() + "." + d.getDayOfMonth();
    }

    /** 日期时间取日期部分：yyyy.M.d */
    private String dateTime(java.time.LocalDateTime d) {
        return d == null ? "" : date(d.toLocalDate());
    }

    /** 日期区间：与登记表模板风格一致——同年区间右端省略年份，如 2026.9.8-9.9 */
    private String dateRange(java.time.LocalDate start, java.time.LocalDate end) {
        String s = date(start), e = date(end);
        if (s.isEmpty()) return e;
        if (e.isEmpty() || s.equals(e)) return s;
        if (start.getYear() == end.getYear()) {
            return s + "-" + end.getMonthValue() + "." + end.getDayOfMonth();
        }
        return s + "-" + e;
    }

    private List<String> row(String... cells) {
        List<String> r = new ArrayList<String>();
        java.util.Collections.addAll(r, cells);
        return r;
    }
}
