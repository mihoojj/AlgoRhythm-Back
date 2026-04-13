package com.easymusic.service;

/**
 * 文本向量化服务接口
 * 将文本转换为语义向量，用于 RAG 检索
 */
public interface EmbeddingService {

    /**
     * 获取文本的 embedding 向量
     *
     * @param text 输入文本
     * @return 向量数组
     */
    float[] getEmbedding(String text);

    /**
     * 计算两个向量的余弦相似度
     *
     * @param vectorA 向量A
     * @param vectorB 向量B
     * @return 余弦相似度 [-1, 1]
     */
    double cosineSimilarity(float[] vectorA, float[] vectorB);

    /**
     * 将 embedding 向量转为 JSON 字符串（用于存储）
     *
     * @param embedding 向量数组
     * @return JSON 字符串
     */
    String embeddingToJson(float[] embedding);

    /**
     * 从 JSON 字符串解析 embedding 向量
     *
     * @param json JSON 字符串
     * @return 向量数组
     */
    float[] jsonToEmbedding(String json);
}
