package com.arch.nancheng.service;

import com.arch.nancheng.domain.relic.PotteryPatternVO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightRequestVO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 陶片重量统计表 Service 接口
 * <p>
 * 负责陶片重量统计数据的业务校验与写入编排，
 * 关联主体为遗迹（RELIC_CODE），重量单位为克（g）。
 * </p>
 */
public interface RelicPotteryWeightService {

    /**
     * 查询某遗迹下的全部重量统计记录
     *
     * @param relicCode 遗迹编号
     * @return 重量统计记录列表
     */
    List<RelicPotteryWeightVO> listByRelicCode(String relicCode);

    /**
     * 查询某遗迹某层位下的重量统计记录
     *
     * @param relicCode 遗迹编号
     * @param layerName 层位，空字符串表示未分层
     * @return 重量统计记录列表
     */
    List<RelicPotteryWeightVO> listByRelicCodeAndLayer(String relicCode, String layerName);

    /**
     * 保存单格重量数据
     * <p>必填：relicCode、textureType、colorType、patternName；weight 为空时按 0 处理。</p>
     *
     * @param requestVO 重量数据请求对象
     */
    void savePotteryWeight(RelicPotteryWeightRequestVO requestVO);

    /**
     * 批量导入重量数据（Excel 粘贴场景）
     * <p>
     * 整个批次在同一事务内完成，失败整体回滚。
     * mode = cover（默认）按业务唯一键覆盖已有格；
     * mode = replace 先清空该遗迹该层位的全部数据再写入。
     * 导入过程中遇到字典中不存在的纹饰会自动登记到纹饰字典表。
     * </p>
     *
     * @param requestVO 批量导入请求对象
     * @return 实际写入（新增+更新）的记录数
     */
    int importPotteryWeightBatch(RelicPotteryWeightRequestVO requestVO);

    /**
     * 按主键删除单格重量数据
     *
     * @param dbId 主键
     */
    void deletePotteryWeight(String dbId);

    /**
     * 按重量记录主键反查其所属遗迹编号
     * <p>供删除操作做权限判定（需先定位遗迹再做归属与状态校验）。</p>
     *
     * @param dbId 重量记录主键
     * @return 遗迹编号；记录不存在时返回 null
     */
    String getRelicCodeByDbId(String dbId);

    /**
     * 查询纹饰字典（全部未删除项，按排序号升序）
     *
     * @return 纹饰字典列表
     */
    List<PotteryPatternVO> listPatterns();

    /**
     * 查询某遗迹的纹饰行清单（行集合与行序）
     * <p>
     * ★ 行清单是「矩阵有哪些行、按什么顺序排」的唯一真相：
     * 剪贴板导入时按剪贴板中纹饰的出现顺序自动写入，不受固定字典控制。
     * </p>
     *
     * @param relicCode 遗迹编号
     * @return 纹饰行清单（按行序升序）
     */
    List<String> listPatternRows(String relicCode, String layerName);

    /** 查询某遗迹已录入的全部层位（去重，升序） */
    List<String> listLayers(String relicCode);

    /**
     * 删除某遗迹的一个纹饰行（手工删除行）
     * <p>同时清除该纹饰在该遗迹下的全部重量记录，避免残留数据把该行重新补回矩阵。</p>
     *
     * @param relicCode   遗迹编号
     * @param patternName 纹饰名称
     */
    void deletePatternRow(String relicCode, String layerName, String patternName);

    /**
     * 解析「陶片重量统计表」Word 附件中的表格
     * <p>
     * ★ 输入是<b>附件文件（.docx）</b>而不是剪贴板文本：文档里的表格按
     * 「Excel 复制到剪贴板」的语义展开合并单元格（横向合并铺满、纵向合并继承），
     * 再转成 TSV 交由前端按固定列模型解析 ——
     * <b>纹饰行由文档决定，列固定不变</b>。
     * </p>
     *
     * @param file 上传的 Word 文件
     * @return 表格文本（TSV）
     */
    String parseDocxTable(MultipartFile file);

    /**
     * 导出「陶片重量统计表」空白 Word 模板
     * <p>以工程内置的模板文档（templates/pottery-weight-template.docx）为底稿，
     * 仅改写抬头信息（发掘年度、探方号、单位号、统计人、填表时间），表格内容保持为空。</p>
     *
     * @param relicCode    遗迹编号
     * @param recorderName 记录人（当前登录用户姓名），为空则留空
     * @return .docx 文件字节
     */
    byte[] exportTemplateDocx(String relicCode, String recorderName);

    /**
     * 导出「陶片重量统计表」数据 Word 文档
     * <p>样式与空白模板完全一致（同为模板底稿），表格内填入该遗迹的重量统计矩阵、
     * 行合计/行百分比、小计/列百分比、合计/陶质分组百分比。</p>
     * <p>口径与网页端交叉统计矩阵完全一致：同一格（陶质+陶色+纹饰）只取一条记录，
     * 黑皮列的胎色固定为「红褐胎」。</p>
     *
     * @param relicCode    遗迹编号
     * @param recorderName 记录人（当前登录用户姓名），为空则留空
     * @return .docx 文件字节
     */
    byte[] exportStatDocx(String relicCode, String layerName, String recorderName);

}
