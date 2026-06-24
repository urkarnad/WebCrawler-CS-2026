package crawler.protocol;

//packet_type: 2 bytes

public enum PacketType {
    NEW_TASK(0x0001),
    FETCH_TASK(0x0002),
    TASK_RESULT(0x0003),
    HEARTBEAT(0x0004),
    AUTH(0x0005),
    GET_RESULT(0x0006),
    REGISTER(0x0007),
    BLACKLIST_ADD(0x0010),
    KICK_WORKER(0x0011),
    GET_STATS(0x0012),
    RETRY_TASK(0x0013),
    GET_WORKERS(0x0014),
    CANCEL_TASK(0x0015),
    BROADCAST(0x00FF);

    private final int code;

    PacketType(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static PacketType fromCode(int code) {
        for (PacketType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown packet type code: 0x" + Integer.toHexString(code));
    }
}
