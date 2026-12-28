package com.arch.nancheng.manager.impl;

import com.arch.nancheng.common.enums.RelicAttachmentTypeEnum;
import com.arch.nancheng.common.enums.RelicPhotoPhaseEnum;
import com.arch.nancheng.dao.relic.RelicAttachmentMapper;
import com.arch.nancheng.dao.relic.RelicInfoMapper;
import com.arch.nancheng.domain.relic.RelicAttachmentDO;
import com.arch.nancheng.domain.relic.RelicEraCount;
import com.arch.nancheng.domain.relic.RelicInfoDO;
import com.arch.nancheng.domain.relic.RelicInfoDetailVO;
import com.arch.nancheng.domain.relic.RelicInfoRequestVO;
import com.arch.nancheng.domain.relic.RelicInfoVO;
import com.arch.nancheng.manager.RelicInfoManager;
import com.arch.nancheng.manager.assembles.RelicInfoManagerAssembles;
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
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 遗迹信息 Manager 实现类
 * <p>
 * 通过注入 dao 层的 {@link RelicInfoMapper} 完成数据访问，
 * 为上层 service 层提供可复用的业务数据能力。
 * </p>
 */
@Component
public class RelicInfoManagerImpl implements RelicInfoManager {

    /**
     * 遗迹信息 Mapper，由 dao 层提供
     */
    @Autowired
    private RelicInfoMapper relicInfoMapper;

    /**
     * 遗迹附件 Mapper，由 dao 层提供
     */
    @Autowired
    private RelicAttachmentMapper relicAttachmentMapper;

    /**
     * 遗迹附件对外访问的 URL 前缀（与上传根目录对应，供后续静态资源映射使用）
     */
    @Value("${relic.attachment.url-prefix:/uploads/relic-attachment}")
    private String attachmentUrlPrefix;

    /**
     * 遗迹附件存储根目录（与上传时保持一致）
     */
    @Value("${relic.attachment.upload-path}")
    private String attachmentUploadPath;

    /**
     * 影像类附件在 ZIP 导出中的统一父文件夹名（照片/绘图影像/三维影像/视频影像都归入其下）
     */
    private static final String MEDIA_ROOT_NAME = "影像资料";

    /**
     * 分页查询所有遗迹数据
     *
     * @param offset     偏移量
     * @param size       每页数量
     * @param leaderCode 负责人编号（非空时仅统计该负责人名下探方所属的遗迹）
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @return 当前页遗迹信息列表
     */
    @Override
    public List<RelicInfoVO> selectAllPaged(long offset, long size, List<String> visibleCodes, String relicName, String era, String relicCode, String leaderName, String trenchCode, Integer status) {
        return relicInfoMapper.selectAllPaged(offset, size, visibleCodes, relicName, era, relicCode, leaderName, trenchCode, status).stream()
                .map(RelicInfoManagerAssembles::convertToRelicInfoVO)
                .collect(Collectors.toList());
    }

    /**
     * 统计未删除遗迹数据总条数
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级）
     * @return 总记录数
     */
    @Override
    public long countAll(List<String> visibleCodes, String relicName, String era, String relicCode, String leaderName, String trenchCode, Integer status) {
        return relicInfoMapper.countAll(visibleCodes, relicName, era, relicCode, leaderName, trenchCode, status);
    }

    /**
     * 统计未删除遗迹数据总条数（向后兼容单参重载，等价于 countAll(visibleCodes, null, null, null)）
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级）
     * @return 总记录数
     */
    @Override
    public long countAll(List<String> visibleCodes) {
        return relicInfoMapper.countAll(visibleCodes, null, null, null, null, null, null);
    }

    /**
     * 查询全部符合条件的遗迹数据（无分页，用于导出）
     *
     * @param relicName     遗迹名称（模糊检索，可空）
     * @param era           年代（模糊检索，可空）
     * @param relicCode     遗迹编号（模糊检索，可空）
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级）
     * @return 遗迹信息 VO 列表
     */
    @Override
    public List<RelicInfoVO> selectFiltered(String relicName, String era, String relicCode, String leaderName, String trenchCode, List<String> visibleCodes) {
        return relicInfoMapper.selectFiltered(visibleCodes, relicName, era, relicCode, leaderName, trenchCode).stream()
                .map(RelicInfoManagerAssembles::convertToRelicInfoVO)
                .collect(Collectors.toList());
    }

    /**
     * 根据遗迹编号查询未删除的遗迹记录
     *
     * @param relicCode 遗迹编号
     * @return 对应遗迹记录，不存在则返回 null
     */
    @Override
    public RelicInfoDO selectByRelicCode(String relicCode) {
        return relicInfoMapper.selectByRelicCode(relicCode);
    }

    /**
     * 根据主键查询未删除的遗迹记录（供删除前取出遗迹编号以级联清理关联数据）
     *
     * @param dbId 遗迹主键
     * @return 对应遗迹记录，不存在或已删除则返回 null
     */
    @Override
    public RelicInfoDO selectByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        return relicInfoMapper.selectByDbId(dbId.trim());
    }

    /**
     * 保存新增的遗迹信息
     * <p>将请求 VO 转换为 DO，补齐插入/更新时间与删除标志后，交由 MyBatis-Plus BaseMapper 插入落库。</p>
     *
     * @param requestVO 遗迹新增请求对象
     */
    @Override
    public void saveRelicInfo(RelicInfoRequestVO requestVO) {
        RelicInfoDO relicInfoDO = RelicInfoManagerAssembles.convertToRelicInfoDO(requestVO);
        Date now = new Date();
        relicInfoDO.setCreateTime(now);
        relicInfoDO.setUpdateTime(now);
        relicInfoDO.setDeleteFlag(false);
        relicInfoMapper.insert(relicInfoDO);
    }

    /**
     * 根据主键更新遗迹信息
     * <p>将请求 VO 转换为 DO，补充更新时间后按主键（DB_ID）更新业务字段。
     * 只读字段（年度/工作区域/所属探方/发掘者）由前端隐藏或不可编辑，不会被覆盖。</p>
     *
     * @param requestVO 遗迹修改请求对象（需包含主键 dbId）
     */
    @Override
    public void updateRelicInfo(RelicInfoRequestVO requestVO) {
        RelicInfoDO relicInfoDO = RelicInfoManagerAssembles.convertToRelicInfoDO(requestVO);
        // 仅刷新更新时间戳，交由 MyBatis-Plus BaseMapper 按主键更新
        relicInfoDO.setUpdateTime(new Date());
        relicInfoMapper.updateById(relicInfoDO);
    }

    /**
     * 逻辑删除遗迹信息
     * <p>按主键将删除标志位置 1（保留数据，便于审计与恢复）。采用 UpdateWrapper 显式置位，
     * 同时刷新更新时间；DB_ID 为空时不执行，避免误更新全表。</p>
     *
     * @param dbId 遗迹主键
     */
    @Override
    public void deleteRelicInfo(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return;
        }
        UpdateWrapper<RelicInfoDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("DB_ID", dbId.trim())
                .set("DELETE_FLAG", 1)
                .set("UPDATE_TIME", new Date());
        relicInfoMapper.update(null, updateWrapper);
    }

    /**
     * 根据主键查询遗迹完整详情
     * <p>聚合遗迹基本信息（LEFT JOIN 探方派生工作区域/负责人）与附件信息。</p>
     *
     * @param dbId 遗迹主键
     * @return 遗迹详情 VO，若主键不存在则基本信息为 null
     */
    @Override
    public RelicInfoDetailVO selectDetailByDbId(String dbId) {
        RelicInfoDetailVO detailVO = new RelicInfoDetailVO();

        // 遗迹基本信息（含派生字段 areaCode / leaderName）
        RelicInfoDO relicInfoDO = relicInfoMapper.selectByDbId(dbId);
        detailVO.setRelicInfo(RelicInfoManagerAssembles.convertToRelicInfoVO(relicInfoDO));

        // 遗迹附件信息：文档类附件已去重（同一类型只展示最终那一份），影像类附件允许多份
        if (relicInfoDO == null) {
            detailVO.setAttachments(java.util.Collections.emptyList());
            return detailVO;
        }
        detailVO.setAttachments(
                selectLatestAttachmentsByRelicCode(relicInfoDO.getRelicCode()).stream()
                        .map(RelicInfoManagerAssembles::convertToRelicAttachmentVO)
                        .collect(Collectors.toList()));

        // 注：陶片重量统计表数据不在此处装配，改由前端调用独立的 /relic/listPotteryWeight 接口获取。
        // 原因：重量统计表是新引入的子表，若在此处一并装配，一旦该表尚未建好（升级过程中）
        // 会导致整个遗迹详情接口失败、遗迹编辑页完全打不开。拆分为独立接口可避免这种连带故障。

        return detailVO;
    }

    @Override
    public String getTrenchCodeByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return null;
        }
        RelicInfoDO relicInfoDO = relicInfoMapper.selectByRelicCode(relicCode);
        return relicInfoDO == null ? null : relicInfoDO.getTrenchCode();
    }

    @Override
    public String getTrenchCodeByRelicDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        RelicInfoDO relicInfoDO = relicInfoMapper.selectByDbId(dbId);
        return relicInfoDO == null ? null : relicInfoDO.getTrenchCode();
    }

    @Override
    public Integer getStatusByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return null;
        }
        RelicInfoDO relicInfoDO = relicInfoMapper.selectByRelicCode(relicCode);
        return relicInfoDO == null ? null : relicInfoDO.getStatus();
    }

    @Override
    public Integer getStatusByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        RelicInfoDO relicInfoDO = relicInfoMapper.selectByDbId(dbId);
        return relicInfoDO == null ? null : relicInfoDO.getStatus();
    }

    /**
     * 保存遗迹附件记录
     * <p>组装附件 DO（文件地址保存对外可访问的相对 URL，补齐上传时间与审计字段）后落库。</p>
     *
     * @param relicCode        遗迹编号
     * @param fileType         文件类型（1~12）
     * @param subType          附件子分类（可选）：照片 fileType=9 为发掘阶段 1~5；绘图 fileType=10 为 1=电子版、2=扫描版；其余类型不允许携带
     * @param originalFilename 原始文件名（展示用）
     * @param storedName       落盘存储文件名
     */
    @Override
    public void saveRelicAttachment(String relicCode, Integer fileType, Integer subType, String originalFilename, String storedName) {
        // 组装附件记录并持久化
        RelicAttachmentDO attachmentDO = new RelicAttachmentDO();
        attachmentDO.setRelicCode(relicCode);
        attachmentDO.setFileType(fileType);
        attachmentDO.setSubType(subType);
        attachmentDO.setFileName(originalFilename);
        // 文件地址保存对外可访问的相对 URL 路径
        String relativeUrl = buildRelativeUrl(storedName);
        attachmentDO.setFileUrl(relativeUrl);
        attachmentDO.setUploadTime(LocalDateTime.now());
        Date date = new Date();
        attachmentDO.setCreateTime(date);
        attachmentDO.setUpdateTime(date);
        attachmentDO.setDeleteFlag(false);
        relicAttachmentMapper.insert(attachmentDO);
    }

    /**
     * 根据附件主键查询遗迹附件记录
     *
     * @param dbId 附件主键
     * @return 附件记录，若不存在则返回 null
     */
    @Override
    public RelicAttachmentDO getRelicAttachmentById(String dbId) {
        return relicAttachmentMapper.selectById(dbId);
    }

    /**
     * 逻辑删除遗迹附件记录
     * <p>将删除标志位置为 1（保留数据，便于审计与恢复）。</p>
     *
     * @param dbId 附件主键
     */
    @Override
    public void deleteRelicAttachment(String dbId) {
        // 逻辑删除：将删除标志位置为 1（保留数据，便于审计与恢复）
        UpdateWrapper<RelicAttachmentDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("DB_ID", dbId).set("DELETE_FLAG", 1);
        relicAttachmentMapper.update(null, updateWrapper);
    }

    /**
     * 按遗迹编号查询其全部未删除的附件记录
     * <p>用于「导入即覆盖」时清理同一文件类型的旧附件（同一位置只保留最终那一份）。</p>
     *
     * @param relicCode 遗迹编号
     * @return 附件记录列表，无数据时返回空集合
     */
    @Override
    public List<RelicAttachmentDO> selectAttachmentsByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        List<RelicAttachmentDO> list = relicAttachmentMapper.selectByRelicCode(relicCode.trim());
        return list == null ? java.util.Collections.<RelicAttachmentDO>emptyList() : list;
    }

    /**
     * 按遗迹编号查询其附件记录（文档类已去重，只保留最终那一份）
     * <p>与 {@link #selectAllAttachments} 使用同一套去重规则（含磁盘缺失回退），
     * 用于遗迹详情页展示，避免同一位置出现多份历史版本。</p>
     *
     * @param relicCode 遗迹编号
     * @return 去重后的附件记录列表，无数据时返回空集合
     */
    @Override
    public List<RelicAttachmentDO> selectLatestAttachmentsByRelicCode(String relicCode) {
        return dedupeAttachmentsByType(selectAttachmentsByRelicCode(relicCode));
    }

    /**
     * 读取遗迹附件的磁盘文件字节内容
     * <p>从附件记录的 fileUrl（形如 /uploads/relic-attachment/xxx.jpg）中提取存储文件名，
     * 再映射到本地存储根目录读取文件。</p>
     *
     * @param attachmentDO 附件记录（需包含 fileUrl）
     * @return 文件字节内容
     */
    @Override
    public byte[] readAttachmentBytes(RelicAttachmentDO attachmentDO) {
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
            throw new RuntimeException("读取遗迹附件文件失败：" + storedName, e);
        }
    }

    /**
     * 拼接附件对外访问的相对 URL（前缀 + 存储文件名）
     *
     * @param storedName 存储文件名
     * @return 相对 URL，如 /uploads/relic-attachment/xxx.jpg
     */
    private String buildRelativeUrl(String storedName) {
        String prefix = attachmentUrlPrefix.endsWith("/")
                ? attachmentUrlPrefix.substring(0, attachmentUrlPrefix.length() - 1)
                : attachmentUrlPrefix;
        return prefix + "/" + storedName;
    }

    /**
     * 查询可导出的全部遗迹附件（按当前登录角色隔离，支持按遗迹名称/年代/遗迹编号筛选）
     *
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @param leaderCode 负责人编号（非空时仅返回该负责人名下探方所属遗迹的附件）
     * @return 遗迹附件记录列表
     */
    @Override
    public List<RelicAttachmentDO> selectAllAttachments(String relicName, String era, String relicCode, String leaderName, String trenchCode, List<String> visibleCodes) {
        List<RelicAttachmentDO> all = relicAttachmentMapper.selectAllAttachments(relicName, era, relicCode, leaderName, trenchCode, visibleCodes);
        return dedupeAttachmentsByType(all);
    }

    /**
     * 附件按「遗迹编号 + 文件类型」去重：文档类只保留最终那一份
     * <p>★ 规则：文档类附件（FILE_TYPE 1~8：发掘记录/记录表/各登记表/各统计表/器物卡片/兽骨鉴定）
     * 同一 (RELIC_CODE, FILE_TYPE) 只保留一份，按上传时间倒序取最新的；
     * 影像类附件（FILE_TYPE 9~12：照片/绘图/三维/视频）允许多份，全部保留。</p>
     * <p>★ 磁盘回退：若最新那条记录的磁盘文件已丢失（附件记录还在、文件被清理），
     * 自动回退到该类型下磁盘文件仍存在的次新一条，避免导出时整类缺失；
     * 若该类型所有文件都已丢失，则该类型不产出任何条目（无可导出的内容）。</p>
     *
     * @param all 待去重的附件记录（可为空）
     * @return 去重后的附件记录列表
     */
    private List<RelicAttachmentDO> dedupeAttachmentsByType(List<RelicAttachmentDO> all) {
        if (all == null || all.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        // 1. 按 (遗迹编号, 文件类型) 分组，组内按上传时间倒序（新的在前）
        java.util.Map<String, List<RelicAttachmentDO>> grouped = new java.util.LinkedHashMap<>();
        for (RelicAttachmentDO att : all) {
            if (att == null) {
                continue;
            }
            String key = (att.getRelicCode() == null ? "" : att.getRelicCode().trim())
                    + "#" + att.getFileType();
            grouped.computeIfAbsent(key, k -> new java.util.ArrayList<>()).add(att);
        }

        // 2. 逐组取最终那一份（影像类整组保留）
        List<RelicAttachmentDO> result = new java.util.ArrayList<>();
        for (List<RelicAttachmentDO> group : grouped.values()) {
            if (group.isEmpty()) {
                continue;
            }
            Integer fileType = group.get(0).getFileType();
            if (fileType == null || fileType >= 9) {
                // 照片/绘图/三维/视频：允许多份，全部保留
                result.addAll(group);
                continue;
            }
            // 文档类：按上传时间倒序（上传时间为空时以创建时间为准），取第一条磁盘文件仍存在的
            group.sort((a, b) -> {
                long ta = attachmentTimeMillis(a);
                long tb = attachmentTimeMillis(b);
                return Long.compare(tb, ta);
            });
            for (RelicAttachmentDO candidate : group) {
                if (attachmentFileExists(candidate)) {
                    result.add(candidate);
                    break;
                }
            }
        }
        return result;
    }

    /**
     * 取附件记录的时间戳（优先 UPLOAD_TIME，其次 CREATE_TIME），用于排序
     */
    private long attachmentTimeMillis(RelicAttachmentDO att) {
        if (att.getUploadTime() != null) {
            // JDK8 的 LocalDateTime 无 toInstant，需先 atZone 到系统默认时区
            return att.getUploadTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        }
        Date create = att.getCreateTime();
        return create == null ? 0L : create.getTime();
    }

    /**
     * 判断附件记录的磁盘文件是否仍然存在
     */
    private boolean attachmentFileExists(RelicAttachmentDO att) {
        if (att == null || att.getFileUrl() == null || att.getFileUrl().trim().isEmpty()) {
            return false;
        }
        String storedName = att.getFileUrl();
        int slash = storedName.lastIndexOf('/');
        if (slash >= 0) {
            storedName = storedName.substring(slash + 1);
        }
        Path filePath = Paths.get(attachmentUploadPath).resolve(storedName);
        return Files.isRegularFile(filePath);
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
     * 将遗迹附件按"遗迹编号 / 附件类型"两级目录写入 ZIP 输出流。
     * <p>条目路径形如 {@code 遗迹编号/附件类型中文名/文件名}；文件名使用原始文件名（同名冲突时追加序号）。
     * 附件文件从磁盘按 fileUrl 末段解析后流式写入，避免整包加载进内存。磁盘缺失的文件自动跳过。</p>
     * <p>本方法会自行创建并 finish 一个全新的 {@link ZipOutputStream}；若需向已打开的 ZOS 追加条目（如组合导出），
     * 请改用 {@link #appendRelicAttachmentEntries}。</p>
     *
     * @param attachments 遗迹附件记录列表
     * @param out         目标输出流（调用方负责 flush/close）
     */
    @Override
    public int writeRelicAttachmentsZip(List<RelicAttachmentDO> attachments, OutputStream out) {
        if (attachments == null || attachments.isEmpty()) {
            return 0;
        }
        // 记录已使用的条目名，避免同一目录内文件名冲突
        Set<String> usedEntries = new HashSet<>();
        ZipOutputStream zos = new ZipOutputStream(out, StandardCharsets.UTF_8);
        try {
            int written = appendRelicAttachmentEntries(attachments, zos, usedEntries);
            zos.finish();
            zos.flush();
            return written;
        } catch (IOException e) {
            throw new RuntimeException("生成遗迹附件压缩包失败", e);
        }
    }

    /**
     * 将遗迹附件条目追加写入【已打开】的 ZIP 输出流（不创建、不 finish/close ZOS，由调用方控制）。
     * <p>文档类条目路径形如 {@code 遗迹编号/附件类型中文名/文件名}；影像类（照片/绘图影像/三维影像/视频影像）
     * 统一置于 {@code 遗迹编号/影像资料/类型中文名/[阶段]/文件名} 下（照片带发掘阶段子目录）。
     * 文件名使用原始文件名（同名冲突时追加序号）。附件文件从磁盘按 fileUrl 末段解析后流式写入。磁盘缺失的文件自动跳过。</p>
     *
     * @param attachments 遗迹附件记录列表
     * @param zos         已打开的 ZipOutputStream
     * @param usedEntries 已占用条目名集合（共享，用于文件名冲突去重）
     * @return 实际成功写入 ZIP 的附件条目数（磁盘缺失被跳过的条目不计入）
     */
    @Override
    public int appendRelicAttachmentEntries(List<RelicAttachmentDO> attachments, ZipOutputStream zos, Set<String> usedEntries) {
        if (attachments == null || attachments.isEmpty()) {
            return 0;
        }
        int written = 0;
        try {
            for (RelicAttachmentDO att : attachments) {
                if (att == null) {
                    continue;
                }
                // 1. 一级目录：遗迹编号
                String relicCode = (att.getRelicCode() == null || att.getRelicCode().trim().isEmpty())
                        ? "未知遗迹" : att.getRelicCode().trim();
                // 2. 二级目录：附件类型中文名（映射失败时使用"其他"）
                RelicAttachmentTypeEnum typeEnum = RelicAttachmentTypeEnum.getByCode(att.getFileType());
                String typeName = typeEnum != null ? typeEnum.getTypeName() : "其他";
                StringBuilder dirBuilder = new StringBuilder(sanitizeZipName(relicCode));
                // 2.0 影像类（FILE_TYPE 9~12：照片/绘图影像/三维影像/视频影像）统一置于"影像资料"文件夹下
                boolean isMedia = typeEnum != null && typeEnum.getCode() != null && typeEnum.getCode() >= 9;
                if (isMedia) {
                    dirBuilder.append("/").append(sanitizeZipName(MEDIA_ROOT_NAME));
                }
                dirBuilder.append("/").append(sanitizeZipName(typeName));
                // 2.1 照片（FILE_TYPE=9）按发掘阶段追加子目录：.../影像资料/照片/阶段/文件名；
                //     阶段缺失（历史数据）时归入"未分类"
                if (typeEnum == RelicAttachmentTypeEnum.IMAGE_MATERIAL && att.getSubType() != null) {
                    RelicPhotoPhaseEnum phase = RelicPhotoPhaseEnum.getByCode(att.getSubType());
                    dirBuilder.append("/").append(sanitizeZipName(phase != null ? phase.getPhaseName() : "未分类"));
                }
                // 3. 文件名：优先原始文件名，缺失时回退为主键
                String rawName = (att.getFileName() == null || att.getFileName().trim().isEmpty())
                        ? (att.getDbId() != null ? att.getDbId() : "file")
                        : att.getFileName().trim();
                // 3.1 统计表附件（陶片数量/陶片重量/器型统计表）：重命名为「遗迹编号+统计表名」，
                //     避免原始文件名携带其他探方/遗迹标识造成误导（如导出 H398 压缩包内却是 M25xxx.docx）
                if (typeEnum == RelicAttachmentTypeEnum.POTTERY_COUNT
                        || typeEnum == RelicAttachmentTypeEnum.POTTERY_WEIGHT
                        || typeEnum == RelicAttachmentTypeEnum.POTTERY_TYPE_STATISTICS) {
                    rawName = relicCode + typeName + "表" + statsTableExtension(att.getFileName());
                }
                String entryName = uniqueEntryName(usedEntries,
                        dirBuilder + "/" + sanitizeZipName(rawName));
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
            throw new RuntimeException("生成遗迹附件压缩包失败", e);
        }
        return written;
    }

    /**
     * 组合导出：将遗迹基本信息 Excel 与各遗迹附件打包为单个 ZIP。
     * <p>ZIP 顶层固定写入 Excel 文件「遗迹数据_YYYYMMDD.xls」（即原"导出"按钮产出的遗迹基本信息表，不含"发掘方式"列）；
     * 随后将各遗迹附件按 {@code 遗迹编号/附件类型中文名/文件名} 两级目录追加进同一压缩包。</p>
     *
     * @param relics       遗迹 VO 列表（用于生成顶层 Excel，可为空——此时 Excel 仅含表头）
     * @param attachments  附件记录列表（可为空）
     * @param out          目标输出流（调用方负责 flush/close）
     * @return 实际成功写入 ZIP 的附件条目数（Excel 不计入；磁盘缺失被跳过的条目不计入）
     */
    @Override
    public int exportCombinedZip(List<RelicInfoVO> relics, List<RelicAttachmentDO> attachments, OutputStream out) {
        return exportCombinedZip(relics, attachments, null, out);
    }

    @Override
    public int exportCombinedZip(List<RelicInfoVO> relics, List<RelicAttachmentDO> attachments,
                                 Map<String, byte[]> statDocs, OutputStream out) {
        Set<String> usedEntries = new HashSet<>();
        ZipOutputStream zos = new ZipOutputStream(out, StandardCharsets.UTF_8);
        try {
            // 1. 顶层：遗迹基本信息 Excel（始终生成，至少含表头，沿用原"导出"按钮的文件名）
            String dateStr = new SimpleDateFormat("yyyyMMdd").format(new Date());
            String excelEntry = uniqueEntryName(usedEntries, "遗迹数据_" + dateStr + ".xls");
            zos.putNextEntry(new ZipEntry(excelEntry));
            zos.write(buildRelicExcelXml(relics).getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            // 2. 采集资料中的统计表文档：service 层从数据库实时生成，写入"遗迹编号/统计表/文件名"
            int statWritten = 0;
            if (statDocs != null && !statDocs.isEmpty()) {
                for (Map.Entry<String, byte[]> e : statDocs.entrySet()) {
                    if (e.getKey() == null || e.getValue() == null) {
                        continue;
                    }
                    String entryName = uniqueEntryName(usedEntries, e.getKey());
                    zos.putNextEntry(new ZipEntry(entryName));
                    zos.write(e.getValue());
                    zos.closeEntry();
                    statWritten++;
                }
            }
            // 3. 其余附件：排除已被动态文档取代的统计表类原始附件（ft=3~8），避免"非最新数据"与重复
            List<RelicAttachmentDO> restAttachments = new ArrayList<>();
            if (attachments != null) {
                for (RelicAttachmentDO att : attachments) {
                    if (att == null || att.getFileType() == null) {
                        continue;
                    }
                    if (att.getFileType() >= 3 && att.getFileType() <= 8) {
                        continue;
                    }
                    restAttachments.add(att);
                }
            }
            int written = appendRelicAttachmentEntries(restAttachments, zos, usedEntries);
            zos.finish();
            zos.flush();
            return statWritten + written;
        } catch (IOException e) {
            throw new RuntimeException("生成遗迹组合导出压缩包失败", e);
        }
    }

    /**
     * 根据遗迹 VO 列表生成遗迹基本信息 Excel（SpreadsheetML XML，与前端"导出"按钮保持一致：
     * 列顺序与中文表头一致，且刻意排除"发掘方式"列）。
     *
     * @param relics 遗迹 VO 列表（可为空）
     * @return Excel XML 字符串（UTF-8）
     */
    private String buildRelicExcelXml(List<RelicInfoVO> relics) {
        final String[] headers = {"年度", "遗迹编号", "遗迹名称", "年代", "遗迹平面形状", "遗迹剖面形状",
                "开口层位", "所属探方", "工作区域", "负责人", "扰乱情况", "堆积特点", "与其他遗迹关系"};
        StringBuilder sb = new StringBuilder();
        sb.append("<Row>");
        for (String h : headers) {
            sb.append(xmlCell(h));
        }
        sb.append("</Row>");
        if (relics != null) {
            for (RelicInfoVO r : relics) {
                String[] vals = {
                        r.getYear() == null ? "" : String.valueOf(r.getYear()),
                        r.getRelicCode(), r.getRelicName(), r.getEra(),
                        r.getPlaneShape(), r.getProfileShape(), r.getOpenLayer(),
                        r.getTrenchCode(), r.getAreaCode(), r.getLeaderName(),
                        r.getDisturbSituation(), r.getAccumFeature(), r.getRelicRelation()
                };
                sb.append("<Row>");
                for (String v : vals) {
                    sb.append(xmlCell(v));
                }
                sb.append("</Row>");
            }
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?mso-application progid=\"Excel.Sheet\"?>\n"
                + "<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" "
                + "xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">"
                + "<Worksheet ss:Name=\"遗迹数据\"><Table>" + sb + "</Table></Worksheet>"
                + "</Workbook>";
    }

    /**
     * 生成单个 Excel 单元格 XML（数值自动判定为 Number 类型，其余为 String，并对特殊字符转义）。
     */
    private static String xmlCell(String v) {
        String s = (v == null) ? "" : v;
        boolean isNum = !s.isEmpty() && s.matches("-?\\d+(\\.\\d+)?");
        return "<Cell><Data ss:Type=\"" + (isNum ? "Number" : "String") + "\">" + xmlEscape(s) + "</Data></Cell>";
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
     * 按年代（ERA）分组统计未删除遗迹的数量构成
     *
     * @return 年代与对应数量的列表（按数量降序）
     */
    @Override
    public List<RelicEraCount> countByEra() {
        return relicInfoMapper.selectEraComposition();
    }
}
