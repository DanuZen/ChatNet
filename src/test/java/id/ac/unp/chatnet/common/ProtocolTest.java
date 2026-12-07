package id.ac.unp.chatnet.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProtocolTest {

    @Test
    void encodeDecodePreservesPipeAndNewline() {
        String encoded = Protocol.encode(Protocol.CMD_MSG_SEND, "budi_01", "Halo | semua\nbaris kedua");
        Protocol.Frame frame = Protocol.decode(encoded);
        assertEquals(Protocol.CMD_MSG_SEND, frame.command());
        assertEquals(2, frame.fieldCount());
        assertEquals("budi_01", frame.field(0));
        assertEquals("Halo | semua\nbaris kedua", frame.field(1));
    }

    @Test
    void encodeDecodeEmptyField() {
        String encoded = Protocol.encode(Protocol.CMD_MSG_SEND, "", "pesan umum");
        Protocol.Frame frame = Protocol.decode(encoded);
        assertEquals("", frame.field(0));
        assertEquals("pesan umum", frame.field(1));
    }

    @Test
    void decodeRejectsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> Protocol.decode(""));
        assertThrows(IllegalArgumentException.class, () -> Protocol.decode(null));
        assertThrows(IllegalArgumentException.class, () -> Protocol.decode("CMD|invalid_base64!"));
    }
}
