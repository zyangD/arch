package com.arch.nancheng.manager.impl;

import com.arch.nancheng.common.enums.MessageReadEnum;
import com.arch.nancheng.common.enums.MessageTypeEnum;
import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.dao.message.MessageMapper;
import com.arch.nancheng.domain.message.MessageDO;
import com.arch.nancheng.manager.MessageManager;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 消息服务实现类
 * <p>通过注入 dao 层的 {@link MessageMapper} 完成消息的查询、未读计数与已读标记，为上层 service 提供能力。</p>
 */
@Component
public class MessageManagerImpl implements MessageManager {

    @Autowired
    private MessageMapper messageMapper;

    @Override
    public PageResult<MessageDO> listByReceiver(String receiverCode, long pageNum, long pageSize, Integer readFlag) {
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }
        LambdaQueryWrapper<MessageDO> countWrapper = baseWrapper(receiverCode, readFlag);
        long total = messageMapper.selectCount(countWrapper);

        long offset = (pageNum - 1) * pageSize;
        LambdaQueryWrapper<MessageDO> listWrapper = baseWrapper(receiverCode, readFlag)
                .orderByDesc(MessageDO::getCreateTime)
                .last("LIMIT " + offset + "," + pageSize);
        List<MessageDO> list = messageMapper.selectList(listWrapper);
        return PageResult.build(pageNum, pageSize, total, list);
    }

    @Override
    public long countUnread(String receiverCode, String type) {
        LambdaQueryWrapper<MessageDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MessageDO::getReceiverCode, receiverCode)
                .eq(MessageDO::getReadFlag, MessageReadEnum.UNREAD.getCode());
        if (type != null && !type.isEmpty()) {
            wrapper.eq(MessageDO::getType, type);
        }
        return messageMapper.selectCount(wrapper);
    }

    @Override
    public void markRead(String id, String receiverCode) {
        UpdateWrapper<MessageDO> wrapper = new UpdateWrapper<>();
        wrapper.eq("DB_ID", id).eq("RECEIVER_CODE", receiverCode)
                .set("READ_FLAG", MessageReadEnum.READ.getCode());
        messageMapper.update(null, wrapper);
    }

    @Override
    public void markAllRead(String receiverCode) {
        UpdateWrapper<MessageDO> wrapper = new UpdateWrapper<>();
        wrapper.eq("RECEIVER_CODE", receiverCode)
                .set("READ_FLAG", MessageReadEnum.READ.getCode());
        messageMapper.update(null, wrapper);
    }

    @Override
    public void markReadByBiz(String bizId, String receiverCode) {
        if (bizId == null || bizId.isEmpty() || receiverCode == null || receiverCode.isEmpty()) {
            return;
        }
        UpdateWrapper<MessageDO> wrapper = new UpdateWrapper<>();
        wrapper.eq("RECEIVER_CODE", receiverCode)
                .eq("BIZ_ID", bizId)
                .eq("TYPE", MessageTypeEnum.TODO.getCode())
                .set("READ_FLAG", MessageReadEnum.READ.getCode());
        messageMapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<MessageDO> baseWrapper(String receiverCode, Integer readFlag) {
        LambdaQueryWrapper<MessageDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MessageDO::getReceiverCode, receiverCode);
        if (readFlag != null) {
            wrapper.eq(MessageDO::getReadFlag, readFlag);
        }
        return wrapper;
    }
}
