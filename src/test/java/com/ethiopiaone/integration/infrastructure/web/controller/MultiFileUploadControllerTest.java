package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.out.SubmissionFileRepository;
import com.ethiopiaone.integration.application.service.MultiFileProperties;
import com.ethiopiaone.integration.application.service.MultiFileUploadService;
import com.ethiopiaone.integration.application.service.MultiFileUploadValidator;
import com.ethiopiaone.integration.domain.model.SubmissionFile;
import com.ethiopiaone.integration.infrastructure.storage.MinioProperties;
import com.ethiopiaone.integration.infrastructure.storage.MinioStorageService;
import com.ethiopiaone.integration.infrastructure.web.controller.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.util.unit.DataSize;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MultiFileUploadControllerTest {

    private MockMvc mockMvc;
    private SubmissionFileRepository fileRepository;
    private MinioStorageService minioService;
    private MinioProperties minioProperties;
    private MultiFileProperties multiFileProperties;
    private List<SubmissionFile> savedRows;

    @BeforeEach
    void setUp() {
        fileRepository = Mockito.mock(SubmissionFileRepository.class);
        minioService = Mockito.mock(MinioStorageService.class);
        minioProperties = Mockito.mock(MinioProperties.class);
        when(minioProperties.getCitizenDocsBucket()).thenReturn("citizen-docs");
        when(minioProperties.getPublicEndpoint()).thenReturn("http://localhost:9000");

        savedRows = new ArrayList<>();
        when(fileRepository.findBySubmissionIdAndFieldKey(any(), any())).thenReturn(List.of());
        when(fileRepository.saveAll(any())).thenAnswer(invocation -> {
            List<SubmissionFile> files = invocation.getArgument(0);
            savedRows.addAll(files);
            return files;
        });

        when(minioService.uploadFile(anyString(), any(InputStream.class), anyLong(), anyString()))
                .thenReturn("stored-object-name");

        multiFileProperties = new MultiFileProperties();
        multiFileProperties.setMaxFiles(10);
        multiFileProperties.setMaxFileSize(DataSize.ofMegabytes(10));
        multiFileProperties.setMaxTotalSize(DataSize.ofMegabytes(20));
        multiFileProperties.setAllowedTypes(List.of("application/pdf", "image/png", "image/jpeg", "image/jpg"));

        MultiFileUploadValidator validator = new MultiFileUploadValidator();
        MultiFileUploadService service = new MultiFileUploadService(
                minioService,
                minioProperties,
                fileRepository,
                validator
        );

        MultiFileUploadController controller = new MultiFileUploadController(service, multiFileProperties);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void uploadThreeFiles_returns201AndThreeRows() throws Exception {
        UUID submissionId = UUID.randomUUID();

        // Valid magic bytes: PDF (%PDF-), PNG (\x89PNG\r\n\x1a\n), JPEG (\xff\xd8\xff)
        byte[] pdfBytes = new byte[]{0x25, 0x50, 0x44, 0x46, 0x2d, 0x31, 0x2e, 0x34};
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x00};
        byte[] jpegBytes = new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe0, 0x00};

        MockMultipartFile file1 = new MockMultipartFile("files", "doc1.pdf", "application/pdf", pdfBytes);
        MockMultipartFile file2 = new MockMultipartFile("files", "photo.png", "image/png", pngBytes);
        MockMultipartFile file3 = new MockMultipartFile("files", "scan.jpg", "image/jpeg", jpegBytes);

        mockMvc.perform(multipart("/api/v2/submissions/{submissionId}/files", submissionId)
                        .file(file1)
                        .file(file2)
                        .file(file3)
                        .param("fieldKey", "passportAttachments"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].originalName").value("doc1.pdf"))
                .andExpect(jsonPath("$[1].originalName").value("photo.png"))
                .andExpect(jsonPath("$[2].originalName").value("scan.jpg"));

        // Verify 3 SubmissionFile rows saved to repository
        ArgumentCaptor<List<SubmissionFile>> captor = ArgumentCaptor.forClass(List.class);
        verify(fileRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(3);
        assertThat(savedRows).hasSize(3);
        assertThat(savedRows.stream().map(SubmissionFile::originalName))
                .containsExactly("doc1.pdf", "photo.png", "scan.jpg");
    }

    @Test
    void uploadOversizeFile_returns400WithPerFileError() throws Exception {
        UUID submissionId = UUID.randomUUID();

        // Set maxFileSize to 1 KB in properties to test oversize file without generating 10MB in memory
        multiFileProperties.setMaxFileSize(DataSize.ofKilobytes(1));

        // Create file larger than 1 KB with valid PDF signature
        byte[] oversizeBytes = new byte[2048];
        oversizeBytes[0] = 0x25;
        oversizeBytes[1] = 0x50;
        oversizeBytes[2] = 0x44;
        oversizeBytes[3] = 0x46; // %PDF

        MockMultipartFile oversizeFile = new MockMultipartFile(
                "files",
                "too_large.pdf",
                "application/pdf",
                oversizeBytes
        );

        mockMvc.perform(multipart("/api/v2/submissions/{submissionId}/files", submissionId)
                        .file(oversizeFile)
                        .param("fieldKey", "documents"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("multi.file.too_large"))
                .andExpect(jsonPath("$.errors").isArray())
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].fileName").value("too_large.pdf"))
                .andExpect(jsonPath("$.errors[0].error").isNotEmpty())
                .andExpect(jsonPath("$.errors[0].code").value("multi.file.too_large"));

        // No rows should be saved
        assertThat(savedRows).isEmpty();
    }
}
