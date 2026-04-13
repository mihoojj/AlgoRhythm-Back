package com.easymusic.service;

/**
 * RAG 检索增强生成服务接口
 * <p>
 * 负责从音乐知识库中检索与用户输入相关的知识片段，
 * 用于增强大模型的 Prompt，提升音乐创作的专业性和准确性
 */
public interface RagService {

    /**
     * 根据用户输入检索相关知识上下文
     *
     * @param userInput 用户输入文本
     * @return 检索到的知识上下文（拼接好的文本），null 表示无相关知识
     */
    String retrieveContext(String userInput);

    /**
     * 根据用户输入检索相关知识上下文（指定返回条数）
     *
     * @param userInput 用户输入文本
     * @param topK      返回的最相关知识数量
     * @return 检索到的知识上下文
     */
    String retrieveContext(String userInput, int topK);

    /**
     * 刷新知识库缓存
     */
    void refreshCache();
}
