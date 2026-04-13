package com.easymusic.service.impl;

import com.alibaba.fastjson2.JSON;
import com.easymusic.entity.enums.MusicStatusEnum;
import com.easymusic.entity.enums.PageSize;
import com.easymusic.entity.enums.UserBehaviorTypeEnum;
import com.easymusic.entity.po.MusicCreation;
import com.easymusic.entity.po.MusicInfo;
import com.easymusic.entity.query.MusicInfoQuery;
import com.easymusic.entity.query.SimplePage;
import com.easymusic.entity.vo.PaginationResultVO;
import com.easymusic.mappers.MusicInfoMapper;
import com.easymusic.service.MusicCreationService;
import com.easymusic.service.RecommendService;
import com.easymusic.service.UserBehaviorService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 个性化推荐服务实现
 * <p>
 * 采用混合推荐策略：
 * 1. 基于用户的协同过滤（User-Based Collaborative Filtering）
 * 2. 基于内容的推荐（Content-Based Filtering）
 * 3. 加权融合两种策略的推荐分数
 * 4. 冷启动时降级为热门推荐
 */
@Slf4j
@Service("recommendService")
public class RecommendServiceImpl implements RecommendService {

    @Resource
    private UserBehaviorService userBehaviorService;

    @Resource
    private MusicInfoMapper<MusicInfo, MusicInfoQuery> musicInfoMapper;

    @Resource
    private MusicCreationService musicCreationService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 协同过滤权重
     */
    private static final double CF_WEIGHT = 0.6;

    /**
     * 内容推荐权重
     */
    private static final double CB_WEIGHT = 0.4;

    /**
     * 冷启动阈值（用户行为数少于此值时使用热门推荐）
     */
    private static final int COLD_START_THRESHOLD = 5;

    /**
     * 相似用户数量
     */
    private static final int SIMILAR_USER_COUNT = 10;

    /**
     * 推荐缓存前缀
     */
    private static final String RECOMMEND_CACHE_PREFIX = "recommend:user:";

    /**
     * 缓存过期时间（分钟）
     */
    private static final int CACHE_EXPIRE_MINUTES = 30;

    @Override
    public PaginationResultVO<MusicInfo> getRecommendations(String userId, Integer pageNo, Integer pageSize) {
        if (pageNo == null || pageNo < 1) {
            pageNo = 1;
        }
        if (pageSize == null) {
            pageSize = PageSize.SIZE15.getSize();
        }

        // 尝试从缓存获取推荐结果
        String cacheKey = RECOMMEND_CACHE_PREFIX + userId;
        List<String> cachedMusicIds = (List<String>) redisTemplate.opsForValue().get(cacheKey);

        List<String> recommendedMusicIds;
        if (cachedMusicIds != null && !cachedMusicIds.isEmpty()) {
            recommendedMusicIds = cachedMusicIds;
        } else {
            recommendedMusicIds = generateRecommendations(userId);
            // 缓存推荐结果
            if (!recommendedMusicIds.isEmpty()) {
                redisTemplate.opsForValue().set(cacheKey, recommendedMusicIds, CACHE_EXPIRE_MINUTES, TimeUnit.MINUTES);
            }
        }

        // 分页处理
        int totalCount = recommendedMusicIds.size();
        int start = (pageNo - 1) * pageSize;
        int end = Math.min(start + pageSize, totalCount);

        if (start >= totalCount) {
            // 超出范围，返回空结果
            return new PaginationResultVO<>(totalCount, pageSize, pageNo, 0, new ArrayList<>());
        }

        List<String> pagedMusicIds = recommendedMusicIds.subList(start, end);

        // 查询音乐详情
        List<MusicInfo> musicList = new ArrayList<>();
        for (String musicId : pagedMusicIds) {
            MusicInfo musicInfo = musicInfoMapper.selectByMusicId(musicId);
            if (musicInfo != null) {
                musicList.add(musicInfo);
            }
        }

        int pageTotal = (int) Math.ceil((double) totalCount / pageSize);
        return new PaginationResultVO<>(totalCount, pageSize, pageNo, pageTotal, musicList);
    }

    @Override
    public List<MusicInfo> getSimilarMusic(String musicId, int topN) {
        // 获取目标音乐的特征向量
        Map<String, Double> targetFeature = getMusicFeatureVector(musicId);
        if (targetFeature.isEmpty()) {
            return new ArrayList<>();
        }

        // 获取所有已完成的音乐
        MusicInfoQuery query = new MusicInfoQuery();
        query.setMusicStatus(MusicStatusEnum.CREATED.getStatus());
        List<MusicInfo> allMusic = musicInfoMapper.selectList(query);

        // 计算每首音乐与目标音乐的内容相似度
        List<Map.Entry<String, Double>> similarities = new ArrayList<>();
        for (MusicInfo music : allMusic) {
            if (music.getMusicId().equals(musicId)) {
                continue;
            }
            Map<String, Double> feature = getMusicFeatureVector(music.getMusicId());
            double similarity = cosineSimilarity(targetFeature, feature);
            if (similarity > 0) {
                similarities.add(new AbstractMap.SimpleEntry<>(music.getMusicId(), similarity));
            }
        }

        // 按相似度排序取TopN
        similarities.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        List<MusicInfo> result = new ArrayList<>();
        for (int i = 0; i < Math.min(topN, similarities.size()); i++) {
            MusicInfo musicInfo = musicInfoMapper.selectByMusicId(similarities.get(i).getKey());
            if (musicInfo != null) {
                result.add(musicInfo);
            }
        }
        return result;
    }

    @Override
    public Map<String, Object> getRecommendStats() {
        Map<String, Object> stats = new HashMap<>();
        // 行为分布统计
        List<Map<String, Object>> behaviorStats = userBehaviorService.getBehaviorStats();
        stats.put("behaviorDistribution", behaviorStats);

        // 总用户数和总音乐数
        MusicInfoQuery query = new MusicInfoQuery();
        query.setMusicStatus(MusicStatusEnum.CREATED.getStatus());
        Integer totalMusic = musicInfoMapper.selectCount(query);
        stats.put("totalMusic", totalMusic);

        return stats;
    }

    // ============ 核心推荐算法 ============

    /**
     * 生成推荐列表（混合推荐策略）
     */
    private List<String> generateRecommendations(String userId) {
        // 获取用户行为数据
        List<Map<String, Object>> userBehaviors = userBehaviorService.getBehaviorsByUserId(userId);

        // 冷启动检测：行为数不足时使用热门推荐
        if (userBehaviors.size() < COLD_START_THRESHOLD) {
            log.info("用户 {} 行为数据不足({})，使用热门推荐", userId, userBehaviors.size());
            return getHotRecommendations();
        }

        // 获取用户已交互的音乐集合
        Set<String> interactedMusicIds = userBehaviors.stream()
                .map(b -> (String) b.get("musicId"))
                .collect(Collectors.toSet());

        // 1. 协同过滤推荐
        Map<String, Double> cfScores = collaborativeFilteringRecommend(userId, interactedMusicIds);

        // 2. 内容推荐
        Map<String, Double> cbScores = contentBasedRecommend(userId, userBehaviors, interactedMusicIds);

        // 3. 混合推荐：加权融合
        Map<String, Double> hybridScores = new HashMap<>();

        // 合并所有候选音乐
        Set<String> allCandidates = new HashSet<>();
        allCandidates.addAll(cfScores.keySet());
        allCandidates.addAll(cbScores.keySet());

        for (String musicId : allCandidates) {
            double cfScore = cfScores.getOrDefault(musicId, 0.0);
            double cbScore = cbScores.getOrDefault(musicId, 0.0);
            double hybridScore = CF_WEIGHT * cfScore + CB_WEIGHT * cbScore;
            hybridScores.put(musicId, hybridScore);
        }

        // 按分数排序
        List<String> result = hybridScores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        // 如果推荐结果不足，用热门推荐补充
        if (result.size() < 20) {
            List<String> hotList = getHotRecommendations();
            for (String musicId : hotList) {
                if (!result.contains(musicId) && !interactedMusicIds.contains(musicId)) {
                    result.add(musicId);
                }
                if (result.size() >= 50) break;
            }
        }

        log.info("为用户 {} 生成 {} 条推荐结果（CF: {}, CB: {}）", userId, result.size(), cfScores.size(), cbScores.size());
        return result;
    }

    /**
     * 基于用户的协同过滤推荐
     * <p>
     * 算法步骤：
     * 1. 构建用户-音乐评分矩阵（评分 = 行为权重）
     * 2. 计算用户之间的余弦相似度
     * 3. 找到 Top-K 相似用户
     * 4. 推荐相似用户喜欢但目标用户未交互过的音乐
     */
    private Map<String, Double> collaborativeFilteringRecommend(String userId, Set<String> interactedMusicIds) {
        // 1. 获取所有用户行为数据
        List<Map<String, Object>> allBehaviors = userBehaviorService.getAllBehaviors();

        // 2. 构建用户-音乐评分矩阵
        // key: userId, value: {musicId -> rating}
        Map<String, Map<String, Double>> userRatingMatrix = new HashMap<>();
        for (Map<String, Object> behavior : allBehaviors) {
            String bUserId = (String) behavior.get("userId");
            String bMusicId = (String) behavior.get("musicId");
            Integer actionType = ((Number) behavior.get("actionType")).intValue();

            UserBehaviorTypeEnum behaviorType = UserBehaviorTypeEnum.getByType(actionType);
            double weight = behaviorType != null ? behaviorType.getWeight() : 1.0;

            userRatingMatrix.computeIfAbsent(bUserId, k -> new HashMap<>())
                    .merge(bMusicId, weight, Double::sum);
        }

        // 3. 获取目标用户的评分向量
        Map<String, Double> targetRatings = userRatingMatrix.getOrDefault(userId, new HashMap<>());
        if (targetRatings.isEmpty()) {
            return new HashMap<>();
        }

        // 4. 计算与其他用户的余弦相似度
        List<Map.Entry<String, Double>> userSimilarities = new ArrayList<>();
        for (Map.Entry<String, Map<String, Double>> entry : userRatingMatrix.entrySet()) {
            String otherUserId = entry.getKey();
            if (otherUserId.equals(userId)) continue;

            Map<String, Double> otherRatings = entry.getValue();
            double similarity = cosineSimilarity(targetRatings, otherRatings);
            if (similarity > 0) {
                userSimilarities.add(new AbstractMap.SimpleEntry<>(otherUserId, similarity));
            }
        }

        // 5. 取 Top-K 相似用户
        userSimilarities.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        List<Map.Entry<String, Double>> topSimilarUsers = userSimilarities.subList(
                0, Math.min(SIMILAR_USER_COUNT, userSimilarities.size()));

        // 6. 基于相似用户生成推荐分数
        Map<String, Double> recommendScores = new HashMap<>();
        for (Map.Entry<String, Double> similarUser : topSimilarUsers) {
            String similarUserId = similarUser.getKey();
            double similarity = similarUser.getValue();
            Map<String, Double> similarUserRatings = userRatingMatrix.get(similarUserId);

            for (Map.Entry<String, Double> rating : similarUserRatings.entrySet()) {
                String musicId = rating.getKey();
                // 排除用户已交互的音乐
                if (interactedMusicIds.contains(musicId)) continue;

                double score = similarity * rating.getValue();
                recommendScores.merge(musicId, score, Double::sum);
            }
        }

        // 归一化分数到 [0, 1]
        if (!recommendScores.isEmpty()) {
            double maxScore = Collections.max(recommendScores.values());
            if (maxScore > 0) {
                recommendScores.replaceAll((k, v) -> v / maxScore);
            }
        }

        return recommendScores;
    }

    /**
     * 基于内容的推荐
     * <p>
     * 算法步骤：
     * 1. 从 MusicCreation 的 settings 中提取音乐特征标签（style, mood, voiceType）
     * 2. 将标签编码为特征向量
     * 3. 构建用户偏好向量（基于用户历史交互音乐的特征加权平均）
     * 4. 计算候选音乐与用户偏好的余弦相似度
     */
    private Map<String, Double> contentBasedRecommend(String userId, List<Map<String, Object>> userBehaviors,
                                                       Set<String> interactedMusicIds) {
        // 1. 构建用户偏好向量
        Map<String, Double> userPreference = buildUserPreferenceVector(userBehaviors);
        if (userPreference.isEmpty()) {
            return new HashMap<>();
        }

        // 2. 获取所有候选音乐
        MusicInfoQuery query = new MusicInfoQuery();
        query.setMusicStatus(MusicStatusEnum.CREATED.getStatus());
        List<MusicInfo> allMusic = musicInfoMapper.selectList(query);

        // 3. 计算每首候选音乐与用户偏好的相似度
        Map<String, Double> scores = new HashMap<>();
        for (MusicInfo music : allMusic) {
            if (interactedMusicIds.contains(music.getMusicId())) continue;

            Map<String, Double> musicFeature = getMusicFeatureVector(music.getMusicId());
            if (musicFeature.isEmpty()) continue;

            double similarity = cosineSimilarity(userPreference, musicFeature);
            if (similarity > 0) {
                scores.put(music.getMusicId(), similarity);
            }
        }

        return scores;
    }

    /**
     * 构建用户偏好向量
     * 基于用户交互过的音乐的特征向量加权平均
     */
    private Map<String, Double> buildUserPreferenceVector(List<Map<String, Object>> userBehaviors) {
        Map<String, Double> preferenceVector = new HashMap<>();
        double totalWeight = 0;

        for (Map<String, Object> behavior : userBehaviors) {
            String musicId = (String) behavior.get("musicId");
            Integer actionType = ((Number) behavior.get("actionType")).intValue();

            UserBehaviorTypeEnum behaviorType = UserBehaviorTypeEnum.getByType(actionType);
            double weight = behaviorType != null ? behaviorType.getWeight() : 1.0;

            Map<String, Double> musicFeature = getMusicFeatureVector(musicId);
            for (Map.Entry<String, Double> entry : musicFeature.entrySet()) {
                preferenceVector.merge(entry.getKey(), entry.getValue() * weight, Double::sum);
            }
            totalWeight += weight;
        }

        // 归一化（加权平均）
        if (totalWeight > 0) {
            double finalTotalWeight = totalWeight;
            preferenceVector.replaceAll((k, v) -> v / finalTotalWeight);
        }

        return preferenceVector;
    }

    /**
     * 获取音乐的内容特征向量
     * 从 MusicCreation.settings JSON 中提取标签并编码
     */
    private Map<String, Double> getMusicFeatureVector(String musicId) {
        Map<String, Double> featureVector = new HashMap<>();

        try {
            MusicInfo musicInfo = musicInfoMapper.selectByMusicId(musicId);
            if (musicInfo == null || musicInfo.getCreationId() == null) {
                return featureVector;
            }

            MusicCreation creation = musicCreationService.getMusicCreationByCreationId(musicInfo.getCreationId());
            if (creation == null || creation.getSettings() == null || creation.getSettings().isEmpty()) {
                return featureVector;
            }

            // 解析 settings JSON，提取标签特征
            Map<String, Object> settings = JSON.parseObject(creation.getSettings(), Map.class);

            // 风格特征（one-hot 编码）
            String genre = (String) settings.get("musicGener");
            if (genre != null && !genre.isEmpty()) {
                featureVector.put("genre:" + genre, 1.0);
            }

            // 情绪特征
            String emotion = (String) settings.get("musicEmotion");
            if (emotion != null && !emotion.isEmpty()) {
                featureVector.put("emotion:" + emotion, 1.0);
            }

            // 人声特征
            String sex = (String) settings.get("musicSex");
            if (sex != null && !sex.isEmpty()) {
                featureVector.put("voice:" + sex, 1.0);
            }

            // 音乐类型特征
            if (musicInfo.getMusicType() != null) {
                featureVector.put("type:" + musicInfo.getMusicType(), 1.0);
            }

        } catch (Exception e) {
            log.debug("解析音乐特征失败 musicId={}", musicId, e);
        }

        return featureVector;
    }

    /**
     * 热门推荐（冷启动降级策略）
     * 按播放量 + 点赞数加权排序
     */
    private List<String> getHotRecommendations() {
        MusicInfoQuery query = new MusicInfoQuery();
        query.setMusicStatus(MusicStatusEnum.CREATED.getStatus());
        query.setOrderBy("(m.play_count + m.good_count * 3) desc");
        query.setPageSize(50);
        query.setSimplePage(new SimplePage(1, 50, 50));

        List<MusicInfo> hotMusic = musicInfoMapper.selectList(query);
        return hotMusic.stream()
                .map(MusicInfo::getMusicId)
                .collect(Collectors.toList());
    }

    // ============ 数学工具方法 ============

    /**
     * 计算两个稀疏向量的余弦相似度
     * <p>
     * cos(A, B) = (A · B) / (||A|| × ||B||)
     *
     * @param vectorA 向量A（Map: 维度名 -> 值）
     * @param vectorB 向量B（Map: 维度名 -> 值）
     * @return 余弦相似度 [0, 1]
     */
    private double cosineSimilarity(Map<String, Double> vectorA, Map<String, Double> vectorB) {
        if (vectorA.isEmpty() || vectorB.isEmpty()) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        // 计算点积（只需遍历较小的向量）
        Map<String, Double> smaller = vectorA.size() <= vectorB.size() ? vectorA : vectorB;
        Map<String, Double> larger = vectorA.size() <= vectorB.size() ? vectorB : vectorA;

        for (Map.Entry<String, Double> entry : smaller.entrySet()) {
            Double bValue = larger.get(entry.getKey());
            if (bValue != null) {
                dotProduct += entry.getValue() * bValue;
            }
        }

        // 计算模长
        for (Double value : vectorA.values()) {
            normA += value * value;
        }
        for (Double value : vectorB.values()) {
            normB += value * value;
        }

        normA = Math.sqrt(normA);
        normB = Math.sqrt(normB);

        if (normA == 0 || normB == 0) {
            return 0.0;
        }

        return dotProduct / (normA * normB);
    }
}
