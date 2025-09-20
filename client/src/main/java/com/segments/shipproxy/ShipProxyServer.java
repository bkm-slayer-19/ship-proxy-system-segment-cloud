package com.segments.shipproxy;

import java.io.*;
import java.net.*;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;
import java.util.logging.Level;

public class ShipProxyServer {
    private static final Logger logger = Logger.getLogger(ShipProxyServer.class.getName());
    private static final int DEFAULT_PROXY_PORT = 8080;
    private static final int DEFAULT_OFFSHORE_PORT = 9999;
    private static final String DEFAULT_OFFSHORE_HOST = "localhost";

    private ServerSocket proxyServerSocket;
    private Socket offshoreConnection;
    private volatile boolean running = false;
    private ExecutorService httpExecutor;
    private ExecutorService tcpExecutor;
    private BlockingQueue<ProxyRequest> requestQueue;
    private String offshoreHost;
    private int offshorePort;
    private AtomicLong requestIdCounter;

    public static void main(String[] args) {
        String offshoreHost = System.getenv("OFFSHORE_HOST");
        if (offshoreHost == null) {
            offshoreHost = DEFAULT_OFFSHORE_HOST;
        }

        int proxyPort = DEFAULT_PROXY_PORT;
        int offshorePort = DEFAULT_OFFSHORE_PORT;

        if (args.length > 0) {
            try {
                proxyPort = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                logger.log(Level.WARNING, "Invalid proxy port, using default: " + DEFAULT_PROXY_PORT);
            }
        }

        if (args.length > 1) {
            offshoreHost = args[1];
        }

        if (args.length > 2) {
            try {
                offshorePort = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                logger.log(Level.WARNING, "Invalid offshore port, using default: " + DEFAULT_OFFSHORE_PORT);
            }
        }

        ShipProxyServer server = new ShipProxyServer(offshoreHost, offshorePort);
        server.start(proxyPort);
    }

    public ShipProxyServer(String offshoreHost, int offshorePort) {
        this.offshoreHost = offshoreHost;
        this.offshorePort = offshorePort;
        this.requestQueue = new LinkedBlockingQueue<>();
        this.requestIdCounter = new AtomicLong(0);
    }

    public void start(int proxyPort) {
        try {
            proxyServerSocket = new ServerSocket(proxyPort);
            running = true;
            httpExecutor = Executors.newCachedThreadPool();
            tcpExecutor = Executors.newSingleThreadExecutor();

            logger.info("Ship Proxy Server started on port " + proxyPort);
            logger.info("Connecting to offshore proxy at " + offshoreHost + ":" + offshorePort);

            tcpExecutor.submit(new OffshoreConnectionHandler());

            while (running) {
                try {
                    Socket clientSocket = proxyServerSocket.accept();
                    logger.info("New HTTP client connection: " + clientSocket.getRemoteSocketAddress());
                    httpExecutor.submit(new HttpClientHandler(clientSocket));
                } catch (SocketException e) {
                    if (running) {
                        logger.log(Level.SEVERE, "Error accepting HTTP connection", e);
                    }
                }
            }
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Error starting proxy server", e);
        }
    }

    public void stop() {
        running = false;
        if (httpExecutor != null) {
            httpExecutor.shutdown();
        }
        if (tcpExecutor != null) {
            tcpExecutor.shutdown();
        }
        if (proxyServerSocket != null) {
            try {
                proxyServerSocket.close();
            } catch (IOException e) {
                logger.log(Level.WARNING, "Error closing proxy server socket", e);
            }
        }
        if (offshoreConnection != null) {
            try {
                offshoreConnection.close();
            } catch (IOException e) {
                logger.log(Level.WARNING, "Error closing offshore connection", e);
            }
        }
    }

    private class HttpClientHandler implements Runnable {
        private final Socket clientSocket;
        private final Logger logger = Logger.getLogger(HttpClientHandler.class.getName());

        public HttpClientHandler(Socket clientSocket) {
            this.clientSocket = clientSocket;
        }

        @Override
        public void run() {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                 OutputStream clientOutput = clientSocket.getOutputStream()) {

                StringBuilder requestBuilder = new StringBuilder();
                String line;
                int contentLength = 0;
                boolean isConnect = false;

                while ((line = reader.readLine()) != null) {
                    requestBuilder.append(line).append("\r\n");

                    if (line.startsWith("CONNECT ")) {
                        isConnect = true;
                    }

                    if (line.toLowerCase().startsWith("content-length:")) {
                        contentLength = Integer.parseInt(line.substring(15).trim());
                    }

                    if (line.isEmpty()) {
                        break;
                    }
                }

                if (contentLength > 0) {
                    char[] body = new char[contentLength];
                    reader.read(body, 0, contentLength);
                    requestBuilder.append(new String(body));
                }

                String httpRequest = requestBuilder.toString();
                logger.info("Received HTTP request: " + httpRequest.split("\r\n")[0]);

                if (isConnect) {
                    handleConnectRequest(httpRequest, clientOutput);
                } else {
                    handleHttpRequest(httpRequest, clientOutput);
                }

            } catch (IOException e) {
                logger.log(Level.WARNING, "Error handling HTTP client", e);
            } finally {
                try {
                    clientSocket.close();
                } catch (IOException e) {
                    logger.log(Level.WARNING, "Error closing client socket", e);
                }
            }
        }

        private void handleConnectRequest(String httpRequest, OutputStream clientOutput) throws IOException {
            ProxyRequest request = new ProxyRequest(requestIdCounter.incrementAndGet(), httpRequest);

            try {
                requestQueue.put(request);
                byte[] response = request.getResponse();

                if (new String(response, "UTF-8").startsWith("HTTP/1.1 200")) {
                    clientOutput.write(response);
                    clientOutput.flush();

                    handleTunneling(clientSocket);
                } else {
                    clientOutput.write(response);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.log(Level.WARNING, "Interrupted while queuing CONNECT request", e);
            }
        }

        private void handleHttpRequest(String httpRequest, OutputStream clientOutput) throws IOException {
            ProxyRequest request = new ProxyRequest(requestIdCounter.incrementAndGet(), httpRequest);

            try {
                requestQueue.put(request);
                byte[] response = request.getResponse();
                clientOutput.write(response);
                clientOutput.flush();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.log(Level.WARNING, "Interrupted while queuing HTTP request", e);
            }
        }

        private void handleTunneling(Socket clientSocket) {
            logger.info("Starting HTTPS tunnel for: " + clientSocket.getRemoteSocketAddress());
        }
    }

    private class OffshoreConnectionHandler implements Runnable {
        private final Logger logger = Logger.getLogger(OffshoreConnectionHandler.class.getName());
        private DataInputStream offshoreInput;
        private DataOutputStream offshoreOutput;

        @Override
        public void run() {
            while (running) {
                try {
                    connectToOffshore();
                    processRequests();
                } catch (IOException e) {
                    logger.log(Level.SEVERE, "Lost connection to offshore proxy, reconnecting...", e);
                    try {
                        Thread.sleep(5000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        private void connectToOffshore() throws IOException {
            if (offshoreConnection != null && !offshoreConnection.isClosed()) {
                return;
            }

            offshoreConnection = new Socket(offshoreHost, offshorePort);
            offshoreInput = new DataInputStream(new BufferedInputStream(offshoreConnection.getInputStream()));
            offshoreOutput = new DataOutputStream(new BufferedOutputStream(offshoreConnection.getOutputStream()));

            logger.info("Connected to offshore proxy: " + offshoreConnection.getRemoteSocketAddress());
        }

        private void processRequests() throws IOException {
            while (running && !offshoreConnection.isClosed()) {
                try {
                    ProxyRequest request = requestQueue.take();

                    byte[] requestBytes = request.getHttpRequest().getBytes("UTF-8");

                    offshoreOutput.writeInt(requestBytes.length);
                    offshoreOutput.writeByte(0);
                    offshoreOutput.write(requestBytes);
                    offshoreOutput.flush();

                    logger.info("Sent request " + request.getId() + " to offshore proxy");

                    int responseLength = offshoreInput.readInt();
                    byte responseType = offshoreInput.readByte();

                    if (responseType != 1) {
                        logger.warning("Invalid response type: " + responseType);
                        continue;
                    }

                    byte[] responseBytes = new byte[responseLength];
                    offshoreInput.readFully(responseBytes);

                    request.setResponse(responseBytes);
                    logger.info("Received response for request " + request.getId());

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.info("Request processing interrupted");
                    break;
                } catch (EOFException e) {
                    logger.warning("Offshore connection closed unexpectedly");
                    throw new IOException("Connection lost", e);
                }
            }
        }
    }
}