package com.soft.ecommerce.service.impl;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileServiceImplTest {

    @Mock
    private Cloudinary cloudinary;

    @Mock
    private Uploader uploader;

    @InjectMocks
    private FileServiceImpl fileService;

    @Test
    void uploadImage_whenValidFile_shouldUploadBytesAndReturnSecureUrl() throws IOException {
        byte[] content = "fake-jpeg-bytes".getBytes();
        MockMultipartFile file = new MockMultipartFile("image", "product.jpg", "image/jpeg", content);

        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(eq(content), any(Map.class)))
                .thenReturn(Map.of("secure_url", "https://res.cloudinary.com/demo/image/upload/v1/product.jpg"));

        String url = fileService.uploadImage(file);

        assertThat(url).isEqualTo("https://res.cloudinary.com/demo/image/upload/v1/product.jpg");
        verify(uploader).upload(eq(content), any(Map.class));
    }

    @Test
    void uploadImage_whenCloudinaryThrowsIOException_shouldPropagateException() throws IOException {
        MockMultipartFile file = new MockMultipartFile("image", "broken.jpg", "image/jpeg", new byte[]{1, 2});

        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(byte[].class), any(Map.class))).thenThrow(new IOException("Upload failed"));

        assertThatThrownBy(() -> fileService.uploadImage(file))
                .isInstanceOf(IOException.class)
                .hasMessage("Upload failed");
    }
}
