package com.easymusic.entity.enums;

/**
 * 用户行为类型枚举
 */
public enum UserBehaviorTypeEnum {

    PLAY(0, "播放", 1),
    LIKE(1, "点赞", 3),
    COLLECT(2, "收藏", 5),
    CREATE(3, "创作", 2);

    private Integer type;
    private String desc;
    private Integer weight;

    UserBehaviorTypeEnum(Integer type, String desc, Integer weight) {
        this.type = type;
        this.desc = desc;
        this.weight = weight;
    }

    public Integer getType() {
        return type;
    }

    public String getDesc() {
        return desc;
    }

    public Integer getWeight() {
        return weight;
    }

    public static UserBehaviorTypeEnum getByType(Integer type) {
        for (UserBehaviorTypeEnum item : UserBehaviorTypeEnum.values()) {
            if (item.getType().equals(type)) {
                return item;
            }
        }
        return null;
    }
}
