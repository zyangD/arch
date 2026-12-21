package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.trench.TrenchAttachmentMapper;
import com.arch.nancheng.dao.trench.TrenchDrawingRegisterMapper;
import com.arch.nancheng.dao.trench.TrenchInfoMapper;
import com.arch.nancheng.dao.trench.TrenchPhotographRegisterMapper;
import com.arch.nancheng.dao.trench.TrenchRegisterMapper;
import com.arch.nancheng.dao.trench.TrenchRtkRegisterMapper;
import com.arch.nancheng.dao.trench.TrenchSmallFindRegisterMapper;
import com.arch.nancheng.domain.trench.*;
import com.arch.nancheng.common.enums.AttachmentTypeEnum;
import com.arch.nancheng.manager.TrenchInfoManager;
import com.arch.nancheng.manager.assembles.TrenchInfoManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 探方信息 Manager 实现类
 * <p>
 * 通过注入 dao 层的各 Mapper 完成数据访问，
 * 为上层 service 层提供可复用的业务数据能力。
 * </p>
 */
@Component
public class TrenchInfoManagerImpl implements TrenchInfoManager {

    /**
     * 探方信息 Mapper，由 dao 层提供
     */
    @Autowired
    private TrenchInfoMapper trenchInfoMapper;

    @Autowired
    private TrenchAttachmentMapper trenchAttachmentMapper;

    @Autowired
    private TrenchDrawingRegisterMapper trenchDrawingRegisterMapper;

    @Autowired
    private TrenchPhotographRegisterMapper trenchPhotographRegisterMapper;

    @Autowired
    private TrenchRegisterMapper trenchRegisterMapper;

    @Autowired
    private TrenchRtkRegisterMapper trenchRtkRegisterMapper;

    @Autowired
    private TrenchSmallFindRegisterMapper trenchSmallFindRegisterMapper;

    /**
     * 探方附件对外访问的 URL 前缀（与上传根目录对应，供后续静态资源映射使用）
     */
    @Value("${trench.attachment.url-prefix:/uploads/trench-attachment}")
    private String attachmentUrlPrefix;

    /**
     * 探方附件存储根目录（与上传时保持一致）
     */
    @Value("${trench.attachment.upload-path}")
    private String attachmentUploadPath;

    /**
     * 查询所有探方数据
     *
     * @return 探方信息列表
     */
    @Override
    public List<TrenchInfoVO> selectAll() {
        return trenchInfoMapper.selectAll().stream()
                .map(TrenchInfoManagerAssembles::convertToTrenchInfoVO)
                .collect(Collectors.toList());
    }

    /**
     * 分页查询所有探方数据
     *
     * @param offset 偏移量
     * @param size   每页数量
     * @return 当前页探方信息列表
     */
    @Override
    public List<TrenchInfoVO> selectAllPaged(long offset, long size, List<String> visibleCodes) {
        return trenchInfoMapper.selectAllPaged(offset, size, visibleCodes).stream()
                .map(TrenchInfoManagerAssembles::convertToTrenchInfoVO)
                .collect(Collectors.toList());
    }

    /**
     * 统计未删除探方数据总条数
     *
     * @param leaderCode 负责人编号（非空时仅统计该负责人名下）
     * @return 总记录数
     */
    @Override
    public long countAll(List<String> visibleCodes) {
        return trenchInfoMapper.countAll(visibleCodes);
    }

    /**
     * 分页查询所有探方数据（支持按负责人/探方编号/发掘区号筛选）
     *
     * @param offset     偏移量
     * @param size       每页数量
     * @param userCode   负责人编号（非空时仅查该负责人名下）
     * @param trenchCode 探方编号
     * @param areaCode   发掘区号
     * @return 当前页探方信息列表
     */
    @Override
    public List<TrenchInfoVO> selectAllPaged(long offset, long size, List<String> visibleCodes, String trenchCode, String areaCode, String leaderName, Integer status) {
        return trenchInfoMapper.selectAllPagedFiltered(offset, size, visibleCodes, trenchCode, areaCode, leaderName, status).stream()
                .map(TrenchInfoManagerAssembles::convertToTrenchInfoVO)
                .collect(Collectors.toList());
    }

    /**
     * 统计未删除探方数据总条数（支持按负责人/探方编号/发掘区号筛选）
     *
     * @param userCode   负责人编号
     * @param trenchCode 探方编号
     * @param areaCode   发掘区号
     * @param status     审批状态（可空）
     * @return 总记录数
     */
    @Override
    public long countAll(List<String> visibleCodes, String trenchCode, String areaCode, String leaderName, Integer status) {
        return trenchInfoMapper.countAllFiltered(visibleCodes, trenchCode, areaCode, leaderName, status);
    }

    /**
     * 查询所有符合筛选条件的探方数据（无分页，用于导出）
     *
     * @param trenchCode 探方编号
     * @param areaCode   发掘区号
     * @param userCode   负责人编号（非空时仅查该负责人名下）
     * @return 探方信息列表
     */
    @Override
    public List<TrenchInfoVO> selectFiltered(String trenchCode, String areaCode, String leaderName, List<String> visibleCodes) {
        return trenchInfoMapper.selectFiltered(trenchCode, areaCode, leaderName, visibleCodes).stream()
                .map(TrenchInfoManagerAssembles::convertToTrenchInfoVO)
                .collect(Collectors.toList());
    }

    /**
     * 导出探方数据：根据筛选条件查询全部探方，并逐个聚合完整详情（基本信息 + 各类登记项）。
     *
     * @param trenchCode 探方编号
     * @param areaCode   发掘区号
     * @param userCode   负责人编号（学生角色自动隔离为本人名下）
     * @return 探方详情 VO 列表
     */
    @Override
    public List<TrenchInfoDetailVO> exportData(String trenchCode, String areaCode, String leaderName, List<String> visibleCodes) {
        List<TrenchInfoVO> list = selectFiltered(trenchCode, areaCode, leaderName, visibleCodes);
        List<TrenchInfoDetailVO> result = new ArrayList<>();
        for (TrenchInfoVO vo : list) {
            if (vo == null || vo.getTrenchCode() == null) {
                continue;
            }
            result.add(selectDetailByTrenchCode(vo.getTrenchCode()));
        }
        return result;
    }

    /**
     * 根据探方负责人编号查询探方数据
     *
     * @param leaderCode 探方负责人编号，如 NC_001
     * @return 探方信息列表
     */
    @Override
    public List<TrenchInfoVO> selectByVisibleCodes(List<String> visibleCodes) {
        return trenchInfoMapper.selectByVisibleCodes(visibleCodes).stream()
                .map(TrenchInfoManagerAssembles::convertToTrenchInfoVO)
                .collect(Collectors.toList());
    }

    /**
     * 根据探方编号查询探方完整详情
     * <p>聚合探方基本信息、附件、绘图登记、摄影登记、登记模块、RTK 登记、小件登记等关联信息。</p>
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 探方详情 VO，若探方编号不存在则基本信息为 null
     */
    @Override
    public TrenchInfoDetailVO selectDetailByTrenchCode(String trenchCode) {
        TrenchInfoDetailVO detailVO = new TrenchInfoDetailVO();

        // 探方基本信息
        detailVO.setTrenchInfo(
                TrenchInfoManagerAssembles.convertToTrenchInfoVO(
                        trenchInfoMapper.selectByTrenchCode(trenchCode)));

        // 探方附件信息
        detailVO.setAttachments(
                trenchAttachmentMapper.selectByTrenchCode(trenchCode).stream()
                        .map(TrenchInfoManagerAssembles::convertToTrenchAttachmentVO)
                        .collect(Collectors.toList()));

        // 探方绘图登记信息
        detailVO.setDrawingRegisters(
                trenchDrawingRegisterMapper.selectByTrenchCode(trenchCode).stream()
                        .map(TrenchInfoManagerAssembles::convertToTrenchDrawingRegisterVO)
                        .collect(Collectors.toList()));

        // 探方摄影登记信息
        detailVO.setPhotographRegisters(
                trenchPhotographRegisterMapper.selectByTrenchCode(trenchCode).stream()
                        .map(TrenchInfoManagerAssembles::convertToTrenchPhotographRegisterVO)
                        .collect(Collectors.toList()));

        // 探方登记模块信息
        detailVO.setRegisters(
                trenchRegisterMapper.selectByTrenchCode(trenchCode).stream()
                        .map(TrenchInfoManagerAssembles::convertToTrenchRegisterVO)
                        .collect(Collectors.toList()));

        // 探方 RTK 登记信息
        detailVO.setRtkRegisters(
                trenchRtkRegisterMapper.selectByTrenchCode(trenchCode).stream()
                        .map(TrenchInfoManagerAssembles::convertToTrenchRtkRegisterVO)
                        .collect(Collectors.toList()));

        // 探方小件登记信息
        detailVO.setSmallFindRegisters(
                trenchSmallFindRegisterMapper.selectByTrenchCode(trenchCode).stream()
                        .map(TrenchInfoManagerAssembles::convertToTrenchSmallFindRegisterVO)
                        .collect(Collectors.toList()));

        return detailVO;
    }

    @Override
    public String getLeaderCodeByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return null;
        }
        TrenchInfoDO trenchInfoDO = trenchInfoMapper.selectByTrenchCode(trenchCode);
        return trenchInfoDO == null ? null : trenchInfoDO.getLeaderCode();
    }

    @Override
    public Integer getStatusByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return null;
        }
        TrenchInfoDO trenchInfoDO = trenchInfoMapper.selectByTrenchCode(trenchCode);
        return trenchInfoDO == null ? null : trenchInfoDO.getStatus();
    }

    @Override
    public String getTrenchCodeByChildDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        // 依序在附件表与 5 张登记项表中按主键反查所属探方编号（uuid 主键全局唯一，至多命中其一）
        TrenchAttachmentDO attachmentDO = trenchAttachmentMapper.selectById(dbId);
        if (attachmentDO != null && attachmentDO.getTrenchCode() != null) {
            return attachmentDO.getTrenchCode();
        }
        TrenchRegisterDO registerDO = trenchRegisterMapper.selectById(dbId);
        if (registerDO != null && registerDO.getTrenchCode() != null) {
            return registerDO.getTrenchCode();
        }
        TrenchSmallFindRegisterDO smallFindDO = trenchSmallFindRegisterMapper.selectById(dbId);
        if (smallFindDO != null && smallFindDO.getTrenchCode() != null) {
            return smallFindDO.getTrenchCode();
        }
        TrenchDrawingRegisterDO drawingDO = trenchDrawingRegisterMapper.selectById(dbId);
        if (drawingDO != null && drawingDO.getTrenchCode() != null) {
            return drawingDO.getTrenchCode();
        }
        TrenchPhotographRegisterDO photographDO = trenchPhotographRegisterMapper.selectById(dbId);
        if (photographDO != null && photographDO.getTrenchCode() != null) {
            return photographDO.getTrenchCode();
        }
        TrenchRtkRegisterDO rtkDO = trenchRtkRegisterMapper.selectById(dbId);
        if (rtkDO != null && rtkDO.getTrenchCode() != null) {
            return rtkDO.getTrenchCode();
        }
        return null;
    }

    @Override
    public void saveTrenchAttachment(String trenchCode, Integer fileType, Integer subType, String originalFilename, String storedName) {
        // 3. 组装附件记录并持久化
        TrenchAttachmentDO attachmentDO = new TrenchAttachmentDO();
        attachmentDO.setTrenchCode(trenchCode);
        attachmentDO.setFileType(fileType);
        attachmentDO.setSubType(subType == null ? 0 : subType);
        attachmentDO.setFileName(originalFilename);
        // 文件地址保存对外可访问的相对 URL 路径
        String relativeUrl = buildRelativeUrl(storedName);
        attachmentDO.setFileUrl(relativeUrl);
        LocalDateTime now = LocalDateTime.now();
        attachmentDO.setUploadTime(now);
        Date date = new Date();
        attachmentDO.setCreateTime(date);
        attachmentDO.setUpdateTime(date);
        attachmentDO.setDeleteFlag(false);
        trenchAttachmentMapper.insert(attachmentDO);
    }

    @Override
    public TrenchAttachmentDO getAttachmentById(String dbId) {
        return trenchAttachmentMapper.selectById(dbId);
    }

    @Override
    public void deleteTrenchAttachment(String dbId) {
        // 逻辑删除：将删除标志位置为 1（保留数据，便于审计与恢复）
        UpdateWrapper<TrenchAttachmentDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("DB_ID", dbId).set("DELETE_FLAG", 1);
        trenchAttachmentMapper.update(null, updateWrapper);
    }

    /**
     * 读取探方附件的磁盘文件字节内容
     * <p>从附件记录的 fileUrl（形如 /uploads/trench-attachment/xxx.jpg）中提取存储文件名，
     * 再映射到本地存储根目录读取文件。</p>
     *
     * @param attachmentDO 附件记录（需包含 fileUrl）
     * @return 文件字节内容
     */
    @Override
    public byte[] readAttachmentBytes(TrenchAttachmentDO attachmentDO) {
        if (attachmentDO == null || attachmentDO.getFileUrl() == null || attachmentDO.getFileUrl().trim().isEmpty()) {
            throw new IllegalArgumentException("附件文件地址为空，无法读取文件");
        }
        // 1. 从相对 URL 中提取存储文件名（取最后一段路径）
        String fileUrl = attachmentDO.getFileUrl();
        String storedName = fileUrl;
        int slashIndex = fileUrl.lastIndexOf('/');
        if (slashIndex >= 0) {
            storedName = fileUrl.substring(slashIndex + 1);
        }
        // 2. 映射到本地存储目录并读取文件内容
        Path filePath = Paths.get(attachmentUploadPath).resolve(storedName);
        if (!Files.exists(filePath)) {
            throw new IllegalArgumentException("附件文件不存在：" + storedName);
        }
        try {
            return Files.readAllBytes(filePath);
        } catch (IOException e) {
            throw new RuntimeException("读取探方附件文件失败：" + storedName, e);
        }
    }

    @Override
    public List<TrenchAttachmentDO> selectAllAttachments(String trenchCode, String areaCode, String leaderName, List<String> visibleCodes) {
        return trenchAttachmentMapper.selectAllAttachments(trenchCode, areaCode, leaderName, visibleCodes);
    }

    // ============ 影像资料导出文件夹命名（与前端 square-edit.html 的 mediaFileTypes / photoSubTypes / drawingSubTypes 保持一致） ============
    /** 影像类附件在 ZIP 中的统一父文件夹名（照片/绘图/视频/三维建模都归入其下） */
    private static final String MEDIA_ROOT_NAME = "影像资料";
    /** 影像资料子文件夹名：fileType → 文件夹名（照片/绘图 复用 UI tab 标签；视频/三维建模沿用原类型名） */
    private static final Map<Integer, String> MEDIA_PARENT_NAME = new HashMap<>();
    static {
        MEDIA_PARENT_NAME.put(6, "照片");
        MEDIA_PARENT_NAME.put(7, "绘图");
        MEDIA_PARENT_NAME.put(8, "视频影像资料");
        MEDIA_PARENT_NAME.put(9, "三维建模");
    }
    /** 照片子分类（fileType=6 的 subType → 中文名），与前端 photoSubTypes 一致 */
    private static final Map<Integer, String> PHOTO_SUBTYPE_NAME = new HashMap<>();
    static {
        PHOTO_SUBTYPE_NAME.put(1, "四壁照");
        PHOTO_SUBTYPE_NAME.put(2, "探方层下照");
        PHOTO_SUBTYPE_NAME.put(3, "小件照");
        PHOTO_SUBTYPE_NAME.put(4, "建模照");
        PHOTO_SUBTYPE_NAME.put(5, "室内整理照");
    }
    /** 绘图子分类（fileType=7 的 subType → 中文名），与前端 drawingSubTypes 一致 */
    private static final Map<Integer, String> DRAWING_SUBTYPE_NAME = new HashMap<>();
    static {
        DRAWING_SUBTYPE_NAME.put(1, "电子版");
        DRAWING_SUBTYPE_NAME.put(2, "扫描版");
    }

    /**
     * 从原始文件名中提取扩展名（含点）；缺失或异常时默认返回 ".docx"（统计表均为 Word 文档）。
     *
     * @param fileName 原始文件名（可为 null）
     * @return 形如 ".docx"/".xlsx" 的扩展名后缀
     */
    private static String statsTableExtension(String fileName) {
        if (fileName != null) {
            String name = fileName.trim();
            int dot = name.lastIndexOf('.');
            if (dot > 0 && dot < name.length() - 1) {
                String ext = name.substring(dot).toLowerCase();
                if (ext.matches("\\.[a-z0-9]{1,10}")) {
                    return ext;
                }
            }
        }
        return ".docx";
    }

    /**
     * 计算单个探方附件在 ZIP 中的条目路径。
     * <p>结构：{@code 探方编号 / [影像资料] / 父文件夹 / [子分类] / 文件名}。
     * 影像类（照片6/绘图7/视频8/三维建模9）统一置于"影像资料"文件夹下：
     * 照片、绘图以"照片/绘图"为父文件夹并额外按子分类（四壁照/电子版等）建子文件夹；
     * 视频、三维建模以类型名为父文件夹、无子分类；
     * 其余（发掘记录等文档类型）不使用"影像资料"层级，直接以附件类型中文名为父文件夹。子分类未知时归入"其他"。</p>
     *
     * @param att         附件记录（需含 trenchCode / fileType / subType / fileName / dbId）
     * @param usedEntries 已占用条目名集合（用于文件名冲突去重）
     * @return 去重后的 ZIP 条目名
     */
    private String buildAttachmentEntryName(TrenchAttachmentDO att, Set<String> usedEntries) {
        // 1. 一级目录：探方编号
        String trenchCode = (att.getTrenchCode() == null || att.getTrenchCode().trim().isEmpty())
                ? "未知探方" : att.getTrenchCode().trim();
        // 2. 二级目录（父文件夹）与（可选）三级目录（子分类）
        int fileType = att.getFileType() == null ? 0 : att.getFileType();
        String parent;
        String sub = null;
        boolean hasSub = false;
        boolean isMedia = MEDIA_PARENT_NAME.containsKey(fileType);
        if (isMedia) {
            parent = MEDIA_PARENT_NAME.get(fileType);
            if (fileType == 6) {            // 照片：按 photoSubTypes 建子文件夹
                hasSub = true;
                sub = att.getSubType() == null ? null : PHOTO_SUBTYPE_NAME.get(att.getSubType());
            } else if (fileType == 7) {     // 绘图：按 drawingSubTypes 建子文件夹
                hasSub = true;
                sub = att.getSubType() == null ? null : DRAWING_SUBTYPE_NAME.get(att.getSubType());
            }
        } else {
            AttachmentTypeEnum typeEnum = AttachmentTypeEnum.getByCode(fileType);
            parent = typeEnum != null ? typeEnum.getTypeName() : "其他";
        }
        if (hasSub && sub == null) {
            sub = "其他";
        }
        // 3. 文件名：优先原始文件名，缺失时回退为主键
        String rawName = (att.getFileName() == null || att.getFileName().trim().isEmpty())
                ? (att.getDbId() != null ? att.getDbId() : "file")
                : att.getFileName().trim();
        // 3.1 统计表附件（陶片数量/陶片重量/器物统计表）：重命名为「探方编号+统计表名」，
        //     避免原始文件名携带其他探方/遗迹标识造成误导（如导出 T0101 压缩包内却是 H398xxx.docx）
        if (fileType == AttachmentTypeEnum.POTTERY_COUNT.getCode()
                || fileType == AttachmentTypeEnum.POTTERY_WEIGHT.getCode()
                || fileType == AttachmentTypeEnum.ARTIFACT_STATISTICS.getCode()) {
            rawName = trenchCode + parent + statsTableExtension(att.getFileName());
        }
        StringBuilder path = new StringBuilder(sanitizeZipName(trenchCode));
        // 影像类统一置于"影像资料"文件夹下
        if (isMedia) {
            path.append("/").append(sanitizeZipName(MEDIA_ROOT_NAME));
        }
        path.append("/").append(sanitizeZipName(parent));
        if (hasSub) {
            path.append("/").append(sanitizeZipName(sub));
        }
        path.append("/").append(sanitizeZipName(rawName));
        return uniqueEntryName(usedEntries, path.toString());
    }

    /**
     * 将探方附件按"探方编号 / 父文件夹 / [子分类]"目录写入 ZIP 输出流。
     * <p>影像类条目路径形如 {@code 探方编号/影像资料/照片/四壁照/文件名}（照片、绘图带子分类）或 {@code 探方编号/影像资料/视频影像资料/文件名}（视频、三维建模无子分类）；
     * 其余文档类条目路径形如 {@code 探方编号/发掘记录/文件名}。文件名使用原始文件名（同名冲突时追加序号）。
     * 附件文件从磁盘按 fileUrl 末段解析后流式写入，避免整包加载进内存。磁盘缺失的文件自动跳过。</p>
     *
     * @param attachments 探方附件记录列表
     * @param out         目标输出流（调用方负责 flush/close）
     */
    @Override
    public int writeAttachmentsZip(List<TrenchAttachmentDO> attachments, OutputStream out) {
        if (attachments == null || attachments.isEmpty()) {
            return 0;
        }
        // 记录已使用的条目名，避免同一目录内文件名冲突
        Set<String> usedEntries = new HashSet<>();
        int written = 0;
        ZipOutputStream zos = new ZipOutputStream(out, StandardCharsets.UTF_8);
        try {
            for (TrenchAttachmentDO att : attachments) {
                if (att == null) {
                    continue;
                }
                // 计算 ZIP 条目路径：探方编号 / 父文件夹 / [子分类] / 文件名
                String entryName = buildAttachmentEntryName(att, usedEntries);
                // 4. 解析磁盘文件
                String storedName = att.getFileUrl();
                if (storedName != null) {
                    int slash = storedName.lastIndexOf('/');
                    if (slash >= 0) {
                        storedName = storedName.substring(slash + 1);
                    }
                }
                if (storedName == null || storedName.trim().isEmpty()) {
                    continue;
                }
                Path filePath = Paths.get(attachmentUploadPath).resolve(storedName);
                if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                    // 磁盘文件缺失：跳过该条目，避免产出残缺/损坏的压缩包
                    continue;
                }
                // 5. 写入 ZIP 条目
                zos.putNextEntry(new ZipEntry(entryName));
                try (InputStream in = new BufferedInputStream(Files.newInputStream(filePath))) {
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = in.read(buffer)) != -1) {
                        zos.write(buffer, 0, len);
                    }
                }
                zos.closeEntry();
                written++;
            }
            zos.finish();
            zos.flush();
        } catch (IOException e) {
            throw new RuntimeException("生成探方附件压缩包失败", e);
        }
        return written;
    }

    /**
     * 将探方附件条目追加写入【已打开】的 ZIP 输出流（不创建、不 finish/close ZOS，由调用方控制）。
     * <p>影像类条目路径形如 {@code 探方编号/影像资料/照片/四壁照/文件名}（照片、绘图带子分类）或 {@code 探方编号/影像资料/视频影像资料/文件名}（视频、三维建模无子分类）；
     * 其余文档类条目路径形如 {@code 探方编号/发掘记录/文件名}。文件名使用原始文件名（同名冲突时追加序号）。
     * 附件文件从磁盘按 fileUrl 末段解析后流式写入；磁盘缺失的文件自动跳过。</p>
     *
     * @param attachments 探方附件记录列表
     * @param zos         已打开的 ZipOutputStream
     * @param usedEntries 已占用条目名集合（共享，用于文件名冲突去重）
     * @return 实际成功写入 ZIP 的附件条目数（磁盘缺失被跳过的条目不计入）
     */
    @Override
    public int appendTrenchAttachmentEntries(List<TrenchAttachmentDO> attachments, ZipOutputStream zos, Set<String> usedEntries) {
        if (attachments == null || attachments.isEmpty()) {
            return 0;
        }
        int written = 0;
        try {
            for (TrenchAttachmentDO att : attachments) {
                if (att == null) {
                    continue;
                }
                // 计算 ZIP 条目路径：探方编号 / 父文件夹 / [子分类] / 文件名
                String entryName = buildAttachmentEntryName(att, usedEntries);
                // 4. 解析磁盘文件
                String storedName = att.getFileUrl();
                if (storedName != null) {
                    int slash = storedName.lastIndexOf('/');
                    if (slash >= 0) {
                        storedName = storedName.substring(slash + 1);
                    }
                }
                if (storedName == null || storedName.trim().isEmpty()) {
                    continue;
                }
                Path filePath = Paths.get(attachmentUploadPath).resolve(storedName);
                if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                    // 磁盘文件缺失：跳过该条目，避免产出残缺/损坏的压缩包
                    continue;
                }
                // 5. 写入 ZIP 条目
                zos.putNextEntry(new ZipEntry(entryName));
                try (InputStream in = new BufferedInputStream(Files.newInputStream(filePath))) {
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = in.read(buffer)) != -1) {
                        zos.write(buffer, 0, len);
                    }
                }
                zos.closeEntry();
                written++;
            }
        } catch (IOException e) {
            throw new RuntimeException("生成探方附件压缩包失败", e);
        }
        return written;
    }

    /**
     * 行式登记模块（9 个）名称，按前端 square-edit.html 的 modules 顺序，不含 4 个文档型统计表模块。
     */
    private static final String[] REG_MODULE_NAMES = {
            "小件登记", "陶片、石块登记", "人骨登记", "兽骨登记", "土样、植硅石登记",
            "炭样登记", "绘图登记", "摄影登记", "RTK数据"
    };

    /**
     * 组合导出旧回退逻辑：将行式登记模块（9 个）按探方生成 SpreadsheetML Excel，写入 {@code 探方编号/登记模块/模块名.xls}。
     * <p>仅对存在数据的模块生成文件，避免产出大量空表。数据口径与前端「导出数据项」一致：
     * 小件/绘图/摄影/RTK 取各自独立列表；陶片石块(1,2)/人骨(3)/兽骨(4)/土样植硅石(5,7)/炭样(6) 从通用登记按 regType 过滤。</p>
     *
     * @param details     探方详情列表（含各登记数据）
     * @param zos         已打开的 ZipOutputStream
     * @param usedEntries 已占用条目名集合（共享去重）
     * @return 实际写入的登记模块 Excel 文件数（非附件，不计入附件 skipped 统计）
     */
    private int appendRegisterModuleEntries(List<TrenchInfoDetailVO> details, ZipOutputStream zos, Set<String> usedEntries)
            throws IOException {
        if (details == null || details.isEmpty()) {
            return 0;
        }
        int written = 0;
        for (TrenchInfoDetailVO d : details) {
            if (d == null) {
                continue;
            }
            TrenchInfoVO t = d.getTrenchInfo();
            String tc = (t != null && t.getTrenchCode() != null && !t.getTrenchCode().trim().isEmpty())
                    ? t.getTrenchCode().trim() : "未知探方";
            for (String module : REG_MODULE_NAMES) {
                List<String[]> rows = buildRegisterModuleRows(d, module);
                if (rows.isEmpty()) {
                    continue;
                }
                String[] headers = regModuleHeaders(module);
                String xml = buildSingleSheetExcel(module, headers, rows);
                String entryName = uniqueEntryName(usedEntries,
                        sanitizeZipName(tc) + "/登记模块/" + sanitizeZipName(module) + ".xls");
                zos.putNextEntry(new ZipEntry(entryName));
                zos.write(xml.getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
                written++;
            }
        }
        return written;
    }

    /**
     * 生成单个登记模块的数据行（列顺序与 {@link #regModuleHeaders(String)} 一一对应）。
     */
    private List<String[]> buildRegisterModuleRows(TrenchInfoDetailVO d, String module) {
        List<String[]> rows = new ArrayList<>();
        switch (module) {
            case "小件登记": {
                if (d.getSmallFindRegisters() != null) {
                    for (TrenchSmallFindRegisterVO r : d.getSmallFindRegisters()) {
                        rows.add(new String[]{
                                val(r.getFindCode()), val(r.getArtifactName()),
                                TEXTURE_MAP.getOrDefault(r.getTexture(), val(r.getTexture())),
                                val(r.getQuantity()), val(r.getRtkCode()),
                                val(r.getCoordWest()), val(r.getCoordSouth()), val(r.getCoordDepth()),
                                val(r.getRecordDate()), val(r.getRemark())
                        });
                    }
                }
                break;
            }
            case "陶片、石块登记": {
                rows.addAll(regModuleRows(d.getRegisters(), new int[]{1, 2},
                        new String[]{"regCode", "sampleUnit", "sampleName", "quantity", "collector", "startDate", "endDate", "remark"}));
                break;
            }
            case "人骨登记": {
                rows.addAll(regModuleRows(d.getRegisters(), new int[]{3},
                        new String[]{"regCode", "sampleUnit", "quantity", "collector", "startDate", "remark"}));
                break;
            }
            case "兽骨登记": {
                rows.addAll(regModuleRows(d.getRegisters(), new int[]{4},
                        new String[]{"regCode", "sampleUnit", "quantity", "collector", "startDate", "endDate", "remark"}));
                break;
            }
            case "土样、植硅石登记": {
                rows.addAll(regModuleRows(d.getRegisters(), new int[]{5, 7},
                        new String[]{"regCode", "sampleUnit", "sampleName", "quantity", "collector", "startDate", "remark"}));
                break;
            }
            case "炭样登记": {
                rows.addAll(regModuleRows(d.getRegisters(), new int[]{6},
                        new String[]{"regCode", "sampleUnit", "sampleName", "quantity", "collector", "startDate", "remark"}));
                break;
            }
            case "绘图登记": {
                if (d.getDrawingRegisters() != null) {
                    for (TrenchDrawingRegisterVO r : d.getDrawingRegisters()) {
                        rows.add(new String[]{
                                val(r.getDrawingType()), val(r.getDrawingCode()), val(r.getDrawingName()),
                                val(r.getScale()), val(r.getDrawingTime()), val(r.getDrawingMethod()),
                                val(r.getDraftsman()), val(r.getRemark())
                        });
                    }
                }
                break;
            }
            case "摄影登记": {
                if (d.getPhotographRegisters() != null) {
                    for (TrenchPhotographRegisterVO r : d.getPhotographRegisters()) {
                        rows.add(new String[]{
                                val(r.getPhotoContent()), val(r.getCameraType()), val(r.getPhotoCode()),
                                val(r.getPhotoDir()), val(r.getWeather()), val(r.getShootTime()),
                                val(r.getPhotographer()), val(r.getRemark())
                        });
                    }
                }
                break;
            }
            case "RTK数据": {
                if (d.getRtkRegisters() != null) {
                    for (TrenchRtkRegisterVO r : d.getRtkRegisters()) {
                        rows.add(new String[]{
                                val(r.getRelatedCode()), val(r.getOpenLayer()), val(r.getCoord()),
                                val(r.getPointName()), val(r.getRecordTime()), val(r.getRemark())
                        });
                    }
                }
                break;
            }
            default:
                break;
        }
        return rows;
    }

    /**
     * 从通用登记列表按 regType 过滤并抽取指定字段（供陶片石块/人骨/兽骨/土样植硅石/炭样模块复用）。
     */
    private List<String[]> regModuleRows(List<TrenchRegisterVO> registers, int[] regTypes, String[] fields) {
        List<String[]> rows = new ArrayList<>();
        if (registers == null) {
            return rows;
        }
        for (TrenchRegisterVO r : registers) {
            if (r == null || r.getRegType() == null) {
                continue;
            }
            boolean matched = false;
            for (int type : regTypes) {
                if (r.getRegType() == type) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                continue;
            }
            String[] row = new String[fields.length];
            for (int i = 0; i < fields.length; i++) {
                row[i] = regFieldValue(r, fields[i]);
            }
            rows.add(row);
        }
        return rows;
    }

    private String regFieldValue(TrenchRegisterVO r, String field) {
        switch (field) {
            case "regCode": return val(r.getRegCode());
            case "sampleUnit": return val(r.getSampleUnit());
            case "sampleName": return val(r.getSampleName());
            case "quantity": return val(r.getQuantity());
            case "collector": return val(r.getCollector());
            case "startDate": return val(r.getStartDate());
            case "endDate": return val(r.getEndDate());
            case "remark": return val(r.getRemark());
            default: return "";
        }
    }

    /**
     * 登记模块表头（与前端 square-edit.html 的 headers 去掉「序号/操作」后一致）。
     */
    private String[] regModuleHeaders(String module) {
        switch (module) {
            case "小件登记":
                return new String[]{"出土编号", "器物名称", "质地", "数量", "RTK", "坐标西(米)", "坐标南(米)", "坐标深(米)", "日期", "备注"};
            case "陶片、石块登记":
                return new String[]{"编号", "出土单位（位置）", "名称", "数量", "采集者", "起始时间", "结束时间", "备注"};
            case "人骨登记":
                return new String[]{"编号", "取样单位（位置）", "数量", "采集者", "日期", "备注"};
            case "兽骨登记":
                return new String[]{"编号", "取样单位（位置）", "数量", "采集者", "起始时间", "结束时间", "备注"};
            case "土样、植硅石登记":
                return new String[]{"编号", "取样单位（位置）", "名称", "数量", "采集者", "日期", "备注"};
            case "炭样登记":
                return new String[]{"编号", "取样单位（位置）", "样本名称", "数量", "采集者", "日期", "备注"};
            case "绘图登记":
                return new String[]{"类型", "绘图号", "图名", "比例", "绘图时间", "绘图方式", "绘图人", "备注"};
            case "摄影登记":
                return new String[]{"拍摄内容", "相机类型", "摄影号", "拍摄方向", "天气", "时间", "摄影者", "备注"};
            case "RTK数据":
                return new String[]{"遗迹号/小件号", "开口层位", "坐标", "名称/修改点位信息", "时间", "备注"};
            default:
                return new String[0];
        }
    }

    /**
     * 生成只含一个 Worksheet 的 SpreadsheetML Excel（供登记模块单独导出使用）。
     */
    private String buildSingleSheetExcel(String sheetName, String[] headers, List<String[]> rows) {
        String sheets = sheetXml(sheetName, headers, rows);
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?mso-application progid=\"Excel.Sheet\"?>\n"
                + "<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">"
                + sheets + "</Workbook>";
    }

    /**
     * 组合导出时，将统计表文档（探方附件 fileType=2~5：发掘出土器物登记表/陶片数量统计表/陶片重量统计表/器型统计表）
     * 写入 {@code 探方编号/统计表/原始文件名}。磁盘缺失的附件自动跳过。
     *
     * @return 实际成功写入的统计表附件数
     */
    private int appendStatDocEntries(List<TrenchAttachmentDO> attachments, ZipOutputStream zos, Set<String> usedEntries)
            throws IOException {
        if (attachments == null || attachments.isEmpty()) {
            return 0;
        }
        int written = 0;
        for (TrenchAttachmentDO att : attachments) {
            if (att == null || att.getFileType() == null) {
                continue;
            }
            int fileType = att.getFileType();
            if (fileType < 2 || fileType > 5) {
                continue;
            }
            String storedName = att.getFileUrl();
            if (storedName != null) {
                int slash = storedName.lastIndexOf('/');
                if (slash >= 0) {
                    storedName = storedName.substring(slash + 1);
                }
            }
            if (storedName == null || storedName.trim().isEmpty()) {
                continue;
            }
            Path filePath = Paths.get(attachmentUploadPath).resolve(storedName);
            if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                continue;
            }
            String tc = (att.getTrenchCode() == null || att.getTrenchCode().trim().isEmpty())
                    ? "未知探方" : att.getTrenchCode().trim();
            String rawName = (att.getFileName() == null || att.getFileName().trim().isEmpty())
                    ? (att.getDbId() != null ? att.getDbId() : "file") : att.getFileName().trim();
            String entryName = uniqueEntryName(usedEntries,
                    sanitizeZipName(tc) + "/统计表/" + sanitizeZipName(rawName));
            zos.putNextEntry(new ZipEntry(entryName));
            try (InputStream in = new BufferedInputStream(Files.newInputStream(filePath))) {
                byte[] buffer = new byte[8192];
                int len;
                while ((len = in.read(buffer)) != -1) {
                    zos.write(buffer, 0, len);
                }
            }
            zos.closeEntry();
            written++;
        }
        return written;
    }

    /**
     * 组合导出：将探方基本信息 Excel（多 sheet）、每个探方的登记模块 Word 文档/统计表文档、以及各探方附件打包为单个 ZIP。
     * <p>ZIP 结构：
     * <pre>
     * 探方数据_YYYYMMDD.xls                        顶层汇总表
     * 探方编号/登记模块/探方编号+登记表名.docx      该探方各登记项 Word 文档（与页面「下载Word登记表」一致，含砖瓦登记；仅有数据者）
     * 探方编号/统计表/统计表名.docx                该探方统计表 Word 文档（仅有数据者）
     * 探方编号/影像资料/照片/[子分类]/文件名        照片(ft=6)、绘图(ft=7)、视频(ft=8)、三维建模(ft=9)
     * 探方编号/父文件夹/[子分类]/文件名             其余文档附件（发掘记录等）
     * </pre>
     *
     * @param details     探方详情 VO 列表（用于生成顶层 Excel，可为空）
     * @param attachments 附件记录列表（可为空）
     * @param out         目标输出流（调用方负责 flush/close）
     * @return 实际成功写入 ZIP 的附件条目数（登记模块 Word 文档与顶层 Excel 不计入；磁盘缺失被跳过的条目不计入）
     */
    @Override
    public int exportCombinedZip(List<TrenchInfoDetailVO> details, List<TrenchAttachmentDO> attachments, OutputStream out) {
        return exportCombinedZip(details, attachments, null, out);
    }

    @Override
    public int exportCombinedZip(List<TrenchInfoDetailVO> details, List<TrenchAttachmentDO> attachments,
                                 Map<String, byte[]> dynamicDocs, OutputStream out) {
        Set<String> usedEntries = new HashSet<>();
        ZipOutputStream zos = new ZipOutputStream(out, StandardCharsets.UTF_8);
        try {
            // 1. 顶层：探方基本信息 Excel（始终生成，至少含表头，沿用原"导出"按钮的文件名）
            String dateStr = new SimpleDateFormat("yyyyMMdd").format(new Date());
            String excelEntry = uniqueEntryName(usedEntries, "探方数据_" + dateStr + ".xls");
            zos.putNextEntry(new ZipEntry(excelEntry));
            zos.write(buildTrenchExcelXml(details).getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            // 2. 动态生成的文档（service 层按最新数据生成）：
            //    登记模块 Word 登记表（探方编号/登记模块/探方编号+表名.docx，含砖瓦登记）
            //    + 统计表 Word 文档（探方编号/统计表/...）
            int statWritten;
            if (dynamicDocs != null && !dynamicDocs.isEmpty()) {
                statWritten = writeGeneratedStatDocs(dynamicDocs, zos, usedEntries);
            } else {
                // 兼容旧调用：无动态文档时沿用登记模块 Excel + 上传的原始统计表附件
                appendRegisterModuleEntries(details, zos, usedEntries);
                statWritten = appendStatDocEntries(attachments, zos, usedEntries);
            }
            // 4. 其余附件（排除已归入"统计表"的 ft=2~5，避免重复）
            List<TrenchAttachmentDO> otherAttachments = new ArrayList<>();
            if (attachments != null) {
                for (TrenchAttachmentDO att : attachments) {
                    if (att == null || att.getFileType() == null) {
                        continue;
                    }
                    int ft = att.getFileType();
                    if (ft >= 2 && ft <= 5) {
                        continue;
                    }
                    otherAttachments.add(att);
                }
            }
            int otherWritten = appendTrenchAttachmentEntries(otherAttachments, zos, usedEntries);
            zos.finish();
            zos.flush();
            return statWritten + otherWritten;
        } catch (IOException e) {
            throw new RuntimeException("生成探方组合导出压缩包失败", e);
        }
    }

    /**
     * 将 service 层动态生成的文档（登记模块 Word 文档 + 统计表 Word 文档）写入 ZIP（entryName 已含完整相对路径）。
     *
     * @param statDocs    entryName -> 文件字节
     * @param zos         已打开的 ZipOutputStream
     * @param usedEntries 已占用条目名集合（共享去重）
     * @return 写入条目数
     */
    private int writeGeneratedStatDocs(Map<String, byte[]> statDocs, ZipOutputStream zos, Set<String> usedEntries)
            throws IOException {
        int written = 0;
        for (Map.Entry<String, byte[]> e : statDocs.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) {
                continue;
            }
            String entryName = uniqueEntryName(usedEntries, e.getKey());
            zos.putNextEntry(new ZipEntry(entryName));
            zos.write(e.getValue());
            zos.closeEntry();
            written++;
        }
        return written;
    }

    /**
     * 登记类型编码 → 中文名（与前端 REG_TYPE_MAP 保持一致）
     */
    private static final Map<Integer, String> REG_TYPE_MAP = new HashMap<>();
    /**
     * 质地编码 → 中文名（与前端 TEXTURE_MAP 保持一致）
     */
    private static final Map<Integer, String> TEXTURE_MAP = new HashMap<>();
    static {
        REG_TYPE_MAP.put(1, "陶片"); REG_TYPE_MAP.put(2, "石块"); REG_TYPE_MAP.put(3, "人骨");
        REG_TYPE_MAP.put(4, "兽骨"); REG_TYPE_MAP.put(5, "土样"); REG_TYPE_MAP.put(6, "炭粒"); REG_TYPE_MAP.put(7, "植硅石");
        TEXTURE_MAP.put(0, "石");TEXTURE_MAP.put(1, "骨");TEXTURE_MAP.put(2, "陶");TEXTURE_MAP.put(3, "铜");
        TEXTURE_MAP.put(4, "铁");TEXTURE_MAP.put(5, "砖");TEXTURE_MAP.put(6, "瓦");TEXTURE_MAP.put(7, "蚌");
        TEXTURE_MAP.put(8, "角");TEXTURE_MAP.put(9, "牙");
    }

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 将任意值转为 Excel 单元格显示文本：布尔→是/否；LocalDate→yyyy-MM-dd；
     * LocalDateTime→yyyy-MM-dd HH:mm:ss；其余→toString（null→空串）。
     */
    private static String val(Object v) {
        if (v == null) {
            return "";
        }
        if (v instanceof Boolean) {
            return (Boolean) v ? "是" : "否";
        }
        if (v instanceof LocalDate) {
            return ((LocalDate) v).format(DATE_FMT);
        }
        if (v instanceof LocalDateTime) {
            return ((LocalDateTime) v).format(DATETIME_FMT);
        }
        return v.toString();
    }

    /**
     * 根据探方详情 VO 列表生成探方基本信息 Excel（SpreadsheetML XML）。
     * <p>共 10 个 Sheet，顺序与探方编辑页「登记模块」一致：
     * 探方基本信息 / 小件登记 / 陶片、石块登记 / 人骨登记 / 兽骨登记 /
     * 土样、植硅石登记 / 炭样登记 / 绘图登记 / 摄影登记 / RTK数据。</p>
     * <p>登记类 Sheet 按前端模块的 regType 归并（陶片石块=1/2、人骨=3、兽骨=4、
     * 土样植硅石=5/7、炭样=6），列结构与页面模块的表头一一对应，
     * 各 Sheet 首列统一为「探方编号」（合并导出含多个探方）。</p>
     *
     * @param details 探方详情 VO 列表（可为空）
     * @return Excel XML 字符串（UTF-8）
     */
    private String buildTrenchExcelXml(List<TrenchInfoDetailVO> details) {
        final String[] basicHeaders = {"探方编号", "发掘区号", "探方负责人姓名", "年度", "发掘经过"};
        // 陶片、石块登记（regType 1/2）：含类别列与起止时间
        final String[] potHeaders = {"探方编号", "类别", "编号", "出土单位（位置）", "名称", "数量", "采集者", "起始时间", "结束时间", "备注"};
        // 人骨登记（regType 3）：仅单个日期
        final String[] humanHeaders = {"探方编号", "编号", "取样单位（位置）", "数量", "采集者", "日期", "备注"};
        // 兽骨登记（regType 4）：起始/结束时间两列
        final String[] animalHeaders = {"探方编号", "编号", "取样单位（位置）", "数量", "采集者", "起始时间", "结束时间", "备注"};
        // 土样、植硅石登记（regType 5/7）：含类别列与单个日期
        final String[] soilHeaders = {"探方编号", "类别", "编号", "取样单位（位置）", "名称", "数量", "采集者", "日期", "备注"};
        // 炭样登记（regType 6）：样本名称 + 单个日期
        final String[] charHeaders = {"探方编号", "编号", "取样单位（位置）", "样本名称", "数量", "采集者", "日期", "备注"};
        final String[] drawHeaders = {"探方编号", "类型", "绘图号", "图名", "比例", "绘图时间", "绘图方式", "绘图人", "备注"};
        final String[] photoHeaders = {"探方编号", "类型", "拍摄内容", "相机类型", "摄影号", "摄影方向", "天气", "拍摄时间", "拍摄者", "备注"};
        final String[] rtkHeaders = {"探方编号", "遗迹号/小件号", "开口层位", "坐标", "点位名称", "是否修改点位", "是否二次打点", "是否补充点位", "记录时间", "备注"};

        List<String[]> basicRows = new ArrayList<>();
        List<String[]> potRows = new ArrayList<>();
        List<String[]> humanRows = new ArrayList<>();
        List<String[]> animalRows = new ArrayList<>();
        List<String[]> soilRows = new ArrayList<>();
        List<String[]> charRows = new ArrayList<>();
        List<String[]> smallRows = new ArrayList<>();
        List<String[]> drawRows = new ArrayList<>();
        List<String[]> photoRows = new ArrayList<>();
        List<String[]> rtkRows = new ArrayList<>();

        if (details != null) {
            for (TrenchInfoDetailVO d : details) {
                TrenchInfoVO t = d.getTrenchInfo();
                String tc = (t != null && t.getTrenchCode() != null) ? t.getTrenchCode() : "";
                // Sheet1 探方基本信息
                basicRows.add(new String[]{
                        val(t == null ? "" : t.getTrenchCode()),
                        val(t == null ? "" : t.getAreaCode()),
                        val(t == null ? "" : t.getLeaderName()),
                        val(t == null ? null : t.getYear()),
                        val(t == null ? "" : t.getExcaProcess())
                });
                // 登记类 Sheet：按前端登记模块拆分（regType 1/2→陶片石块，3→人骨，4→兽骨，5/7→土样植硅石，6→炭样）
                if (d.getRegisters() != null) {
                    for (TrenchRegisterVO r : d.getRegisters()) {
                        Integer rt = r.getRegType();
                        if (rt == null) {
                            continue;
                        }
                        if (rt == 1 || rt == 2) {
                            // 陶片、石块登记：编号/出土单位（位置）/名称/数量/采集者/起始时间/结束时间/备注
                            potRows.add(new String[]{
                                    tc,
                                    REG_TYPE_MAP.getOrDefault(rt, val(rt)),
                                    val(r.getRegCode()), val(r.getSampleUnit()), val(r.getSampleName()),
                                    val(r.getQuantity()), val(r.getCollector()),
                                    val(r.getStartDate()), val(r.getEndDate()), val(r.getRemark())
                            });
                        } else if (rt == 3) {
                            // 人骨登记：编号/取样单位（位置）/数量/采集者/日期/备注（结束时间在页面亦不展示）
                            humanRows.add(new String[]{
                                    tc,
                                    val(r.getRegCode()), val(r.getSampleUnit()),
                                    val(r.getQuantity()), val(r.getCollector()), val(r.getStartDate()), val(r.getRemark())
                            });
                        } else if (rt == 4) {
                            // 兽骨登记：编号/取样单位（位置）/数量/采集者/起始时间/结束时间/备注
                            animalRows.add(new String[]{
                                    tc,
                                    val(r.getRegCode()), val(r.getSampleUnit()),
                                    val(r.getQuantity()), val(r.getCollector()),
                                    val(r.getStartDate()), val(r.getEndDate()), val(r.getRemark())
                            });
                        } else if (rt == 5 || rt == 7) {
                            // 土样、植硅石登记：类别/编号/取样单位（位置）/名称/数量/采集者/日期/备注
                            soilRows.add(new String[]{
                                    tc,
                                    REG_TYPE_MAP.getOrDefault(rt, val(rt)),
                                    val(r.getRegCode()), val(r.getSampleUnit()), val(r.getSampleName()),
                                    val(r.getQuantity()), val(r.getCollector()), val(r.getStartDate()), val(r.getRemark())
                            });
                        } else if (rt == 6) {
                            // 炭样登记：编号/取样单位（位置）/样本名称/数量/采集者/日期/备注
                            charRows.add(new String[]{
                                    tc,
                                    val(r.getRegCode()), val(r.getSampleUnit()), val(r.getSampleName()),
                                    val(r.getQuantity()), val(r.getCollector()), val(r.getStartDate()), val(r.getRemark())
                            });
                        }
                    }
                }
                // Sheet3 小件登记
                if (d.getSmallFindRegisters() != null) {
                    for (TrenchSmallFindRegisterVO r : d.getSmallFindRegisters()) {
                        smallRows.add(new String[]{
                                tc,
                                val(r.getFindCode()), val(r.getArtifactName()),
                                TEXTURE_MAP.getOrDefault(r.getTexture(), val(r.getTexture())),
                                val(r.getQuantity()), val(r.getRtkCode()),
                                val(r.getCoordWest()), val(r.getCoordSouth()), val(r.getCoordDepth()),
                                val(r.getRecordDate()), val(r.getRemark())
                        });
                    }
                }
                // Sheet4 绘图登记
                if (d.getDrawingRegisters() != null) {
                    for (TrenchDrawingRegisterVO r : d.getDrawingRegisters()) {
                        drawRows.add(new String[]{
                                tc,
                                val(r.getDrawingType()),
                                val(r.getDrawingCode()), val(r.getDrawingName()), val(r.getScale()),
                                val(r.getDrawingTime()), val(r.getDrawingMethod()), val(r.getDraftsman()), val(r.getRemark())
                        });
                    }
                }
                // Sheet5 摄影登记
                if (d.getPhotographRegisters() != null) {
                    for (TrenchPhotographRegisterVO r : d.getPhotographRegisters()) {
                        photoRows.add(new String[]{
                                tc,
                                val(r.getPhotoType()),
                                val(r.getPhotoContent()), val(r.getCameraType()), val(r.getPhotoCode()),
                                val(r.getPhotoDir()), val(r.getWeather()), val(r.getShootTime()), val(r.getPhotographer()), val(r.getRemark())
                        });
                    }
                }
                // Sheet6 RTK 数据
                if (d.getRtkRegisters() != null) {
                    for (TrenchRtkRegisterVO r : d.getRtkRegisters()) {
                        rtkRows.add(new String[]{
                                tc,
                                val(r.getRelatedCode()), val(r.getOpenLayer()), val(r.getCoord()), val(r.getPointName()),
                                val(r.getModifyPointFlag()), val(r.getSecondPointFlag()), val(r.getSuppPointFlag()),
                                val(r.getRecordTime()), val(r.getRemark())
                        });
                    }
                }
            }
        }

        String sheets = sheetXml("探方基本信息", basicHeaders, basicRows)
                + sheetXmlSmall(smallRows)
                + sheetXml("陶片、石块登记", potHeaders, potRows)
                + sheetXml("人骨登记", humanHeaders, humanRows)
                + sheetXml("兽骨登记", animalHeaders, animalRows)
                + sheetXml("土样、植硅石登记", soilHeaders, soilRows)
                + sheetXml("炭样登记", charHeaders, charRows)
                + sheetXml("绘图登记", drawHeaders, drawRows)
                + sheetXml("摄影登记", photoHeaders, photoRows)
                + sheetXml("RTK数据", rtkHeaders, rtkRows);

        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?mso-application progid=\"Excel.Sheet\"?>\n"
                + "<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">"
                + sheets + "</Workbook>";
    }

    /**
     * 生成单个 Worksheet XML（表头 + 数据行）。
     */
    private String sheetXml(String name, String[] headers, List<String[]> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("<Row>");
        for (String h : headers) {
            sb.append(xmlCell(h));
        }
        sb.append("</Row>");
        if (rows != null) {
            for (String[] r : rows) {
                sb.append("<Row>");
                for (String c : r) {
                    sb.append(xmlCell(c));
                }
                sb.append("</Row>");
            }
        }
        return "<Worksheet ss:Name=\"" + xmlEscape(name) + "\"><Table>" + sb + "</Table></Worksheet>";
    }

    /**
     * 生成单个 Excel 单元格 XML（数值自动判定为 Number 类型，其余为 String，并对特殊字符转义）。
     */
    private static String xmlCell(String v) {
        return xmlCell(v, 0, 0, 0);
    }

    /**
     * 生成单个 Excel 单元格 XML，支持横向/纵向合并（ss:MergeAcross / ss:MergeDown）。
     *
     * @param v           单元格文本
     * @param mergeAcross 向右合并的额外列数（0 表示不横向合并）
     * @param mergeDown   向下合并的额外行数（0 表示不纵向合并）
     */
    private static String xmlCell(String v, int mergeAcross, int mergeDown) {
        return xmlCell(v, 0, mergeAcross, mergeDown);
    }

    /**
     * 生成单个 Excel 单元格 XML，支持指定列位置（ss:Index）、横向/纵向合并。
     * <p>第二行表头（如小件登记的\"西/南/深\"）必须显式用 {@code index} 定位列号，
     * 否则 Excel 会将其顺序排在已纵向合并（MergeDown=1）覆盖的列上而导致内容丢失。</p>
     *
     * @param v           单元格文本
     * @param index       单元格所在列号（1 起；0 表示按当前顺序自动续列）
     * @param mergeAcross 向右合并的额外列数（0 表示不横向合并）
     * @param mergeDown   向下合并的额外行数（0 表示不纵向合并）
     */
    private static String xmlCell(String v, int index, int mergeAcross, int mergeDown) {
        String s = (v == null) ? "" : v;
        StringBuilder attrs = new StringBuilder();
        if (index > 0) {
            attrs.append(" ss:Index=\"").append(index).append("\"");
        }
        if (mergeAcross > 0) {
            attrs.append(" ss:MergeAcross=\"").append(mergeAcross).append("\"");
        }
        if (mergeDown > 0) {
            attrs.append(" ss:MergeDown=\"").append(mergeDown).append("\"");
        }
        boolean isNum = !s.isEmpty() && s.matches("-?\\d+(\\.\\d+)?");
        return "<Cell" + attrs + "><Data ss:Type=\"" + (isNum ? "Number" : "String") + "\">" + xmlEscape(s) + "</Data></Cell>";
    }

    /**
     * 生成小件登记 Worksheet XML：两行表头，其中"坐标(米)"横向跨三列（MergeAcross=2），
     * 其下方依次为"西 / 南 / 深"三个子列；普通列头（探方编号、出土编号等）纵向跨两行以保持对齐。
     * 数据行仍按 西/南/深 三列分别落位（coordWest / coordSouth / coordDepth）。
     */
    private String sheetXmlSmall(List<String[]> rows) {
        StringBuilder sb = new StringBuilder();
        // 第一行表头：普通列纵向合并两行；"坐标(米)"横向合并三列（覆盖其下的 西/南/深 三列）
        sb.append("<Row>");
        sb.append(xmlCell("探方编号", 0, 1));
        sb.append(xmlCell("出土编号", 0, 1));
        sb.append(xmlCell("器物名称", 0, 1));
        sb.append(xmlCell("质地", 0, 1));
        sb.append(xmlCell("数量", 0, 1));
        sb.append(xmlCell("RTK点位编号", 0, 1));
        sb.append(xmlCell("坐标(米)", 2, 0));
        sb.append(xmlCell("日期", 0, 1));
        sb.append(xmlCell("备注", 0, 1));
        sb.append("</Row>");
        // 第二行表头：仅"坐标(米)"分组下的子列 西/南/深。
        // 必须用 ss:Index 显式定位到列 7/8/9，因为前 6 列与第 10/11 列已被第一行的纵向合并（MergeDown=1）覆盖，
        // 若顺序排布会被 Excel 误放到被合并列而丢失。
        sb.append("<Row>");
        sb.append(xmlCell("西", 7, 0, 0));
        sb.append(xmlCell("南", 8, 0, 0));
        sb.append(xmlCell("深", 9, 0, 0));
        sb.append("</Row>");
        if (rows != null) {
            for (String[] r : rows) {
                sb.append("<Row>");
                for (String c : r) {
                    sb.append(xmlCell(c));
                }
                sb.append("</Row>");
            }
        }
        return "<Worksheet ss:Name=\"小件登记\"><Table>" + sb + "</Table></Worksheet>";
    }

    /**
     * 对文本做 XML 特殊字符转义，避免生成的 Excel XML 非法。
     */
    private static String xmlEscape(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    /**
     * 清理文件名中的非法字符（路径分隔符、Windows 保留字符等），并避免以 "." 开头造成隐藏文件。
     */
    private String sanitizeZipName(String name) {
        if (name == null) {
            return "file";
        }
        String cleaned = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (cleaned.isEmpty()) {
            return "file";
        }
        // 避免以 "." 开头
        while (cleaned.startsWith(".")) {
            cleaned = cleaned.substring(1);
        }
        return cleaned.isEmpty() ? "file" : cleaned;
    }

    /**
     * 保证 ZIP 条目名在压缩包内唯一：若已存在，则在末段文件名后追加 "_序号"。
     */
    private String uniqueEntryName(Set<String> used, String entryName) {
        if (used.add(entryName)) {
            return entryName;
        }
        int dot = entryName.lastIndexOf('.');
        String base = dot > 0 ? entryName.substring(0, dot) : entryName;
        String ext = dot > 0 ? entryName.substring(dot) : "";
        int idx = 1;
        String candidate;
        do {
            candidate = base + "_" + idx + ext;
            idx++;
        } while (!used.add(candidate));
        return candidate;
    }

    /**
     * 保存探方登记项数据
     * <p>补充审计字段后调用 MyBatis-Plus 的 insert 落库，主键由 ASSIGN_UUID 策略生成。</p>
     *
     * @param registerVO 探方登记项数据对象
     * @return 落库后的探方登记项 DO（含生成的主键 dbId）
     */
    @Override
    public void saveTrenchRegister(TrenchRegisterRequestVO registerVO) {
        // 将入参 VO 转换为 DO，再补充审计字段后落库
        TrenchRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchRegisterDO(registerVO);
        Date now = new Date();
        registerDO.setCreateTime(now);
        registerDO.setUpdateTime(now);
        registerDO.setDeleteFlag(false);
        // 登记序号：优先采用前端传入值；未传（null）时，按 探方编号 + 登记类型（regType）统计未删除条数 +1，连续流水（不按天重置、删除不重排）
        if (registerVO.getSeqNo() != null) {
            registerDO.setSeqNo(registerVO.getSeqNo());
        } else {
            Long cnt = trenchRegisterMapper.selectCount(new QueryWrapper<TrenchRegisterDO>()
                .eq("TRENCH_CODE", registerDO.getTrenchCode()).eq("REG_TYPE", registerDO.getRegType()).eq("DELETE_FLAG", 0));
            registerDO.setSeqNo((cnt == null ? 0 : cnt.intValue()) + 1);
        }
        trenchRegisterMapper.insert(registerDO);
    }

    @Override
    public void deleteTrenchRegister(String dbId) {
        // 逻辑删除：将删除标志位置为 1（保留数据，便于审计与恢复），与 deleteTrenchAttachment 保持一致
        UpdateWrapper<TrenchRegisterDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("DB_ID", dbId).set("DELETE_FLAG", 1);
        trenchRegisterMapper.update(null, updateWrapper);
    }

    @Override
    public void updateTrenchRegister(TrenchRegisterRequestVO registerRequestVO) {
        // 将入参 VO 转换为 DO，补充更新时间后按主键（DB_ID）更新业务字段
        TrenchRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchRegisterDO(registerRequestVO);
        registerDO.setUpdateTime(new Date());
        // 序号允许在前端编辑后回写；未传（null）则保留数据库原值（assembler 未复制 seqNo，updateById 不会清空它）
        if (registerRequestVO.getSeqNo() != null) {
            registerDO.setSeqNo(registerRequestVO.getSeqNo());
        }
        trenchRegisterMapper.updateById(registerDO);
    }

    // ==================== 小件登记 ====================

    @Override
    public void saveSmallFindRegister(TrenchSmallFindRegisterRequestVO requestVO) {
        // 质地校验：仅允许 0石/1骨/2陶/3铜/4铁/5砖/6瓦/7蚌/8角/9牙（与前端 textureLabels 一致），
        // 非法值直接拒绝，避免绕过前端把无法展示的 code 写进库
        Integer texture = requestVO.getTexture();
        if (texture != null && (texture < 0 || texture > 9)) {
            throw new IllegalArgumentException("质地取值非法：" + texture + "，仅支持 0石 / 1骨 / 2陶 / 3铜 / 4铁 / 5砖 / 6瓦 / 7蚌 / 8角 / 9牙");
        }
        TrenchSmallFindRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchSmallFindRegisterDO(requestVO);
        Date now = new Date();
        registerDO.setCreateTime(now);
        registerDO.setUpdateTime(now);
        registerDO.setDeleteFlag(false);
        // 登记序号：优先采用前端传入值；未传时按 探方编号 统计未删除条数 +1，连续流水
        if (requestVO.getSeqNo() != null) {
            registerDO.setSeqNo(requestVO.getSeqNo());
        } else {
            Long cnt = trenchSmallFindRegisterMapper.selectCount(new QueryWrapper<TrenchSmallFindRegisterDO>()
                .eq("TRENCH_CODE", registerDO.getTrenchCode()).eq("DELETE_FLAG", 0));
            registerDO.setSeqNo((cnt == null ? 0 : cnt.intValue()) + 1);
        }
        trenchSmallFindRegisterMapper.insert(registerDO);
    }

    @Override
    public void deleteSmallFindRegister(String dbId) {
        // 逻辑删除：将删除标志位置为 1（保留数据，便于审计与恢复）
        UpdateWrapper<TrenchSmallFindRegisterDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("DB_ID", dbId).set("DELETE_FLAG", 1);
        trenchSmallFindRegisterMapper.update(null, updateWrapper);
    }

    @Override
    public void updateSmallFindRegister(TrenchSmallFindRegisterRequestVO requestVO) {
        TrenchSmallFindRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchSmallFindRegisterDO(requestVO);
        registerDO.setUpdateTime(new Date());
        if (requestVO.getSeqNo() != null) {
            registerDO.setSeqNo(requestVO.getSeqNo());
        }
        trenchSmallFindRegisterMapper.updateById(registerDO);
    }

    // ==================== 绘图登记 ====================

    @Override
    public void saveDrawingRegister(TrenchDrawingRegisterRequestVO requestVO) {
        TrenchDrawingRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchDrawingRegisterDO(requestVO);
        Date now = new Date();
        registerDO.setCreateTime(now);
        registerDO.setUpdateTime(now);
        registerDO.setDeleteFlag(false);
        // 登记序号：优先采用前端传入值；未传时按 探方编号 统计未删除条数 +1，连续流水
        if (requestVO.getSeqNo() != null) {
            registerDO.setSeqNo(requestVO.getSeqNo());
        } else {
            Long cnt = trenchDrawingRegisterMapper.selectCount(new QueryWrapper<TrenchDrawingRegisterDO>()
                .eq("TRENCH_CODE", registerDO.getTrenchCode()).eq("DELETE_FLAG", 0));
            registerDO.setSeqNo((cnt == null ? 0 : cnt.intValue()) + 1);
        }
        trenchDrawingRegisterMapper.insert(registerDO);
    }

    @Override
    public void deleteDrawingRegister(String dbId) {
        // 逻辑删除：将删除标志位置为 1（保留数据，便于审计与恢复）
        UpdateWrapper<TrenchDrawingRegisterDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("DB_ID", dbId).set("DELETE_FLAG", 1);
        trenchDrawingRegisterMapper.update(null, updateWrapper);
    }

    @Override
    public void updateDrawingRegister(TrenchDrawingRegisterRequestVO requestVO) {
        TrenchDrawingRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchDrawingRegisterDO(requestVO);
        registerDO.setUpdateTime(new Date());
        if (requestVO.getSeqNo() != null) {
            registerDO.setSeqNo(requestVO.getSeqNo());
        }
        trenchDrawingRegisterMapper.updateById(registerDO);
    }

    // ==================== 摄影登记 ====================

    @Override
    public void savePhotographRegister(TrenchPhotographRegisterRequestVO requestVO) {
        TrenchPhotographRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchPhotographRegisterDO(requestVO);
        Date now = new Date();
        registerDO.setCreateTime(now);
        registerDO.setUpdateTime(now);
        registerDO.setDeleteFlag(false);
        // 登记序号：优先采用前端传入值；未传时按 探方编号 统计未删除条数 +1，连续流水
        if (requestVO.getSeqNo() != null) {
            registerDO.setSeqNo(requestVO.getSeqNo());
        } else {
            Long cnt = trenchPhotographRegisterMapper.selectCount(new QueryWrapper<TrenchPhotographRegisterDO>()
                .eq("TRENCH_CODE", registerDO.getTrenchCode()).eq("DELETE_FLAG", 0));
            registerDO.setSeqNo((cnt == null ? 0 : cnt.intValue()) + 1);
        }
        trenchPhotographRegisterMapper.insert(registerDO);
    }

    @Override
    public void deletePhotographRegister(String dbId) {
        // 逻辑删除：将删除标志位置为 1（保留数据，便于审计与恢复）
        UpdateWrapper<TrenchPhotographRegisterDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("DB_ID", dbId).set("DELETE_FLAG", 1);
        trenchPhotographRegisterMapper.update(null, updateWrapper);
    }

    @Override
    public void updatePhotographRegister(TrenchPhotographRegisterRequestVO requestVO) {
        TrenchPhotographRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchPhotographRegisterDO(requestVO);
        registerDO.setUpdateTime(new Date());
        if (requestVO.getSeqNo() != null) {
            registerDO.setSeqNo(requestVO.getSeqNo());
        }
        trenchPhotographRegisterMapper.updateById(registerDO);
    }

    // ==================== RTK 数据 ====================

    @Override
    public void saveRtkRegister(TrenchRtkRegisterRequestVO requestVO) {
        TrenchRtkRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchRtkRegisterDO(requestVO);
        Date now = new Date();
        registerDO.setCreateTime(now);
        registerDO.setUpdateTime(now);
        registerDO.setDeleteFlag(false);
        // 登记序号：优先采用前端传入值；未传时按 探方编号 统计未删除条数 +1，连续流水
        if (requestVO.getSeqNo() != null) {
            registerDO.setSeqNo(requestVO.getSeqNo());
        } else {
            Long cnt = trenchRtkRegisterMapper.selectCount(new QueryWrapper<TrenchRtkRegisterDO>()
                .eq("TRENCH_CODE", registerDO.getTrenchCode()).eq("DELETE_FLAG", 0));
            registerDO.setSeqNo((cnt == null ? 0 : cnt.intValue()) + 1);
        }
        trenchRtkRegisterMapper.insert(registerDO);
    }

    @Override
    public void deleteRtkRegister(String dbId) {
        // 逻辑删除：将删除标志位置为 1（保留数据，便于审计与恢复）
        UpdateWrapper<TrenchRtkRegisterDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("DB_ID", dbId).set("DELETE_FLAG", 1);
        trenchRtkRegisterMapper.update(null, updateWrapper);
    }

    @Override
    public void updateRtkRegister(TrenchRtkRegisterRequestVO requestVO) {
        TrenchRtkRegisterDO registerDO = TrenchInfoManagerAssembles.convertToTrenchRtkRegisterDO(requestVO);
        registerDO.setUpdateTime(new Date());
        if (requestVO.getSeqNo() != null) {
            registerDO.setSeqNo(requestVO.getSeqNo());
        }
        trenchRtkRegisterMapper.updateById(registerDO);
    }

    /**
     * 根据探方编号更新探方基本信息（仅持久化可编辑的「发掘经过」字段）。
     * <p>使用 UpdateWrapper 按 TRENCH_CODE 定位记录，设置 EXCAV_PROCESS 与 UPDATE_TIME，
     * 避免对只读字段（年度 / 发掘区 / 负责人等）产生意外覆盖。</p>
     *
     * @param requestVO 探方基本信息更新对象（需包含 trenchCode）
     */
    @Override
    public void updateTrenchInfo(TrenchInfoUpdateRequestVO requestVO) {
        UpdateWrapper<TrenchInfoDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("TRENCH_CODE", requestVO.getTrenchCode())
                    .set("EXCAV_PROCESS", requestVO.getExcaProcess())
                    .set("UPDATE_TIME", new Date());
        trenchInfoMapper.update(null, updateWrapper);
    }

    /**
     * 统计各探方登记模块（子表）的未删除记录数。
     * <p>通过 MyBatis-Plus 的 selectCount 对每个登记子表按 {@code DELETE_FLAG = 0} 计数，
     * 结果以固定键名映射到 Map 返回，供数据总览制成占比扇形图。</p>
     *
     * @return 模块名 → 记录数的映射
     */
    @Override
    public Map<String, Long> getRegistrationModuleCounts() {
        Map<String, Long> counts = new java.util.HashMap<>(8);
        counts.put("trenchRegister", safeCount(trenchRegisterMapper));
        counts.put("smallFind", safeCount(trenchSmallFindRegisterMapper));
        counts.put("drawing", safeCount(trenchDrawingRegisterMapper));
        counts.put("photograph", safeCount(trenchPhotographRegisterMapper));
        counts.put("rtk", safeCount(trenchRtkRegisterMapper));
        return counts;
    }

    @Override
    public Map<Integer, Long> getTrenchRegisterTypeCounts() {
        Map<Integer, Long> result = new java.util.HashMap<>(8);
        List<Map<String, Object>> rows = trenchRegisterMapper.countByRegType();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Object rt = row.get("regType");
                Object cnt = row.get("cnt");
                if (rt == null || cnt == null) {
                    continue;
                }
                int type = ((Number) rt).intValue();
                long count = ((Number) cnt).longValue();
                result.put(type, count);
            }
        }
        return result;
    }

    /**
     * 安全统计某张登记子表中未删除的记录数（DELETE_FLAG = 0）。
     *
     * @param mapper 任意探方登记子表 Mapper
     * @param <T>    登记子表对应的实体类型
     * @return 记录条数，结果为 null 时返回 0
     */
    private <T> long safeCount(com.baomidou.mybatisplus.core.mapper.BaseMapper<T> mapper) {
        Long n = mapper.selectCount(new QueryWrapper<T>().eq("DELETE_FLAG", false));
        return n == null ? 0L : n.longValue();
    }

    @Override
    public TrenchInfoDO selectByTrenchCode(String trenchCode) {
        return trenchInfoMapper.selectByTrenchCode(trenchCode);
    }

    /**
     * 拼接对外访问的相对 URL 路径
     */
    private String buildRelativeUrl(String storedName) {
        String prefix = attachmentUrlPrefix.endsWith("/")
                ? attachmentUrlPrefix.substring(0, attachmentUrlPrefix.length() - 1)
                : attachmentUrlPrefix;
        return prefix + "/" + storedName;
    }

}
