package com.arch.nancheng.service;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.relic.RelicAttachmentDO;
import com.arch.nancheng.domain.relic.RelicInfoDetailVO;
import com.arch.nancheng.domain.relic.RelicInfoRequestVO;
import com.arch.nancheng.domain.relic.RelicInfoVO;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.io.OutputStream;
import java.util.List;

/**
 * 遗迹信息 Service 接口
 * <p>
 * 对外提供业务逻辑能力，内部通过 manager 层访问数据。
 * </p>
 */
public interface RelicInfoService {

    /**
     * 分页查询所有遗迹数据
     * <p>在 service 层完成分页逻辑：校验分页参数、计算偏移量、查询当前页数据与总记录数，并组装为分页结果。
     * 支持按遗迹名称 / 年代 / 遗迹编号模糊检索（条件为空时忽略）。</p>
     *
     * @param pageNum    页码（从 1 开始）
     * @param pageSize   每页数量
     * @param session    会话（用于角色数据隔离）
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @return 分页结果，包含当前页数据与总记录数
     */
    PageResult<RelicInfoVO> selectAllPaged(long pageNum, long pageSize, HttpSession session, String relicName, String era, String relicCode, String leaderName, String trenchCode, Integer status);

    /**
     * 导出遗迹数据：根据筛选条件查询全部遗迹（无分页），返回遗迹 VO 列表供前端生成 Excel。
     * <p>仅能导出当前登录用户可见集合（本人 + 全部下级）名下探方所属遗迹，避免越权。
     * 注意：导出字段不含"发掘方式"（excavMethod）。</p>
     *
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 遗迹信息 VO 列表
     */
    List<RelicInfoVO> exportData(String relicName, String era, String relicCode, String leaderName, String trenchCode, HttpSession session);

    /**
     * 查询可导出的全部遗迹附件（按当前登录角色隔离，支持筛选）。
     * <p>仅返回当前登录用户可见集合（本人 + 全部下级）名下探方所属遗迹的附件，避免越权。</p>
     *
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 遗迹附件记录列表
     */
    List<RelicAttachmentDO> listExportAttachments(String relicName, String era, String relicCode, String leaderName, String trenchCode, HttpSession session);

    /**
     * 将遗迹附件按"遗迹编号 / 附件类型"两级目录写入 ZIP 输出流（供导出下载）。
     *
     * @param attachments 遗迹附件记录列表
     * @param out         目标输出流（通常为 HttpServletResponse 的输出流）
     * @return 实际成功写入 ZIP 的附件条目数
     */
    int exportAttachmentsZip(List<RelicAttachmentDO> attachments, OutputStream out);

    /**
     * 组合导出：将遗迹基本信息 Excel 与各遗迹附件打包为单个 ZIP。
     * <p>ZIP 顶层为遗迹基本信息 Excel（即原"导出"按钮文件，不含"发掘方式"列），
     * 附件沿用"遗迹编号/附件类型/文件名"两级目录结构，由 manager 层合并写入同一压缩包。</p>
     *
     * @param relics       遗迹 VO 列表（用于生成顶层 Excel，可为空）
     * @param attachments  附件记录列表（可为空）
     * @param out          目标输出流
     * @return 实际写入 ZIP 的附件条目数（Excel 不计入）
     */
    int exportCombinedZip(List<RelicInfoVO> relics, List<RelicAttachmentDO> attachments, OutputStream out);

    /**
     * 新增遗迹信息
     * <p>对请求参数做基础校验（编号/探方编号必填、编号唯一）后，交由 manager 层保存。</p>
     *
     * @param requestVO 遗迹新增请求对象，必填：relicCode（遗迹编号）、trenchCode（探方编号）
     */
    void addRelicInfo(RelicInfoRequestVO requestVO);

    /**
     * 根据主键更新遗迹信息
     * <p>校验主键与必填字段后，交由 manager 层按主键更新业务字段。</p>
     *
     * @param requestVO 遗迹修改请求对象，必填：dbId（遗迹主键）、relicCode（遗迹编号）、trenchCode（探方编号）
     */
    void updateRelicInfo(RelicInfoRequestVO requestVO);

    /**
     * 逻辑删除遗迹信息
     * <p>校验主键非空后，交由 manager 层按主键逻辑删除遗迹记录（删除标志置 1）。</p>
     *
     * @param dbId 遗迹主键
     */
    void deleteRelicInfo(String dbId);

    /**
     * 根据主键查询遗迹完整详情
     * <p>包含遗迹基本信息（含关联探方派生的工作区域/负责人）与附件信息。</p>
     *
     * @param dbId 遗迹主键
     * @return 遗迹详情 VO，若主键不存在则基本信息为 null
     */
    RelicInfoDetailVO selectDetailByDbId(String dbId);

    /**
     * 上传遗迹附件
     * <p>按算法生成唯一文件名后落盘保存，并将附件信息记录到遗迹附件表。</p>
     *
     * @param relicCode 遗迹编号，如 H01
     * @param fileType  文件类型（1~12，见 RelicAttachmentTypeEnum）
     * @param subType   附件子分类（可选）：照片 fileType=9 为发掘阶段 1~5；绘图 fileType=10 为 1=电子版、2=扫描版；其余类型不允许携带
     * @param file      上传的文件
     */
    void uploadAttachment(String relicCode, Integer fileType, Integer subType, MultipartFile file);

    /**
     * 覆盖存档遗迹附件（导入统计表/登记表时使用）
     * <p>★ 语义：<b>同一遗迹 + 同一文件类型只保留最终那一份</b>。
     * 导入新文件前，先把该遗迹该类型已有的附件全部清掉（磁盘文件物理删除 + 记录逻辑删除），
     * 再保存新件，避免同一位置堆积多份历史版本。</p>
     *
     * @param relicCode 遗迹编号，如 H01
     * @param fileType  文件类型（1~12，见 RelicAttachmentTypeEnum）
     * @param file      上传的文件
     */
    void replaceAttachment(String relicCode, Integer fileType, MultipartFile file);

    /**
     * 删除遗迹附件
     * <p>根据附件主键：先定位磁盘文件并将其文件名后缀加上"已删除"标记，再将附件记录逻辑删除。</p>
     *
     * @param dbId 附件主键
     */
    void deleteAttachment(String dbId);

    /**
     * 根据附件主键查询附件记录
     *
     * @param dbId 附件主键
     * @return 附件记录，若不存在则返回 null
     */
    RelicAttachmentDO getAttachmentById(String dbId);

    /**
     * 查询指定遗迹、指定附件类型最近一份有效附件的原始上传文件名
     * <p>用于统计表/登记表等下载时，以下载时展示的文件名优先使用用户上传时的原始文件名，
     * 而非「遗迹编号 + 固定表名」。找不到有效附件时返回 null，由调用方回退默认名。</p>
     *
     * @param relicCode 遗迹编号
     * @param fileType  附件类型编码（见 RelicAttachmentTypeEnum）
     * @return 原始上传文件名；无有效附件时返回 null
     */
    String getLatestAttachmentFileNameByType(String relicCode, Integer fileType);

    /**
     * 下载遗迹附件
     * <p>根据附件主键查询附件记录，定位磁盘文件并读取内容返回，供 controller 写出下载响应。</p>
     *
     * @param dbId 附件主键
     * @return 文件字节内容
     */
    byte[] downloadAttachment(String dbId);
}
