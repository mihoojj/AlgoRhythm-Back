package com.easymusic.controller;

import com.easymusic.entity.vo.ResponseVO;
import com.easymusic.service.RecommendService;
import com.easymusic.service.UserBehaviorService;
import com.easymusic.entity.query.UserBehaviorQuery;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 推荐系统管理 Controller
 */
@RestController
@RequestMapping("/recommend")
public class RecommendController extends ABaseController {

    @Resource
    private RecommendService recommendService;

    @Resource
    private UserBehaviorService userBehaviorService;

    /**
     * 获取推荐效果统计数据
     */
    @RequestMapping("/getStats")
    public ResponseVO getStats() {
        return getSuccessResponseVO(recommendService.getRecommendStats());
    }

    /**
     * 获取用户行为列表
     */
    @RequestMapping("/loadBehaviorList")
    public ResponseVO loadBehaviorList(UserBehaviorQuery query) {
        query.setOrderBy("m.create_time desc");
        return getSuccessResponseVO(userBehaviorService.findListByPage(query));
    }
}
