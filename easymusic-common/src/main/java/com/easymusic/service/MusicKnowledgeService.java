package com.easymusic.service;

import com.easymusic.entity.po.MusicKnowledge;
import com.easymusic.entity.query.MusicKnowledgeQuery;
import com.easymusic.entity.vo.PaginationResultVO;

import java.util.List;

/**
 * 音乐知识库 业务接口
 */
public interface MusicKnowledgeService {

    List<MusicKnowledge> findListByParam(MusicKnowledgeQuery param);

    Integer findCountByParam(MusicKnowledgeQuery param);

    PaginationResultVO<MusicKnowledge> findListByPage(MusicKnowledgeQuery param);

    Integer add(MusicKnowledge bean);

    Integer addBatch(List<MusicKnowledge> listBean);

    Integer addOrUpdateBatch(List<MusicKnowledge> listBean);

    Integer updateByParam(MusicKnowledge bean, MusicKnowledgeQuery param);

    Integer deleteByParam(MusicKnowledgeQuery param);

    MusicKnowledge getMusicKnowledgeById(Integer id);

    Integer updateMusicKnowledgeById(MusicKnowledge bean, Integer id);

    Integer deleteMusicKnowledgeById(Integer id);

    /**
     * 新增知识（自动生成embedding向量）
     */
    void addWithEmbedding(MusicKnowledge bean);

    /**
     * 更新知识（自动重新生成embedding向量）
     */
    void updateWithEmbedding(MusicKnowledge bean, Integer id);

    /**
     * 获取所有有向量的知识
     */
    List<MusicKnowledge> getAllWithEmbedding();
}
