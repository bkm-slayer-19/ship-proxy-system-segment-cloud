package com.segments.shipproxy;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class ProxyRequest {
    private final long id;
    private final String httpRequest;
    private byte[] response;
    private final CountDownLatch responseLatch;

    public ProxyRequest(long id, String httpRequest) {
        this.id = id;
        this.httpRequest = httpRequest;
        this.responseLatch = new CountDownLatch(1);
    }

    public long getId() {
        return id;
    }

    public String getHttpRequest() {
        return httpRequest;
    }

    public void setResponse(byte[] response) {
        this.response = response;
        responseLatch.countDown();
    }

    public byte[] getResponse() throws InterruptedException {
        if (responseLatch.await(60, TimeUnit.SECONDS)) {
            return response;
        } else {
            throw new RuntimeException("Timeout waiting for response");
        }
    }
}