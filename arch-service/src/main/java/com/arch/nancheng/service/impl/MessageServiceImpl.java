package com.arch.nancheng.service.impl;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.message.MessageDO;
import com.arch.nancheng.manager.MessageManager;
import com.arch.nancheng.service.MessageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 消息服务实现类（委托消息 Manager）
 */
@Service
public class MessageServiceImpl implements MessageService {

    @Autowired
    private MessageManager messageManager;

    @Override
    public PageResult<MessageDO> listByReceiver(String receiverCode, long pageNum, long pageSize, Integer readFlag) {
        return messageManager.listByReceiver(receiverCode, pageNum, pageSize, readFlag);
    }

    @Override
    public long countUnread(String receiverCode, String type) {
        return messageManager.countUnread(receiverCode, type);
    }

    @Override
    public void markRead(String id, String receiverCode) {
        messageManager.markRead(id, receiverCode);
    }

    @Override
    public void markReadByBiz(String bizId, String receiverCode) {
        messageManager.markReadByBiz(bizId, receiverCode);
    }

    @Override
    public void markAllRead(String receiverCode) {
        messageManager.markAllRead(receiverCode);
    }
}
