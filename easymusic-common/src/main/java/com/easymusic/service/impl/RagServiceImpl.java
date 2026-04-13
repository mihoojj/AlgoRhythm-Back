package com.easymusic.service.impl;

import com.easymusic.entity.po.MusicKnowledge;
import com.easymusic.service.EmbeddingService;
import com.easymusic.service.MusicKnowledgeService;
import com.easymusic.service.RagService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * RAG 检索增强生成服务实现
 * <p>
 * 核心流程：
 * 1. 将用户输入转换为 embedding 向量
 * 2. 从知识库中加载所有知识的 embedding 向量（带缓存）
 * 3. 计算余弦相似度，取 Top-K 最相关的知识片段
 * 4. 将检索结果拼装为上下文文本，注入到 System Prompt 中
 */
@Slf4j
@Service("ragService")
public class RagServiceImpl implements RagService {

    @Resource
    private EmbeddingService embeddingService;

    @Resource
    private MusicKnowledgeService musicKnowledgeService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 默认返回的知识条数
     */
    private static final int DEFAULT_TOP_K = 3;

    /**
     * 相似度阈值（低于此值的不返回）
     */
    private static final double SIMILARITY_THRESHOLD = 0.3;

    /**
     * 知识库缓存key
     */
    private static final String KNOWLEDGE_CACHE_KEY = "rag:knowledge:all";

    /**
     * 缓存过期时间（分钟）
     */
    private static final int CACHE_EXPIRE_MINUTES = 60;

    @Override
    public String retrieveContext(String userInput) {
        return retrieveContext(userInput, DEFAULT_TOP_K);
    }

    @Override
    public String retrieveContext(String userInput, int topK) {
        if (userInput == null || userInput.trim().isEmpty()) {
            return null;
        }

        try {
            // 1. 将用户输入转换为 embedding 向量
            float[] queryEmbedding = embeddingService.getEmbedding(userInput);
            if (queryEmbedding.length == 0) {
                log.warn("用户输入 embedding 生成失败，跳过 RAG 检索");
                return null;
            }

            // 2. 加载知识库（带缓存）
            List<MusicKnowledge> knowledgeList = loadKnowledgeWithCache();
            if (knowledgeList.isEmpty()) {
                log.debug("知识库为空，跳过 RAG 检索");
                return null;
            }

            // 3. 计算相似度并排序
            List<ScoredKnowledge> scoredList = new ArrayList<>();
            for (MusicKnowledge knowledge : knowledgeList) {
                float[] knowledgeEmbedding = embeddingService.jsonToEmbedding(knowledge.getEmbedding());
                if (knowledgeEmbedding.length == 0) continue;

                double similarity = embeddingService.cosineSimilarity(queryEmbedding, knowledgeEmbedding);
                if (similarity >= SIMILARITY_THRESHOLD) {
                    scoredList.add(new ScoredKnowledge(knowledge, similarity));
                }
            }

            // 4. 按相似度降序排列，取 Top-K
            scoredList.sort((a, b) -> Double.compare(b.score, a.score));
            List<ScoredKnowledge> topResults = scoredList.subList(0, Math.min(topK, scoredList.size()));

            if (topResults.isEmpty()) {
                log.debug("未检索到相关知识（输入: {}）", userInput.substring(0, Math.min(50, userInput.length())));
                return null;
            }

            // 5. 拼装上下文文本
            StringBuilder context = new StringBuilder();
            for (int i = 0; i < topResults.size(); i++) {
                ScoredKnowledge scored = topResults.get(i);
                context.append(i + 1).append(". 【").append(scored.knowledge.getTitle()).append("】\n");
                context.append(scored.knowledge.getContent()).append("\n\n");
            }

            log.info("RAG 检索成功，返回 {} 条相关知识（最高相似度: {}）",
                    topResults.size(), String.format("%.3f", topResults.get(0).score));
            return context.toString().trim();

        } catch (Exception e) {
            log.error("RAG 检索异常", e);
            return null;
        }
    }

    @Override
    public void refreshCache() {
        redisTemplate.delete(KNOWLEDGE_CACHE_KEY);
        log.info("RAG 知识库缓存已清除");
    }

    /**
     * 加载知识库（带 Redis 缓存）
     */
    @SuppressWarnings("unchecked")
    private List<MusicKnowledge> loadKnowledgeWithCache() {
        // 尝试从缓存加载
        List<MusicKnowledge> cached = (List<MusicKnowledge>) redisTemplate.opsForValue().get(KNOWLEDGE_CACHE_KEY);
        if (cached != null) {
            return cached;
        }

        // 从数据库加载
        List<MusicKnowledge> knowledgeList = musicKnowledgeService.getAllWithEmbedding();
        if (!knowledgeList.isEmpty()) {
            redisTemplate.opsForValue().set(KNOWLEDGE_CACHE_KEY, knowledgeList, CACHE_EXPIRE_MINUTES, TimeUnit.MINUTES);
        }

        return knowledgeList;
    }

    /**
     * 带分数的知识对象
     */
    private static class ScoredKnowledge {
        MusicKnowledge knowledge;
        double score;

        ScoredKnowledge(MusicKnowledge knowledge, double score) {
            this.knowledge = knowledge;
            this.score = score;
        }
    }
}
