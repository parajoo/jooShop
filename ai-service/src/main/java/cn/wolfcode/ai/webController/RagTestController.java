package cn.wolfcode.ai.webController;
import cn.wolfcode.ai.service.AfterSaleRagService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/test")
public class RagTestController {
    private final AfterSaleRagService service;

    public RagTestController(AfterSaleRagService service) {
        this.service = service;
    }

    @GetMapping("/after-sale")
    public String test(@RequestParam String q) {
        return service.handleAfterSale(q, "demo","demo");
    }
}

