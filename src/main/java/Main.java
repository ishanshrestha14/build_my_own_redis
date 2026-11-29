import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

public class Main {
  public static void main(String[] args) {
    // You can use print statements as follows for debugging, they'll be visible
    // when running tests.
    System.out.println("Logs from your program will appear here!");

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
                  .getBytes(StandardCharsets.US_ASCII)
              );
              continue;
            }

            String message = arguments.get(1);

            byte[] response = RespEncoder.encodeBulkString(message);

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
