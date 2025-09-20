package com.segments.offshoreproxy;

import java.util.ArrayList;
import java.util.List;

public class HttpRequestParser {
    private String method;
    private String path;
    private String version;
    private String host;
    private List<String> headers;
    private String body;

    public HttpRequestParser(String httpRequest) {
        parse(httpRequest);
    }

    private void parse(String httpRequest) {
        String[] lines = httpRequest.split("\r\n");
        headers = new ArrayList<>();

        if (lines.length == 0) {
            throw new IllegalArgumentException("Empty HTTP request");
        }

        String[] requestLine = lines[0].split(" ", 3);
        if (requestLine.length < 3) {
            throw new IllegalArgumentException("Invalid HTTP request line");
        }

        method = requestLine[0];
        path = requestLine[1];
        version = requestLine[2];

        int bodyStart = -1;
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isEmpty()) {
                bodyStart = i + 1;
                break;
            }

            headers.add(lines[i]);

            if (lines[i].toLowerCase().startsWith("host:")) {
                host = lines[i].substring(5).trim();
            }
        }

        if (bodyStart != -1 && bodyStart < lines.length) {
            StringBuilder bodyBuilder = new StringBuilder();
            for (int i = bodyStart; i < lines.length; i++) {
                if (i > bodyStart) {
                    bodyBuilder.append("\r\n");
                }
                bodyBuilder.append(lines[i]);
            }
            body = bodyBuilder.toString();
        }
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public String getVersion() {
        return version;
    }

    public String getHost() {
        return host;
    }

    public List<String> getHeaders() {
        return headers;
    }

    public String getBody() {
        return body;
    }
}