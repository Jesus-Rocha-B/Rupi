package pe.rupi.api.material;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

class MaterialVideoUploadTest {
    @TempDir Path storagePath;

    @Test
    void acceptsMp4AndKeepsPlayableMime() throws Exception {
        var service = new MaterialStorageService(mock(JdbcTemplate.class), storagePath.toString());
        var file = new MockMultipartFile("file", "clase.mp4", "video/mp4", new byte[] {0, 0, 0, 24});
        var stored = service.storeFile(file, "123e4567-e89b-12d3-a456-426614174000");
        assertEquals("video/mp4", stored.mimeType());
        assertTrue(Files.exists(stored.diskPath()));
    }
}
