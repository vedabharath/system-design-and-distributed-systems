package com.systemdesign.blobupload.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class BlobNameGeneratorTest {

    private BlobNameGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new BlobNameGenerator();
    }

    @Test
    void generate_shouldCreateValidBlobName() {
        String blobName = generator.generate("orders", "json");

        assertNotNull(blobName);
        assertTrue(blobName.endsWith(".json"));
        assertTrue(blobName.contains("orders-"));
        assertTrue(blobName.contains("/"));
    }

    @Test
    void generate_shouldIncludeDatePath() {
        String blobName = generator.generate("payments", "csv");
        LocalDate today = LocalDate.now();

        String expectedDatePath = String.format("%04d/%02d/%02d", 
                today.getYear(), today.getMonthValue(), today.getDayOfMonth());

        assertTrue(blobName.startsWith(expectedDatePath));
    }

    @Test
    void generate_withCustomDate_shouldUseProvidedDate() {
        LocalDate customDate = LocalDate.of(2024, 6, 15);
        String blobName = generator.generate("notifications", "log", customDate);

        assertTrue(blobName.startsWith("2024/06/15/"));
    }

    @Test
    void generateWithCategory_shouldIncludeSubCategory() {
        String blobName = generator.generateWithCategory("payments", "daily-report", "csv");

        assertTrue(blobName.contains("/daily-report/"));
        assertTrue(blobName.contains("payments-"));
    }

    @Test
    void generateForBatch_shouldIncludeBatchInfo() {
        String blobName = generator.generateForBatch("orders", "batch-123", 5, "json");

        assertTrue(blobName.contains("/batch-batch-123/"));
        assertTrue(blobName.contains("orders-0005.json"));
    }

    @Test
    void parseDateFromBlobName_shouldExtractDate() {
        String blobName = "2024/06/15/orders-123456789-abc12345.json";
        
        LocalDate parsed = generator.parseDateFromBlobName(blobName);

        assertEquals(LocalDate.of(2024, 6, 15), parsed);
    }

    @Test
    void generate_shouldProduceUniqueNames() {
        String name1 = generator.generate("test", "txt");
        String name2 = generator.generate("test", "txt");

        assertNotEquals(name1, name2);
    }
}

