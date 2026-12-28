package com.arch.nancheng.service.impl;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.relic.RelicAttachmentDO;
import com.arch.nancheng.domain.relic.RelicInfoDO;
import com.arch.nancheng.domain.relic.RelicInfoDetailVO;
import com.arch.nancheng.domain.relic.RelicInfoRequestVO;
import com.arch.nancheng.domain.relic.RelicInfoVO;
import com.arch.nancheng.common.enums.RelicAttachmentTypeEnum;
import com.arch.nancheng.common.enums.RelicPhotoPhaseEnum;
import com.arch.nancheng.manager.RelicArtifactCardManager;
import com.arch.nancheng.manager.RelicArtifactManager;
import com.arch.nancheng.manager.RelicBoneAppraisalManager;
import com.arch.nancheng.manager.RelicBrickTileManager;
import com.arch.nancheng.manager.RelicInfoManager;
import com.arch.nancheng.manager.RelicStatSignatureManager;
import com.arch.nancheng.manager.RelicPotteryCountManager;
import com.arch.nancheng.manager.RelicPotteryCountPatternManager;
import com.arch.nancheng.manager.RelicPotteryTypeManager;
import com.arch.nancheng.manager.RelicPotteryTypePatternManager;
import com.arch.nancheng.manager.RelicPotteryWeightManager;
import com.arch.nancheng.manager.RelicPotteryWeightPatternManager;
import com.arch.nancheng.service.RelicInfoService;
import com.arch.nancheng.service.UserInfoService;
import com.arch.nancheng.service.RelicArtifactCardService;
import com.arch.nancheng.service.RelicArtifactService;
import com.arch.nancheng.service.RelicBoneAppraisalService;
import com.arch.nancheng.service.RelicPotteryCountService;
import com.arch.nancheng.service.RelicPotteryTypeService;
import com.arch.nancheng.service.RelicPotteryWeightService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 遗迹信息 Service 实现类
 * <p>
 * 通过注入 manager 层的 {@link RelicInfoManager} 完成业务数据获取，
 * 业务逻辑与数据访问解耦。
 * </p>
 */
@Service
public class RelicInfoServiceImpl implements RelicInfoService {

    /**
     * 遗迹信息 Manager，由 manager 层提供
     */
    @Autowired
    private RelicInfoManager relicInfoManager;

    /**
     * 遗迹附件上传根目录（可通过配置覆盖，默认使用用户目录下的 arch-center/uploads/relic-attachment）
     */
    @Value("${relic.attachment.upload-path}")
    private String attachmentUploadPath;

    @Autowired
    private UserInfoService userService;

    @Autowired
    private RelicPotteryWeightService relicPotteryWeightService;
    @Autowired
    private RelicPotteryCountService relicPotteryCountService;
    @Autowired
    private RelicPotteryTypeService relicPotteryTypeService;
    @Autowired
    private RelicArtifactService relicArtifactService;
    @Autowired
    private RelicBoneAppraisalService relicBoneAppraisalService;
    @Autowired
    private RelicArtifactCardService relicArtifactCardService;

    /* 删除遗迹时需按 RELIC_CODE 一并清理的统计表/清单表 Manager */
    @Autowired private RelicPotteryWeightManager relicPotteryWeightManager;
    @Autowired private RelicPotteryWeightPatternManager relicPotteryWeightPatternManager;
    @Autowired private RelicPotteryCountManager relicPotteryCountManager;
    @Autowired private RelicPotteryCountPatternManager relicPotteryCountPatternManager;
    @Autowired private RelicPotteryTypeManager relicPotteryTypeManager;
    @Autowired private RelicPotteryTypePatternManager relicPotteryTypePatternManager;
    @Autowired private RelicBrickTileManager relicBrickTileManager;
    @Autowired private RelicArtifactManager relicArtifactManager;
    @Autowired private RelicArtifactCardManager relicArtifactCardManager;
    @Autowired private RelicBoneAppraisalManager relicBoneAppraisalManager;
    @Autowired private RelicStatSignatureManager relicStatSignatureManager;

    /**
     * 分页查询所有遗迹数据
     * <p>分页查询逻辑在 service 层实现：校验并修正分页参数，计算偏移量，
     * 分别获取当前页数据与总记录数，最后组装为 {@link PageResult}。</p>
     *
     * @param pageNum    页码（从 1 开始）
     * @param pageSize   每页数量
     * @param session    会话（用于角色数据隔离）
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @return 分页结果，包含当前页数据与总记录数
     */
    @Override
    public PageResult<RelicInfoVO> selectAllPaged(long pageNum, long pageSize, HttpSession session, String relicName, String era, String relicCode, String leaderName, String trenchCode, Integer status) {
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
        List<RelicInfoVO> list = relicInfoManager.selectAllPaged(offset, pageSize, visibleCodes, relicName, era, relicCode, leaderName, trenchCode, status);
        long total = relicInfoManager.countAll(visibleCodes, relicName, era, relicCode, leaderName, trenchCode, status);
        // 4. 组装分页结果
        return PageResult.build(pageNum, pageSize, total, list);
    }

    /**
     * 导出遗迹数据：根据筛选条件查询全部遗迹（无分页）。
     * <p>学生角色仅能导出本人名下探方所属遗迹（通过 {@code resolveLeaderCode} 自动隔离，避免越权）。</p>
     *
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 遗迹信息 VO 列表
     */
    @Override
    public List<RelicInfoVO> exportData(String relicName, String era, String relicCode, String leaderName, String trenchCode, HttpSession session) {
        List<String> visibleCodes = userService.getVisibleUserCodes(session);
        return relicInfoManager.selectFiltered(relicName, era, relicCode, leaderName, trenchCode, visibleCodes);
    }

    /**
     * 查询可导出的全部遗迹附件（按当前登录角色隔离，支持筛选）。
     *
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 遗迹附件记录列表
     */
    @Override
    public List<RelicAttachmentDO> listExportAttachments(String relicName, String era, String relicCode, String leaderName, String trenchCode, HttpSession session) {
        List<String> visibleCodes = userService.getVisibleUserCodes(session);
        return relicInfoManager.selectAllAttachments(relicName, era, relicCode, leaderName, trenchCode, visibleCodes);
    }

    /**
     * 将遗迹附件按"遗迹编号 / 附件类型"两级目录写入 ZIP 输出流。
     *
     * @param attachments 遗迹附件记录列表
     * @param out         目标输出流（调用方负责 flush/close）
     */
    @Override
    public int exportAttachmentsZip(List<RelicAttachmentDO> attachments, OutputStream out) {
        return relicInfoManager.writeRelicAttachmentsZip(attachments, out);
    }

    /**
     * 组合导出：将遗迹基本信息 Excel 与各遗迹附件打包为单个 ZIP。
     *
     * @param relics       遗迹 VO 列表（用于生成顶层 Excel，可为空）
     * @param attachments  附件记录列表（可为空）
     * @param out          目标输出流
     * @return 实际写入 ZIP 的附件条目数（Excel 不计入）
     */
    @Override
    public int exportCombinedZip(List<RelicInfoVO> relics, List<RelicAttachmentDO> attachments, OutputStream out) {
        // 从数据库实时生成每个遗迹的采集资料统计表文档（文件名统一用"遗迹号+表名"，内容为最新数据）
        Map<String, byte[]> statDocs = new LinkedHashMap<>();
        if (relics != null) {
            for (RelicInfoVO relic : relics) {
                if (relic == null || relic.getRelicCode() == null || relic.getRelicCode().trim().isEmpty()) {
                    continue;
                }
                String code = relic.getRelicCode().trim();
                String dir = code + "/统计表/";
                // 陶片重量统计表：按层位各导出一份（无数据跳过，不生成空文件）
                for (String layer : withEmptyFallback(relicPotteryWeightService.listLayers(code))) {
                    final String l = layer;
                    putStatDoc(statDocs, dir + code + layerSuffix(l) + "陶片重量统计表.docx",
                            () -> notEmpty(relicPotteryWeightService.listByRelicCodeAndLayer(code, l)),
                            () -> relicPotteryWeightService.exportStatDocx(code, l, ""));
                }
                // 陶片数量统计表：按层位各导出一份
                for (String layer : withEmptyFallback(relicPotteryCountService.listLayers(code))) {
                    final String l = layer;
                    putStatDoc(statDocs, dir + code + layerSuffix(l) + "陶片数量统计表.docx",
                            () -> notEmpty(relicPotteryCountService.listByRelicCodeAndLayer(code, l)),
                            () -> relicPotteryCountService.exportStatDocx(code, l, ""));
                }
                // 器型统计表：按层位各导出一份
                for (String layer : withEmptyFallback(relicPotteryTypeService.listLayers(code))) {
                    final String l = layer;
                    putStatDoc(statDocs, dir + code + layerSuffix(l) + "器型统计表.docx",
                            () -> notEmpty(relicPotteryTypeService.listByRelicCodeAndLayer(code, l)),
                            () -> relicPotteryTypeService.exportStatDocx(code, l, ""));
                }
                // 出土器物登记表（无数据跳过，不生成空文件）
                putStatDoc(statDocs, dir + code + "出土器物登记表.docx",
                        () -> notEmpty(relicArtifactService.listAll(code)),
                        () -> relicArtifactService.exportStatDocx(code, "", "", ""));
                // 器物卡片（无数据跳过，不生成空文件）
                putStatDoc(statDocs, dir + code + "器物卡片.docx",
                        () -> notEmpty(relicArtifactCardService.listAll(code)),
                        () -> relicArtifactCardService.exportStatDocx(code));
                // 兽骨鉴定表（无数据跳过，不生成空文件）
                putStatDoc(statDocs, dir + code + "兽骨鉴定表.xlsx",
                        () -> notEmpty(relicBoneAppraisalService.listAll(code)),
                        () -> relicBoneAppraisalService.exportStatXlsx(code));
            }
        }
        return relicInfoManager.exportCombinedZip(relics, attachments, statDocs, out);
    }

    /**
     * 尝试生成单个统计表文档并放入集合。
     * <p>先通过 {@code hasData} 判断该遗迹是否存在对应统计数据：无数据则直接跳过，
     * 从根源上避免导出只有表头、没有数据行的空文件；有数据但生成过程抛异常时同样跳过，
     * 不影响整体导出。</p>
     */
    /** 层位列表为空时兜底为「未分层（空串）」，保证历史数据仍能被批量导出。 */
    private java.util.List<String> withEmptyFallback(java.util.List<String> layers) {
        if (layers == null || layers.isEmpty()) {
            java.util.List<String> one = new java.util.ArrayList<>();
            one.add("");
            return one;
        }
        return layers;
    }

    /** 下载文件名层位后缀：空层位返回空串，否则返回 "-<层位>"。 */
    private String layerSuffix(String layerName) {
        return (layerName == null || layerName.trim().isEmpty()) ? "" : "-" + layerName.trim();
    }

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
            // 该遗迹暂无此类统计数据或生成失败，跳过该文档（与逐条下载时的"暂无数据"表现一致）
        }
    }

    /** 集合非空判断（null 或空均视为无数据）。 */
    private static boolean notEmpty(java.util.Collection<?> c) {
        return c != null && !c.isEmpty();
    }

    /**
     * 新增遗迹信息
     * <p>校验必填字段（遗迹编号、探方编号）与编号唯一性后，交由 manager 层保存。</p>
     *
     * @param requestVO 遗迹新增请求对象，必填：relicCode（遗迹编号）、trenchCode（探方编号）
     */
    @Override
    public void addRelicInfo(RelicInfoRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("遗迹数据不能为空");
        }
        if (requestVO.getRelicCode() == null || requestVO.getRelicCode().trim().isEmpty()) {
            throw new IllegalArgumentException("遗迹编号不能为空");
        }
        if (requestVO.getTrenchCode() == null || requestVO.getTrenchCode().trim().isEmpty()) {
            throw new IllegalArgumentException("所属探方编号不能为空");
        }
        if (requestVO.getYear() != null && (requestVO.getYear() < 1900 || requestVO.getYear() > 2100)) {
            throw new IllegalArgumentException("年度必须在 1900~2100 之间");
        }
        // 编号唯一性校验：仅校验未删除记录（selectByRelicCode 带 DELETE_FLAG = 0）；
        // 已逻辑删除的同编码遗迹允许重新新增，数据库侧 uk_relic_code 已降级为普通索引 idx_relic_code
        RelicInfoDO existed = relicInfoManager.selectByRelicCode(requestVO.getRelicCode().trim());
        if (existed != null) {
            throw new IllegalArgumentException("遗迹编号重复：" + requestVO.getRelicCode());
        }
        // 统一去除首尾空白后落库
        requestVO.setRelicCode(requestVO.getRelicCode().trim());
        requestVO.setTrenchCode(requestVO.getTrenchCode().trim());
        relicInfoManager.saveRelicInfo(requestVO);
    }

    /**
     * 根据主键更新遗迹信息
     * <p>校验主键与必填字段后，交由 manager 层按主键更新业务字段。</p>
     *
     * @param requestVO 遗迹修改请求对象，必填：dbId（遗迹主键）、relicCode、trenchCode
     */
    @Override
    public void updateRelicInfo(RelicInfoRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("遗迹数据不能为空");
        }
        if (requestVO.getDbId() == null || requestVO.getDbId().trim().isEmpty()) {
            throw new IllegalArgumentException("遗迹主键不能为空");
        }
        if (requestVO.getRelicCode() == null || requestVO.getRelicCode().trim().isEmpty()) {
            throw new IllegalArgumentException("遗迹编号不能为空");
        }
        if (requestVO.getTrenchCode() == null || requestVO.getTrenchCode().trim().isEmpty()) {
            throw new IllegalArgumentException("所属探方编号不能为空");
        }
        if (requestVO.getYear() != null && (requestVO.getYear() < 1900 || requestVO.getYear() > 2100)) {
            throw new IllegalArgumentException("年度必须在 1900~2100 之间");
        }
        requestVO.setDbId(requestVO.getDbId().trim());
        requestVO.setRelicCode(requestVO.getRelicCode().trim());
        requestVO.setTrenchCode(requestVO.getTrenchCode().trim());
        relicInfoManager.updateRelicInfo(requestVO);
    }

    /**
     * 删除遗迹信息：主表逻辑删除，同时清理同遗迹编号的全部附件与统计表/清单表数据
     * <p>① 附件记录按单件删除口径处理（磁盘文件重命名加「已删除」标记 + 数据库记录逻辑删除），
     * 便于追溯；② 全部统计表、行清单表与登记表按 RELIC_CODE 物理删除，避免同编码遗迹重建时
     * 撞上不含 DELETE_FLAG 的业务唯一索引；③ 遗迹主表逻辑删除（DELETE_FLAG=1），保留审计数据。</p>
     *
     * @param dbId 遗迹主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRelicInfo(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("遗迹主键不能为空");
        }
        String id = dbId.trim();
        // 1. 主表逻辑删除前先取出遗迹编号（仅命中未删除记录）
        RelicInfoDO relic = relicInfoManager.selectByDbId(id);
        String relicCode = relic != null ? relic.getRelicCode() : null;
        if (relicCode != null && !relicCode.trim().isEmpty()) {
            String code = relicCode.trim();
            // 2. 关联附件：磁盘文件重命名标记删除 + 附件记录逻辑删除
            for (RelicAttachmentDO attachment : relicInfoManager.selectAttachmentsByRelicCode(code)) {
                if (attachment == null) {
                    continue;
                }
                renameDeletedFile(attachment.getFileUrl());
                relicInfoManager.deleteRelicAttachment(attachment.getDbId());
            }
            // 3. 统计表 / 行清单表 / 登记表：按遗迹编号物理清空（跨层位）
            relicPotteryWeightManager.deleteByRelicCode(code);
            relicPotteryWeightPatternManager.deleteByRelicCode(code);
            relicPotteryCountManager.deleteByRelicCode(code);
            relicPotteryCountPatternManager.deleteByRelicCode(code);
            relicPotteryTypeManager.deleteByRelicCode(code);
            relicPotteryTypePatternManager.deleteByRelicCode(code);
            relicBrickTileManager.deleteByRelicCode(code);
            relicArtifactManager.deleteByRelicCode(code);
            relicArtifactCardManager.deleteByRelicCode(code);
            relicBoneAppraisalManager.deleteByRelicCode(code);
            relicStatSignatureManager.deleteByRelicCode(code);
        }
        // 4. 遗迹主表逻辑删除
        relicInfoManager.deleteRelicInfo(id);
    }

    /**
     * 根据主键查询遗迹完整详情
     * <p>校验主键非空后，交由 manager 层聚合基本信息（含关联探方派生字段）与附件信息。</p>
     *
     * @param dbId 遗迹主键
     * @return 遗迹详情 VO，若主键不存在则基本信息为 null
     */
    @Override
    public RelicInfoDetailVO selectDetailByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("遗迹主键不能为空");
        }
        return relicInfoManager.selectDetailByDbId(dbId.trim());
    }

    /**
     * 上传遗迹附件
     * <p>按算法生成唯一文件名后落盘保存，并将附件信息记录到遗迹附件表。</p>
     *
     * @param relicCode 遗迹编号，如 H01
     * @param fileType  文件类型（1~12）
     * @param subType   附件子分类（可选）：照片 fileType=9 为发掘阶段 1~5；绘图 fileType=10 为版本 1=电子版、2=扫描版；
     *                  其余类型不允许携带子分类
     * @param file      上传的文件
     */
    @Override
    public void uploadAttachment(String relicCode, Integer fileType, Integer subType, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        if (relicCode == null || relicCode.trim().isEmpty()) {
            throw new IllegalArgumentException("遗迹编号不能为空");
        }
        if (fileType == null) {
            throw new IllegalArgumentException("文件类型不能为空");
        }

        // 0. 解析附件类型（校验编码合法性，并用于文件名中携带中文类型名）
        RelicAttachmentTypeEnum attachmentType = RelicAttachmentTypeEnum.getByCode(fileType);
        if (attachmentType == null) {
            throw new IllegalArgumentException("不支持的附件类型编码：" + fileType);
        }

        // 0.1 子分类校验：照片（fileType=9）按发掘阶段、绘图（fileType=10）按版本区分子分类，其余类型不允许携带。
        //     绘图与照片共用 relic_attachment.SUB_TYPE 列、由 FILE_TYPE 区分语义，故绘图 1/2 表示电子版/扫描版。
        //     前端绘图上传（电子版/扫描版两个页签）会携带 subType，必须在此放行，否则绘图上传会被误拒绝。
        String subTypeLabel = null;
        if (subType != null) {
            Integer photoCode = RelicAttachmentTypeEnum.IMAGE_MATERIAL.getCode();
            Integer drawingCode = RelicAttachmentTypeEnum.DRAWING_MATERIAL.getCode();
            if (photoCode.equals(fileType)) {
                RelicPhotoPhaseEnum photoPhase = RelicPhotoPhaseEnum.getByCode(subType);
                if (photoPhase == null) {
                    throw new IllegalArgumentException("不支持的照片阶段编码：" + subType);
                }
                subTypeLabel = photoPhase.getPhaseName();
            } else if (drawingCode.equals(fileType)) {
                // 绘图版本：1=电子版，2=扫描版（与前端 drawingSubTypes 口径一致）
                if (Integer.valueOf(1).equals(subType)) {
                    subTypeLabel = "电子版";
                } else if (Integer.valueOf(2).equals(subType)) {
                    subTypeLabel = "扫描版";
                } else {
                    throw new IllegalArgumentException("不支持的绘图版本编码：" + subType + "（1=电子版，2=扫描版）");
                }
            } else {
                throw new IllegalArgumentException("仅照片与绘图附件支持子分类（subType 仅对 fileType=9/10 有效）");
            }
        }

        // 1. 按算法生成唯一存储文件名（带子分类时在类型名后追加，如 遗迹编号_照片-发掘前期_xxx.jpg、遗迹编号_绘图影像-电子版_xxx.pdf）
        String typeLabel = subTypeLabel != null
                ? attachmentType.getTypeName() + "-" + subTypeLabel
                : attachmentType.getTypeName();
        String originalFilename = file.getOriginalFilename();
        String extension = extractExtension(originalFilename);
        String storedName = generateStoredFileName(relicCode, typeLabel, extension);

        // 2. 落盘保存文件
        Path uploadDir = Paths.get(attachmentUploadPath);
        try {
            Files.createDirectories(uploadDir);
            Path targetPath = uploadDir.resolve(storedName);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("保存遗迹附件文件失败：" + storedName, e);
        }

        relicInfoManager.saveRelicAttachment(relicCode, fileType, subType, originalFilename, storedName);
    }

    /**
     * 覆盖存档遗迹附件（导入统计表/登记表时使用）
     * <p>★ 语义：<b>同一遗迹 + 同一文件类型只保留最终那一份</b>。
     * 流程：先把该遗迹该类型已有的附件全部清理掉（磁盘文件重命名加"已删除"标记 + 记录逻辑删除），
     * 再按普通上传流程落盘保存新件，避免同一位置堆积多份历史版本。</p>
     * <p>注意：照片（fileType=9）、绘图（fileType=10）等允许多份的影像资料不走本方法，仍走普通上传。</p>
     *
     * @param relicCode 遗迹编号，如 H01
     * @param fileType  文件类型（1~12，见 RelicAttachmentTypeEnum）
     * @param file      上传的文件
     */
    @Override
    public void replaceAttachment(String relicCode, Integer fileType, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        if (relicCode == null || relicCode.trim().isEmpty()) {
            throw new IllegalArgumentException("遗迹编号不能为空");
        }
        if (fileType == null) {
            throw new IllegalArgumentException("文件类型不能为空");
        }

        // 1. 清理该遗迹该文件类型下的历史附件（磁盘文件标记删除 + 记录逻辑删除）
        List<RelicAttachmentDO> oldAttachments = relicInfoManager.selectAttachmentsByRelicCode(relicCode);
        if (oldAttachments != null && !oldAttachments.isEmpty()) {
            for (RelicAttachmentDO old : oldAttachments) {
                if (old == null || !fileType.equals(old.getFileType())) {
                    continue;
                }
                // 磁盘文件：重命名加"已删除"标记（保留文件本体，便于追溯）
                renameDeletedFile(old.getFileUrl());
                // 数据库记录：逻辑删除
                relicInfoManager.deleteRelicAttachment(old.getDbId());
            }
        }

        // 2. 保存新件（复用普通上传流程，落盘 + 记录）
        uploadAttachment(relicCode, fileType, null, file);
    }

    /**
     * 删除遗迹附件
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
        RelicAttachmentDO attachmentDO = relicInfoManager.getRelicAttachmentById(dbId);
        if (attachmentDO == null) {
            throw new IllegalArgumentException("附件记录不存在：" + dbId);
        }

        // 2. 定位磁盘文件并将文件名后缀加上"已删除"标记
        renameDeletedFile(attachmentDO.getFileUrl());

        // 3. 逻辑删除：将附件记录删除标志位置为 1
        relicInfoManager.deleteRelicAttachment(dbId);
    }

    /**
     * 根据附件主键查询附件记录
     *
     * @param dbId 附件主键
     * @return 附件记录，若不存在则返回 null
     */
    @Override
    public RelicAttachmentDO getAttachmentById(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("附件主键不能为空");
        }
        return relicInfoManager.getRelicAttachmentById(dbId);
    }

    @Override
    public String getLatestAttachmentFileNameByType(String relicCode, Integer fileType) {
        if (relicCode == null || relicCode.trim().isEmpty() || fileType == null) {
            return null;
        }
        List<RelicAttachmentDO> all = relicInfoManager.selectAttachmentsByRelicCode(relicCode.trim());
        if (all == null || all.isEmpty()) {
            return null;
        }
        RelicAttachmentDO latest = null;
        long latestTime = Long.MIN_VALUE;
        for (RelicAttachmentDO att : all) {
            if (att == null || !fileType.equals(att.getFileType())) {
                continue;
            }
            // 跳过逻辑删除的记录
            if (att.getDeleteFlag() != null && att.getDeleteFlag()) {
                continue;
            }
            String name = att.getFileName();
            if (name == null || name.trim().isEmpty()) {
                continue;
            }
            long t = att.getUploadTime() != null
                    ? att.getUploadTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    : (att.getCreateTime() != null ? att.getCreateTime().getTime() : 0L);
            if (t >= latestTime) {
                latestTime = t;
                latest = att;
            }
        }
        return latest != null ? latest.getFileName().trim() : null;
    }

    /**
     * 下载遗迹附件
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
        RelicAttachmentDO attachmentDO = relicInfoManager.getRelicAttachmentById(dbId);
        if (attachmentDO == null) {
            throw new IllegalArgumentException("附件记录不存在：" + dbId);
        }
        // 2. 读取磁盘文件内容并返回
        return relicInfoManager.readAttachmentBytes(attachmentDO);
    }

    /**
     * 将已删除附件的磁盘文件重命名（文件名后缀加"已删除"标记）；文件不存在时跳过。
     *
     * @param fileUrl 附件相对 URL（形如 /uploads/relic-attachment/xxx.jpg）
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
            throw new RuntimeException("重命名遗迹附件文件失败：" + storedName, e);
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
     * 提取文件名中的扩展名（含点）；无扩展名时返回空串。
     *
     * @param filename 原始文件名
     * @return 扩展名（如 .docx），无则返回 ""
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
     * 文件名生成算法：遗迹编号 + 附件类型中文名 + UUID（去横线） + 毫秒时间戳 + 原始扩展名，
     * 既保证唯一性，又保留可追溯的遗迹编号前缀、类型中文名与原始格式。
     *
     * @param relicCode 遗迹编号，如 H01
     * @param typeName  附件类型中文名（来自枚举），如 "图片影像"
     * @param extension 原始扩展名（含点），如 .jpg
     * @return 存储文件名
     */
    private String generateStoredFileName(String relicCode, String typeName, String extension) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        long timestamp = System.currentTimeMillis();
        String safeRelicCode = relicCode.replaceAll("[^A-Za-z0-9_-]", "_");
        // 中文类型名做安全处理：仅保留中文、字母、数字、下划线、连字符，其余替换为下划线
        String safeTypeName = typeName.replaceAll("[^一-龥A-Za-z0-9_-]", "_");
        return safeRelicCode + "_" + safeTypeName + "_" + uuid + "_" + timestamp + extension;
    }
}
