package id.ac.unp.chatnet.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidatorTest {

    @Test
    void usernameValidation() {
        assertNull(Validator.validateUsername("wira_23"));
        assertNull(Validator.validateUsername("abcd"));
        assertNotNull(Validator.validateUsername("abc"));
        assertNotNull(Validator.validateUsername("user name"));
        assertNotNull(Validator.validateUsername("user@123"));
        assertNotNull(Validator.validateUsername("a".repeat(21)));
        assertNotNull(Validator.validateUsername(null));
    }

    @Test
    void displayNameValidation() {
        assertNull(Validator.validateDisplayName("Wira Fikri"));
        assertNotNull(Validator.validateDisplayName("   "));
        assertNotNull(Validator.validateDisplayName("a".repeat(41)));
        assertNotNull(Validator.validateDisplayName("Nama\nBuruk"));
    }

    @Test
    void passwordValidation() {
        assertNull(Validator.validatePassword("rahasia123"));
        assertNotNull(Validator.validatePassword("12345"));
        assertNotNull(Validator.validatePassword("p".repeat(65)));
        assertNotNull(Validator.validatePassword(null));
    }

    @Test
    void messageValidation() {
        assertNull(Validator.validateMessage("Halo semua!"));
        assertNotNull(Validator.validateMessage("   "));
        assertNotNull(Validator.validateMessage("x".repeat(1001)));
    }

    @Test
    void fileValidationAndSanitization() {
        assertNull(Validator.validateFile("foto.png", 1024));
        assertNull(Validator.validateFile("laporan.pdf", Validator.MAX_FILE_SIZE_BYTES));
        assertNotNull(Validator.validateFile("malware.exe", 512));
        assertNotNull(Validator.validateFile("besar.zip", Validator.MAX_FILE_SIZE_BYTES + 1));
        assertNotNull(Validator.validateFile("kosong.txt", 0));

        assertEquals("secret.txt", Validator.sanitizeFileName("../../etc/secret.txt"));
        assertEquals("gambar.jpg", Validator.sanitizeFileName("C:\\Users\\test\\gambar.jpg"));
        assertTrue(Validator.isImageFile("foto.JPG"));
        assertFalse(Validator.isImageFile("dokumen.pdf"));
    }
}
