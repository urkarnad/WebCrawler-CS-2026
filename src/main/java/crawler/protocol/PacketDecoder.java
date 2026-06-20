package crawler.protocol;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.zip.CRC32;

public class PacketDecoder {
    private static final int HEADER_SIZE = 12;

    public Packet decode(DataInputStream in) throws IOException {
        byte[] header = new byte[HEADER_SIZE];
        in.readFully(header);

        ByteBuffer headerBuffer = ByteBuffer.wrap(header);
        byte version = headerBuffer.get();
        int typeCode = headerBuffer.getShort() & 0xFFFF;
        int taskId = headerBuffer.getInt();
        byte flags = headerBuffer.get();
        int payloadLength = headerBuffer.getInt();

        byte[] payload = new byte[payloadLength];
        in.readFully(payload);

        byte[] checksumBytes = new byte[4];
        in.readFully(checksumBytes);
        long receivedChecksum = ByteBuffer.wrap(checksumBytes).getInt() & 0xFFFFFFFFL;

        long actualChecksum = computeCrc32(header, payload);
        if (actualChecksum != receivedChecksum) {
            throw new IOException("Checksum mismatch: packet corrupted in transit "
                    + "(expected " + receivedChecksum + ", got " + actualChecksum + ")");
        }

        PacketType type = PacketType.fromCode(typeCode);
        return new Packet(version, type, taskId, flags, payload);
    }

    private long computeCrc32(byte[] header, byte[] payload) {
        CRC32 crc32 = new CRC32();
        crc32.update(header);
        crc32.update(payload);
        return crc32.getValue();
    }
}
