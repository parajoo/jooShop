package cn.wolfcode.ai.domain.rag;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.*;

@Component
public class RulesLoader implements ApplicationRunner {

    private final VectorStore vectorStore;

    public RulesLoader(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }


    @Override
    public void run(ApplicationArguments args) throws Exception {
        var resource = new ClassPathResource("rules.txt");
        String all = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String[] parts = all.split("(?m)^---\\s*$");
        // 以 --- 分割
        List<Document> docs = Arrays.stream(parts)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Document::new)
                .toList();

        vectorStore.add(docs);
        System.out.println("Loaded docs = " + docs.size());
    }
}
