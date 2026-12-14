package com.arch.nancheng.domain.ai;

import java.io.Serializable;

/**
 * 自然语言查库请求。
 */
public class AiQueryReq implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户的自然语言问题 */
    private String question;

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }
}
