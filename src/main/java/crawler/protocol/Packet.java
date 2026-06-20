package crawler.protocol;

import java.util.Arrays;

public class Packet {
    public static final byte CURRENT_VERSION = 0x01;

    byte version;
    public PacketType type;
    public int taskId;
    final byte flags;
    public byte[] payload;

    public Packet(byte version, PacketType type, int taskId, byte flags, byte[] payload) {
        this.version = version;
        this.type = type;
        this.taskId = taskId;
        this.flags = flags;
        this.payload = payload != null ? payload : new byte[0];
    }

    public Packet(PacketType type, int taskId, byte[] payload) {
        this(CURRENT_VERSION, type, taskId, (byte) 0, payload);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;

        if (!(o instanceof Packet other)) return false;

        return version == other.version
                && type == other.type
                && taskId == other.taskId
                && flags == other.flags
                && Arrays.equals(payload, other.payload);
    }

    @Override
    public int hashCode() {
        int result = Byte.hashCode(version);
        result = 31 * result + type.hashCode();
        result = 31 * result + taskId;
        result = 31 * result + Byte.hashCode(flags);
        result = 31 * result + Arrays.hashCode(payload);
        return result;
    }

    @Override
    public String toString() {
        return "Packet{version=" + version + ", type=" + type + ", taskId=" + taskId
                + ", flags=" + flags + ", payloadLength=" + payload.length + "}";
    }
}
