package com.easymusic.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.easymusic.entity.config.LLMConfig;
import com.easymusic.service.EmbeddingService;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * 文本向量化服务实现
 * <p>
 * 调用通义千问 DashScope 的 text-embedding-v3 模型
 * 将文本转换为高维语义向量，用于 RAG 知识检索
 */
@Slf4j
@Service("embeddingService")
public class EmbeddingServiceImpl implements EmbeddingService {

    /**
     * DashScope Embedding API 地址
     */
    private static final String EMBEDDING_API_URL =
            "https://dashscope.aliyuncs.com/api/v1/services/embeddings/text-embedding/text-embedding";

    /**
     * Embedding 模型
     */
    private static final String EMBEDDING_MODEL = "text-embedding-v3";

    private final LLMConfig llmConfig;
    private final OkHttpClient httpClient;

    public EmbeddingServiceImpl(LLMConfig llmConfig) {
        this.llmConfig = llmConfig;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
        log.info("EmbeddingService initialized with model: {}", EMBEDDING_MODEL);
    }

    @Override
    public float[] getEmbedding(String text) {
        if (text == null || text.trim().isEmpty()) {
            return new float[0];
        }

        // 文本截断（embedding 模型有长度限制）
        if (text.length() > 2048) {
            text = text.substring(0, 2048);
        }

        // 构建请求体
        JSONObject requestBody = new JSONObject();
        JSONObject model = new JSONObject();
        model.put("model", EMBEDDING_MODEL);

        JSONObject input = new JSONObject();
        JSONArray texts = new JSONArray();
        texts.add(text);
        input.put("texts", texts);

        JSONObject parameters = new JSONObject();
        parameters.put("text_type", "query");

        requestBody.put("model", EMBEDDING_MODEL);
        requestBody.put("input", input);
        requestBody.put("parameters", parameters);

        // 发送请求
        Request request = new Request.Builder()
                .url(EMBEDDING_API_URL)
                .addHeader("Authorization", "Bearer " + llmConfig.getQwen().getApiKey())
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(
                        requestBody.toJSONString(),
                        MediaType.parse("application/json; charset=utf-8")))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                log.error("Embedding API 调用失败, status: {}, body: {}",
                        response.code(), response.body() != null ? response.body().string() : "null");
                return new float[0];
            }

            String responseBody = response.body().string();
            JSONObject jsonResponse = JSON.parseObject(responseBody);

            // 解析响应
            JSONObject output = jsonResponse.getJSONObject("output");
            if (output == null) {
                log.error("Embedding API 响应格式异常: {}", responseBody);
                return new float[0];
            }

            JSONArray embeddings = output.getJSONArray("embeddings");
            if (embeddings == null || embeddings.isEmpty()) {
                log.error("Embedding API 返回空向量: {}", responseBody);
                return new float[0];
            }

            JSONArray embeddingArray = embeddings.getJSONObject(0).getJSONArray("embedding");
            float[] result = new float[embeddingArray.size()];
            for (int i = 0; i < embeddingArray.size(); i++) {
                result[i] = embeddingArray.getFloatValue(i);
            }

            log.debug("成功生成 embedding 向量, 维度: {}", result.length);
            return result;

        } catch (IOException e) {
            log.error("Embedding API 调用异常", e);
            return new float[0];
        }
    }

    @Override
    public double cosineSimilarity(float[] vectorA, float[] vectorB) {
        if (vectorA == null || vectorB == null || vectorA.length == 0 || vectorB.length == 0) {
            return 0.0;
        }
        if (vectorA.length != vectorB.length) {
            log.warn("向量维度不匹配: {} vs {}", vectorA.length, vectorB.length);
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < vectorA.length; i++) {
            dotProduct += vectorA[i] * vectorB[i];
            normA += vectorA[i] * vectorA[i];
            normB += vectorB[i] * vectorB[i];
        }

        normA = Math.sqrt(normA);
        normB = Math.sqrt(normB);

        if (normA == 0 || normB == 0) {
            return 0.0;
        }

        return dotProduct / (normA * normB);
    }

    @Override
    public String embeddingToJson(float[] embedding) {
        if (embedding == null || embedding.length == 0) {
            return null;
        }
        return JSON.toJSONString(embedding);
    }

    @Override
    public float[] jsonToEmbedding(String json) {
        if (json == null || json.isEmpty()) {
            return new float[0];
        }
        try {
            JSONArray array = JSON.parseArray(json);
            float[] result = new float[array.size()];
            for (int i = 0; i < array.size(); i++) {
                result[i] = array.getFloatValue(i);
            }
            return result;
        } catch (Exception e) {
            log.error("解析 embedding JSON 失败", e);
            return new float[0];
        }
    }
}
