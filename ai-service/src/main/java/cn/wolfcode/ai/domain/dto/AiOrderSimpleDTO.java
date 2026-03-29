package cn.wolfcode.ai.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AiOrderSimpleDTO {

    private String orderNo;
    private Long userId;
    private String productName;
    private Integer productCount;
    private BigDecimal seckillPrice;
    private Integer status;
    private String statusDesc;
    private String createDate;
    private String payDate;
    private Integer payType;
    private String payTypeDesc;
}
