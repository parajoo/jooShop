package cn.wolfcode.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AfterSaleEvalSummary {
    private int total;

    private int recallAt3Hits;
    private int recallAt8Hits;
    private int hitAt3Hits;

    private int top1BeforeRerankHits;
    private int top1Hits;

    private double recallAt3;
    private double recallAt8;
    private double hitAt3;

    private double top1BeforeRerankAccuracy;
    private double top1Accuracy;

    private List<AfterSaleEvalItemResult> details;
}