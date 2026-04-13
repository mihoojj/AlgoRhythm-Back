package com.easymusic.service;

import com.easymusic.entity.po.MusicInfo;
import com.easymusic.entity.vo.PaginationResultVO;

import java.util.List;
import java.util.Map;

/**
 * 个性化推荐服务接口
 */
public interface RecommendService {

    /**
     * 获取个性化推荐音乐列表（混合推荐策略）
     *
     * @param userId 当前用户ID
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 推荐音乐分页结果
     */
    PaginationResultVO<MusicInfo> getRecommendations(String userId, Integer pageNo, Integer pageSize);

    /**
     * 获取相似音乐推荐（基于内容的推荐）
     *
     * @param musicId 当前音乐ID
     * @param topN 返回数量
     * @return 相似音乐列表
     */
    List<MusicInfo> getSimilarMusic(String musicId, int topN);

    /**
     * 获取推荐效果统计数据
     *
     * @return 统计数据
     */
    Map<String, Object> getRecommendStats();
}
