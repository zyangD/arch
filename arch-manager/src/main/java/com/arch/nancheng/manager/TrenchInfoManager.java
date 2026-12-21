package com.arch.nancheng.manager;

import com.arch.nancheng.domain.trench.*;

import java.io.OutputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipOutputStream;

/**
 * 探方信息 Manager 接口
 * <p>
 * 处于 dao 层与 service 层之间，负责组合、编排 dao 层的基础数据访问能力，
 * 供上层 service 调用。
 * </p>
 */
public interface TrenchInfoManager {

    /**
     * 查询所有探方数据
     *
     * @return 探方信息列表
     */
    List<TrenchInfoVO> selectAll();

    /**
     * 根据可见用户编码集合查询探方数据（本人 + 全部下级）
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级）
     * @return 探方信息列表
     */
    List<TrenchInfoVO> selectByVisibleCodes(List<String> visibleCodes);

    /**
     * 根据探方编号查询探方完整详情
     * <p>包含探方基本信息、附件、绘图登记、摄影登记、登记模块、RTK 登记、小件登记等信息。</p>
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 探方详情 VO，若探方编号不存在则基本信息为 null
     */
    TrenchInfoDetailVO selectDetailByTrenchCode(String trenchCode);

    /**
     * 根据探方编号查询该探方负责人编号（LEADER_CODE，即数据归属人用户编码）
     * <p>供数据编辑权限校验判断"当前用户是否有权编辑该探方数据"使用。</p>
     *
     * @param trenchCode 探方编号
     * @return 负责人用户编码（ownerUserCode）；探方不存在或参数为空时返回 null
     */
    String getLeaderCodeByTrenchCode(String trenchCode);

    /**
     * 根据探方编号查询该探方当前审批状态（trench_info.STATUS，见 ApprovalStatusEnum）。
     * <p>供编辑权限守卫判断"探方是否处于审批中/终审中（此时禁止修改）"使用。</p>
     *
     * @param trenchCode 探方编号
     * @return 审批状态码（0保存/1审批中/2初审通过待终审/3终审中/4已通过/5已驳回）；探方不存在或参数为空时返回 null
     */
    Integer getStatusByTrenchCode(String trenchCode);

    /**
     * 根据探方子表（附件 / 各类登记项）主键反查其所属探方编号
     * <p>供数据编辑权限校验判断"当前用户能否编辑该子表记录"使用：依次在附件表与 5 张登记项表中按主键查找，
     * 命中任一则返回其 trenchCode。</p>
     *
     * @param dbId 子表记录主键
     * @return 所属探方编号；未命中任一子表时返回 null
     */
    String getTrenchCodeByChildDbId(String dbId);

    /**
     * 分页查询所有探方数据
     * <p>按偏移量与每页数量返回一页数据（业务字段已转换为 VO），供上层 service 组装分页结果。</p>
     *
     * @param offset        偏移量（由 service 计算：(pageNum - 1) * pageSize）
     * @param size          每页数量
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级；非空时仅查可见集合名下）
     * @return 当前页探方信息列表
     */
    List<TrenchInfoVO> selectAllPaged(long offset, long size, List<String> visibleCodes);

    /**
     * 分页查询探方数据（支持按负责人/探方编号/发掘区号筛选）
     *
     * @param offset        偏移量
     * @param size          每页数量
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级；非空时仅查可见集合名下）
     * @param trenchCode    探方编号
     * @param areaCode      发掘区号
     * @return 当前页探方信息列表
     */
    List<TrenchInfoVO> selectAllPaged(long offset, long size, List<String> visibleCodes, String trenchCode, String areaCode, String leaderName, Integer status);

    /**
     * 统计未删除探方数据总条数
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅统计可见集合名下）
     * @return 总记录数
     */
    long countAll(List<String> visibleCodes);

    /**
     * 统计未删除探方数据总条数（支持按负责人/探方编号/发掘区号筛选）
     *
     * @param visibleCodes  可见用户编码集合
     * @param trenchCode    探方编号
     * @param areaCode      发掘区号
     * @return 总记录数
     */
    long countAll(List<String> visibleCodes, String trenchCode, String areaCode, String leaderName, Integer status);

    /**
     * 查询所有符合筛选条件的探方数据（无分页，用于导出）
     *
     * @param trenchCode   探方编号
     * @param areaCode     发掘区号
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅查可见集合名下）
     * @return 探方信息列表
     */
    List<TrenchInfoVO> selectFiltered(String trenchCode, String areaCode, String leaderName, List<String> visibleCodes);

    /**
     * 导出探方数据：根据筛选条件查询全部探方，并聚合每个探方的完整详情（基本信息 + 各类登记项），
     * 供前端生成多 sheet 的 Excel 文件。
     *
     * @param trenchCode   探方编号
     * @param areaCode     发掘区号
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅查可见集合名下，角色自动隔离）
     * @return 探方详情 VO 列表
     */
    List<TrenchInfoDetailVO> exportData(String trenchCode, String areaCode, String leaderName, List<String> visibleCodes);

    /**
     * 保存探方附件信息
     * <p>将附件记录落库到探方附件表，主键由 MyBatis-Plus 的 ASSIGN_UUID 策略生成。</p>
     *
     * @param trenchCode       探方编码，用于标识所属的探方
     * @param fileType         文件类型，用于区分不同种类的附件
     * @param subType          附件子分类：照片(1四壁照,2探方层下照,3小件照,4建模照,5室内整理照)；绘图(1电子版,2扫描版)；null=未分类
     * @param originalFilename 原始文件名，即用户上传时的文件名
     * @param storedName       存储文件名，即文件在服务器上存储的名称
     */
    void saveTrenchAttachment(String trenchCode, Integer fileType, Integer subType, String originalFilename, String storedName);

    /**
     * 根据主键查询探方附件记录
     *
     * @param dbId 附件主键
     * @return 附件记录，若不存在则返回 null
     */
    TrenchAttachmentDO getAttachmentById(String dbId);

    /**
     * 查询符合条件的全部探方附件（支持按探方编号/发掘区号/负责人筛选，排除已删除）
     * <p>通过 LEFT JOIN trench_info 关联负责人与发掘区号，便于学生角色隔离为本人名下数据。</p>
     *
     * @param trenchCode   探方编号（可空）
     * @param areaCode     发掘区号（可空）
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；可空；非空时仅查可见集合名下，用于角色隔离）
     * @return 探方附件记录列表
     */
    List<TrenchAttachmentDO> selectAllAttachments(String trenchCode, String areaCode, String leaderName, List<String> visibleCodes);

    /**
     * 将探方附件按"探方编号 / 附件类型"两级目录写入 ZIP 输出流。
     * <p>每个附件在 ZIP 中的条目路径为 {@code 探方编号/附件类型中文名/文件名}，
     * 文件名使用原始文件名（同名时自动追加序号去重）。附件文件从磁盘读取后流式写入，避免整包加载进内存。
     * 磁盘缺失的文件会被跳过（不写入 ZIP）。</p>
     *
     * @param attachments 探方附件记录列表（需包含 trenchCode、fileType、fileName、fileUrl）
     * @param out         目标输出流（通常为 HttpServletResponse 的输出流，调用方负责 flush/close）
     * @return 实际成功写入 ZIP 的附件条目数（磁盘缺失被跳过的条目不计入）
     */
    int writeAttachmentsZip(List<TrenchAttachmentDO> attachments, OutputStream out);

    /**
     * 将探方附件条目追加写入【已打开】的 ZIP 输出流（不创建、不 finish/close ZOS，由调用方控制）。
     * <p>条目路径形如 {@code 探方编号/附件类型中文名/文件名}；文件名使用原始文件名（同名冲突时追加序号）。
     * 附件文件从磁盘按 fileUrl 末段解析后流式写入；磁盘缺失的文件自动跳过。</p>
     *
     * @param attachments 探方附件记录列表
     * @param zos         已打开的 ZipOutputStream
     * @param usedEntries 已占用条目名集合（共享，用于文件名冲突去重）
     * @return 实际成功写入 ZIP 的附件条目数（磁盘缺失被跳过的条目不计入）
     */
    int appendTrenchAttachmentEntries(List<TrenchAttachmentDO> attachments, ZipOutputStream zos, Set<String> usedEntries);

    /**
     * 组合导出：将探方基本信息 Excel（多 sheet）、每个探方的登记模块/统计表文档与各探方附件打包为单个 ZIP。
     * <p>ZIP 结构：顶层「探方数据_YYYYMMDD.xls」；每探方 {@code 探方编号/登记模块/模块名.xls}（行式登记模块，仅有数据者）、
     * {@code 探方编号/统计表/原始文件名}（上传的统计表文档 ft=2~5）；其余附件按 {@code 探方编号/父文件夹/[子分类]/文件名} 追加。</p>
     *
     * @param details     探方详情 VO 列表（用于生成顶层 Excel 与登记模块 Excel，可为空）
     * @param attachments 附件记录列表（可为空）
     * @param out         目标输出流（调用方负责 flush/close）
     * @return 实际成功写入 ZIP 的附件条目数（登记模块 Excel 与顶层 Excel 不计入；磁盘缺失被跳过的条目不计入）
     */
    int exportCombinedZip(List<TrenchInfoDetailVO> details, List<TrenchAttachmentDO> attachments, OutputStream out);

    /**
     * 组合导出（含动态生成的登记模块 Word 文档与统计表文档）：与 {@link #exportCombinedZip(List, List, OutputStream)} 一致，
     * 但登记模块 Word 文档与统计表文档由 service 层从数据库实时生成后以 {@code entryName -> 字节} 形式传入，
     * 分别写入 {@code 探方编号/登记模块/} 与 {@code 探方编号/统计表/} 目录，取代旧的行式登记模块 Excel 与上传的原始统计表附件。
     *
     * @param details     探方详情 VO 列表
     * @param attachments 附件记录列表
     * @param dynamicDocs 动态生成的文档（key=ZIP 内相对路径，value=文件字节），可为空
     * @param out         目标输出流
     * @return 实际成功写入 ZIP 的附件条目数（动态文档、顶层 Excel 不计入）
     */
    int exportCombinedZip(List<TrenchInfoDetailVO> details, List<TrenchAttachmentDO> attachments,
                          Map<String, byte[]> dynamicDocs, OutputStream out);

    /**
     * 逻辑删除探方附件记录（将删除标志位置为 1）
     * <p>数据保留，便于审计与恢复，仅通过 {@code DELETE_FLAG} 标记删除。</p>
     *
     * @param dbId 附件主键
     */
    void deleteTrenchAttachment(String dbId);

    /**
     * 读取探方附件的磁盘文件字节内容
     * <p>根据附件记录中的文件相对 URL，映射到本地存储目录后读取文件内容，供上层下载使用。</p>
     *
     * @param attachmentDO 附件记录（需包含 fileUrl）
     * @return 文件字节内容
     */
    byte[] readAttachmentBytes(TrenchAttachmentDO attachmentDO);

    /**
     * 保存探方登记项数据
     * <p>补充审计字段（创建时间、更新时间、删除标志）后落库，主键由 MyBatis-Plus 的 ASSIGN_UUID 策略生成。</p>
     *
     * @param registerRequestVO 探方登记项数据对象
     * @return 落库后的探方登记项 DO（含生成的主键 dbId）
     */
    void saveTrenchRegister(TrenchRegisterRequestVO registerRequestVO);

    /**
     * 逻辑删除探方登记项记录（将删除标志位置为 1）
     * <p>数据保留，便于审计与恢复，仅通过 {@code DELETE_FLAG} 标记删除。</p>
     *
     * @param dbId 登记项主键
     */
    void deleteTrenchRegister(String dbId);

    /**
     * 根据主键更新探方登记项数据
     * <p>补充更新时间后，按主键更新记录的业务字段。</p>
     *
     * @param registerRequestVO 探方登记项数据对象（需包含主键 dbId）
     */
    void updateTrenchRegister(TrenchRegisterRequestVO registerRequestVO);

    // ==================== 小件登记 ====================

    /**
     * 保存小件出土登记项
     *
     * @param requestVO 小件登记数据对象
     */
    void saveSmallFindRegister(TrenchSmallFindRegisterRequestVO requestVO);

    /**
     * 逻辑删除小件出土登记项（删除标志位置为 1）
     *
     * @param dbId 登记项主键
     */
    void deleteSmallFindRegister(String dbId);

    /**
     * 根据主键更新小件出土登记项
     *
     * @param requestVO 小件登记数据对象（需包含主键 dbId）
     */
    void updateSmallFindRegister(TrenchSmallFindRegisterRequestVO requestVO);

    // ==================== 绘图登记 ====================

    /**
     * 保存绘图登记项
     *
     * @param requestVO 绘图登记数据对象
     */
    void saveDrawingRegister(TrenchDrawingRegisterRequestVO requestVO);

    /**
     * 逻辑删除绘图登记项（删除标志位置为 1）
     *
     * @param dbId 登记项主键
     */
    void deleteDrawingRegister(String dbId);

    /**
     * 根据主键更新绘图登记项
     *
     * @param requestVO 绘图登记数据对象（需包含主键 dbId）
     */
    void updateDrawingRegister(TrenchDrawingRegisterRequestVO requestVO);

    // ==================== 摄影登记 ====================

    /**
     * 保存摄影登记项
     *
     * @param requestVO 摄影登记数据对象
     */
    void savePhotographRegister(TrenchPhotographRegisterRequestVO requestVO);

    /**
     * 逻辑删除摄影登记项（删除标志位置为 1）
     *
     * @param dbId 登记项主键
     */
    void deletePhotographRegister(String dbId);

    /**
     * 根据主键更新摄影登记项
     *
     * @param requestVO 摄影登记数据对象（需包含主键 dbId）
     */
    void updatePhotographRegister(TrenchPhotographRegisterRequestVO requestVO);

    // ==================== RTK 数据 ====================

    /**
     * 保存 RTK 登记项
     *
     * @param requestVO RTK 登记数据对象
     */
    void saveRtkRegister(TrenchRtkRegisterRequestVO requestVO);

    /**
     * 逻辑删除 RTK 登记项（删除标志位置为 1）
     *
     * @param dbId 登记项主键
     */
    void deleteRtkRegister(String dbId);

    /**
     * 根据主键更新 RTK 登记项
     *
     * @param requestVO RTK 登记数据对象（需包含主键 dbId）
     */
    void updateRtkRegister(TrenchRtkRegisterRequestVO requestVO);

    /**
     * 根据探方编号更新探方基本信息（仅持久化可编辑字段：发掘经过 EXCAV_PROCESS）
     * <p>其余基本信息为只读展示，不参与更新。</p>
     *
     * @param requestVO 探方基本信息更新对象（需包含 trenchCode）
     */
    void updateTrenchInfo(TrenchInfoUpdateRequestVO requestVO);

    /**
     * 统计各探方登记模块（子表）的未删除记录数，供数据总览"探方登记模块占比"扇形图使用。
     * <p>返回的 Map 键固定为：trenchRegister（探方登记表）、smallFind（小件登记）、
     * drawing（绘图登记）、photograph（摄影登记）、rtk（RTK 数据），值为对应记录条数。</p>
     *
     * @return 模块名 → 记录数的映射
     */
    Map<String, Long> getRegistrationModuleCounts();

    /**
     * 按登记类型(REG_TYPE)分组统计"探方登记表"(trench_register)各类型的未删除记录数。
     * <p>键为 regType：1=陶片, 2=石块, 3=人骨, 4=兽骨, 5=土样, 6=炭粒, 7=植硅石；值为对应记录条数。
     * 供数据总览"探方登记表按类型拆分"使用。</p>
     *
     * @return regType → 记录数的映射
     */
    Map<Integer, Long> getTrenchRegisterTypeCounts();

    /**
     * 根据探方编号查询未删除的探方记录（供统计表导出 Word 表头填充使用）。
     *
     * @param trenchCode 探方编号
     * @return 对应探方记录，不存在则返回 null
     */
    TrenchInfoDO selectByTrenchCode(String trenchCode);
}
