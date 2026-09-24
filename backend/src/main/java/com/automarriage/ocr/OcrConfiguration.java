package com.automarriage.ocr;

import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class OcrConfiguration {
  @Bean
  public DocumentExtractionService documentExtractionService(
      @Value("${app.ocr.tesseract-command:tesseract}") String tesseractCommand) {
    return new TesseractDocumentExtractionService(tesseractCommand);
  }

  @Bean
  public Executor ocrExecutor() {
    var executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(2);
    executor.setQueueCapacity(50);
    executor.setThreadNamePrefix("ocr-");
    executor.initialize();
    return executor;
  }
}
