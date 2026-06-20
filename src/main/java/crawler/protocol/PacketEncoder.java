package crawler.protocol;

//HEADER:
//version: 1 byte
//packet_type: 2 bytes
//task_id: 4 bytes
//flags: 1 byte
//payload_length: 4 bytes
//HEADER SUM: 1 + 2 + 4 + 1 + 4 = 12

//payload: n bytes
//checksum: 4 bytes

import java.nio.ByteBuffer;
import java.util.zip.CRC32;

public class PacketEncoder {
    private final int HEADER_SIZE = 12;
    private final int CHECKSUM_SIZE = 4;

    public byte[] encode(Packet packet) {
        byte[] payload = packet.payload;
        int bodySize = HEADER_SIZE + payload.length;

        ByteBuffer buffer = ByteBuffer.allocate(bodySize + CHECKSUM_SIZE);

        writeHeaderAndPayload(buffer, packet, payload);

        long checksum = computeCrc32(buffer.array(), 0, bodySize);
        buffer.putInt((int) checksum);

        return buffer.array();
    }

    private void writeHeaderAndPayload(ByteBuffer buffer, Packet packet, byte[] payload) {
        buffer.put(packet.version);
        buffer.putShort((short) packet.type.getCode());
        buffer.putInt(packet.taskId);
        buffer.put(packet.flags);
        buffer.putInt(payload.length);
        buffer.put(payload);
    }

    private long computeCrc32(byte[] data, int offset, int length) {
        CRC32 crc32 = new CRC32();
        crc32.update(data, offset, length);
        return crc32.getValue();
    }
}
