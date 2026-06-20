package crawler.protocol;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PacketEncoderDecoderTest {

    private final PacketEncoder encoder = new PacketEncoder();
    private final PacketDecoder decoder = new PacketDecoder();

    @Test
    void encodeThenDecode_returnsEquivalentPacket() throws IOException {
        byte[] payload = "https://example.com".getBytes(StandardCharsets.UTF_8);
        Packet original = new Packet(PacketType.NEW_TASK, 42, payload);

        Packet decoded = roundTrip(original);

        assertEquals(original.version, decoded.version);
        assertEquals(original.type, decoded.type);
        assertEquals(original.taskId, decoded.taskId);
        assertEquals(original.flags, decoded.flags);
        assertArrayEquals(original.payload, decoded.payload);
    }

    @Test
    void encodeThenDecode_worksWithEmptyPayload() throws IOException {
        Packet original = new Packet(PacketType.HEARTBEAT, 7, new byte[0]);

        Packet decoded = roundTrip(original);

        assertEquals(PacketType.HEARTBEAT, decoded.type);
        assertEquals(0, decoded.payload.length);
    }

    @Test
    void encodeThenDecode_preservesAllPacketTypes() throws IOException {
        for (PacketType type : PacketType.values()) {
            Packet original = new Packet(type, 1, new byte[]{1, 2, 3});
            Packet decoded = roundTrip(original);
            assertEquals(type, decoded.type);
        }
    }

    @Test
    void decode_detectsCorruptedPayload() {
        byte[] payload = "https://example.com".getBytes(StandardCharsets.UTF_8);
        Packet original = new Packet(PacketType.NEW_TASK, 1, payload);
        byte[] encoded = encoder.encode(original);

        encoded[20] = (byte) (encoded[20] ^ 0xFF);

        DataInputStream in = new DataInputStream(new ByteArrayInputStream(encoded));

        assertThrows(IOException.class, () -> decoder.decode(in));
    }

    @Test
    void decode_rejectsUnknownPacketType() {
        byte[] garbage = new byte[]{
                0x01,
                (byte) 0x99, (byte) 0x99,
                0, 0, 0, 1,
                0,
                0, 0, 0, 0,
                0, 0, 0, 0
        };
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(garbage));

        assertThrows(IOException.class, () -> decoder.decode(in));
    }

    private Packet roundTrip(Packet original) throws IOException {
        byte[] encoded = encoder.encode(original);
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(encoded));
        return decoder.decode(in);
    }
}
