package com.easymusic.mappers;

import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 用户行为记录 数据库操作接口
 */
public interface UserBehaviorMapper<T, P> extends BaseMapper<T, P> {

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
     * 查询用户行为聚合数据（用于协同过滤）
     * 返回 List<Map>: userId, musicId, actionType
     */
    List<Map<String, Object>> selectAllBehaviors();

    /**
     * 查询指定用户的行为记录
     */
    List<Map<String, Object>> selectBehaviorsByUserId(@Param("userId") String userId);

    /**
     * 查询行为统计（用于推荐效果分析）
     */
    List<Map<String, Object>> selectBehaviorStats();
}
