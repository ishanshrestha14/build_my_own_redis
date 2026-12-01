import java.nio.charset.StandardCharsets;

public class RespEncoder {
    public static byte[] encodeBulkString(String value) {
        byte[] data = value.getBytes(StandardCharsets.UTF_8);

        String header = "$" + data.length + "\r\n";
        
        byte[] headerBytes = header.getBytes(StandardCharsets.US_ASCII);
        byte[] terminator = "\r\n".getBytes(StandardCharsets.US_ASCII);

        byte[] response = new byte[
                headerBytes.length + data.length + terminator.length
        ];

        System.arraycopy(headerBytes, 0, response, 0, headerBytes.length);
        System.arraycopy(data, 0, response, headerBytes.length, data.length);
        System.arraycopy(
                terminator, 0, response,
                headerBytes.length + data.length, terminator.length
        );

        return response;
    }

    public static byte[] encodeSimpleString(String value) {
        return ("+" + value + "\r\n").getBytes(StandardCharsets.US_ASCII);
    }

    public static byte[] encodeNullBulkString() {
        return "$-1\r\n".getBytes(StandardCharsets.US_ASCII);
    }
}
