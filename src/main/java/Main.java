import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class Main {
  private static final Map<String, Entry> store = new ConcurrentHashMap<>();

  private static final Map<String, String> config = new ConcurrentHashMap<>();

  private static final Set<String> CONFIG_KEYS = Set.of("dir", "appendonly", "appenddirname", "appendfilename", "appendfsync");

  static {
    config.put("dir", System.getProperty("user.dir"));
    config.put("appendonly", "no");
    config.put("appenddirname", "appendonlydir");
    config.put("appendfilename", "appendonly.aof");
    config.put("appendfsync", "everysec");
  }

  private record Entry(String value, long expiresAt) {
    boolean isExpired() {
      return expiresAt != -1 && System.currentTimeMillis() >= expiresAt;
    }
  }

  private static void parseArgs(String[] args) {
    for (int i = 0; i + 1 < args.length; i++) {
      if (!args[i].startsWith("--")) {
        continue;
      }

      String name = args[i].substring(2).toLowerCase(Locale.ROOT);

      if (CONFIG_KEYS.contains(name)) {
        config.put(name, args[i+1]);
        i++;
      }
    }
  }
  public static void main(String[] args) {
    // You can use print statements as follows for debugging, they'll be visible
    // when running tests.
    System.out.println("Logs from your program will appear here!");

    parseArgs(args);

    int port = 6379;
    try (ServerSocket serverSocket = new ServerSocket(port);) {
      serverSocket.setReuseAddress(true);
      // Wait for connection from client.
      while (true) {
        Socket client = serverSocket.accept();

        new Thread(() -> handleClient(client)).start();
      }
    } catch (IOException e) {
      System.out.println("IOException: " + e.getMessage());
    }
  }

  private static void handleClient(Socket clientSocket) {
    try (Socket client = clientSocket) {

      InputStream input = client.getInputStream();

      while (true) {
        List<String> arguments = RespParser.readCommand(input);

        if (arguments == null)
          break;

        if (arguments.isEmpty())
          continue;

        String command = arguments.get(0).toUpperCase(Locale.ROOT); // makes command matching case-insensitive

        switch (command) {
          case "PING" -> {
            client.getOutputStream().write(
                "+PONG\r\n".getBytes(StandardCharsets.US_ASCII));
          }

          case "ECHO" -> {
            if (arguments.size() != 2) {
              client.getOutputStream().write(
                  "-ERR wrong number of arguments for 'echo' command\r\n"
                      .getBytes(StandardCharsets.US_ASCII));
              continue;
            }

            String message = arguments.get(1);

            byte[] response = RespEncoder.encodeBulkString(message);

            client.getOutputStream().write(response);
          }

          case "SET" -> {
            if (arguments.size() != 3 & arguments.size() != 5) {
              client.getOutputStream().write(
                  "-ERR wrong number of arguments for 'set' command\r\n"
                      .getBytes(StandardCharsets.US_ASCII));
              continue;
            }

            String key = arguments.get(1);
            String value = arguments.get(2);
            long expiresAt = -1;

            if (arguments.size() == 5) {
              String option = arguments.get(3).toUpperCase(Locale.ROOT);

              if (!option.equals("PX")) {
                client.getOutputStream().write(
                    "-ERR syntax error\r\n".getBytes(StandardCharsets.US_ASCII));
                continue;
              }

              try {
                long milliseconds = Long.parseLong(arguments.get(4));

                if (milliseconds <= 0) {
                  client.getOutputStream().write(
                      "-ERR invalid expire time in 'set' command\r\n"
                          .getBytes(StandardCharsets.US_ASCII));
                  continue;
                }

                expiresAt = System.currentTimeMillis() + milliseconds;
              } catch (NumberFormatException e) {
                client.getOutputStream().write(
                    "-ERR value is not an integer or out of range\r\n"
                        .getBytes(StandardCharsets.US_ASCII));
                continue;
              }
            }

            store.put(key, new Entry(value, expiresAt));

            client.getOutputStream().write(
                RespEncoder.encodeSimpleString("OK"));
          }

          case "GET" -> {
            if (arguments.size() != 2) {
              client.getOutputStream().write(
                  "-ERR wrong number of arguments for 'get' command\r\n"
                      .getBytes(StandardCharsets.US_ASCII));
              continue;
            }

            String key = arguments.get(1);
            Entry entry = store.get(key);

            if (entry != null && entry.isExpired()) {
              store.remove(key, entry);
              entry = null;
            }

            byte[] response = (entry == null)
                ? RespEncoder.encodeNullBulkString()
                : RespEncoder.encodeBulkString(entry.value());

            client.getOutputStream().write(response);
          }

          case "CONFIG" -> {
            if (arguments.size() != 3 || !arguments.get(1).equalsIgnoreCase("GET")) {
              client.getOutputStream().write(
                "-ERR wrong number of arguments for 'config' command\r\n"
                .getBytes(StandardCharsets.US_ASCII)
              );
              continue;
            }

            String name = arguments.get(2).toLowerCase(Locale.ROOT);
            String value = config.get(name);

            byte[] response = (value == null) 
            ? RespEncoder.encodeArray(List.of())
            : RespEncoder.encodeArray(List.of(name, value));

            client.getOutputStream().write(response);
          }

          default -> {
            client.getOutputStream().write(
                "-ERR unknown command\r\n"
                    .getBytes(StandardCharsets.US_ASCII));
          }
        }
      }
    } catch (IOException e) {
      System.out.println("Client connection error: " + e.getMessage());

    }
  }
}
