package cn.wolfcode.ai.feign;

import cn.wolfcode.ai.domain.dto.AiOrderSimpleDTO;
import cn.wolfcode.ai.domain.dto.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "seckill-service", url = "http://localhost:8061")
public interface OrderQueryFeignClient {

    @GetMapping("/api/order/query/by-phone")
    Result<List<AiOrderSimpleDTO>> queryByPhone(@RequestParam("phone") Long phone);

    @GetMapping("/api/order/query/by-phone-keyword")
    Result<List<AiOrderSimpleDTO>> queryByPhoneAndKeyword(@RequestParam("phone") Long phone,
                                                          @RequestParam(value = "keyword", required = false) String keyword);
}
