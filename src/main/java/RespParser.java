import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class RespParser {
    public static List<String> readCommand(InputStream input) throws IOException {
        String header = readLine(input);

        if (header == null)
            return null;

        if (!header.startsWith("*")) {
            throw new IOException("Expected RESP array");
        }

        int count = Integer.parseInt(header.substring(1));
        List<String> arguments = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            String bulkHeader = readLine(input);

            if (bulkHeader == null || !bulkHeader.startsWith("$")) {
                throw new IOException("Expected RESP bulk string");
            }

            int length = Integer.parseInt(bulkHeader.substring(1));

            if (length < 0) {
                throw new IOException("Null bulk strings are not supported");
            }

            byte[] data = input.readNBytes(length);

            if (data.length != length) {
                throw new EOFException("Incomplete bulk string");
            }

            int cr = input.read();
            int lf = input.read();

            if (cr != '\r' || lf != '\n') {
                throw new IOException("Invalid bulk string terminator");
            }

            arguments.add(new String(data, StandardCharsets.UTF_8));
        }

        return arguments;
    }

    private static String readLine(InputStream input) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        while (true) {
            int current = input.read();

            if (current == -1) {
                if (buffer.size() == 0) {
                    return null;
                }
                throw new EOFException("Incomplete RESP line");
            }

            if (current == '\r') {
                int next = input.read();

                if (next != '\n') {
                    throw new IOException("Expected LF after CR");
                }

                return buffer.toString(StandardCharsets.US_ASCII);
            }

            buffer.write(current);
        }
    }
}
