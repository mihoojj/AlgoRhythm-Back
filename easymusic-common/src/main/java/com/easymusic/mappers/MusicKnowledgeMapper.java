package com.easymusic.mappers;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 音乐知识库 数据库操作接口
 */
public interface MusicKnowledgeMapper<T, P> extends BaseMapper<T, P> {

    /**
     * 根据Id更新
     */
    Integer updateById(@Param("bean") T t, @Param("id") Integer id);

    /**
     * 根据Id删除
     */
    Integer deleteById(@Param("id") Integer id);

    /**
     * 根据Id获取对象
     */
    T selectById(@Param("id") Integer id);

    /**
     * 查询所有有向量的知识（用于RAG检索）
     */
    List<T> selectAllWithEmbedding();
}
