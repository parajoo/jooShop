package cn.wolfcode.ai.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RagConfig {

    @Bean
    public VectorStore vectorStore(EmbeddingModel embeddingModel){
        //SimpleVectorStore:based on memory
        System.out.println("embeddingModel class = " + embeddingModel.getClass().getName());
        return SimpleVectorStore.builder(embeddingModel).build();
    }
}
