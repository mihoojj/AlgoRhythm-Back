package com.easymusic.entity.query;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

@Data
public class ProductInfo {
    private String productId;
    private String productName;
    private String cover;
    private BigDecimal price;
    private String productDescription;
    private Date createTime;
    private Integer onsaleType;
    private Integer integer;
    private Integer sort;
}
