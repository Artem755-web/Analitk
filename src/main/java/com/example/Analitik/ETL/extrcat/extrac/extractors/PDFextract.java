package com.example.Analitik.ETL.extrcat.extrac.extractors;

import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractRequest;
import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractedRecord;
import com.example.Analitik.ETL.extrcat.extrac.extractors.enums.SourceType;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class PDFextract implements DataSourceExtractor {

    private static final long MAX_FILE_SIZE = 50 * 1024 * 1024; // 50 MB

    private static final int MAX_PAGE_COUNT = 500;

    private static final int PDF_HEADER_SEARCH_LIMIT = 1024;

    @Override
    public SourceType getSourceType(){
        return SourceType.PDF;
    }

    @Override
    public List<ExtractedRecord> extract(ExtractRequest request){
        if(request.sourceName() == null || request.sourceName().isBlank()){
            throw new IllegalArgumentException("The source is blank!");
        }

        Path path = Path.of(request.sourceName())
                .toAbsolutePath()
                .normalize();

        if(!Files.exists(path)){
            throw new IllegalArgumentException("PDF file does not exist!");
        }

        if(!Files.isRegularFile(path)){
            throw new IllegalArgumentException("Path must point to a regular file!");
        }

        if(!Files.isReadable(path)){
            throw new IllegalArgumentException("Error! PDF file is not readable!");
        }

        String fileName  = path.getFileName()
                .toString()
                .toLowerCase();

        if (!fileName.endsWith(".pdf")) {
            throw new IllegalArgumentException(
                    "File must have PDF extension!"
            );
        }

        try {

            // 7. Перевірка розміру файлу

            long fileSize = Files.size(path);

            if (fileSize == 0) {
                throw new IllegalArgumentException(
                        "PDF file is empty!"
                );
            }

            if (fileSize > MAX_FILE_SIZE) {
                throw new IllegalArgumentException(
                        "PDF file exceeds maximum size of 50 MB!"
                );
            }

            // 8. Перевірка PDF-сигнатури

            validatePdfSignature(path);

            List<ExtractedRecord> records = new ArrayList<>();

            // 9. Відкриття PDF

            try (PDDocument document = Loader.loadPDF(path.toFile())) {

                // 10. Перевірка шифрування

                if (document.isEncrypted()) {
                    throw new IllegalArgumentException(
                            "Encrypted PDF files are not supported!"
                    );
                }

                // 11. Перевірка кількості сторінок

                int pageCount = document.getNumberOfPages();

                if (pageCount == 0) {
                    throw new IllegalArgumentException(
                            "PDF document contains no pages!"
                    );
                }

                if (pageCount > MAX_PAGE_COUNT) {
                    throw new IllegalArgumentException(
                            "PDF document exceeds maximum page count!"
                    );
                }

                // 12. Ініціалізація PDF Text Extractor

                PDFTextStripper stripper = new PDFTextStripper();

                // 13. Витягування тексту зі сторінок

                for (int page = 1; page <= pageCount; page++) {

                    stripper.setStartPage(page);
                    stripper.setEndPage(page);

                    String text = stripper.getText(document);

                    if (text == null || text.isBlank()) {
                        continue;
                    }

                    // 14. Формування ExtractedRecord

                    Map<String, Object> data = new LinkedHashMap<>();

                    data.put("pageNumber", page);
                    data.put("text", text.trim());
                    data.put("fileName", fileName);
                    data.put("fileSize", fileSize);
                    data.put("totalPages", pageCount);

                    records.add(
                            new ExtractedRecord(
                                    "page-" + page,
                                    SourceType.PDF,
                                    data
                            )
                    );
                }
            }

            // 15. Перевірка результату Extract

            if (records.isEmpty()) {
                throw new IllegalArgumentException(
                        "No extractable text found in PDF. " +
                                "The document may be scanned and require OCR."
                );
            }

            return records;

        } catch (IOException e) {

            throw new RuntimeException(
                    "Failed to extract PDF!",
                    e
            );
        }
    }

    // Перевірка PDF Magic Bytes

    private void validatePdfSignature(Path path) throws IOException {

        byte[] header = new byte[PDF_HEADER_SEARCH_LIMIT];

        int bytesRead;

        try (InputStream inputStream = Files.newInputStream(path)) {
            bytesRead = inputStream.read(header);
        }

        if (bytesRead < 5) {
            throw new IllegalArgumentException(
                    "Invalid PDF file signature!"
            );
        }

        byte[] signature = "%PDF-".getBytes(StandardCharsets.US_ASCII);

        boolean validSignature = false;

        for (int i = 0; i <= bytesRead - signature.length; i++) {

            boolean matches = true;

            for (int j = 0; j < signature.length; j++) {

                if (header[i + j] != signature[j]) {
                    matches = false;
                    break;
                }
            }

            if (matches) {
                validSignature = true;
                break;
            }
        }

        if (!validSignature) {
            throw new IllegalArgumentException(
                    "File does not contain a valid PDF signature!"
            );
        }
    }
}
