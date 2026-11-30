package com.arch.nancheng.dao.message;

import com.arch.nancheng.domain.message.MessageDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * 消息 Mapper 接口
 * <p>继承 MyBatis-Plus BaseMapper，基础增删改查由其提供；收件箱列表、未读计数等查询在 manager 层用 QueryWrapper 完成。</p>
 */
public interface MessageMapper extends BaseMapper<MessageDO> {
}
