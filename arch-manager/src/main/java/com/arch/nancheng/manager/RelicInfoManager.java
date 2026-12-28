package com.arch.nancheng.manager;

import com.arch.nancheng.domain.relic.RelicAttachmentDO;
import com.arch.nancheng.domain.relic.RelicEraCount;
import com.arch.nancheng.domain.relic.RelicInfoDO;
import com.arch.nancheng.domain.relic.RelicInfoDetailVO;
import com.arch.nancheng.domain.relic.RelicInfoRequestVO;
import com.arch.nancheng.domain.relic.RelicInfoVO;

import java.io.OutputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipOutputStream;

/**
 * 遗迹信息 Manager 接口
 * <p>
 * 处于 dao 层与 service 层之间，负责组合、编排 dao 层的基础数据访问能力，
 * 供上层 service 调用。
 * </p>
 */
public interface RelicInfoManager {

    /**
     * 分页查询所有遗迹数据
     * <p>按偏移量与每页数量返回一页数据（业务字段已转换为 VO），供上层 service 组装分页结果。
     * 支持按遗迹名称 / 年代 / 遗迹编号模糊检索（条件为空时忽略）。</p>
     *
     * @param offset        偏移量（由 service 计算：(pageNum - 1) * pageSize）
     * @param size          每页数量
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级；非空时仅查可见集合名下探方所属的遗迹）
     * @param relicName     遗迹名称（模糊检索，可空）
     * @param era           年代（模糊检索，可空）
     * @param relicCode     遗迹编号（模糊检索，可空）
     * @return 当前页遗迹信息列表
     */
    List<RelicInfoVO> selectAllPaged(long offset, long size, List<String> visibleCodes, String relicName, String era, String relicCode, String leaderName, String trenchCode, Integer status);

    /**
     * 统计未删除遗迹数据总条数
     * <p>过滤条件与 {@link #selectAllPaged} 保持一致。</p>
     *
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级）
     * @param relicName     遗迹名称（模糊检索，可空）
     * @param era           年代（模糊检索，可空）
     * @param relicCode     遗迹编号（模糊检索，可空）
     * @param status        审批状态（可空）
     * @return 总记录数
     */
    long countAll(List<String> visibleCodes, String relicName, String era, String relicCode, String leaderName, String trenchCode, Integer status);

    /**
     * 统计未删除遗迹数据总条数（向后兼容单参重载，等价于 {@code countAll(visibleCodes, null, null, null)}）。
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级）
     * @return 总记录数
     */
    long countAll(List<String> visibleCodes);

    /**
     * 查询全部符合条件的遗迹数据（无分页，用于导出）
     * <p>过滤条件与 {@link #selectAllPaged} 保持一致，仅去掉分页，结果已转换为 VO。</p>
     *
     * @param relicName     遗迹名称（模糊检索，可空）
     * @param era           年代（模糊检索，可空）
     * @param relicCode     遗迹编号（模糊检索，可空）
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级）
     * @return 遗迹信息 VO 列表
     */
    List<RelicInfoVO> selectFiltered(String relicName, String era, String relicCode, String leaderName, String trenchCode, List<String> visibleCodes);

    /**
     * 根据遗迹编号查询未删除的遗迹记录
     * <p>供 service 层在新增前做编号唯一性校验。</p>
     *
     * @param relicCode 遗迹编号
     * @return 对应遗迹记录，不存在则返回 null
     */
    RelicInfoDO selectByRelicCode(String relicCode);

    /**
     * 根据主键查询未删除的遗迹记录（供删除前取出遗迹编号以级联清理关联数据）
     *
     * @param dbId 遗迹主键
     * @return 对应遗迹记录，不存在或已删除则返回 null
     */
    RelicInfoDO selectByDbId(String dbId);

    /**
     * 保存新增的遗迹信息
     * <p>将请求 VO 转换为 DO，补齐主键、时间与删除标志后落库。</p>
     *
     * @param requestVO 遗迹新增请求对象
     */
    void saveRelicInfo(RelicInfoRequestVO requestVO);

    /**
     * 根据主键更新遗迹信息
     * <p>将请求 VO 转换为 DO，补充更新时间后，按主键（DB_ID）更新业务字段。</p>
     *
     * @param requestVO 遗迹修改请求对象（需包含主键 dbId）
     */
    void updateRelicInfo(RelicInfoRequestVO requestVO);

    /**
     * 逻辑删除遗迹信息
     * <p>按主键将删除标志位置 1（保留数据，便于审计与恢复），列表等查询自动排除已删除记录。</p>
     *
     * @param dbId 遗迹主键
     */
    void deleteRelicInfo(String dbId);

    /**
     * 根据主键查询遗迹完整详情
     * <p>聚合遗迹基本信息（含关联探方派生的工作区域/负责人）与附件信息。</p>
     *
     * @param dbId 遗迹主键
     * @return 遗迹详情 VO，若主键不存在则基本信息为 null
     */
    RelicInfoDetailVO selectDetailByDbId(String dbId);

    /**
     * 根据遗迹编号查询其所属探方编号（遗迹数据归属 = 所属探方的负责人）
     * <p>供数据编辑权限校验判断"当前用户是否有权编辑该遗迹数据"使用。</p>
     *
     * @param relicCode 遗迹编号
     * @return 所属探方编号；遗迹不存在或参数为空时返回 null
     */
    String getTrenchCodeByRelicCode(String relicCode);

    /**
     * 根据遗迹主键查询其所属探方编号
     *
     * @param dbId 遗迹主键
     * @return 所属探方编号；遗迹不存在或参数为空时返回 null
     */
    String getTrenchCodeByRelicDbId(String dbId);

    /**
     * 根据遗迹编号查询该遗迹当前审批状态（relic_info.STATUS，见 ApprovalStatusEnum）。
     * <p>供编辑权限守卫判断"遗迹是否处于审批中/终审中（此时禁止修改）"使用。</p>
     *
     * @param relicCode 遗迹编号
     * @return 审批状态码（0保存/1审批中/2初审通过待终审/3终审中/4已通过/5已驳回）；遗迹不存在或参数为空时返回 null
     */
    Integer getStatusByRelicCode(String relicCode);

    /**
     * 根据遗迹主键查询该遗迹当前审批状态（relic_info.STATUS，见 ApprovalStatusEnum）。
     *
     * @param dbId 遗迹主键
     * @return 审批状态码；遗迹不存在或参数为空时返回 null
     */
    Integer getStatusByDbId(String dbId);

    /**
     * 保存遗迹附件记录
     * <p>组装附件 DO（补齐上传时间与审计字段）后落库，文件本体已由 service 层落盘。</p>
     *
     * @param relicCode        遗迹编号
     * @param fileType         文件类型（1~12，见 relic_attachment.FILE_TYPE）
     * @param subType          附件子分类（可选）：照片 fileType=9 为发掘阶段 1~5；绘图 fileType=10 为 1=电子版、2=扫描版；其余类型不允许携带
     * @param originalFilename 原始文件名（展示用）
     * @param storedName       落盘存储文件名
     */
    void saveRelicAttachment(String relicCode, Integer fileType, Integer subType, String originalFilename, String storedName);

    /**
     * 根据附件主键查询遗迹附件记录
     *
     * @param dbId 附件主键
     * @return 附件记录，若不存在则返回 null
     */
    RelicAttachmentDO getRelicAttachmentById(String dbId);

    /**
     * 逻辑删除遗迹附件记录
     * <p>将删除标志位置为 1（保留数据，便于审计与恢复）。</p>
     *
     * @param dbId 附件主键
     */
    void deleteRelicAttachment(String dbId);

    /**
     * 按遗迹编号查询其全部未删除的附件记录
     * <p>用于「导入即覆盖」时清理同一文件类型的旧附件（同一位置只保留最终那一份）。</p>
     *
     * @param relicCode 遗迹编号
     * @return 附件记录列表，无数据时返回空集合
     */
    List<RelicAttachmentDO> selectAttachmentsByRelicCode(String relicCode);

    /**
     * 按遗迹编号查询其附件记录（文档类已去重，只保留最终那一份）
     * <p>用于遗迹详情页展示：文档类附件（FILE_TYPE 1~8）同一类型只返回最终那一份
     * （磁盘文件丢失时自动回退到次新的可用文件），影像类附件（FILE_TYPE 9~12）全部返回。</p>
     *
     * @param relicCode 遗迹编号
     * @return 去重后的附件记录列表，无数据时返回空集合
     */
    List<RelicAttachmentDO> selectLatestAttachmentsByRelicCode(String relicCode);

    /**
     * 读取遗迹附件的磁盘文件字节内容
     * <p>从附件记录的 fileUrl 中提取存储文件名，再映射到本地存储根目录读取文件。</p>
     *
     * @param attachmentDO 附件记录（需包含 fileUrl）
     * @return 文件字节内容
     */
    byte[] readAttachmentBytes(RelicAttachmentDO attachmentDO);

    /**
     * 查询可导出的全部遗迹附件（按当前登录角色隔离，支持按遗迹名称/年代/遗迹编号筛选）
     * <p>学生角色仅返回本人名下探方所属遗迹的附件（通过 leaderCode 隔离，避免越权）。</p>
     *
     * @param relicName     遗迹名称（模糊检索，可空）
     * @param era           年代（模糊检索，可空）
     * @param relicCode     遗迹编号（模糊检索，可空）
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级；非空时仅返回可见集合名下探方所属遗迹的附件）
     * @return 遗迹附件记录列表
     */
    List<RelicAttachmentDO> selectAllAttachments(String relicName, String era, String relicCode, String leaderName, String trenchCode, List<String> visibleCodes);

    /**
     * 将遗迹附件按"遗迹编号 / 附件类型"两级目录写入 ZIP 输出流。
     * <p>条目路径形如 {@code 遗迹编号/附件类型中文名/文件名}；文件名使用原始文件名（同名冲突时追加序号）。
     * 附件文件从磁盘按 fileUrl 末段解析后流式写入，避免整包加载进内存。磁盘缺失的文件自动跳过。</p>
     *
     * @param attachments 遗迹附件记录列表
     * @param out         目标输出流（调用方负责 flush/close）
     * @return 实际成功写入 ZIP 的附件条目数（磁盘缺失被跳过的条目不计入）
     */
    int writeRelicAttachmentsZip(List<RelicAttachmentDO> attachments, OutputStream out);

    /**
     * 将遗迹附件条目写入【已打开】的 ZIP 输出流（不创建/不关闭 ZOS，由调用方控制 finish/close），供组合导出复用。
     * <p>条目路径沿用单独导出的结构 {@code 遗迹编号/附件类型中文名/文件名}；磁盘缺失的文件自动跳过。</p>
     *
     * @param attachments 遗迹附件记录列表
     * @param zos         已打开的 ZipOutputStream（调用方负责 finish/close）
     * @param usedEntries 已占用条目名集合（调用方传入共享集合，用于文件名冲突去重）
     * @return 实际成功写入 ZIP 的附件条目数（磁盘缺失被跳过的条目不计入）
     */
    int appendRelicAttachmentEntries(List<RelicAttachmentDO> attachments, ZipOutputStream zos, Set<String> usedEntries);

    /**
     * 组合导出：将遗迹基本信息 Excel 与各遗迹附件打包为单个 ZIP（顶层为 Excel，附件沿用"遗迹编号/附件类型/文件名"结构）。
     * <p>ZIP 顶层固定写入 Excel 文件「遗迹数据_YYYYMMDD.xls」（即原"导出"按钮产出的遗迹基本信息表，不含"发掘方式"列）；
     * 随后将各遗迹附件按 {@code 遗迹编号/附件类型中文名/文件名} 两级目录追加进同一压缩包。</p>
     *
     * @param relics       遗迹 VO 列表（用于生成顶层 Excel，可为空——此时 Excel 仅含表头）
     * @param attachments  附件记录列表（可为空）
     * @param out          目标输出流（调用方负责 flush/close，本方法内部会 finish ZOS）
     * @return 实际成功写入 ZIP 的附件条目数（Excel 不计入；磁盘缺失被跳过的条目不计入）
     */
    int exportCombinedZip(List<RelicInfoVO> relics, List<RelicAttachmentDO> attachments, OutputStream out);

    /**
     * 组合导出（含动态生成的采集资料统计表文档）：与 {@link #exportCombinedZip(List, List, OutputStream)} 一致，
     * 但统计表文档由 service 层从数据库实时生成后以 {@code entryName -> 字节} 形式传入，
     * 写入 {@code 遗迹编号/统计表/} 目录，取代原上传的原始统计表附件。
     *
     * @param relics      遗迹 VO 列表
     * @param attachments 附件记录列表
     * @param statDocs    动态生成的统计表文档（key=ZIP 内相对路径，value=文件字节），可为空
     * @param out         目标输出流
     * @return 实际成功写入 ZIP 的附件条目数（统计表文档与顶层 Excel 不计入）
     */
    int exportCombinedZip(List<RelicInfoVO> relics, List<RelicAttachmentDO> attachments,
                          Map<String, byte[]> statDocs, OutputStream out);

    /**
     * 按年代（ERA）分组统计未删除遗迹的数量构成
     * <p>供数据总览"遗迹年代构成"扇形图使用；年代为空的记录归并为"未填年代"。</p>
     *
     * @return 年代与对应数量的列表（按数量降序）
     */
    List<RelicEraCount> countByEra();
}
