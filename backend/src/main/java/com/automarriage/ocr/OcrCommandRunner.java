package com.automarriage.ocr;

import java.io.IOException;
import java.util.List;

@FunctionalInterface
interface OcrCommandRunner {
  OcrCommandResult run(List<String> command) throws IOException, InterruptedException;
}
