package com.automarriage.ocr;

import java.nio.file.Path;

public interface OcrEngine {
  OcrPageResult recognize(Path image);
}
