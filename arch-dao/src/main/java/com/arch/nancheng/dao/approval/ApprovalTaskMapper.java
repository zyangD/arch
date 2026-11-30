package com.arch.nancheng.dao.approval;

import com.arch.nancheng.domain.approval.ApprovalTaskDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * 审批节点（任务） Mapper 接口
 * <p>继承 MyBatis-Plus BaseMapper，基础增删改查由其提供；待我审批等查询在 manager 层用 QueryWrapper 完成。</p>
 */
public interface ApprovalTaskMapper extends BaseMapper<ApprovalTaskDO> {
}
