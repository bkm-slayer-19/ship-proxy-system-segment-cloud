package com.segments.offshoreproxy;

import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;
import java.util.logging.Level;

public class OffshoreProxyServer {
    private static final Logger logger = Logger.getLogger(OffshoreProxyServer.class.getName());
    private static final int DEFAULT_PORT = 9999;
    private ServerSocket serverSocket;
    private volatile boolean running = false;
    private ExecutorService executor;

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                logger.log(Level.WARNING, "Invalid port number, using default: " + DEFAULT_PORT);
            }
        }

        OffshoreProxyServer server = new OffshoreProxyServer();
        server.start(port);
    }

    public void start(int port) {
        try {
            serverSocket = new ServerSocket(port);
            running = true;
            executor = Executors.newCachedThreadPool();

            logger.info("Offshore Proxy Server started on port " + port);

            while (running) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    logger.info("New connection from: " + clientSocket.getRemoteSocketAddress());
                    executor.submit(new ClientHandler(clientSocket));
                } catch (SocketException e) {
                    if (running) {
                        logger.log(Level.SEVERE, "Error accepting connection", e);
                    }
                }
            }
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Error starting server", e);
        }
    }

    public void stop() {
        running = false;
        if (executor != null) {
            executor.shutdown();
        }
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                logger.log(Level.WARNING, "Error closing server socket", e);
            }
        }
    }

    private static class ClientHandler implements Runnable {
        private final Socket clientSocket;
        private final Logger logger = Logger.getLogger(ClientHandler.class.getName());

        public ClientHandler(Socket clientSocket) {
            this.clientSocket = clientSocket;
        }

        @Override
        public void run() {
            try (DataInputStream input = new DataInputStream(new BufferedInputStream(clientSocket.getInputStream()));
                 DataOutputStream output = new DataOutputStream(new BufferedOutputStream(clientSocket.getOutputStream()))) {

                logger.info("Handling client: " + clientSocket.getRemoteSocketAddress());

                while (!clientSocket.isClosed()) {
                    try {
                        int payloadLength = input.readInt();
                        byte type = input.readByte();

                        if (type != 0) {
                            logger.warning("Invalid message type: " + type);
                            continue;
                        }

                        byte[] payload = new byte[payloadLength];
                        input.readFully(payload);

                        String httpRequest = new String(payload, "UTF-8");
                        logger.info("Received HTTP request: " + httpRequest.split("\r\n")[0]);

                        byte[] response = processHttpRequest(httpRequest);

                        output.writeInt(response.length);
                        output.writeByte(1);
                        output.write(response);
                        output.flush();

                    } catch (EOFException e) {
                        logger.info("Client disconnected: " + clientSocket.getRemoteSocketAddress());
                        break;
                    } catch (IOException e) {
                        logger.log(Level.WARNING, "Error processing request", e);
                        break;
                    }
                }
            } catch (IOException e) {
                logger.log(Level.SEVERE, "Error handling client", e);
            } finally {
                try {
                    clientSocket.close();
                } catch (IOException e) {
                    logger.log(Level.WARNING, "Error closing client socket", e);
                }
            }
        }

        private byte[] processHttpRequest(String httpRequest) {
            try {
                HttpRequestParser parser = new HttpRequestParser(httpRequest);

                if ("CONNECT".equals(parser.getMethod())) {
                    return handleConnect(parser);
                } else {
                    return handleHttpRequest(parser);
                }
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Error processing HTTP request", e);
                return createErrorResponse(500, "Internal Server Error");
            }
        }

        private byte[] handleConnect(HttpRequestParser parser) {
            String[] hostPort = parser.getPath().split(":");
            String host = hostPort[0];
            int port = hostPort.length > 1 ? Integer.parseInt(hostPort[1]) : 443;

            try (Socket targetSocket = new Socket(host, port)) {
                return "HTTP/1.1 200 Connection Established\r\n\r\n".getBytes("UTF-8");
            } catch (IOException e) {
                logger.log(Level.WARNING, "Failed to connect to " + host + ":" + port, e);
                return createErrorResponse(502, "Bad Gateway");
            }
        }

        private byte[] handleHttpRequest(HttpRequestParser parser) {
            try {
                URL url = new URL(parser.getPath().startsWith("http") ? parser.getPath() : "http://" + parser.getHost() + parser.getPath());
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();

                connection.setRequestMethod(parser.getMethod());
                connection.setConnectTimeout(30000);
                connection.setReadTimeout(30000);

                for (String header : parser.getHeaders()) {
                    String[] parts = header.split(":", 2);
                    if (parts.length == 2 && !parts[0].trim().equalsIgnoreCase("Host")) {
                        connection.setRequestProperty(parts[0].trim(), parts[1].trim());
                    }
                }

                if (parser.getBody() != null && !parser.getBody().isEmpty()) {
                    connection.setDoOutput(true);
                    try (OutputStream os = connection.getOutputStream()) {
                        os.write(parser.getBody().getBytes("UTF-8"));
                    }
                }

                int responseCode = connection.getResponseCode();
                String responseMessage = connection.getResponseMessage();

                StringBuilder response = new StringBuilder();
                response.append("HTTP/1.1 ").append(responseCode).append(" ").append(responseMessage).append("\r\n");

                for (String key : connection.getHeaderFields().keySet()) {
                    if (key != null) {
                        for (String value : connection.getHeaderFields().get(key)) {
                            response.append(key).append(": ").append(value).append("\r\n");
                        }
                    }
                }
                response.append("\r\n");

                InputStream inputStream = responseCode >= 400 ? connection.getErrorStream() : connection.getInputStream();
                if (inputStream != null) {
                    ByteArrayOutputStream bodyStream = new ByteArrayOutputStream();
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = inputStream.read(buffer)) != -1) {
                        bodyStream.write(buffer, 0, bytesRead);
                    }
                    response.append(bodyStream.toString("UTF-8"));
                }

                return response.toString().getBytes("UTF-8");

            } catch (IOException e) {
                logger.log(Level.WARNING, "Error forwarding HTTP request", e);
                return createErrorResponse(502, "Bad Gateway");
            }
        }

        private byte[] createErrorResponse(int code, String message) {
            String response = "HTTP/1.1 " + code + " " + message + "\r\n" +
                            "Content-Type: text/plain\r\n" +
                            "Content-Length: " + message.length() + "\r\n" +
                            "\r\n" +
                            message;
            try {
                return response.getBytes("UTF-8");
            } catch (UnsupportedEncodingException e) {
                return response.getBytes();
            }
        }
    }
}