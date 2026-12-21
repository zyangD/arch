package com.arch.nancheng.service;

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
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.io.OutputStream;
import java.util.List;

/**
 * 探方信息 Service 接口
 * <p>
 * 对外提供业务逻辑能力，内部通过 manager 层访问数据。
 * </p>
 */
public interface TrenchInfoService {

    /**
     * 查询探方数据（用于新增遗迹等下拉框填充）
     * <p>按当前登录角色做数据隔离：领队（role=1）返回全部探方，学生（role=2）仅返回本人名下（LEADER_CODE = 本人编号）的探方。</p>
     *
     * @param session 会话（用于角色数据隔离）
     * @return 探方信息列表
     */
    List<TrenchInfoVO> selectAll(HttpSession session);

    /**
     * 分页查询所有探方数据
     * <p>在 service 层完成分页逻辑：校验分页参数、计算偏移量、查询当前页数据与总记录数，并组装为分页结果。</p>
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页数量
     * @return 分页结果，包含当前页数据与总记录数
     */
    PageResult<TrenchInfoVO> selectAllPaged(long pageNum, long pageSize, HttpSession session);

    /**
     * 分页查询探方数据（支持按探方编号/发掘区号筛选）
     *
     * @param pageNum    页码（从 1 开始）
     * @param pageSize   每页数量
     * @param session    会话（用于角色数据隔离）
     * @param trenchCode 探方编号（筛选条件，可空）
     * @param areaCode   发掘区号（筛选条件，可空）
     * @return 分页结果，包含当前页数据与总记录数
     */
    PageResult<TrenchInfoVO> selectAllPaged(long pageNum, long pageSize, HttpSession session, String trenchCode, String areaCode, String leaderName, Integer status);

    /**
     * 导出探方数据：根据筛选条件查询全部探方，并聚合每个探方的完整详情（基本信息 + 各类登记项）。
     * <p>学生角色仅能导出本人名下探方（通过 {@code resolveLeaderCode} 自动隔离）。</p>
     *
     * @param trenchCode 探方编号（筛选条件，可空）
     * @param areaCode   发掘区号（筛选条件，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 探方详情 VO 列表
     */
    List<TrenchInfoDetailVO> exportData(String trenchCode, String areaCode, String leaderName, HttpSession session);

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
     * 上传探方附件
     * <p>将文件按算法命名后落盘保存，并将附件信息记录到探方附件表。</p>
     *
     * @param trenchCode 探方编号，如 NC_001
     * @param fileType   文件类型：1=发掘记录，2=发掘出土器物(标本)登记表，3=陶片数量统计表，
     *                   4=陶片重量统计表，5=器物统计表，6=图片影像资料，7=绘图影像资料，8=视频影像资料，9=三维建模
     * @param subType    附件子分类：照片(1四壁照,2探方层下照,3小件照,4建模照,5室内整理照)；绘图(1电子版,2扫描版)；null=未分类
     * @param file       上传的文件
     */
    void uploadAttachment(String trenchCode, Integer fileType, Integer subType, MultipartFile file);

    /**
     * 删除探方附件
     * <p>根据附件主键，将磁盘文件重命名标记（文件名后缀加"已删除"），并将附件记录逻辑删除（删除标志位置为 1）。</p>
     *
     * @param dbId 附件主键
     */
    void deleteAttachment(String dbId);

    /**
     * 根据附件主键查询附件记录（用于下载时获取文件名与磁盘路径）
     *
     * @param dbId 附件主键
     * @return 附件记录，若不存在则返回 null
     */
    TrenchAttachmentDO getAttachmentById(String dbId);

    /**
     * 下载探方附件
     * <p>根据附件主键查询附件记录并读取磁盘文件内容，返回文件字节流供 controller 写出响应。</p>
     *
     * @param dbId 附件主键
     * @return 文件字节内容
     */
    byte[] downloadAttachment(String dbId);

    /**
     * 查询可导出的全部探方附件（按当前登录角色隔离，支持按探方编号/发掘区号筛选）。
     * <p>学生角色仅返回本人名下探方的附件（通过 {@code resolveLeaderCode} 自动隔离）。</p>
     *
     * @param trenchCode 探方编号（筛选条件，可空）
     * @param areaCode   发掘区号（筛选条件，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 探方附件记录列表
     */
    List<TrenchAttachmentDO> listExportAttachments(String trenchCode, String areaCode, String leaderName, HttpSession session);

    /**
     * 将探方附件按"探方编号 / 附件类型"两级目录写入 ZIP 输出流（供导出下载）。
     *
     * @param attachments 探方附件记录列表
     * @param out         目标输出流（通常为 HttpServletResponse 的输出流）
     * @return 实际成功写入 ZIP 的附件条目数
     */
    int exportAttachmentsZip(List<TrenchAttachmentDO> attachments, OutputStream out);

    /**
     * 组合导出：将探方基本信息 Excel（多 sheet）、每探方登记模块/统计表文档与各探方附件打包为单个 ZIP（供导出下载）。
     *
     * @param details     探方详情 VO 列表（用于生成顶层 Excel 与登记模块 Excel）
     * @param attachments 探方附件记录列表
     * @param out         目标输出流（通常为 HttpServletResponse 的输出流）
     * @return 实际成功写入 ZIP 的附件条目数（登记模块 Excel 与顶层 Excel 不计入）
     */
    int exportCombinedZip(List<TrenchInfoDetailVO> details, List<TrenchAttachmentDO> attachments, OutputStream out);

    /**
     * 新增探方登记项
     * <p>对请求参数做基础校验后，保存探方登记项数据。</p>
     *
     * @param registerVO 探方登记项数据对象，必填：trenchCode（探方编号）、regType（登记类型）
     * @return 新增后的探方登记项 VO（含生成的主键 dbId）
     */
    void addTrenchRegister(TrenchRegisterRequestVO registerVO);

    /**
     * 删除探方登记项
     * <p>根据登记项主键，将记录逻辑删除（删除标志位置为 1）。</p>
     *
     * @param dbId 探方登记项主键
     */
    void deleteTrenchRegister(String dbId);

    /**
     * 修改探方登记项
     * <p>根据主键更新探方登记项数据，必填：dbId（主键）。</p>
     *
     * @param registerRequestVO 探方登记项数据对象
     */
    void updateTrenchRegister(TrenchRegisterRequestVO registerRequestVO);

    // ==================== 小件登记 ====================

    /**
     * 新增小件出土登记项
     *
     * @param requestVO 小件登记数据对象，必填：trenchCode（探方编号）
     */
    void addSmallFindRegister(TrenchSmallFindRegisterRequestVO requestVO);

    /**
     * 删除小件出土登记项（逻辑删除）
     *
     * @param dbId 登记项主键
     */
    void deleteSmallFindRegister(String dbId);

    /**
     * 修改小件出土登记项
     *
     * @param requestVO 小件登记数据对象，必填：dbId（主键）
     */
    void updateSmallFindRegister(TrenchSmallFindRegisterRequestVO requestVO);

    // ==================== 绘图登记 ====================

    /**
     * 新增绘图登记项
     *
     * @param requestVO 绘图登记数据对象，必填：trenchCode（探方编号）
     */
    void addDrawingRegister(TrenchDrawingRegisterRequestVO requestVO);

    /**
     * 删除绘图登记项（逻辑删除）
     *
     * @param dbId 登记项主键
     */
    void deleteDrawingRegister(String dbId);

    /**
     * 修改绘图登记项
     *
     * @param requestVO 绘图登记数据对象，必填：dbId（主键）
     */
    void updateDrawingRegister(TrenchDrawingRegisterRequestVO requestVO);

    // ==================== 摄影登记 ====================

    /**
     * 新增摄影登记项
     *
     * @param requestVO 摄影登记数据对象，必填：trenchCode（探方编号）
     */
    void addPhotographRegister(TrenchPhotographRegisterRequestVO requestVO);

    /**
     * 删除摄影登记项（逻辑删除）
     *
     * @param dbId 登记项主键
     */
    void deletePhotographRegister(String dbId);

    /**
     * 修改摄影登记项
     *
     * @param requestVO 摄影登记数据对象，必填：dbId（主键）
     */
    void updatePhotographRegister(TrenchPhotographRegisterRequestVO requestVO);

    // ==================== RTK 数据 ====================

    /**
     * 新增 RTK 登记项
     *
     * @param requestVO RTK 登记数据对象，必填：trenchCode（探方编号）
     */
    void addRtkRegister(TrenchRtkRegisterRequestVO requestVO);

    /**
     * 删除 RTK 登记项（逻辑删除）
     *
     * @param dbId 登记项主键
     */
    void deleteRtkRegister(String dbId);

    /**
     * 修改 RTK 登记项
     *
     * @param requestVO RTK 登记数据对象，必填：dbId（主键）
     */
    void updateRtkRegister(TrenchRtkRegisterRequestVO requestVO);

    /**
     * 修改探方基本信息（仅可编辑字段：发掘经过）
     * <p>根据探方编号更新基本信息，目前仅持久化「发掘经过」(EXCAV_PROCESS)；其余基本信息
     * （年度 / 发掘区 / 探方编号 / 负责人）为只读展示，不参与更新。</p>
     *
     * @param requestVO 探方基本信息更新对象，必填：trenchCode（探方编号）
     */
    void updateTrenchInfo(TrenchInfoUpdateRequestVO requestVO);

    /**
     * 导出探方登记项 Word 登记表（导出的列结构/表头与批量导入模板一致，可直接再次导入）。
     * <p>数据取自探方最新登记数据（与页面表格一致），按模板类型映射列与字段。</p>
     *
     * @param trenchCode 探方编号
     * @param template   模板类型：pottery|smallfind|sample|bone|drawing|photo|rtk
     * @param regType    登记类别（reg 类模块用于过滤陶片/石块/砖瓦/土样/植硅石/炭样/人骨/兽骨；其他模块传 null）
     * @param title      表格标题（如「陶片登记表」）
     * @return docx 字节
     */
    byte[] exportRegisterDocx(String trenchCode, String template, Integer regType, String title);
}
